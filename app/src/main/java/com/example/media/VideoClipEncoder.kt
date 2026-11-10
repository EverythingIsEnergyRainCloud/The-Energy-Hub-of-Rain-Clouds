package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.example.data.model.VideoStoryboardScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object VideoClipEncoder {

    private const val WIDTH = 720
    private const val HEIGHT = 720
    private const val FPS = 24
    private const val SECONDS_PER_SCENE = 3
    private const val BIT_RATE = 2_400_000

    suspend fun encodeStoryboardToMp4(
        context: Context,
        scenes: List<VideoStoryboardScene>
    ): File = withContext(Dispatchers.Default) {
        val validScenes = scenes.filter { it.bitmap != null }
        require(validScenes.isNotEmpty()) { "At least one synthesized scene frame is required to encode MP4." }

        val mediaDir = File(context.cacheDir, "media").apply { mkdirs() }
        val outputFile = File(mediaDir, "flowstack_clip_${System.currentTimeMillis()}.mp4")

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val bufferInfo = MediaCodec.BufferInfo()
        var trackIndex = -1
        var muxerStarted = false

        val framesPerScene = FPS * SECONDS_PER_SCENE
        val totalFrames = validScenes.size * framesPerScene

        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val gradientPaint = Paint().apply {
            shader = LinearGradient(
                0f, HEIGHT * 0.62f, 0f, HEIGHT.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(215, 8, 12, 22)),
                null,
                Shader.TileMode.CLAMP
            )
        }

        try {
            for (frameIdx in 0 until totalFrames) {
                drainEncoder(encoder, muxer, bufferInfo, endOfStream = false, getTrack = { trackIndex }) { newTrack ->
                    trackIndex = newTrack
                    muxerStarted = true
                }

                val sceneIdx = (frameIdx / framesPerScene).coerceIn(validScenes.indices)
                val progress = (frameIdx % framesPerScene).toFloat() / framesPerScene.toFloat()
                val scene = validScenes[sceneIdx]
                val bmp = scene.bitmap!!

                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawAnimatedSceneFrame(
                        canvas = canvas,
                        bmp = bmp,
                        scene = scene,
                        progress = progress,
                        sceneNumber = sceneIdx + 1,
                        totalScenes = validScenes.size,
                        gradientPaint = gradientPaint,
                        captionPaint = captionPaint,
                        badgePaint = badgePaint
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
            }

            drainEncoder(encoder, muxer, bufferInfo, endOfStream = true, getTrack = { trackIndex }) { newTrack ->
                trackIndex = newTrack
                muxerStarted = true
            }
        } finally {
            try {
                encoder.stop()
            } catch (_: Exception) {
            }
            try {
                encoder.release()
            } catch (_: Exception) {
            }
            try {
                inputSurface.release()
            } catch (_: Exception) {
            }
            if (muxerStarted) {
                try {
                    muxer.stop()
                } catch (_: Exception) {
                }
            }
            try {
                muxer.release()
            } catch (_: Exception) {
            }
        }

        outputFile
    }

    private fun drawAnimatedSceneFrame(
        canvas: Canvas,
        bmp: Bitmap,
        scene: VideoStoryboardScene,
        progress: Float,
        sceneNumber: Int,
        totalScenes: Int,
        gradientPaint: Paint,
        captionPaint: Paint,
        badgePaint: Paint
    ) {
        canvas.drawColor(Color.parseColor("#0B0F1A"))

        val baseScale = maxOf(
            WIDTH.toFloat() / bmp.width.toFloat(),
            HEIGHT.toFloat() / bmp.height.toFloat()
        )
        val motionScale = when (scene.motionType) {
            "ZOOM_OUT" -> baseScale * (1.18f - 0.14f * progress)
            "PAN_RIGHT" -> baseScale * 1.14f
            else -> baseScale * (1.02f + 0.15f * progress)
        }

        val scaledW = bmp.width * motionScale
        val scaledH = bmp.height * motionScale
        val panX = if (scene.motionType == "PAN_RIGHT") {
            (WIDTH - scaledW) * (0.85f - 0.70f * progress)
        } else {
            (WIDTH - scaledW) / 2f
        }
        val panY = (HEIGHT - scaledH) / 2f

        val matrix = Matrix().apply {
            postScale(motionScale, motionScale)
            postTranslate(panX, panY)
        }
        canvas.drawBitmap(bmp, matrix, Paint(Paint.FILTER_BITMAP_FLAG))

        // Lower-third cinematic overlay
        canvas.drawRect(RectF(0f, HEIGHT * 0.58f, WIDTH.toFloat(), HEIGHT.toFloat()), gradientPaint)
        canvas.drawText("SCENE $sceneNumber/$totalScenes • ${scene.motionType}", 36f, 52f, badgePaint)

        // Wrap caption cleanly into up to 2 lines
        val words = scene.caption.split(" ")
        val line1 = StringBuilder()
        val line2 = StringBuilder()
        for (w in words) {
            if (line1.length + w.length < 34) {
                if (line1.isNotEmpty()) line1.append(' ')
                line1.append(w)
            } else {
                if (line2.isNotEmpty()) line2.append(' ')
                line2.append(w)
            }
        }
        if (line2.isEmpty()) {
            canvas.drawText(line1.toString(), WIDTH / 2f, HEIGHT - 64f, captionPaint)
        } else {
            canvas.drawText(line1.toString(), WIDTH / 2f, HEIGHT - 92f, captionPaint)
            canvas.drawText(line2.toString(), WIDTH / 2f, HEIGHT - 54f, captionPaint)
        }
    }

    private inline fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        getTrack: () -> Int,
        onMuxerStarted: (Int) -> Unit
    ) {
        if (endOfStream) {
            encoder.signalEndOfInputStream()
        }
        while (true) {
            val status = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
            if (status == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
            } else if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val newFormat = encoder.outputFormat
                val track = muxer.addTrack(newFormat)
                muxer.start()
                onMuxerStarted(track)
            } else if (status >= 0) {
                val encodedData = encoder.getOutputBuffer(status)
                if (encodedData != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    val track = getTrack()
                    if (track >= 0) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        bufferInfo.presentationTimeUs = System.nanoTime() / 1000L
                        muxer.writeSampleData(track, encodedData, bufferInfo)
                    }
                }
                encoder.releaseOutputBuffer(status, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break
                }
            }
        }
    }
}
