package com.voiceshield.app

import android.app.Application
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.voiceshield.app.model.*
import com.voiceshield.app.repository.AudioAnalysisRepository
import com.voiceshield.app.repository.AudioFileMetadataSource
import com.voiceshield.app.repository.LocalDevelopmentAudioAnalysisRepository
import com.voiceshield.app.ui.screens.AudioAnalysisContent
import com.voiceshield.app.ui.screens.AudioAnalysisResultScreen
import com.voiceshield.app.ui.theme.VoiceShieldTheme
import com.voiceshield.app.viewmodel.AudioAnalysisViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AudioAnalysisFeatureTest {
    @get:Rule val compose = createComposeRule()

    @Test fun localRepositoryReturnsStructuredFixedDevelopmentResult() = runBlocking {
        val repository: AudioAnalysisRepository = LocalDevelopmentAudioAnalysisRepository()
        val result = repository.analyzeAudio(Uri.EMPTY, "sample.wav").getOrThrow()
        assertEquals(72, result.riskScore)
        assertEquals(AudioRiskState.FAKE, result.state)
        assertEquals("sample.wav", result.fileName)
        assertTrue(result.analysisCompletedAt > 0)
    }

    @Test fun resultScreenRendersEveryRiskState() {
        val riskState = mutableStateOf(AudioRiskState.SAFE)
        compose.setContent {
            VoiceShieldTheme {
                AudioAnalysisResultScreen(
                    result = sampleResult(riskState.value),
                    onUploadAnother = {},
                    onBackToHome = {}
                )
            }
        }
        AudioRiskState.entries.forEach { state ->
            riskState.value = state
            compose.waitForIdle()
            compose.onNodeWithText(state.name).assertIsDisplayed()
            compose.onNodeWithContentDescription("Risk score 72 out of 100").assertIsDisplayed()
        }
    }

    @Test fun resultActionsExposeUploadAnotherAndBackHomeCallbacks() {
        var uploads = 0
        var home = 0
        compose.setContent {
            VoiceShieldTheme {
                AudioAnalysisResultScreen(sampleResult(AudioRiskState.FAKE), { uploads++ }, { home++ })
            }
        }
        compose.onNodeWithText("Upload Another File").performClick()
        compose.onNodeWithText("Back to Home").performClick()
        assertEquals(1, uploads)
        assertEquals(1, home)
    }

    @Test fun emptyAndReadyStatesShowSelectionAndMetadata() {
        var selections = 0
        val state = mutableStateOf<AudioAnalysisUiState>(AudioAnalysisUiState.Idle)
        compose.setContent {
            VoiceShieldTheme {
                AudioAnalysisContent(state.value, {}, { selections++ }, {})
            }
        }
        compose.onNodeWithText("Select Audio File").assertIsDisplayed().performClick()
        assertEquals(1, selections)

        state.value = AudioAnalysisUiState.Ready(SelectedAudioFile(Uri.EMPTY, "voice.m4a", "audio/mp4", 2048))
        compose.onNodeWithText("voice.m4a").assertIsDisplayed()
        compose.onNodeWithText("audio/mp4").assertIsDisplayed()
        compose.onNodeWithText("2.0 KB").assertIsDisplayed()
        compose.onNodeWithText("Analyze Audio").assertIsDisplayed()
    }

    @Test fun errorStateProvidesRecoveryAction() {
        var selections = 0
        compose.setContent {
            VoiceShieldTheme {
                AudioAnalysisContent(AudioAnalysisUiState.Error("File could not be opened."), {}, { selections++ }, {})
            }
        }
        compose.onNodeWithText("File could not be opened.").assertIsDisplayed()
        compose.onNodeWithText("Choose Audio File").performClick()
        assertEquals(1, selections)
    }

    @Test fun pickerCancellationLeavesWorkflowWithoutSelection() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = AudioAnalysisViewModel(application, LocalDevelopmentAudioAnalysisRepository()) {
            Result.failure(IllegalArgumentException("unused"))
        }
        viewModel.onPickerResult(null)
        assertEquals(AudioAnalysisUiState.Idle, viewModel.uiState.value)
    }

    @Test fun uriSelectionLoadsProvidedFileMetadata() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val uri = Uri.parse("content://test/audio/voice.m4a")
        val selected = SelectedAudioFile(uri, "voice.m4a", "audio/mp4", 2048)
        val viewModel = AudioAnalysisViewModel(application, LocalDevelopmentAudioAnalysisRepository(), AudioFileMetadataSource {
            Result.success(selected)
        })
        viewModel.onPickerResult(uri)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertEquals(AudioAnalysisUiState.Ready(selected), viewModel.uiState.value)
    }

    @Test fun repositoryFailureBecomesRecoverableErrorState() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val uri = Uri.parse("content://test/audio/voice.wav")
        val selected = SelectedAudioFile(uri, "voice.wav", "audio/wav", null)
        val failingRepository = AudioAnalysisRepository { _, _ -> Result.failure(IllegalStateException("Analysis unavailable")) }
        val viewModel = AudioAnalysisViewModel(application, failingRepository, AudioFileMetadataSource { Result.success(selected) })
        viewModel.onPickerResult(uri)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        viewModel.analyzeSelectedAudio()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val state = viewModel.uiState.value as AudioAnalysisUiState.Error
        assertEquals("Analysis unavailable", state.message)
        assertEquals(selected, state.file)
    }

    private fun sampleResult(state: AudioRiskState) = AudioAnalysisResult(
        riskScore = 72,
        state = state,
        fileName = "sample.wav",
        analysisCompletedAt = 1_700_000_000_000L
    )
}
