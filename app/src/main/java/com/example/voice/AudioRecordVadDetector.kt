package com.example.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Low-power Stage-1 Voice Activity Detector backed by Android's [AudioRecord] API.
 * Monitors 16 kHz mono 16-bit PCM frames using adaptive noise-floor tracking, RMS energy,
 * and zero-crossing rate (ZCR) to trigger wake-word verification only when human speech occurs.
 */
class AudioRecordVadDetector(
    private val sampleRateHz: Int = 16_000,
    private val frameSizeSamples: Int = 1_600 // 100 ms per frame at 16 kHz
) {
    sealed class Result {
        data object SpeechDetected : Result()
        data object Paused : Result()
        data class Failure(val reason: String) : Result()
    }

    @SuppressLint("MissingPermission")
    suspend fun waitForSpeech(
        sensitivityProvider: () -> WakeWordSensitivity,
        shouldPause: () -> Boolean,
        onAudioLevel: (Float) -> Unit
    ): Result {
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            return Result.Failure("Unsupported audio configuration")
        }

        val bufferSizeBytes = maxOf(minBuffer * 2, frameSizeSamples * 4)
        var recorder: AudioRecord? = null

        try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSizeBytes
            )

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return Result.Failure("AudioRecord failed to initialize")
            }

            recorder.startRecording()

            val buffer = ShortArray(frameSizeSamples)
            var noiseFloor = 240.0
            var consecutiveSpeechFrames = 0

            while (currentCoroutineContext().isActive) {
                if (shouldPause()) {
                    onAudioLevel(0f)
                    return Result.Paused
                }

                val read = recorder.read(buffer, 0, buffer.size)
                if (read <= 0) {
                    delay(40)
                    continue
                }

                val metrics = analyzeFrame(buffer, read)
                val normalized = ((metrics.rms - 120.0) / 3800.0).toFloat().coerceIn(0f, 1f)
                onAudioLevel(normalized)

                val sensitivity = sensitivityProvider()
                val dynamicThreshold = maxOf(
                    sensitivity.rmsThreshold,
                    noiseFloor * sensitivity.noiseMultiplier
                )

                // Speech typically exhibits moderate ZCR (0.02..0.38) and energy above dynamic threshold
                val looksLikeVoice = metrics.rms >= dynamicThreshold &&
                    metrics.zeroCrossingRate in 0.015..0.45

                if (looksLikeVoice) {
                    consecutiveSpeechFrames++
                    if (consecutiveSpeechFrames >= sensitivity.requiredActiveFrames) {
                        return Result.SpeechDetected
                    }
                } else {
                    consecutiveSpeechFrames = 0
                    // Smoothly adapt ambient noise floor during non-speech frames
                    noiseFloor = (noiseFloor * 0.94 + metrics.rms * 0.06).coerceIn(120.0, 1400.0)
                }
            }
            return Result.Paused
        } catch (se: SecurityException) {
            return Result.Failure("Microphone permission denied")
        } catch (ex: Exception) {
            return Result.Failure(ex.message ?: "AudioRecord error")
        } finally {
            try {
                if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            } catch (_: Exception) {
            }
            try {
                recorder?.release()
            } catch (_: Exception) {
            }
            onAudioLevel(0f)
        }
    }

    data class FrameMetrics(
        val rms: Double,
        val zeroCrossingRate: Double
    )

    companion object {
        fun analyzeFrame(samples: ShortArray, count: Int): FrameMetrics {
            if (count <= 0) return FrameMetrics(0.0, 0.0)
            var sumSquares = 0.0
            var zeroCrossings = 0
            var prev = samples[0].toInt()
            for (i in 0 until count) {
                val sample = samples[i].toInt()
                sumSquares += sample.toDouble() * sample.toDouble()
                if (i > 0 && ((prev >= 0 && sample < 0) || (prev < 0 && sample >= 0))) {
                    if (abs(sample - prev) > 60) {
                        zeroCrossings++
                    }
                }
                prev = sample
            }
            val rms = sqrt(sumSquares / count)
            val zcr = zeroCrossings.toDouble() / count
            return FrameMetrics(rms = rms, zeroCrossingRate = zcr)
        }
    }
}
