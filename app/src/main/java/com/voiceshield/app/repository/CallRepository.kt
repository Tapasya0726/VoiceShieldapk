package com.voiceshield.app.repository

import com.voiceshield.app.model.CallConnectionState
import com.voiceshield.app.model.CallSessionState
import com.voiceshield.app.model.Contact
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

interface CallRepository {
    val sessionState: StateFlow<CallSessionState>
    
    fun startOutgoingCall(contact: Contact)
    fun triggerIncomingCall(contact: Contact)
    fun answerIncomingCall()
    fun declineIncomingCall()
    fun endCall()
    
    // Audio/Feature controls
    fun setMuted(muted: Boolean)
    fun setSpeakerEnabled(enabled: Boolean)
    fun setHold(enabled: Boolean)
    fun sendDtmf(digit: Char)
}

class MockCallRepository : CallRepository {
    private val _sessionState = MutableStateFlow(CallSessionState())
    override val sessionState = _sessionState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var durationJob: Job? = null

    override fun startOutgoingCall(contact: Contact) {
        _sessionState.value = CallSessionState(
            callId = UUID.randomUUID().toString(),
            contact = contact,
            connectionState = CallConnectionState.CONNECTING
        )
        
        scope.launch {
            delay(3000)
            if (_sessionState.value.connectionState == CallConnectionState.CONNECTING) {
                startActiveCall()
            }
        }
    }

    private fun startActiveCall() {
        _sessionState.value = _sessionState.value.copy(
            connectionState = CallConnectionState.ACTIVE
        )
        startDurationTimer()
    }

    private fun startDurationTimer() {
        durationJob?.cancel()
        durationJob = scope.launch {
            while (isActive) {
                delay(1000)
                if (_sessionState.value.connectionState == CallConnectionState.ACTIVE) {
                    _sessionState.value = _sessionState.value.copy(
                        durationSeconds = _sessionState.value.durationSeconds + 1
                    )
                }
            }
        }
    }

    override fun triggerIncomingCall(contact: Contact) {
        _sessionState.value = CallSessionState(
            callId = UUID.randomUUID().toString(),
            incomingContact = contact,
            connectionState = CallConnectionState.CONNECTING // In incoming mode, we use incomingContact
        )
    }

    override fun answerIncomingCall() {
        val incoming = _sessionState.value.incomingContact ?: return
        _sessionState.value = _sessionState.value.copy(
            contact = incoming,
            incomingContact = null,
            connectionState = CallConnectionState.ACTIVE
        )
        startDurationTimer()
    }

    override fun declineIncomingCall() {
        _sessionState.value = CallSessionState(connectionState = CallConnectionState.IDLE)
        durationJob?.cancel()
    }

    override fun endCall() {
        _sessionState.value = _sessionState.value.copy(connectionState = CallConnectionState.ENDED)
        durationJob?.cancel()
        scope.launch {
            delay(500) // Brief delay for End screen to capture final result
            // Final transition to IDLE is usually handled by navigation/VM
        }
    }

    override fun setMuted(muted: Boolean) {
        _sessionState.value = _sessionState.value.copy(isMuted = muted)
    }

    override fun setSpeakerEnabled(enabled: Boolean) {
        _sessionState.value = _sessionState.value.copy(isSpeakerEnabled = enabled)
    }

    override fun setHold(enabled: Boolean) {
        val newState = if (enabled) CallConnectionState.ON_HOLD else CallConnectionState.ACTIVE
        _sessionState.value = _sessionState.value.copy(connectionState = newState)
    }

    override fun sendDtmf(digit: Char) {
        _sessionState.value = _sessionState.value.copy(
            keypadDigits = _sessionState.value.keypadDigits + digit
        )
    }
}
