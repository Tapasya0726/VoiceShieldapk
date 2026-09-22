package com.voiceshield.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voiceshield.app.model.CallAnalysisState
import com.voiceshield.app.model.CallConnectionState
import com.voiceshield.app.model.CallHistoryEntry
import com.voiceshield.app.model.CallSessionState
import com.voiceshield.app.model.Contact
import com.voiceshield.app.repository.Repositories
import com.voiceshield.app.repository.WebRtcCallRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID
import com.google.firebase.auth.FirebaseAuth

class CallViewModel(application: Application) : AndroidViewModel(application) {

    private val callRepository = Repositories.getCallRepository(application)
    private val analysisRepository = Repositories.analysisRepository

    val sessionState = callRepository.sessionState.stateIn(viewModelScope, SharingStarted.Eagerly,
        CallSessionState()
    )
    val callAnalysisState = analysisRepository.observeAnalysis().stateIn(viewModelScope, SharingStarted.Eagerly, CallAnalysisState())

    private var lastCompletedHistoryEntry: CallHistoryEntry? = null

    init {
        viewModelScope.launch {
            sessionState.collectLatest { state ->
                when (state.connectionState) {
                    CallConnectionState.ACTIVE -> {
                        analysisRepository.startAnalysis(state.callId ?: "")
                    }
                    CallConnectionState.ENDED -> {
                        val finalAnalysis = callAnalysisState.value
                        val contact = state.contact
                        val finalDuration = state.durationSeconds
                        val uid = FirebaseAuth.getInstance().currentUser?.uid
                        
                        if (uid != null && contact != null) {
                            Log.d("CallVM", "CALL_RECORDED callId=${state.callId} duration=$finalDuration")
                            lastCompletedHistoryEntry = CallHistoryEntry(
                                id = state.callId ?: UUID.randomUUID().toString(),
                                firebaseUid = uid,
                                contactName = contact.name,
                                contactVoiceShieldId = contact.voiceShieldId,
                                timestamp = System.currentTimeMillis(),
                                durationSeconds = finalDuration,
                                finalState = finalAnalysis.state,
                                finalRiskScore = finalAnalysis.riskScore
                            )
                        }
                        analysisRepository.stopAnalysis()
                    }
                    CallConnectionState.IDLE -> {
                        analysisRepository.stopAnalysis()
                    }
                    else -> {}
                }
            }
        }
    }

    fun startOutgoingCall(contact: Contact) {
        callRepository.startOutgoingCall(contact)
    }

    fun triggerDemoIncomingCall(contact: Contact) {
        callRepository.triggerIncomingCall(contact)
    }

    fun answerIncomingCall() {
        callRepository.answerIncomingCall()
    }

    fun declineIncomingCall() {
        callRepository.declineIncomingCall()
    }

    fun endCall() {
        callRepository.endCall()
    }

    // Controls
    fun toggleMute() {
        callRepository.setMuted(!sessionState.value.isMuted)
    }

    fun toggleSpeaker() {
        callRepository.setSpeakerEnabled(!sessionState.value.isSpeakerEnabled)
    }

    fun toggleHold() {
        val isCurrentlyHold = sessionState.value.connectionState == CallConnectionState.ON_HOLD
        callRepository.setHold(!isCurrentlyHold)
    }

    fun sendDtmf(digit: Char) {
        callRepository.sendDtmf(digit)
    }

    fun getFinalCallResult(): CallHistoryEntry? = lastCompletedHistoryEntry
    
    fun clearFinalCallResult() {
        lastCompletedHistoryEntry = null
        (callRepository as? WebRtcCallRepository)?.resetToIdle()
    }
}
