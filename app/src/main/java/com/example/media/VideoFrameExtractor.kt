package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExtractedVideoPayload(
    val durationMs: Long,
    val durationLabel: String,
    val resolutionLabel: String,
    val keyframes: List<Bitmap>
)

object VideoFrameExtractor {

    suspend fun extractVideoKeyframes(context: Context, videoUri: Uri): ExtractedVideoPayload =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, videoUri)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 60_000L
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: "1920"
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: "1080"

                val totalSeconds = (durationMs / 1000L).coerceAtLeast(1L)
                val mins = totalSeconds / 60L
                val secs = totalSeconds % 60L
                val durationLabel = if (mins >= 60) {
                    "${mins / 60}h ${mins % 60}m"
                } else {
                    "${mins}m ${secs}s"
                }

                val fractions = listOf(0.10, 0.35, 0.65, 0.90)
                val frames = mutableListOf<Bitmap>()
                for (frac in fractions) {
                    val timeUs = (durationMs * frac * 1000.0).toLong()
                    val rawFrame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (rawFrame != null) {
                        frames.add(scaleBitmapMaxEdge(rawFrame, 768))
                    }
                }
                ExtractedVideoPayload(
                    durationMs = durationMs,
                    durationLabel = durationLabel,
                    resolutionLabel = "${width}x${height}",
                    keyframes = frames
                )
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

    suspend fun decodeBitmapFromUri(context: Context, imageUri: Uri, maxEdge: Int = 1024): Bitmap? =
        withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(imageUri)?.use { stream ->
                val decoded = BitmapFactory.decodeStream(stream) ?: return@withContext null
                scaleBitmapMaxEdge(decoded, maxEdge)
            }
        }

    fun scaleBitmapMaxEdge(src: Bitmap, maxEdge: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxEdge && h <= maxEdge) return src
        val ratio = maxEdge.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }

    data class PickedFileInspection(
        val displayName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val extractedTextOrSummary: String
    )

    suspend fun inspectPickedDocumentOrMediaUri(context: Context, uri: Uri): PickedFileInspection =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri).orEmpty()
            var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Saved_Research_File"
            var sizeBytes = 0L

            try {
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            val queried = cursor.getString(nameIdx)
                            if (!queried.isNullOrBlank()) name = queried
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } catch (_: Exception) {
            }

            val isReadableText = mime.startsWith("text/") ||
                mime.contains("json") ||
                mime.contains("xml") ||
                mime.contains("csv") ||
                name.endsWith(".md", ignoreCase = true) ||
                name.endsWith(".txt", ignoreCase = true) ||
                name.endsWith(".srt", ignoreCase = true) ||
                name.endsWith(".vtt", ignoreCase = true) ||
                name.endsWith(".json", ignoreCase = true) ||
                name.endsWith(".kt", ignoreCase = true) ||
                name.endsWith(".py", ignoreCase = true)

            val summary = when {
                isReadableText -> {
                    try {
                        resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                            val buf = CharArray(5500)
                            val n = reader.read(buf)
                            if (n > 0) String(buf, 0, n).trim() else ""
                        }.orEmpty().ifBlank { "Attached text file: $name (${mime.ifBlank { "text/plain" }})" }
                    } catch (_: Exception) {
                        "Attached text document: $name"
                    }
                }
                mime.startsWith("video/") -> {
                    try {
                        val videoMeta = extractVideoKeyframes(context, uri)
                        "Local/Google Photos Video File '$name' • Duration: ${videoMeta.durationLabel} • Resolution: ${videoMeta.resolutionLabel}"
                    } catch (_: Exception) {
                        "Video file '$name' ($mime, ${sizeBytes / 1024} KB)"
                    }
                }
                mime.startsWith("image/") -> {
                    "Visual reference image '$name' ($mime, ${sizeBytes / 1024} KB)"
                }
                mime.startsWith("audio/") -> {
                    "Audio recording / stem '$name' ($mime, ${sizeBytes / 1024} KB)"
                }
                else -> {
                    val kb = if (sizeBytes > 0) "${sizeBytes / 1024} KB" else "linked URI"
                    "Saved research file '$name' (${mime.ifBlank { "document" }}, $kb)"
                }
            }

            PickedFileInspection(
                displayName = name,
                mimeType = mime,
                sizeBytes = sizeBytes,
                extractedTextOrSummary = summary
            )
        }
}
