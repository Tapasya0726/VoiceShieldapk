package com.voiceshield.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voiceshield.app.model.AudioAnalysisUiState
import com.voiceshield.app.repository.AudioAnalysisRepository
import com.voiceshield.app.repository.AudioFileMetadataReader
import com.voiceshield.app.repository.AudioFileMetadataSource
import com.voiceshield.app.repository.LocalDevelopmentAudioAnalysisRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AudioAnalysisViewModel(
    application: Application,
    private val repository: AudioAnalysisRepository,
    private val metadataSource: AudioFileMetadataSource
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application,
        LocalDevelopmentAudioAnalysisRepository(),
        AudioFileMetadataReader(application.contentResolver)
    )
    private val _uiState = MutableStateFlow<AudioAnalysisUiState>(AudioAnalysisUiState.Idle)
    val uiState: StateFlow<AudioAnalysisUiState> = _uiState.asStateFlow()

    fun onPickerResult(uri: Uri?) {
        if (uri == null) return // Picker cancelled: retain the current state safely.
        viewModelScope.launch {
            _uiState.value = AudioAnalysisUiState.ReadingMetadata
            metadataSource.read(uri)
                .onSuccess { _uiState.value = AudioAnalysisUiState.Ready(it) }
                .onFailure { _uiState.value = AudioAnalysisUiState.Error(it.message ?: "Unable to open this audio file.") }
        }
    }

    fun analyzeSelectedAudio() {
        val file = when (val current = _uiState.value) {
            is AudioAnalysisUiState.Ready -> current.file
            is AudioAnalysisUiState.Error -> current.file ?: return
            else -> return
        }
        _uiState.value = AudioAnalysisUiState.Analyzing(file)
        viewModelScope.launch {
            runCatching { repository.analyzeAudio(file.uri, file.fileName).getOrThrow() }
                .onSuccess { _uiState.value = AudioAnalysisUiState.Success(it) }
                .onFailure { _uiState.value = AudioAnalysisUiState.Error(it.message ?: "Unable to analyze this file.", file) }
        }
    }

    fun retryFileSelection() { _uiState.value = AudioAnalysisUiState.Idle }
}
