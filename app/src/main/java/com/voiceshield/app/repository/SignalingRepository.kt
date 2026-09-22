package com.voiceshield.app.repository

import com.google.firebase.database.*
import com.voiceshield.app.model.Contact
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import android.util.Log

sealed class SignalingEvent {
    abstract val callId: String

    data class Offer(
        override val callId: String,
        val sdp: String,
        val callerId: String, // VoiceShield ID
        val callerName: String,
        val callerVoiceShieldId: String
    ) : SignalingEvent()

    data class Answer(
        override val callId: String,
        val sdp: String
    ) : SignalingEvent()

    data class IceCandidate(
        override val callId: String,
        val sdp: String,
        val sdpMid: String,
        val sdpMLineIndex: Int
    ) : SignalingEvent()

    data class Hangup(override val callId: String) : SignalingEvent()
}

interface SignalingRepository {
    val events: Flow<SignalingEvent>
    fun init(userId: String)
    fun sendOffer(targetId: String, callId: String, sdp: String, callerName: String, callerVoiceShieldId: String)
    fun sendAnswer(targetId: String, callId: String, sdp: String)
    fun sendIceCandidate(targetId: String, callId: String, sdp: String, sdpMid: String, sdpMLineIndex: Int)
    fun sendHangup(targetId: String, callId: String)
    fun clear(userId: String)
}

class FirebaseSignalingRepository(private val firebaseDatabase: FirebaseDatabase) : SignalingRepository {
    private val database = firebaseDatabase.reference.child("calls")
    private val _events = Channel<SignalingEvent>(Channel.BUFFERED)
    override val events = _events.receiveAsFlow()
    
    private var currentUserId: String? = null
    private var listener: ValueEventListener? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun init(userId: String) {
        if (currentUserId == userId && listener != null) {
            Log.d("FirebaseSignaling", "SIGNALING_ALREADY_INIT uid=$userId")
            return
        }
        
        shutdownListener()
        
        currentUserId = userId
        Log.d("FirebaseSignaling", "SIGNALING_INIT uid=$userId path=/calls/$userId")
        
        listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.value == null) return
                snapshot.children.forEach { child ->
                    val type = child.child("type").getValue(String::class.java)
                    val callId = child.child("callId").getValue(String::class.java) ?: "unknown_call"
                    
                    Log.d("FirebaseSignaling", "SIGNAL_RECEIVED type=$type callId=$callId")
                    
                    val event = when (type) {
                        "offer" -> {
                            val sdp = child.child("sdp").getValue(String::class.java)
                            val callerId = child.child("callerId").getValue(String::class.java)
                            val callerName = child.child("callerName").getValue(String::class.java) ?: "VoiceShield User"
                            val callerVSId = child.child("callerVoiceShieldId").getValue(String::class.java) ?: callerId ?: "VS-ID"
                            if (sdp != null && callerId != null) {
                                SignalingEvent.Offer(callId, sdp, callerId, callerName, callerVSId)
                            } else null
                        }
                        "answer" -> {
                            val sdp = child.child("sdp").getValue(String::class.java)
                            if (sdp != null) {
                                SignalingEvent.Answer(callId, sdp)
                            } else null
                        }
                        "candidate" -> {
                            val sdp = child.child("sdp").getValue(String::class.java)
                            val sdpMid = child.child("sdpMid").getValue(String::class.java)
                            val sdpMLineIndex = child.child("sdpMLineIndex").getValue(Int::class.java)
                            if (sdp != null && sdpMid != null && sdpMLineIndex != null) {
                                SignalingEvent.IceCandidate(callId, sdp, sdpMid, sdpMLineIndex)
                            } else null
                        }
                        "hangup" -> SignalingEvent.Hangup(callId)
                        else -> null
                    }
                    
                    if (event != null) {
                        scope.launch {
                            Log.d("FirebaseSignaling", "SIGNAL_QUEUED callId=${event.callId}")
                            _events.send(event)
                        }
                    } else {
                        Log.w("FirebaseSignaling", "SIGNAL_FAILED_PARSE type=$type")
                    }
                    
                    // Acknowledge by deleting
                    child.ref.removeValue()
                }
            }
            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseSignaling", "SIGNAL_ERROR error=${error.message}")
            }
        }
        database.child(userId).addValueEventListener(listener!!)
    }

    override fun sendOffer(targetId: String, callId: String, sdp: String, callerName: String, callerVoiceShieldId: String) {
        Log.d("FirebaseSignaling", "SIGNAL_SEND_OFFER to=$targetId callId=$callId")
        val data = mapOf(
            "type" to "offer",
            "callId" to callId,
            "sdp" to sdp,
            "callerId" to (currentUserId ?: ""),
            "callerName" to callerName,
            "callerVoiceShieldId" to callerVoiceShieldId
        )
        database.child(targetId).push().setValue(data)
    }

    override fun sendAnswer(targetId: String, callId: String, sdp: String) {
        Log.d("FirebaseSignaling", "SIGNAL_SEND_ANSWER to=$targetId callId=$callId")
        val data = mapOf(
            "type" to "answer",
            "callId" to callId,
            "sdp" to sdp
        )
        database.child(targetId).push().setValue(data)
    }

    override fun sendIceCandidate(targetId: String, callId: String, sdp: String, sdpMid: String, sdpMLineIndex: Int) {
        Log.d("FirebaseSignaling", "SIGNAL_SEND_ICE to=$targetId callId=$callId mid=$sdpMid")
        val data = mapOf(
            "type" to "candidate",
            "callId" to callId,
            "sdp" to sdp,
            "sdpMid" to sdpMid,
            "sdpMLineIndex" to sdpMLineIndex
        )
        database.child(targetId).push().setValue(data)
    }

    override fun sendHangup(targetId: String, callId: String) {
        Log.d("FirebaseSignaling", "SIGNAL_SEND_HANGUP to=$targetId callId=$callId")
        val data = mapOf(
            "type" to "hangup",
            "callId" to callId
        )
        database.child(targetId).push().setValue(data)
    }

    private fun shutdownListener() {
        currentUserId?.let { uid ->
            listener?.let { database.child(uid).removeEventListener(it) }
        }
        listener = null
    }

    override fun clear(userId: String) {
        Log.d("FirebaseSignaling", "SIGNALING_CLEAR uid=$userId")
        shutdownListener()
        if (userId.isNotEmpty()) {
            database.child(userId).removeValue()
        }
        currentUserId = null
    }
}
