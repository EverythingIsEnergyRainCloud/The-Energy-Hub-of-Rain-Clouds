package com.example.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

object SunoStemSynthesizer {

    private const val SAMPLE_RATE = 22050
    private const val DURATION_SEC = 16

    suspend fun synthesizeBackingStemWav(
        context: Context,
        titleSlug: String,
        bpm: Int,
        moodPreset: Int = 0
    ): File = withContext(Dispatchers.Default) {
        val mediaDir = File(context.cacheDir, "media").apply { mkdirs() }
        val cleanSlug = titleSlug.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24).ifBlank { "stem" }
        val outFile = File(mediaDir, "suno_${cleanSlug}_${System.currentTimeMillis()}.wav")

        val totalSamples = SAMPLE_RATE * DURATION_SEC
        val pcmBuffer = ShortArray(totalSamples)
        val beatDurationSec = 60.0 / bpm.coerceIn(70, 150).toDouble()

        // Harmonic progressions (Hz)
        val progressions = listOf(
            // 0: Lo-Fi Warm Minor 9th progression
            arrayOf(
                doubleArrayOf(220.0, 261.63, 329.63, 392.00),
                doubleArrayOf(174.61, 220.0, 261.63, 329.63),
                doubleArrayOf(196.00, 246.94, 293.66, 392.00),
                doubleArrayOf(164.81, 196.00, 246.94, 329.63)
            ),
            // 1: Synthwave Cyberpunk Pulse
            arrayOf(
                doubleArrayOf(146.83, 220.0, 293.66, 349.23),
                doubleArrayOf(116.54, 174.61, 233.08, 293.66),
                doubleArrayOf(130.81, 196.00, 261.63, 329.63),
                doubleArrayOf(110.00, 164.81, 220.00, 277.18)
            ),
            // 2: Uplifting Creator Chill Pop
            arrayOf(
                doubleArrayOf(261.63, 329.63, 392.00, 493.88),
                doubleArrayOf(196.00, 246.94, 293.66, 392.00),
                doubleArrayOf(220.00, 261.63, 329.63, 392.00),
                doubleArrayOf(174.61, 220.00, 261.63, 349.23)
            )
        )
        val chords = progressions[moodPreset.mod(progressions.size)]
        val rng = Random(bpm + moodPreset * 37)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val beatPos = t / beatDurationSec
            val barIdx = (beatPos / 4.0).toInt() % chords.size
            val chord = chords[barIdx]
            val posInBar = (beatPos % 4.0) * beatDurationSec

            // Warm electric piano pad
            val padEnv = (1.0 - exp(-posInBar * 12.0)) * exp(-posInBar * 0.55)
            var sample = 0.0
            for (freq in chord) {
                sample += 0.11 * padEnv * (sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t))
            }

            // Deep sub-bass on beats
            val subFreq = chord[0] * 0.5
            val beatFrac = (beatPos % 1.0)
            val bassEnv = exp(-beatFrac * 3.8)
            sample += 0.24 * bassEnv * sin(2.0 * PI * subFreq * t)

            // Eighth-note melodic arpeggio
            val arpIdx = ((beatPos * 2.0).toInt()) % chord.size
            val arpFrac = (beatPos * 2.0) % 1.0
            val arpFreq = chord[arpIdx] * 2.0
            val arpEnv = exp(-arpFrac * 6.5)
            sample += 0.09 * arpEnv * sin(2.0 * PI * arpFreq * t)

            // Soft percussion groove (kick on 0 & 2, soft hat on off-beats)
            val stepInBar = beatPos % 4.0
            if (stepInBar < 0.18 || (stepInBar >= 2.0 && stepInBar < 2.18)) {
                val kickT = if (stepInBar >= 2.0) stepInBar - 2.0 else stepInBar
                val kickFreq = 52.0 + 90.0 * exp(-kickT * 28.0)
                sample += 0.28 * exp(-kickT * 16.0) * sin(2.0 * PI * kickFreq * t)
            }
            val hatFrac = (beatPos * 2.0 + 0.5) % 1.0
            if (hatFrac < 0.08) {
                sample += 0.04 * exp(-hatFrac * 45.0) * (rng.nextDouble(-1.0, 1.0))
            }

            // Fade in/out edges cleanly
            val masterEnv = when {
                t < 0.35 -> t / 0.35
                t > DURATION_SEC - 0.6 -> (DURATION_SEC - t) / 0.6
                else -> 1.0
            }
            val clamped = (sample * masterEnv).coerceIn(-0.95, 0.95)
            pcmBuffer[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }

        writeMono16BitWav(outFile, pcmBuffer)
        outFile
    }

    private fun writeMono16BitWav(file: File, pcm: ShortArray) {
        val byteDataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + byteDataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = 1 (PCM)
            putShort(1) // Mono
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2) // ByteRate
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(byteDataSize)
        }

        val audioBytes = ByteArrayOutputStream(44 + byteDataSize)
        audioBytes.write(header.array())
        val sampleBuf = ByteBuffer.allocate(byteDataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) {
            sampleBuf.putShort(s)
        }
        audioBytes.write(sampleBuf.array())

        FileOutputStream(file).use { fos ->
            fos.write(audioBytes.toByteArray())
        }
    }
}
