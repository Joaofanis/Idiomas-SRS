package com.example.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Motor de efeitos sonoros musicais suaves sintetizados offline em PCM 16-bit.
 * Não requer arquivos externos nem conexão com internet.
 */
class SoundEffectsManager(initialEnabled: Boolean = true) {

    enum class SoundCue {
        FLIP,
        SUCCESS,
        ERROR,
        LEVEL_UP,
        CHALLENGE_COMPLETE
    }

    private data class ToneStep(
        val freqHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val volume: Double = 0.22
    )

    companion object {
        private const val TAG = "SoundEffectsManager"
        private const val SAMPLE_RATE = 22050
    }

    @Volatile
    var isEnabled: Boolean = initialEnabled

    private val soundExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "IdiomasSoundFxThread").apply { isDaemon = true }
    }
    private val soundScope = CoroutineScope(SupervisorJob() + soundExecutor.asCoroutineDispatcher())

    private val cueBuffers: Map<SoundCue, ShortArray> by lazy {
        mapOf(
            // Toque curto amadeirado/marimba ao virar cartão
            SoundCue.FLIP to synthesizeSteps(
                totalMs = 95,
                steps = listOf(
                    ToneStep(freqHz = 493.88, startMs = 0, durationMs = 85, volume = 0.16)
                )
            ),
            // Acorde suave ascendente ao acertar (C5 -> E5 -> G5)
            SoundCue.SUCCESS to synthesizeSteps(
                totalMs = 310,
                steps = listOf(
                    ToneStep(freqHz = 523.25, startMs = 0, durationMs = 130, volume = 0.18),
                    ToneStep(freqHz = 659.25, startMs = 70, durationMs = 150, volume = 0.19),
                    ToneStep(freqHz = 783.99, startMs = 140, durationMs = 170, volume = 0.20)
                )
            ),
            // Duas notas descendentes calmas ao errar (A4 -> F4)
            SoundCue.ERROR to synthesizeSteps(
                totalMs = 280,
                steps = listOf(
                    ToneStep(freqHz = 349.23, startMs = 0, durationMs = 120, volume = 0.16),
                    ToneStep(freqHz = 277.18, startMs = 105, durationMs = 170, volume = 0.16)
                )
            ),
            // Arpejo luminoso ao bater meta ou subir de nível (C5 -> E5 -> G5 -> C6)
            SoundCue.LEVEL_UP to synthesizeSteps(
                totalMs = 520,
                steps = listOf(
                    ToneStep(freqHz = 523.25, startMs = 0, durationMs = 150, volume = 0.18),
                    ToneStep(freqHz = 659.25, startMs = 90, durationMs = 160, volume = 0.19),
                    ToneStep(freqHz = 783.99, startMs = 180, durationMs = 180, volume = 0.20),
                    ToneStep(freqHz = 1046.50, startMs = 275, durationMs = 240, volume = 0.22)
                )
            ),
            // Cadência harmônica celebrativa ao concluir uma sequência do desafio
            SoundCue.CHALLENGE_COMPLETE to synthesizeSteps(
                totalMs = 640,
                steps = listOf(
                    ToneStep(freqHz = 392.00, startMs = 0, durationMs = 180, volume = 0.16),
                    ToneStep(freqHz = 493.88, startMs = 95, durationMs = 190, volume = 0.17),
                    ToneStep(freqHz = 587.33, startMs = 190, durationMs = 220, volume = 0.18),
                    ToneStep(freqHz = 783.99, startMs = 285, durationMs = 340, volume = 0.21),
                    ToneStep(freqHz = 587.33, startMs = 285, durationMs = 340, volume = 0.11)
                )
            )
        )
    }

    fun play(cue: SoundCue) {
        if (!isEnabled) return
        soundScope.launch {
            playBuffer(cueBuffers[cue] ?: return@launch)
        }
    }

    private fun playBuffer(samples: ShortArray) {
        var track: AudioTrack? = null
        try {
            val bufferBytes = samples.size * 2
            track = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes,
                    AudioTrack.MODE_STATIC
                )
            }

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                return
            }

            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / SAMPLE_RATE) + 35L
            Thread.sleep(sleepMs)
            track.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Não foi possível reproduzir efeito sonoro: ${e.message}")
        } finally {
            try {
                track?.release()
            } catch (_: Exception) {}
        }
    }

    private fun synthesizeSteps(totalMs: Int, steps: List<ToneStep>): ShortArray {
        val totalSamples = (SAMPLE_RATE * totalMs) / 1000
        val mixed = DoubleArray(totalSamples)

        for (step in steps) {
            val startIdx = (SAMPLE_RATE * step.startMs) / 1000
            val durSamples = ((SAMPLE_RATE * step.durationMs) / 1000).coerceAtLeast(1)
            val attackSamples = (SAMPLE_RATE * 10) / 1000 // 10ms ataque macio sem clique

            for (i in 0 until durSamples) {
                val outIdx = startIdx + i
                if (outIdx >= totalSamples) break

                val t = i.toDouble() / SAMPLE_RATE
                val progress = i.toDouble() / durSamples

                // Envelope orgânico suave (ataque curto + decaimento exponencial + cauda macia)
                val attackEnv = if (i < attackSamples && attackSamples > 0) {
                    i.toDouble() / attackSamples
                } else {
                    1.0
                }
                val decayEnv = exp(-4.2 * progress)
                val tailFade = if (progress > 0.85) ((1.0 - progress) / 0.15).coerceIn(0.0, 1.0) else 1.0
                val envelope = attackEnv * decayEnv * tailFade

                // Timbre marimba/chime suave: fundamental + leve 2º harmônico
                val fundamental = sin(2.0 * PI * step.freqHz * t)
                val harmonic = 0.18 * sin(2.0 * PI * (step.freqHz * 2.0) * t)
                mixed[outIdx] += (fundamental + harmonic) * step.volume * envelope
            }
        }

        return ShortArray(totalSamples) { idx ->
            val clamped = mixed[idx].coerceIn(-0.92, 0.92)
            (clamped * Short.MAX_VALUE).toInt().toShort()
        }
    }

    fun release() {
        try {
            soundScope.cancel()
            soundExecutor.shutdownNow()
        } catch (_: Exception) {}
    }
}
