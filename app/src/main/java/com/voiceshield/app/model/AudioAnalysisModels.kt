package com.voiceshield.app.model

import android.net.Uri

enum class AudioRiskState { SAFE, SUSPICIOUS, FAKE, CRITICAL }

data class AudioAnalysisResult(
    val riskScore: Int,
    val state: AudioRiskState,
    val fileName: String,
    val analysisCompletedAt: Long
) {
    init { require(riskScore in 0..100) }
}

data class SelectedAudioFile(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long?
)

sealed interface AudioAnalysisUiState {
    data object Idle : AudioAnalysisUiState
    data object ReadingMetadata : AudioAnalysisUiState
    data class Ready(val file: SelectedAudioFile) : AudioAnalysisUiState
    data class Analyzing(val file: SelectedAudioFile) : AudioAnalysisUiState
    data class Success(val result: AudioAnalysisResult) : AudioAnalysisUiState
    data class Error(val message: String, val file: SelectedAudioFile? = null) : AudioAnalysisUiState
}
