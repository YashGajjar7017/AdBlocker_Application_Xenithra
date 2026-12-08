package com.prismshield.adblocker.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural PCM audio synthesizer for the Screen Time Blackhole sequence:
 * - Soft staggered glass drop chimes as icons fall
 * - Deep gravitational sub-bass rumble + rising suction whoosh during Blackhole vortex
 * - Crisp resonant lock tone when the countdown modal appears
 */
class BlackholeAudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeJob: Job? = null

    fun playFullBlackholeSequence() {
        stop()
        activeJob = scope.launch {
            // Stage 1: Staggered subtle drop chimes (0.0s - 2.1s)
            val freqs = listOf(880.0, 784.0, 740.0, 659.0, 587.0, 523.0, 440.0, 392.0)
            for (f in freqs) {
                if (!isActive) return@launch
                launch { playTone(freqStart = f, freqEnd = f * 0.72, durationMs = 170, volume = 0.20, noiseMix = 0.04) }
                delay(230L)
            }

            // Stage 2: Empty wallpaper breath pause (~0.9s)
            delay(850L)
            if (!isActive) return@launch

            // Stage 3: Blackhole Singularity Suction Whoosh + Sub-Bass Rumble (2.7s)
            playTone(
                freqStart = 115.0,
                freqEnd = 34.0,
                durationMs = 2650,
                volume = 0.55,
                noiseMix = 0.42,
                sweepReverse = true
            )

            if (!isActive) return@launch
            // Stage 4: Lockout resonant chord chime
            playTone(freqStart = 523.25, freqEnd = 523.25, durationMs = 450, volume = 0.28, noiseMix = 0.0)
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
    }

    private fun playTone(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        volume: Double,
        noiseMix: Double,
        sweepReverse: Boolean = false
    ) {
        val sampleRate = 22050
        val totalSamples = (sampleRate * durationMs) / 1000
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var phase = 0.0
        var sweepPhase = 0.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / totalSamples
            val env = when {
                t < 0.06 -> t / 0.06
                t > 0.78 -> (1.0 - t) / 0.22
                else -> 1.0
            }.coerceIn(0.0, 1.0)

            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            var sample = sin(phase)

            if (sweepReverse) {
                // Rising suction harmonic whoosh layered over sub-bass
                val sweepFreq = 160.0 + 980.0 * (t * t)
                sweepPhase += 2.0 * PI * sweepFreq / sampleRate
                sample = sample * 0.65 + sin(sweepPhase) * 0.35 * exp(-((1.0 - t) * 1.4))
            }

            if (noiseMix > 0.0) {
                val noise = (Random.nextDouble() * 2.0 - 1.0)
                sample = sample * (1.0 - noiseMix) + noise * noiseMix
            }

            val value = (sample * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = value.toShort()
        }

        var track: AudioTrack? = null
        try {
            val minHardwareBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minHardwareBuf <= 0) return
            val minBuf = minHardwareBuf.coerceAtLeast(pcm.size * 2)

            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 40L)
            }
        } catch (_: Throwable) {
        } finally {
            runCatching {
                if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track?.release()
            }
        }
    }
}
