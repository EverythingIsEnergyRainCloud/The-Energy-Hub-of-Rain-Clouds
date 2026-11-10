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
}
