package com.voiceshield.app.webrtc

import android.content.Context
import android.util.Log
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription

class WebRtcManager(private val context: Context) {
    companion object {
        private const val TAG = "WebRtcManager"
    }

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    // Strong ref so native ICE callbacks are not lost after preparePeerConnection() returns.
    private var peerConnectionObserver: PeerConnection.Observer? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    init {
        initFactory()
    }

    private fun initFactory() {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context)
                .setFieldTrials("WebRTC-IntelVP8/Enabled/")
                .setEnableInternalTracer(true)
                .createInitializationOptions()
        )

        val options = PeerConnectionFactory.Options()
        val defaultVideoEncoderFactory = DefaultVideoEncoderFactory(
            null, true, true
        )
        val defaultVideoDecoderFactory = DefaultVideoDecoderFactory(null)

        factory = PeerConnectionFactory.builder()
            .setOptions(options)
            .setVideoEncoderFactory(defaultVideoEncoderFactory)
            .setVideoDecoderFactory(defaultVideoDecoderFactory)
            .createPeerConnectionFactory()
    }

    fun createPeerConnection(observer: PeerConnection.Observer): PeerConnection? {
        // Close previous on this thread so a queued close cannot replace the new PC.
        closeInternal()

        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN

        peerConnectionObserver = observer
        val pc = factory?.createPeerConnection(rtcConfig, observer)
        peerConnection = pc
        Log.d(TAG, "PC_CREATED iceServers=${iceServers.size} attachedObserver=${pc != null}")
        return pc
    }

    fun startLocalAudio() {
        val audioConstraints = MediaConstraints()
        localAudioSource = factory?.createAudioSource(audioConstraints)
        localAudioTrack = factory?.createAudioTrack("ARDAMSa0", localAudioSource)
        localAudioTrack?.setEnabled(true)
    }

    fun getLocalAudioTrack(): AudioTrack? = localAudioTrack

    fun addLocalAudioTrack(pc: PeerConnection): Boolean {
        val track = localAudioTrack ?: return false
        pc.addTrack(track, listOf("ARDAMS"))
        return true
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun createOffer(observer: SdpObserver) {
        val constraints = MediaConstraints()
        constraints.mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        peerConnection?.createOffer(observer, constraints)
    }

    fun createAnswer(observer: SdpObserver) {
        val constraints = MediaConstraints()
        constraints.mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        peerConnection?.createAnswer(observer, constraints)
    }

    fun setLocalDescription(observer: SdpObserver, sdp: SessionDescription) {
        val pc = peerConnection
        if (pc == null) {
            Log.e(TAG, "SET_LOCAL_DESC skipped: PeerConnection is null")
            return
        }
        pc.setLocalDescription(observer, sdp)
    }

    fun setRemoteDescription(observer: SdpObserver, sdp: SessionDescription) {
        peerConnection?.setRemoteDescription(observer, sdp)
    }

    fun addIceCandidate(candidate: IceCandidate) {
        peerConnection?.addIceCandidate(candidate)
    }

    fun close() {
        closeInternal()
    }

    private fun closeInternal() {
        peerConnection?.close()
        peerConnection = null
        peerConnectionObserver = null
        localAudioSource?.dispose()
        localAudioSource = null
        localAudioTrack = null
    }
}
