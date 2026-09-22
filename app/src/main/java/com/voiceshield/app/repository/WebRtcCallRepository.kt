package com.voiceshield.app.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.voiceshield.app.model.*
import com.voiceshield.app.webrtc.WebRtcManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.webrtc.*
import java.util.UUID

class WebRtcCallRepository(
    private val context: Context,
    private val signalingRepository: SignalingRepository
) : CallRepository {

    private val TAG = "WebRtcRepo"
    private val webRtcManager = WebRtcManager(context)
    private val backendWebSocketRepository = BackendWebSocketRepository()
    private val _sessionState = MutableStateFlow(CallSessionState())
    override val sessionState = _sessionState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var durationJob: Job? = null
    
    // User Identity
    private var currentVoiceShieldId: String? = null
    private var currentFirebaseUid: String? = null
    private var currentUserName: String = "VoiceShield User"
    
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    
    // Session context
    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private var isRemoteDescriptionSet = false
    private var isInitialized = false
    private var signalingCollectionJob: Job? = null
    private var peerConnectionObserver: PeerConnection.Observer? = null

    fun initialize(vsId: String, firebaseUid: String, name: String) {
        if (isInitialized && currentVoiceShieldId == vsId) {
            Log.d(TAG, "WEBRTC: REPOSITORY_INIT_SKIPPED vsId=$vsId")
            return
        }
        
        cleanup() // Full reset before starting new session
        
        Log.d(TAG, "WEBRTC: REPOSITORY_INIT vsId=$vsId uid=$firebaseUid name=$name")
        currentVoiceShieldId = vsId
        currentFirebaseUid = firebaseUid
        currentUserName = name
        
        signalingRepository.init(vsId)
        
        signalingCollectionJob = scope.launch {
            signalingRepository.events.collect { event ->
                handleSignalingEvent(event)
            }
        }
        isInitialized = true
    }

    fun cleanup() {
        Log.d(TAG, "WEBRTC: REPOSITORY_CLEANUP")
        backendWebSocketRepository.disconnect()
        signalingCollectionJob?.cancel()
        signalingCollectionJob = null
        
        stopDurationTimer()
        webRtcManager.close()
        peerConnectionObserver = null
        
        currentVoiceShieldId?.let { signalingRepository.clear(it) }
        
        _sessionState.value = CallSessionState()
        pendingIceCandidates.clear()
        isRemoteDescriptionSet = false
        isInitialized = false
        
        // Restore audio
        audioManager.mode = AudioManager.MODE_NORMAL
        audioManager.isSpeakerphoneOn = false
    }

    private fun handleSignalingEvent(event: SignalingEvent) {
        val activeCallId = _sessionState.value.callId
        
        // 1. If IDLE and receiving OFFER, start a new session
        if (event is SignalingEvent.Offer && _sessionState.value.connectionState == CallConnectionState.IDLE) {
            Log.d(TAG, "INCOMING_OFFER callId=${event.callId} caller=${event.callerName}")
            val contact = Contact(event.callerVoiceShieldId, event.callerName, null, event.callerVoiceShieldId, null, true)
            _sessionState.value = CallSessionState(
                callId = event.callId,
                incomingContact = contact,
                contact = contact,
                direction = CallDirection.INCOMING,
                connectionState = CallConnectionState.RINGING
            )
            preparePeerConnection(event.callId)
            
            val sdp = SessionDescription(SessionDescription.Type.OFFER, event.sdp)
            webRtcManager.setRemoteDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    Log.d(TAG, "REMOTE_OFFER_SET callId=${event.callId}")
                    isRemoteDescriptionSet = true
                    drainIceCandidates(event.callId)
                }
            }, sdp)
            return
        }

        // 2. For all other events, verify callId matches active session
        if (activeCallId == null || event.callId != activeCallId) {
            Log.w(TAG, "SIGNAL_IGNORED_MISMATCH active=$activeCallId event=${event.callId} type=${event::class.simpleName}")
            return
        }

        when (event) {
            is SignalingEvent.Answer -> {
                Log.d(TAG, "ANSWER_RECEIVED callId=${event.callId}")
                val sdp = SessionDescription(SessionDescription.Type.ANSWER, event.sdp)
                webRtcManager.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        Log.d(TAG, "REMOTE_ANSWER_SET callId=${event.callId}")
                        isRemoteDescriptionSet = true
                        drainIceCandidates(event.callId)
                    }
                }, sdp)
            }
            is SignalingEvent.IceCandidate -> {
                val candidate = IceCandidate(event.sdpMid, event.sdpMLineIndex, event.sdp)
                if (isRemoteDescriptionSet) {
                    Log.d(TAG, "ICE_ADDED callId=${event.callId} mid=${event.sdpMid}")
                    webRtcManager.addIceCandidate(candidate)
                } else {
                    Log.d(TAG, "ICE_QUEUED callId=${event.callId} mid=${event.sdpMid}")
                    pendingIceCandidates.add(candidate)
                }
            }
            is SignalingEvent.Hangup -> {
                Log.d(TAG, "HANGUP_RECEIVED callId=${event.callId}")
                endCallLocally()
            }
            else -> {}
        }
    }

    private fun drainIceCandidates(callId: String) {
        Log.d(TAG, "ICE_DRAIN callId=$callId count=${pendingIceCandidates.size}")
        pendingIceCandidates.forEach {
            webRtcManager.addIceCandidate(it)
        }
        pendingIceCandidates.clear()
    }

    private fun preparePeerConnection(callId: String) {
        Log.d(TAG, "PREPARE_PC callId=$callId")
        isRemoteDescriptionSet = false
        pendingIceCandidates.clear()
        
        val observer = object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                Log.d(TAG, "ICE_GENERATED callId=$callId mid=${candidate?.sdpMid} mLine=${candidate?.sdpMLineIndex}")
                candidate?.let {
                    val target = _sessionState.value.contact?.voiceShieldId
                    if (target != null) {
                        signalingRepository.sendIceCandidate(target, callId, it.sdp, it.sdpMid, it.sdpMLineIndex)
                    }
                }
            }
            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                Log.d(TAG, "PC_STATE callId=$callId state=$newState")
                if (newState == PeerConnection.PeerConnectionState.CONNECTED) {
                    onCallConnected(callId)
                } else if (newState == PeerConnection.PeerConnectionState.FAILED) {
                    onCallFailed(callId)
                }
            }
            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                Log.d(TAG, "ICE_CONNECTION_STATE callId=$callId state=$newState")
                if (newState == PeerConnection.IceConnectionState.CONNECTED || newState == PeerConnection.IceConnectionState.COMPLETED) {
                    onCallConnected(callId)
                }
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                Log.d(TAG, "ICE_GATHERING_STATE callId=$callId state=$newState")
            }
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                Log.d(TAG, "REMOTE_TRACK_ADDED callId=$callId")
            }
        }
        peerConnectionObserver = observer

        val pc = webRtcManager.createPeerConnection(observer)

        if (pc != null && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            webRtcManager.startLocalAudio()
            if (webRtcManager.addLocalAudioTrack(pc)) {
                Log.d(TAG, "LOCAL_AUDIO_ADDED callId=$callId")
            }
        }
        
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = false
    }

    private fun onCallConnected(callId: String) {
        if (_sessionState.value.callId != callId || _sessionState.value.connectionState == CallConnectionState.ACTIVE) return
        
        Log.d(TAG, "CALL_ACTIVE callId=$callId")
        backendWebSocketRepository.connect(callId)
        val start = System.currentTimeMillis()
        _sessionState.value = _sessionState.value.copy(
            connectionState = CallConnectionState.ACTIVE,
            startedAtMillis = start,
            durationSeconds = 0
        )
        startDurationTimer()
    }

    private fun onCallFailed(callId: String) {
        if (_sessionState.value.callId != callId) return
        Log.e(TAG, "CALL_FAILED callId=$callId")
        _sessionState.value = _sessionState.value.copy(connectionState = CallConnectionState.FAILED)
    }

    override fun startOutgoingCall(contact: Contact) {
        val callId = UUID.randomUUID().toString()
        Log.d(TAG, "OUTGOING_START to=${contact.name} callId=$callId")
        
        _sessionState.value = CallSessionState(
            callId = callId,
            contact = contact,
            direction = CallDirection.OUTGOING,
            connectionState = CallConnectionState.CONNECTING
        )
        
        preparePeerConnection(callId)
        
        webRtcManager.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp?.let {
                    webRtcManager.setLocalDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            Log.d(TAG, "OFFER_SENT callId=$callId")
                            signalingRepository.sendOffer(
                                targetId = contact.voiceShieldId,
                                callId = callId,
                                sdp = sdp.description,
                                callerName = currentUserName,
                                callerVoiceShieldId = currentVoiceShieldId ?: "VS-ID"
                            )
                        }
                    }, it)
                }
            }
        })
    }

    override fun triggerIncomingCall(contact: Contact) {
        // Not used for real signaling
    }

    override fun answerIncomingCall() {
        val callId = _sessionState.value.callId ?: return
        val caller = _sessionState.value.contact ?: return
        
        Log.d(TAG, "ANSWER_START callId=$callId")
        _sessionState.value = _sessionState.value.copy(
            connectionState = CallConnectionState.CONNECTING
        )
        
        webRtcManager.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp?.let {
                    webRtcManager.setLocalDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            Log.d(TAG, "ANSWER_SENT callId=$callId")
                            signalingRepository.sendAnswer(caller.voiceShieldId, callId, it.description)
                        }
                    }, it)
                }
            }
        })
    }

    override fun declineIncomingCall() {
        val callId = _sessionState.value.callId ?: return
        val caller = _sessionState.value.contact ?: return
        Log.d(TAG, "DECLINE_CALL callId=$callId")
        signalingRepository.sendHangup(caller.voiceShieldId, callId)
        endCallLocally()
    }

    override fun endCall() {
        val callId = _sessionState.value.callId ?: return
        val otherSide = _sessionState.value.contact?.voiceShieldId
        Log.d(TAG, "END_CALL callId=$callId")
        otherSide?.let { signalingRepository.sendHangup(it, callId) }
        endCallLocally()
    }

    private fun endCallLocally() {
        backendWebSocketRepository.disconnect()
        val end = System.currentTimeMillis()
        val start = _sessionState.value.startedAtMillis
        val duration = if (start != null) (end - start) / 1000 else _sessionState.value.durationSeconds
        
        Log.d(TAG, "CALL_ENDED_LOCALLY callId=${_sessionState.value.callId} duration=$duration")
        
        _sessionState.value = _sessionState.value.copy(
            connectionState = CallConnectionState.ENDED,
            endedAtMillis = end,
            durationSeconds = duration
        )
        
        stopDurationTimer()
        webRtcManager.close()
        peerConnectionObserver = null
        
        audioManager.mode = AudioManager.MODE_NORMAL
        audioManager.isSpeakerphoneOn = false

        // IDLE reset handled in cleanup() or explicitly after UI captures result
    }
    
    fun resetToIdle() {
        _sessionState.value = CallSessionState(connectionState = CallConnectionState.IDLE)
    }

    private fun startDurationTimer() {
        stopDurationTimer()
        val start = _sessionState.value.startedAtMillis ?: System.currentTimeMillis()
        durationJob = scope.launch {
            while (isActive) {
                delay(1000)
                if (_sessionState.value.connectionState == CallConnectionState.ACTIVE) {
                    val now = System.currentTimeMillis()
                    _sessionState.value = _sessionState.value.copy(
                        durationSeconds = (now - start) / 1000
                    )
                }
            }
        }
    }

    private fun stopDurationTimer() {
        durationJob?.cancel()
        durationJob = null
    }

    override fun setMuted(muted: Boolean) {
        webRtcManager.setMuted(muted)
        _sessionState.value = _sessionState.value.copy(isMuted = muted)
    }

    override fun setSpeakerEnabled(enabled: Boolean) {
        audioManager.isSpeakerphoneOn = enabled
        _sessionState.value = _sessionState.value.copy(isSpeakerEnabled = enabled)
    }

    override fun setHold(enabled: Boolean) {
        val newState = if (enabled) CallConnectionState.ON_HOLD else CallConnectionState.ACTIVE
        _sessionState.value = _sessionState.value.copy(connectionState = newState)
        webRtcManager.setMuted(enabled)
    }

    override fun sendDtmf(digit: Char) {
        _sessionState.value = _sessionState.value.copy(
            keypadDigits = _sessionState.value.keypadDigits + digit
        )
    }

    open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) { Log.e("WebRtcRepo", "SDP_CREATE_FAIL error=$error") }
        override fun onSetFailure(error: String?) { Log.e("WebRtcRepo", "SDP_SET_FAIL error=$error") }
    }
}
