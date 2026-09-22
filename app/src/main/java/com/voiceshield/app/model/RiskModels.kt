package com.voiceshield.app.model

import kotlinx.serialization.Serializable

enum class RiskState {
    SAFE,
    SUSPICIOUS,
    FAKE,
    CRITICAL
}

@Serializable
enum class CallRiskState {
    SAFE,
    SUSPICIOUS,
    FAKE,
    CRITICAL
}

data class CallAnalysisState(
    val riskScore: Int = 0,
    val state: CallRiskState = CallRiskState.SAFE,
    val isAnalyzing: Boolean = false,
    val durationSeconds: Int = 0
)

data class Contact(
    val id: String, // Always VoiceShield ID
    val name: String,
    val phoneNumber: String?,
    val voiceShieldId: String,
    val firebaseUid: String? = null,
    val isAvailable: Boolean
)

@Serializable
data class CallHistoryEntry(
    val id: String, // Call ID (UUID)
    val firebaseUid: String, // Owner of this history record
    val contactName: String,
    val contactVoiceShieldId: String,
    val timestamp: Long,
    val durationSeconds: Long,
    val finalState: CallRiskState,
    val finalRiskScore: Int
)

enum class CallConnectionState {
    IDLE,
    CONNECTING,
    RINGING,
    ACTIVE,
    ON_HOLD,
    ENDED,
    FAILED
}

enum class CallDirection {
    OUTGOING,
    INCOMING
}

data class CallSessionState(
    val callId: String? = null,
    val contact: Contact? = null,
    val direction: CallDirection? = null,
    val startedAtMillis: Long? = null,
    val endedAtMillis: Long? = null,
    val durationSeconds: Long = 0,
    val connectionState: CallConnectionState = CallConnectionState.IDLE,
    val isMuted: Boolean = false,
    val isSpeakerEnabled: Boolean = false,
    val keypadDigits: String = "",
    val incomingContact: Contact? = null,
    val errorMessage: String? = null
)
