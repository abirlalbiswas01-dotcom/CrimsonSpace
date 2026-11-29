package com.crimsonspace.v5

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

object SoundFxEngine {

    private const val SAMPLE_RATE = 44100

    fun playSerpentPortalSfx(durationSec: Double = 1.85) {
        if (!CrimsonStateBus.state.value.sfxEnabled) return
        Thread {
            runCatching {
                val totalSamples = (SAMPLE_RATE * durationSec).toInt()
                val pcm = ShortArray(totalSamples)
                val strikeTime = durationSec * 0.72
                var phaseBass = 0.0
                var phaseLead = 0.0
                var phaseSub = 0.0

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / SAMPLE_RATE
                    var sample = 0.0

                    if (t < strikeTime) {
                        val rise = t / strikeTime
                        val freqBass = 48.0 + (rise * rise * 155.0)
                        val freqLead = 225.0 + (rise * 990.0) + sin(t * 32.0) * 38.0
                        phaseBass += 2.0 * PI * freqBass / SAMPLE_RATE
                        phaseLead += 2.0 * PI * freqLead / SAMPLE_RATE

                        val env = (t / 0.12).coerceIn(0.0, 1.0)
                        val bass = sin(phaseBass) * 0.42
                        val cyberSynth = (sin(phaseLead) + 0.35 * sin(phaseLead * 2.0)) * 0.24 * rise
                        val viperHissEnv = exp(-((t - strikeTime * 0.52) * (t - strikeTime * 0.52)) / 0.12) * 0.19
                        val hiss = (Random.nextDouble() * 2.0 - 1.0) * viperHissEnv

                        sample = (bass + cyberSynth + hiss) * env
                    } else {
                        val dt = t - strikeTime
                        val impactFreq = 136.0 * exp(-dt * 4.5) + 36.0
                        phaseSub += 2.0 * PI * impactFreq / SAMPLE_RATE
                        val subDrop = sin(phaseSub) * exp(-dt * 2.3) * 0.80
                        val metallic = (sin(2.0 * PI * 860.0 * dt) * 0.20 +
                            sin(2.0 * PI * 1290.0 * dt) * 0.14) * exp(-dt * 7.5)
                        val punch = (Random.nextDouble() * 2.0 - 1.0) * exp(-dt * 30.0) * 0.30
                        sample = subDrop + metallic + punch
                    }

                    pcm[i] = (sample.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).toInt().toShort()
                }
                playPcm(pcm)
            }
        }.start()
    }

    fun playModeClick(mode: PerformanceMode) {
        if (!CrimsonStateBus.state.value.sfxEnabled) return
        Thread {
            runCatching {
                val baseFreq = when (mode) {
                    PerformanceMode.ULTRA -> 195.0
                    PerformanceMode.PRO -> 270.0
                    PerformanceMode.NORMAL -> 360.0
                    PerformanceMode.BATTERY_SAVER -> 490.0
                    PerformanceMode.ADVANCED -> 610.0
                }
                val durationSec = 0.14
                val count = (SAMPLE_RATE * durationSec).toInt()
                val pcm = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = baseFreq + (t / durationSec) * (baseFreq * 0.7)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = exp(-t * 18.0)
                    val s = (sin(phase) * 0.55 + sin(phase * 2.0) * 0.20) * env
                    pcm[i] = (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
                playPcm(pcm)
            }
        }.start()
    }

    fun playBoostSweep() {
        if (!CrimsonStateBus.state.value.sfxEnabled) return
        Thread {
            runCatching {
                val durationSec = 0.26
                val count = (SAMPLE_RATE * durationSec).toInt()
                val pcm = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 290.0 + (t / durationSec) * 1060.0
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = (1.0 - (t / durationSec)) * 0.44
                    pcm[i] = ((sin(phase) * env).coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
                playPcm(pcm)
            }
        }.start()
    }

    private fun playPcm(pcm: ShortArray) {
        val track = AudioTrack.Builder()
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
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(pcm, 0, pcm.size)
        track.play()
        val sleepMs = ((pcm.size.toLong() * 1000L) / SAMPLE_RATE) + 50L
        Thread.sleep(sleepMs)
        runCatching {
            track.stop()
            track.release()
        }
    }
}
