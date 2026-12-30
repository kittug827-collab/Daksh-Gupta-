package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.DeviceVoiceOption
import com.example.data.VoicePersona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "SpeechVoiceManager"

class SpeechVoiceManager(
    private val context: Context,
    private val soundEngine: HudSoundEngine
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var rawVoices: List<Voice> = emptyList()
    private val humanVoicePlayer = GeminiVoicePlayer()
    private val voiceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val speechGeneration = AtomicInteger(0)
    private var activeHumanSpeechJob: Job? = null

    @Volatile
    private var lastUtteranceId: String? = null

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<DeviceVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<DeviceVoiceOption>> = _availableVoices.asStateFlow()

    private val _isRecognitionAvailable = MutableStateFlow(
        SpeechRecognizer.isRecognitionAvailable(context)
    )
    val isRecognitionAvailable: StateFlow<Boolean> = _isRecognitionAvailable.asStateFlow()

    private var onFinalTranscript: ((String) -> Unit)? = null
    private var onSpeechError: ((String) -> Unit)? = null
    private var onSpeechFinished: (() -> Unit)? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            _isTtsReady.value = true
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    // Only finish when the final sentence chunk completes.
                    if (utteranceId == null || utteranceId == lastUtteranceId) {
                        _isSpeaking.value = false
                        val cb = onSpeechFinished
                        onSpeechFinished = null
                        cb?.invoke()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == null || utteranceId == lastUtteranceId) {
                        _isSpeaking.value = false
                        onSpeechFinished = null
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    Log.w(TAG, "TTS utterance error code: $errorCode")
                    if (utteranceId == null || utteranceId == lastUtteranceId) {
                        _isSpeaking.value = false
                        onSpeechFinished = null
                    }
                }
            })
            refreshVoices()
        } else {
            Log.w(TAG, "TTS init failed with status $status")
            _isTtsReady.value = false
        }
    }

    fun refreshVoices() {
        if (!ttsReady) return
        try {
            val voices = tts?.voices?.toList().orEmpty()
            // Prioritize natural high-quality English voices (including Studio/HD neural network voices).
            rawVoices = voices.sortedWith(
                compareByDescending<Voice> { it.locale.language.equals("en", ignoreCase = true) }
                    .thenByDescending { it.locale.toLanguageTag().startsWith("en-IN", ignoreCase = true) }
                    .thenByDescending { it.quality }
                    .thenByDescending { it.isNetworkConnectionRequired }
                    .thenBy { it.locale.toLanguageTag() }
                    .thenBy { it.name }
            )
            _availableVoices.value = rawVoices.map { voice ->
                val lang = voice.locale.getDisplayName(Locale.getDefault())
                val qualityLabel = when {
                    voice.quality >= Voice.QUALITY_VERY_HIGH -> "Studio HD"
                    voice.quality >= Voice.QUALITY_HIGH -> "HD Neural"
                    voice.quality >= Voice.QUALITY_NORMAL -> "Standard"
                    else -> "Compact"
                }
                DeviceVoiceOption(
                    id = voice.name,
                    displayName = formatVoiceName(voice),
                    localeTag = voice.locale.toLanguageTag(),
                    languageLabel = lang,
                    qualityLabel = qualityLabel,
                    requiresNetwork = voice.isNetworkConnectionRequired
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not enumerate TTS voices", e)
        }
    }

    private fun formatVoiceName(voice: Voice): String {
        val cleaned = voice.name
            .replace("-local", "")
            .replace("-network", " • HD")
            .replace("en-in-x-", "IN ")
            .replace("en-gb-x-", "UK ")
            .replace("en-us-x-", "US ")
            .replace("en-ie-x-", "IE ")
            .replace("en-au-x-", "AU ")
            .replace("-", " ")
            .replace("_", " ")
        return cleaned.replaceFirstChar { it.uppercase(Locale.getDefault()) }
    }

    fun speak(
        text: String,
        persona: VoicePersona,
        selectedVoiceId: String,
        rate: Float,
        pitch: Float,
        onFinished: (() -> Unit)? = null
    ) {
        if (text.isBlank()) {
            onFinished?.invoke()
            return
        }
        val cleanText = stripMarkdownForSpeech(text)
        if (cleanText.isEmpty()) {
            onFinished?.invoke()
            return
        }

        // Stop any active speech and claim a new generation token.
        stopSpeaking()
        val gen = speechGeneration.incrementAndGet()

        // Use real expressive human neural voice from Gemini TTS unless user picked a specific phone voice.
        if (selectedVoiceId.isBlank()) {
            _isSpeaking.value = true
            onSpeechFinished = onFinished
            activeHumanSpeechJob = voiceScope.launch {
                try {
                    val played = humanVoicePlayer.speakStreamed(
                        text = cleanText,
                        persona = persona,
                        languageLabel = null,
                        onStarted = {
                            if (speechGeneration.get() == gen) {
                                _isSpeaking.value = true
                            }
                        },
                        onFinished = { /* handled below with gen check */ }
                    )
                    if (speechGeneration.get() != gen) return@launch
                    if (played) {
                        _isSpeaking.value = false
                        val cb = onSpeechFinished
                        onSpeechFinished = null
                        cb?.invoke()
                    } else {
                        // Offline or transient TTS issue -> seamless fallback to device TTS.
                        speakWithDeviceTts(cleanText, text, persona, "", rate, pitch, gen, onFinished)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (speechGeneration.get() == gen) {
                        Log.w(TAG, "Human voice stream error; falling back to device TTS", e)
                        speakWithDeviceTts(cleanText, text, persona, "", rate, pitch, gen, onFinished)
                    }
                }
            }
            return
        }

        speakWithDeviceTts(cleanText, text, persona, selectedVoiceId, rate, pitch, gen, onFinished)
    }

    private fun speakWithDeviceTts(
        cleanText: String,
        rawText: String,
        persona: VoicePersona,
        selectedVoiceId: String,
        rate: Float,
        pitch: Float,
        gen: Int,
        onFinished: (() -> Unit)?
    ) {
        if (!ttsReady || speechGeneration.get() != gen) {
            if (speechGeneration.get() == gen) {
                _isSpeaking.value = false
                onSpeechFinished = null
                onFinished?.invoke()
            }
            return
        }
        try {
            val engine = tts ?: return
            onSpeechFinished = onFinished

            val chosenVoice = resolveVoice(persona, selectedVoiceId)
            if (chosenVoice != null) {
                engine.voice = chosenVoice
            } else {
                val targetLocale = Locale.forLanguageTag(persona.preferredLocale)
                val res = engine.setLanguage(targetLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
            }

            // Apply subtle emotional inflection so cheering up sounds warm and hype replies sound lively.
            val (rateDelta, pitchDelta) = emotionModulation(rawText)
            engine.setSpeechRate((rate + rateDelta).coerceIn(0.68f, 1.45f))
            engine.setPitch((pitch + pitchDelta).coerceIn(0.76f, 1.32f))

            val sentences = splitIntoNaturalPhrases(cleanText)
            if (sentences.isEmpty()) {
                _isSpeaking.value = false
                onSpeechFinished = null
                onFinished?.invoke()
                return
            }

            sentences.forEachIndexed { idx, phrase ->
                val utteranceId = UUID.randomUUID().toString()
                if (idx == sentences.lastIndex) {
                    lastUtteranceId = utteranceId
                }
                val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                engine.speak(phrase, queueMode, null, utteranceId)
                if (idx < sentences.lastIndex) {
                    engine.playSilentUtterance(160L, TextToSpeech.QUEUE_ADD, "pause_${idx}_${UUID.randomUUID()}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
            if (speechGeneration.get() == gen) {
                _isSpeaking.value = false
                onSpeechFinished = null
                onFinished?.invoke()
            }
        }
    }

    private fun splitIntoNaturalPhrases(cleanText: String): List<String> {
        if (cleanText.length <= 160) return listOf(cleanText)
        return cleanText
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(cleanText) }
    }

    private fun resolveVoice(persona: VoicePersona, selectedVoiceId: String): Voice? {
        if (selectedVoiceId.isNotBlank()) {
            rawVoices.firstOrNull { it.name == selectedVoiceId }?.let { return it }
        }
        if (rawVoices.isEmpty()) return null

        val targetLocale = persona.preferredLocale.lowercase(Locale.ROOT)
        val langPrefix = targetLocale.substringBefore('-')
        val localeMatches = rawVoices.filter {
            it.locale.toLanguageTag().lowercase(Locale.ROOT).startsWith(targetLocale)
        }.ifEmpty {
            rawVoices.filter { it.locale.toLanguageTag().lowercase(Locale.ROOT).startsWith("en-in") }
        }.ifEmpty {
            rawVoices.filter { it.locale.toLanguageTag().lowercase(Locale.ROOT).startsWith("en-gb") }
        }.ifEmpty {
            rawVoices.filter { it.locale.language.lowercase(Locale.ROOT) == langPrefix }
        }
        if (localeMatches.isEmpty()) return null

        // Prefer highest quality voices (including Google HD/Neural network voices) over robotic compact voices.
        val sortedBest = localeMatches.sortedWith(
            compareByDescending<Voice> { it.quality }
                .thenByDescending { it.isNetworkConnectionRequired }
                .thenBy { it.name }
        )

        val genderMatches = sortedBest.filter { v ->
            val n = v.name.lowercase(Locale.ROOT)
            if (persona.preferFemale) {
                n.contains("female") || n.contains("ena") || n.contains("ene") ||
                    n.contains("sfg") || n.contains("tpf") ||
                    n.contains("veena") || n.contains("gba")
            } else {
                n.contains("male") || n.contains("end") || n.contains("enc") ||
                    n.contains("gbd") || n.contains("rishi") || n.contains("rjs") ||
                    n.contains("aarav") || n.contains("iom")
            }
        }
        val bestPool = genderMatches.ifEmpty { sortedBest }
        // Spread across the top-quality voices so personas sound distinct when multiple HD voices exist.
        val topQuality = bestPool.first().quality
        val topTier = bestPool.filter { it.quality == topQuality }
        return topTier[persona.ordinal % topTier.size]
    }

    fun openSystemTtsSettings() {
        val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val settingsIntent = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(settingsIntent) }
            .onFailure { runCatching { context.startActivity(installIntent) } }
    }

    private fun emotionModulation(raw: String): Pair<Float, Float> {
        val lower = raw.lowercase(Locale.ROOT)
        val cheering = listOf("sorry", "here for you", "don't worry", "deep breath", "got your back", "proud of you", "better soon", "take it easy")
        val upbeat = listOf("haha", "awesome", "yay", "lets go", "let's go", "bro!", "hyped", "epic", "amazing", "tell me", "spill the tea")
        val hasWarmEmoji = raw.contains("💙") || raw.contains("💛") || raw.contains("💖") || raw.contains("🌈")
        val hasHypeEmoji = raw.contains("🔥") || raw.contains("😂") || raw.contains("🤩") || raw.contains("😄") || raw.contains("🎉")
        return when {
            cheering.any { it in lower } || hasWarmEmoji -> -0.05f to -0.02f
            upbeat.any { it in lower } || hasHypeEmoji -> 0.04f to 0.06f
            else -> 0f to 0f
        }
    }

    fun speakInLanguage(
        text: String,
        localeTag: String,
        languageLabel: String? = null,
        rate: Float = 0.98f,
        pitch: Float = 1.0f,
        onFinished: (() -> Unit)? = null
    ) {
        val clean = stripMarkdownForSpeech(text)
        if (clean.isEmpty()) {
            onFinished?.invoke()
            return
        }
        stopSpeaking()
        val gen = speechGeneration.incrementAndGet()
        _isSpeaking.value = true
        onSpeechFinished = onFinished

        activeHumanSpeechJob = voiceScope.launch {
            val langName = languageLabel ?: Locale.forLanguageTag(localeTag).displayLanguage.ifBlank { localeTag }
            val played = try {
                humanVoicePlayer.speakStreamed(
                    text = clean,
                    persona = VoicePersona.JARVIS,
                    languageLabel = langName,
                    onStarted = {
                        if (speechGeneration.get() == gen) {
                            _isSpeaking.value = true
                        }
                    },
                    onFinished = {}
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (speechGeneration.get() != gen) return@launch
            if (played) {
                _isSpeaking.value = false
                val cb = onSpeechFinished
                onSpeechFinished = null
                cb?.invoke()
            } else {
                speakInLanguageDeviceTts(clean, localeTag, rate, pitch, gen, onFinished)
            }
        }
    }

    private fun speakInLanguageDeviceTts(
        clean: String,
        localeTag: String,
        rate: Float,
        pitch: Float,
        gen: Int,
        onFinished: (() -> Unit)?
    ) {
        if (!ttsReady || speechGeneration.get() != gen) {
            if (speechGeneration.get() == gen) {
                _isSpeaking.value = false
                onSpeechFinished = null
                onFinished?.invoke()
            }
            return
        }
        try {
            val engine = tts ?: return
            val targetLocale = Locale.forLanguageTag(localeTag)
            val bestVoice = rawVoices
                .filter { it.locale.language.equals(targetLocale.language, ignoreCase = true) }
                .sortedWith(
                    compareByDescending<Voice> { it.locale.toLanguageTag().equals(localeTag, ignoreCase = true) }
                        .thenByDescending { it.quality }
                        .thenByDescending { it.isNetworkConnectionRequired }
                )
                .firstOrNull()

            if (bestVoice != null) {
                engine.voice = bestVoice
            } else {
                val res = engine.setLanguage(targetLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.forLanguageTag("en-IN"))
                }
            }

            engine.setSpeechRate(rate.coerceIn(0.7f, 1.35f))
            engine.setPitch(pitch.coerceIn(0.8f, 1.25f))

            val utteranceId = UUID.randomUUID().toString()
            lastUtteranceId = utteranceId
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speakInLanguage failed", e)
            if (speechGeneration.get() == gen) {
                _isSpeaking.value = false
                onSpeechFinished = null
                onFinished?.invoke()
            }
        }
    }

    private fun stripMarkdownForSpeech(raw: String): String {
        val noCode = raw
            .replace(Regex("```[\\s\\S]*?```"), "Code block shown on screen.")
            .replace(Regex("[*_#`~>]"), "")
        // Strip emojis, variation selectors, and ZWJ sequences so TTS doesn't read emoji names aloud.
        val sb = StringBuilder(noCode.length)
        var i = 0
        while (i < noCode.length) {
            val cp = noCode.codePointAt(i)
            val type = Character.getType(cp)
            val isEmojiOrModifier =
                type == Character.OTHER_SYMBOL.toInt() ||
                    type == Character.SURROGATE.toInt() ||
                    cp in 0x1F000..0x1FAFF ||
                    cp in 0x2600..0x27BF ||
                    cp == 0xFE0F ||
                    cp == 0x200D ||
                    cp in 0x1F3FB..0x1F3FF
            if (!isEmojiOrModifier) {
                sb.appendCodePoint(cp)
            }
            i += Character.charCount(cp)
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun stopSpeaking() {
        speechGeneration.incrementAndGet()
        activeHumanSpeechJob?.cancel()
        activeHumanSpeechJob = null
        humanVoicePlayer.stop()
        lastUtteranceId = null
        onSpeechFinished = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
    }

    fun startListening(
        persona: VoicePersona,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        startListeningWithLocale(
            localeTag = persona.preferredLocale.ifBlank { Locale.getDefault().toLanguageTag() },
            onResult = onResult,
            onError = onError
        )
    }

    fun startListeningWithLocale(
        localeTag: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _isRecognitionAvailable.value = false
            onError("Speech recognition service is unavailable on this device.")
            return
        }
        _isRecognitionAvailable.value = true
        stopSpeaking()
        stopListening(playTone = false)

        onFinalTranscript = onResult
        onSpeechError = onError
        _partialTranscript.value = ""

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    soundEngine.playListenStart()
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _audioLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _audioLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _audioLevel.value = 0f
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please retry."
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the core to try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during speech recognition."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy. Please wait a moment."
                        else -> "Voice capture stopped (code $error)."
                    }
                    soundEngine.playErrorTone()
                    onSpeechError?.invoke(message)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _audioLevel.value = 0f
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotEmpty()) {
                        _partialTranscript.value = text
                        soundEngine.playListenStop()
                        onFinalTranscript?.invoke(text)
                    } else {
                        onSpeechError?.invoke("No command heard. Please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag.ifBlank { Locale.getDefault().toLanguageTag() })
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _isListening.value = true
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _isListening.value = false
            _audioLevel.value = 0f
            onError(e.localizedMessage ?: "Failed to start microphone capture.")
        }
    }

    fun stopListening(playTone: Boolean = true) {
        if (playTone && _isListening.value) {
            soundEngine.playListenStop()
        }
        _isListening.value = false
        _audioLevel.value = 0f
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        stopListening(playTone = false)
        stopSpeaking()
        voiceScope.cancel()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
