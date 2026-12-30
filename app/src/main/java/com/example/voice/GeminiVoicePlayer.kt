package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.data.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiVoicePlayer"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val TTS_TIMEOUT_MS = 22_000L
private const val DEFAULT_SAMPLE_RATE = 24_000

/**
 * Streams real, expressive human-like neural speech from Gemini 3.1 Flash TTS
 * directly into an Android AudioTrack for low-latency playback.
 */
class GeminiVoicePlayer {
    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val trackLock = Any()

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var stopRequested = false

    @OptIn(PublicPreviewAPI::class)
    private fun modelForVoice(voiceName: String): GenerativeModel {
        return modelCache.getOrPut(voiceName) {
            Firebase.ai.generativeModel(
                modelName = TTS_MODEL_NAME,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(voiceName))
                }
            )
        }
    }

    /** Maps each of the 6 Jarvis personas to a distinct expressive human Gemini voice. */
    fun voiceNameForPersona(persona: VoicePersona): String = when (persona) {
        VoicePersona.JARVIS -> "Puck"    // Warm, lively, friendly buddy (Aarav vibe)
        VoicePersona.FRIDAY -> "Aoede"   // Breezy, smiling, natural female bestie
        VoicePersona.ULTRON -> "Charon"  // Deep, rich, witty expressive friend
        VoicePersona.VISION -> "Orus"    // Calm, kind, soothing empathetic voice
        VoicePersona.EDITH -> "Zephyr"   // Bright, energetic, fun friend
        VoicePersona.ATLAS -> "Fenrir"   // Quick, upbeat, confident cool buddy
    }

    private fun buildExpressivePrompt(
        cleanText: String,
        persona: VoicePersona,
        languageLabel: String?
    ): String {
        val lower = cleanText.lowercase(Locale.ROOT)
        val moodCue = when {
            listOf("sorry", "here for you", "don't worry", "deep breath", "got your back", "proud of you", "better soon", "take it easy", "cheer up")
                .any { it in lower } ->
                "in a genuinely gentle, comforting, smiling human voice that cheers the listener up"
            listOf("haha", "awesome", "yay", "let's go", "bro", "hyped", "epic", "amazing", "tell me", "spill the tea", "what happened")
                .any { it in lower } ->
                "in a lively, playful, warm best-friend human voice full of energy and expression"
            persona == VoicePersona.VISION ->
                "in a calm, kind, deeply warm and natural human voice"
            persona == VoicePersona.ULTRON ->
                "in a cool, charismatic, slightly playful deep human voice"
            else ->
                "in a warm, friendly, conversational human voice with natural pauses and feeling"
        }
        val langCue = if (!languageLabel.isNullOrBlank()) {
            "speaking naturally in $languageLabel"
        } else {
            "with a natural modern Indian-English Aarav-style accent"
        }
        return "Say the following line $langCue, $moodCue. Do not read these instructions aloud:\n$cleanText"
    }

    /**
     * Streams synthesized audio directly to AudioTrack. Returns true if audio played,
     * or false if no audio chunks were produced (allowing caller to fall back cleanly).
     */
    suspend fun speakStreamed(
        text: String,
        persona: VoicePersona,
        languageLabel: String? = null,
        onStarted: () -> Unit,
        onFinished: () -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext false

        stopRequested = false
        val voiceName = voiceNameForPersona(persona)
        val prompt = buildExpressivePrompt(clean, persona, languageLabel)
        val model = modelForVoice(voiceName)

        var track: AudioTrack? = null
        var headerChecked = false
        var playedAnyAudio = false
        var leftoverByte: Byte? = null

        try {
            withTimeout(TTS_TIMEOUT_MS) {
                model.generateContentStream(prompt).collect { chunk ->
                    if (stopRequested) return@collect
                    val parts = chunk.candidates.firstOrNull()?.content?.parts.orEmpty()
                    for (part in parts) {
                        if (stopRequested) break
                        val inline = part as? InlineDataPart ?: continue
                        if (!inline.mimeType.lowercase(Locale.ROOT).startsWith("audio")) continue
                        val rawBytes = inline.inlineData
                        if (rawBytes.isEmpty()) continue

                        var offset = 0
                        var sampleRate = parseSampleRateFromMime(inline.mimeType) ?: DEFAULT_SAMPLE_RATE

                        if (!headerChecked) {
                            headerChecked = true
                            // Detect standard 44-byte RIFF WAV header and extract its sample rate.
                            if (rawBytes.size > 44 &&
                                rawBytes[0] == 'R'.code.toByte() &&
                                rawBytes[1] == 'I'.code.toByte() &&
                                rawBytes[2] == 'F'.code.toByte() &&
                                rawBytes[3] == 'F'.code.toByte()
                            ) {
                                sampleRate = readLittleEndianInt(rawBytes, 24).takeIf { it in 8000..48000 }
                                    ?: sampleRate
                                offset = 44
                            }
                        }

                        if (offset >= rawBytes.size) continue

                        if (track == null) {
                            track = createAudioTrack(sampleRate)
                            synchronized(trackLock) {
                                if (stopRequested) {
                                    track?.release()
                                    track = null
                                    return@collect
                                }
                                activeTrack = track
                            }
                            track?.play()
                            onStarted()
                        }

                        // Ensure 16-bit PCM writes always stay 2-byte aligned across chunk boundaries.
                        val combined: ByteArray = if (leftoverByte != null) {
                            val size = 1 + (rawBytes.size - offset)
                            ByteArray(size).also {
                                it[0] = leftoverByte!!
                                System.arraycopy(rawBytes, offset, it, 1, rawBytes.size - offset)
                            }.also { leftoverByte = null }
                        } else if (offset == 0) {
                            rawBytes
                        } else {
                            rawBytes.copyOfRange(offset, rawBytes.size)
                        }

                        val writableLen = if (combined.size % 2 != 0) {
                            leftoverByte = combined.last()
                            combined.size - 1
                        } else {
                            combined.size
                        }

                        if (writableLen > 0 && !stopRequested) {
                            val written = track?.write(combined, 0, writableLen) ?: 0
                            if (written > 0) playedAnyAudio = true
                        }
                    }
                }
            }
            if (playedAnyAudio && !stopRequested) {
                runCatching { track?.stop() }
            }
            playedAnyAudio
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Gemini TTS timed out after ${TTS_TIMEOUT_MS}ms")
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini TTS failed; will fall back to device TTS", e)
            false
        } finally {
            releaseTrack(track)
            if (!stopRequested) {
                onFinished()
            }
        }
    }

    fun stop() {
        stopRequested = true
        synchronized(trackLock) {
            val t = activeTrack
            activeTrack = null
            if (t != null) {
                runCatching {
                    t.pause()
                    t.flush()
                    t.release()
                }
            }
        }
    }

    private fun releaseTrack(track: AudioTrack?) {
        if (track == null) return
        synchronized(trackLock) {
            if (activeTrack === track) {
                activeTrack = null
            }
        }
        runCatching { track.release() }
    }

    private fun createAudioTrack(sampleRate: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 2)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun parseSampleRateFromMime(mimeType: String): Int? {
        val match = Regex("rate=(\\d+)").find(mimeType.lowercase(Locale.ROOT)) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 8000..48000 }
    }

    private fun readLittleEndianInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
