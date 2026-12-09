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
 * - Stage 1: Realistic resonant water droplet plops (upward pitch chirp + soft liquid splash)
 * - Stage 2: Smooth expanding gravitational Blackhole singularity sub-bass & void suction sweep
 * - Stage 3: Calm muted confirmation chord when countdown card settles
 */
class BlackholeAudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeJob: Job? = null

    fun playFullBlackholeSequence() {
        stop()
        activeJob = scope.launch {
            // Stage 1: Smooth staggered water-droplet plops as icons fall & hit the floor (0.0s - 2.7s)
            val baseDrops = listOf(420.0, 460.0, 390.0, 510.0, 445.0, 480.0, 410.0, 530.0, 435.0, 495.0)
            for (f in baseDrops) {
                if (!isActive) return@launch
                launch { playWaterDroplet(baseFreq = f, volume = 0.28) }
                delay(240L)
            }

            // Calm liquid ripple pause before singularity opens
            delay(450L)
            if (!isActive) return@launch

            // Stage 2: Smooth Blackhole growth & upward cosmic pull (2.8s)
            playTone(
                freqStart = 96.0,
                freqEnd = 36.0,
                durationMs = 2750,
                volume = 0.50,
                noiseMix = 0.28,
                sweepReverse = true
            )

            if (!isActive) return@launch
            // Stage 3: Soft calm lock chime
            playTone(freqStart = 392.0, freqEnd = 392.0, durationMs = 420, volume = 0.20, noiseMix = 0.0)
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
    }

    /**
     * Synthesizes a realistic water droplet sound: rapid upward resonant bubble chirp
     * (classic Rayleigh-Plesset pitch rise) followed by a faint damped ripple tail.
     */
    private fun playWaterDroplet(baseFreq: Double, volume: Double) {
        val sampleRate = 22050
        val durationMs = 210
        val totalSamples = (sampleRate * durationMs) / 1000
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var phase = 0.0
        var splashPhase = 0.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / totalSamples
            // Bubble resonance rises rapidly from baseFreq to ~2.55x baseFreq
            val freq = baseFreq * (1.0 + 1.55 * (t * t))
            phase += 2.0 * PI * freq / sampleRate
            val bubbleEnv = if (t < 0.05) t / 0.05 else exp(-7.5 * (t - 0.05))
            val bubble = sin(phase) * bubbleEnv

            // Soft micro-splash shimmer on impact
            splashPhase += 2.0 * PI * (baseFreq * 3.1) / sampleRate
            val splashEnv = exp(-14.0 * t)
            val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.14 + sin(splashPhase) * 0.22
            val sample = bubble * 0.85 + noise * splashEnv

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
                t < 0.10 -> t / 0.10
                t > 0.78 -> (1.0 - t) / 0.22
                else -> 1.0
            }.coerceIn(0.0, 1.0)

            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            var sample = sin(phase)

            if (sweepReverse) {
                val sweepFreq = 120.0 + 520.0 * (t * t)
                sweepPhase += 2.0 * PI * sweepFreq / sampleRate
                sample = sample * 0.70 + sin(sweepPhase) * 0.30 * exp(-((1.0 - t) * 1.6))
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
