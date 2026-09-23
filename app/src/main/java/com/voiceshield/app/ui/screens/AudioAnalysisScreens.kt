package com.voiceshield.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceshield.app.model.AudioAnalysisResult
import com.voiceshield.app.model.AudioAnalysisUiState
import com.voiceshield.app.model.AudioRiskState
import com.voiceshield.app.ui.theme.*
import com.voiceshield.app.viewmodel.AudioAnalysisViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun AudioAnalysisScreen(viewModel: AudioAnalysisViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        viewModel.onPickerResult(uri)
    }
    AudioAnalysisContent(
        state = state,
        onBack = onBack,
        onSelectFile = { picker.launch(arrayOf("audio/*")) },
        onAnalyze = viewModel::analyzeSelectedAudio
    )
}

@Composable
fun AudioAnalysisContent(
    state: AudioAnalysisUiState,
    onBack: () -> Unit,
    onSelectFile: () -> Unit,
    onAnalyze: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(CyberBackground).padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CyberMint)
            }
            Text("VoiceShield", style = MaterialTheme.typography.titleLarge, color = TextNearWhite, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
        Text("Audio Analysis", style = MaterialTheme.typography.headlineMedium, color = TextNearWhite, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(20.dp))

        when (state) {
            AudioAnalysisUiState.Idle -> EmptyAudioSelection(onSelectFile)
            AudioAnalysisUiState.ReadingMetadata -> LoadingAudioState("Reading audio file details…")
            is AudioAnalysisUiState.Ready -> SelectedAudioCard(state.file.fileName, state.file.mimeType, state.file.sizeBytes, onSelectFile, onAnalyze)
            is AudioAnalysisUiState.Analyzing -> SelectedAudioCard(state.file.fileName, state.file.mimeType, state.file.sizeBytes, onSelectFile, onAnalyze, busy = true)
            is AudioAnalysisUiState.Error -> {
                if (state.file != null) {
                    SelectedAudioCard(state.file.fileName, state.file.mimeType, state.file.sizeBytes, onSelectFile, onAnalyze, error = state.message)
                } else {
                    Text(state.message, color = StatusSuspiciousAmber, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onSelectFile, colors = ButtonDefaults.buttonColors(containerColor = CyberMint)) {
                        Text("Choose Audio File", color = CyberBackground, fontWeight = FontWeight.Bold)
                    }
                }
            }
            is AudioAnalysisUiState.Success -> Text("Preparing result…", color = TextCoolGrayGreen)
        }
    }
}

@Composable
private fun EmptyAudioSelection(onSelectFile: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 56.dp).clip(RoundedCornerShape(24.dp))
            .background(CyberSurface).border(1.dp, CyberMint.copy(alpha = .16f), RoundedCornerShape(24.dp)).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.AudioFile, contentDescription = null, tint = CyberMint, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(18.dp))
        Text("Choose an audio file", color = TextNearWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Select an audio file from your device to get started.", color = TextCoolGrayGreen, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onSelectFile, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = CyberMint), shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Default.UploadFile, contentDescription = null, tint = CyberBackground)
            Spacer(Modifier.width(8.dp))
            Text("Select Audio File", color = CyberBackground, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SelectedAudioCard(fileName: String, mimeType: String, sizeBytes: Long?, onSelectFile: () -> Unit, onAnalyze: () -> Unit, busy: Boolean = false, error: String? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CyberSurface)
            .border(1.dp, CyberMint.copy(alpha = .2f), RoundedCornerShape(24.dp)).padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSafeGreen)
            Spacer(Modifier.width(8.dp))
            Text("File ready", color = StatusSafeGreen, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
        Text(fileName, color = TextNearWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(10.dp))
        MetadataRow("File type", mimeType)
        MetadataRow("File size", sizeBytes?.let(::formatFileSize) ?: "Unknown size")
        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = StatusSuspiciousAmber, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(22.dp))
        Button(onClick = onAnalyze, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = CyberMint), shape = RoundedCornerShape(16.dp)) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = CyberBackground, strokeWidth = 2.dp)
            else Text("Analyze Audio", color = CyberBackground, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onSelectFile, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Choose a different file", color = CyberMint)
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextCoolGrayGreen, style = MaterialTheme.typography.bodySmall)
        Text(value, color = TextNearWhite, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LoadingAudioState(label: String) {
    Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = CyberMint)
        Spacer(Modifier.height(16.dp))
        Text(label, color = TextCoolGrayGreen)
    }
}

@Composable
fun AudioAnalysisResultScreen(result: AudioAnalysisResult, onUploadAnother: () -> Unit, onBackToHome: () -> Unit) {
    BackHandler(onBack = onBackToHome)
    val statusColor = when (result.state) {
        AudioRiskState.SAFE -> StatusSafeGreen
        AudioRiskState.SUSPICIOUS -> StatusSuspiciousAmber
        AudioRiskState.FAKE -> StatusFakeRed
        AudioRiskState.CRITICAL -> StatusCriticalCrimson
    }
    Column(
        modifier = Modifier.fillMaxSize().background(CyberBackground).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBackToHome) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home", tint = CyberMint) }
            Text("VoiceShield", style = MaterialTheme.typography.titleLarge, color = TextNearWhite, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text("VoiceShield Analysis", style = MaterialTheme.typography.headlineSmall, color = TextNearWhite, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(20.dp))
        RiskScoreCircle(result.riskScore, statusColor)
        Spacer(Modifier.height(16.dp))
        Text(result.state.name, color = statusColor, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CyberSurface).padding(20.dp)) {
            Text("AUDIO FILE", color = TextCoolGrayGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(result.fileName, color = TextNearWhite, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            Text("ANALYSIS COMPLETED", color = TextCoolGrayGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(result.analysisCompletedAt)), color = TextNearWhite, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = onUploadAnother, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = CyberMint), shape = RoundedCornerShape(16.dp)) {
            Text("Upload Another File", color = CyberBackground, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onBackToHome, modifier = Modifier.fillMaxWidth().height(56.dp), border = androidx.compose.foundation.BorderStroke(1.dp, CyberMint), shape = RoundedCornerShape(16.dp)) {
            Text("Back to Home", color = CyberMint, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RiskScoreCircle(score: Int, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.size(220.dp).semantics { contentDescription = "Risk score $score out of 100" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(CyberSurfaceVariant, -90f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * score.coerceIn(0, 100) / 100f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", color = TextNearWhite, fontSize = 56.sp, fontWeight = FontWeight.Black)
            Text("/ 100", color = TextCoolGrayGreen, style = MaterialTheme.typography.titleMedium)
            Text("RISK SCORE", color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        }
    }
}

private fun formatFileSize(sizeBytes: Long): String = when {
    sizeBytes < 1024 -> "$sizeBytes B"
    sizeBytes < 1024 * 1024 -> "%.1f KB".format(sizeBytes / 1024.0)
    else -> "%.1f MB".format(sizeBytes / (1024.0 * 1024.0))
}
