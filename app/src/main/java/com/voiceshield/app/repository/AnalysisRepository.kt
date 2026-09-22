package com.voiceshield.app.repository

import com.voiceshield.app.model.CallAnalysisState
import com.voiceshield.app.model.CallRiskState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

interface AnalysisRepository {
    fun startAnalysis(callId: String)
    fun stopAnalysis()
    fun observeAnalysis(): StateFlow<CallAnalysisState>
}

class MockAnalysisRepository : AnalysisRepository {
    private val _analysisState = MutableStateFlow(CallAnalysisState())
    
    private var analysisJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + Job())

    override fun startAnalysis(callId: String) {
        stopAnalysis()
        _analysisState.value = CallAnalysisState(isAnalyzing = true)
        
        analysisJob = scope.launch {
            var seconds = 0
            while (isActive) {
                delay(1000)
                seconds++
                
                // Simulate realistic risk score and state changes
                val newScore = when {
                    seconds < 5 -> Random.nextInt(5, 15)
                    seconds < 15 -> Random.nextInt(15, 45)
                    seconds < 30 -> Random.nextInt(40, 75)
                    else -> Random.nextInt(70, 95)
                }
                
                val newState = when {
                    newScore < 20 -> CallRiskState.SAFE
                    newScore < 50 -> CallRiskState.SUSPICIOUS
                    newScore < 80 -> CallRiskState.FAKE
                    else -> CallRiskState.CRITICAL
                }
                
                _analysisState.value = CallAnalysisState(
                    riskScore = newScore,
                    state = newState,
                    isAnalyzing = true,
                    durationSeconds = seconds
                )
            }
        }
    }

    override fun stopAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
        _analysisState.value = _analysisState.value.copy(isAnalyzing = false)
    }

    override fun observeAnalysis(): StateFlow<CallAnalysisState> = _analysisState.asStateFlow()
}
