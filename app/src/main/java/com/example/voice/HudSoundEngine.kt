package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val TAG = "HudSoundEngine"
private const val SAMPLE_RATE = 22050

class HudSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var enabled: Boolean = true

    fun playListenStart() = playToneSequence(
        listOf(
            ToneSegment(freqStart = 520.0, freqEnd = 780.0, durationMs = 70, gain = 0.22),
            ToneSegment(freqStart = 880.0, freqEnd = 1120.0, durationMs = 95, gain = 0.24)
        )
    )

    fun playListenStop() = playToneSequence(
        listOf(
            ToneSegment(freqStart = 760.0, freqEnd = 480.0, durationMs = 90, gain = 0.18)
        )
    )

    fun playReplyReady() = playToneSequence(
        listOf(
            ToneSegment(freqStart = 660.0, freqEnd = 660.0, durationMs = 60, gain = 0.16),
            ToneSegment(freqStart = 990.0, freqEnd = 1040.0, durationMs = 110, gain = 0.18)
        )
    )

    fun playActionExecuted() = playToneSequence(
        listOf(
            ToneSegment(freqStart = 587.0, freqEnd = 880.0, durationMs = 65, gain = 0.18),
            ToneSegment(freqStart = 1175.0, freqEnd = 1320.0, durationMs = 105, gain = 0.20)
        )
    )

    fun playErrorTone() = playToneSequence(
        listOf(
            ToneSegment(freqStart = 320.0, freqEnd = 220.0, durationMs = 130, gain = 0.22),
            ToneSegment(freqStart = 210.0, freqEnd = 170.0, durationMs = 150, gain = 0.20)
        )
    )

    private data class ToneSegment(
        val freqStart: Double,
        val freqEnd: Double,
        val durationMs: Int,
        val gain: Double
    )

    private fun playToneSequence(segments: List<ToneSegment>) {
        if (!enabled) return
        scope.launch {
            var track: AudioTrack? = null
            try {
                val totalSamples = segments.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@launch
                val pcm = ShortArray(totalSamples)
                var offset = 0
                for (seg in segments) {
                    val count = (SAMPLE_RATE * seg.durationMs) / 1000
                    var phase = 0.0
                    for (i in 0 until count) {
                        val t = i.toDouble() / count.coerceAtLeast(1)
                        val freq = seg.freqStart + (seg.freqEnd - seg.freqStart) * t
                        phase += (2.0 * PI * freq) / SAMPLE_RATE
                        // Smooth attack + exponential release envelope to avoid clicks.
                        val attack = (i / (SAMPLE_RATE * 0.008)).coerceAtMost(1.0)
                        val decay = exp(-3.4 * t)
                        val sample = (sin(phase) * seg.gain * attack * decay * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[offset + i] = sample.toShort()
                    }
                    offset += count
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val minBuffer = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)

                track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(maxOf(minBuffer, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (totalSamples * 1000L) / SAMPLE_RATE + 40L
                kotlinx.coroutines.delay(durationMs)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to play HUD cue", e)
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }
    }
}
