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
 * Synthesizes cinematic space-warp & Blackhole PCM audio:
 * 1) Gentle airy dispersion chimes as icons drift into 4 quadrants
 * 2) Accelerating hyperspace time-travel warp sweep
 * 3) Sudden Blackhole implosion sub-bass hit -> cut to silent void -> calm respawn tone
 */
class BlackholeAudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeJob: Job? = null

    fun playFullBlackholeSequence() {
        stop()
        activeJob = scope.launch {
            // Stage 1: Soft spreading chimes (0.0s - 1.7s)
            val freqs = listOf(420.0, 480.0, 520.0, 580.0)
            for (f in freqs) {
                if (!isActive) return@launch
                launch { playWaterDroplet(baseFreq = f, volume = 0.22) }
                delay(360L)
            }

            // Stage 2: Time-travel hyperspace warp acceleration (~2.2s)
            if (!isActive) return@launch
            playTone(
                freqStart = 140.0,
                freqEnd = 620.0,
                durationMs = 2150,
                volume = 0.36,
                noiseMix = 0.22,
                sweepReverse = true
            )

            // Stage 3: Sudden Blackhole singularity implosion -> abrupt cut to black void
            if (!isActive) return@launch
            playTone(
                freqStart = 135.0,
                freqEnd = 32.0,
                durationMs = 1150,
                volume = 0.56,
                noiseMix = 0.35,
                sweepReverse = false
            )

            delay(450L)
            if (!isActive) return@launch
            // Stage 4: Quiet deep respawn chime
            playTone(freqStart = 329.63, freqEnd = 329.63, durationMs = 420, volume = 0.18, noiseMix = 0.0)
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
    }

    private fun playWaterDroplet(baseFreq: Double, volume: Double) {
        val sampleRate = 22050
        val durationMs = 200
        val totalSamples = (sampleRate * durationMs) / 1000
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / totalSamples
            val freq = baseFreq * (1.0 + 1.45 * (t * t))
            phase += 2.0 * PI * freq / sampleRate
            val env = if (t < 0.05) t / 0.05 else exp(-7.0 * (t - 0.05))
            val sample = sin(phase) * env
            val v = (sample * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = v.toShort()
        }
        playPcmBuffer(pcm, sampleRate, durationMs)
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
                t < 0.08 -> t / 0.08
                t > 0.80 -> (1.0 - t) / 0.20
                else -> 1.0
            }.coerceIn(0.0, 1.0)

            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            var sample = sin(phase)

            if (sweepReverse) {
                val sweepFreq = 220.0 + 760.0 * (t * t)
                sweepPhase += 2.0 * PI * sweepFreq / sampleRate
                sample = sample * 0.65 + sin(sweepPhase) * 0.35
            }

            if (noiseMix > 0.0) {
                val noise = (Random.nextDouble() * 2.0 - 1.0)
                sample = sample * (1.0 - noiseMix) + noise * noiseMix
            }

            val value = (sample * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = value.toShort()
        }
        playPcmBuffer(pcm, sampleRate, durationMs)
    }

    private fun playPcmBuffer(pcm: ShortArray, sampleRate: Int, durationMs: Int) {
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
