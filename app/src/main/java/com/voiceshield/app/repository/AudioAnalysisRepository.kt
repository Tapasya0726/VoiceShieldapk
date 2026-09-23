package com.voiceshield.app.repository

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.voiceshield.app.model.AudioAnalysisResult
import com.voiceshield.app.model.AudioRiskState
import com.voiceshield.app.model.SelectedAudioFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

interface AudioAnalysisRepository {
    suspend fun analyzeAudio(uri: Uri, fileName: String): Result<AudioAnalysisResult>
}

/** In-app development data source. It never opens or uploads the selected audio. */
class LocalDevelopmentAudioAnalysisRepository : AudioAnalysisRepository {
    override suspend fun analyzeAudio(uri: Uri, fileName: String): Result<AudioAnalysisResult> =
        runCatching {
            AudioAnalysisResult(
                riskScore = 72,
                state = AudioRiskState.FAKE,
                fileName = fileName,
                analysisCompletedAt = System.currentTimeMillis()
            )
        }
}

fun interface AudioFileMetadataSource {
    suspend fun read(uri: Uri): Result<SelectedAudioFile>
}

class AudioFileMetadataReader(private val contentResolver: ContentResolver) : AudioFileMetadataSource {
    override suspend fun read(uri: Uri): Result<SelectedAudioFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(uri != Uri.EMPTY && uri.toString().isNotBlank()) { "Choose a valid audio file." }
            val descriptor = requireNotNull(contentResolver.openAssetFileDescriptor(uri, "r")) {
                "This audio file is no longer accessible. Please choose it again."
            }
            descriptor.close()
            val type = runCatching { contentResolver.getType(uri) }.getOrNull()
            var name: String? = null
            var size: Long? = null
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameColumn >= 0) name = cursor.getString(nameColumn)
                            if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn).takeIf { it >= 0 }
                        }
                    }
            }
            val fallbackName = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            val fileName = name?.takeIf { it.isNotBlank() } ?: fallbackName ?: "Unknown file name"
            val supportedByExtension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT) in
                setOf("wav", "mp3", "m4a", "mp4", "aac", "ogg", "opus", "flac", "3gp", "amr")
            require(type?.startsWith("audio/", ignoreCase = true) == true || supportedByExtension) {
                "This file does not appear to be a supported audio file."
            }
            SelectedAudioFile(uri, fileName, type?.takeIf { it.isNotBlank() } ?: "Unknown type", size)
        }
    }
}
