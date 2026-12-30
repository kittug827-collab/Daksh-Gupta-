package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.JarvisAiRepository
import com.example.core.DeviceController
import com.example.core.TelemetrySnapshot
import com.example.data.DeviceAction
import com.example.data.DeviceVoiceOption
import com.example.data.JarvisDatabase
import com.example.data.LogEntry
import com.example.data.PreferencesStore
import com.example.data.QuickProtocol
import com.example.data.VoicePersona
import com.example.data.VoiceSettings
import com.example.voice.HudSoundEngine
import com.example.voice.SpeechVoiceManager
import com.google.firebase.Firebase
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "JarvisViewModel"

data class CoreUiState(
    val status: com.example.data.JarvisStatus = com.example.data.JarvisStatus.STANDBY,
    val lastUserPrompt: String = "",
    val activeResponse: String = "",
    val lastActionBadge: String? = null,
    val errorMessage: String? = null,
    val attachedImageUri: Uri? = null,
    val attachedBitmap: Bitmap? = null,
    val toastMessage: String? = null,
    val clockTime: String = "",
    val clockDate: String = "",
    val summaryText: String? = null,
    val isSummarizing: Boolean = false
)

enum class TranslateLanguage(
    val label: String,
    val nativeHint: String,
    val localeTag: String,
    val promptName: String
) {
    ENGLISH("English", "English", "en-IN", "English"),
    HINDI("Hindi", "हिन्दी", "hi-IN", "Hindi"),
    HINGLISH("Hinglish", "Hindi + English", "en-IN", "Hinglish (casual Hindi in English letters)"),
    ARABIC("Arabic", "العربية", "ar-SA", "Arabic"),
    SPANISH("Spanish", "Español", "es-ES", "Spanish"),
    FRENCH("French", "Français", "fr-FR", "French"),
    GERMAN("German", "Deutsch", "de-DE", "German"),
    BENGALI("Bengali", "বাংলা", "bn-IN", "Bengali"),
    TAMIL("Tamil", "தமிழ்", "ta-IN", "Tamil"),
    TELUGU("Telugu", "తెలుగు", "te-IN", "Telugu"),
    MARATHI("Marathi", "मराठी", "mr-IN", "Marathi"),
    PUNJABI("Punjabi", "ਪੰਜਾਬੀ", "pa-IN", "Punjabi"),
    GUJARATI("Gujarati", "ગુજરાતી", "gu-IN", "Gujarati"),
    URDU("Urdu", "اردو", "ur-PK", "Urdu"),
    JAPANESE("Japanese", "日本語", "ja-JP", "Japanese"),
    KOREAN("Korean", "한국어", "ko-KR", "Korean")
}

data class TranslationTurn(
    val id: Long = System.nanoTime(),
    val sourceLang: TranslateLanguage,
    val targetLang: TranslateLanguage,
    val sourceText: String,
    val translatedText: String
)

data class LiveTranslationState(
    val sourceLang: TranslateLanguage = TranslateLanguage.ENGLISH,
    val targetLang: TranslateLanguage = TranslateLanguage.HINDI,
    val liveLoopEnabled: Boolean = false,
    val isListening: Boolean = false,
    val isTranslating: Boolean = false,
    val currentSourceText: String = "",
    val currentTranslatedText: String = "",
    val error: String? = null,
    val history: List<TranslationTurn> = emptyList()
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = PreferencesStore(appContext)
    private val logDao = JarvisDatabase.getInstance(appContext).logDao()
    private val soundEngine = HudSoundEngine()
    val voiceManager = SpeechVoiceManager(appContext, soundEngine)
    private val deviceController = DeviceController(appContext)
    private val aiRepository = JarvisAiRepository()

    val settings: StateFlow<VoiceSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        VoiceSettings()
    )

    val logs: StateFlow<List<LogEntry>> = logDao.observeAll().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val availableVoices: StateFlow<List<DeviceVoiceOption>> = voiceManager.availableVoices
    val isTtsReady: StateFlow<Boolean> = voiceManager.isTtsReady
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val partialTranscript: StateFlow<String> = voiceManager.partialTranscript
    val audioLevel: StateFlow<Float> = voiceManager.audioLevel
    val isRecognitionAvailable: StateFlow<Boolean> = voiceManager.isRecognitionAvailable

    private val _uiState = MutableStateFlow(CoreUiState())
    val uiState: StateFlow<CoreUiState> = _uiState.asStateFlow()

    private val _translationState = MutableStateFlow(LiveTranslationState())
    val translationState: StateFlow<LiveTranslationState> = _translationState.asStateFlow()

    private val _telemetry = MutableStateFlow(
        TelemetrySnapshot(
            batteryPercent = 100,
            isCharging = false,
            networkLabel = "READY",
            isOnline = true,
            hasTorch = false,
            isTorchOn = false,
            volumePercent = 50
        )
    )
    val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    private val sessionHistory = mutableListOf<Content>()
    private var activeInferenceJob: Job? = null
    private var activeTranslationJob: Job? = null
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEE • MMM dd", Locale.getDefault())

    init {
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.enabled = s.sfxEnabled
            }
        }
        viewModelScope.launch {
            voiceManager.isSpeaking.collect { speaking ->
                _uiState.update { cur ->
                    when {
                        speaking -> cur.copy(status = com.example.data.JarvisStatus.SPEAKING)
                        cur.status == com.example.data.JarvisStatus.SPEAKING ->
                            cur.copy(status = com.example.data.JarvisStatus.STANDBY)
                        else -> cur
                    }
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val now = Date()
                _uiState.update {
                    it.copy(
                        clockTime = timeFormat.format(now),
                        clockDate = dateFormat.format(now).uppercase(Locale.getDefault())
                    )
                }
                delay(1_000L)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                _telemetry.value = deviceController.readSnapshot()
                delay(5_000L)
            }
        }
    }

    fun activePersona(): VoicePersona = VoicePersona.fromId(settings.value.personaId)

    fun refreshTelemetry() {
        _telemetry.value = deviceController.readSnapshot()
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun startVoiceCapture() {
        val persona = activePersona()
        _uiState.update {
            it.copy(
                status = com.example.data.JarvisStatus.LISTENING,
                errorMessage = null
            )
        }
        voiceManager.startListening(
            persona = persona,
            onResult = { transcript ->
                submitCommand(transcript, fromVoice = true)
            },
            onError = { message ->
                _uiState.update {
                    it.copy(
                        status = com.example.data.JarvisStatus.ERROR,
                        errorMessage = message
                    )
                }
            }
        )
    }

    fun stopVoiceCapture() {
        voiceManager.stopListening()
        _uiState.update { cur ->
            if (cur.status == com.example.data.JarvisStatus.LISTENING) {
                cur.copy(status = com.example.data.JarvisStatus.STANDBY)
            } else {
                cur
            }
        }
    }

    fun toggleCoreInteraction() {
        when {
            voiceManager.isListening.value -> stopVoiceCapture()
            voiceManager.isSpeaking.value -> {
                voiceManager.stopSpeaking()
                _uiState.update { it.copy(status = com.example.data.JarvisStatus.STANDBY) }
            }
            else -> startVoiceCapture()
        }
    }

    fun submitCommand(rawInput: String, fromVoice: Boolean = false) {
        val trimmed = rawInput.trim()
        val attachedBmp = _uiState.value.attachedBitmap
        if (trimmed.isEmpty() && attachedBmp == null) return

        voiceManager.stopListening(playTone = false)
        voiceManager.stopSpeaking()
        activeInferenceJob?.cancel()

        val displayPrompt = if (trimmed.isNotEmpty()) trimmed else "Analyze attached image"
        val persona = activePersona()
        val currentSettings = settings.value

        // Check fast zero-latency local device command if no image is attached.
        if (attachedBmp == null) {
            val localAction = deviceController.parseLocalCommand(trimmed)
            if (localAction != null) {
                handleInstantLocalAction(displayPrompt, localAction, persona, currentSettings, fromVoice)
                return
            }
        }

        _uiState.update {
            it.copy(
                status = com.example.data.JarvisStatus.PROCESSING,
                lastUserPrompt = displayPrompt,
                activeResponse = "",
                lastActionBadge = null,
                errorMessage = null
            )
        }

        activeInferenceJob = viewModelScope.launch {
            try {
                val shouldCheckStructured = attachedBmp == null && looksLikeActionableRequest(trimmed)
                val replyText: String
                var actionBadge: String? = null

                if (shouldCheckStructured) {
                    val smart = aiRepository.executeStructuredCommand(persona, trimmed)
                    replyText = smart.text
                    if (smart.suggestedAction != null) {
                        val actionMsg = if (smart.suggestedAction is DeviceAction.SaveNote) {
                            logDao.insert(
                                LogEntry(
                                    userPrompt = displayPrompt,
                                    assistantReply = smart.suggestedAction.content,
                                    personaId = persona.id,
                                    isNote = true,
                                    actionLabel = "Note Saved"
                                )
                            )
                            "Note saved."
                        } else {
                            deviceController.executeAction(smart.suggestedAction)
                        }
                        actionBadge = smart.actionLabel ?: actionMsg
                        soundEngine.playActionExecuted()
                        refreshTelemetry()
                    }
                    _uiState.update {
                        it.copy(
                            activeResponse = replyText,
                            lastActionBadge = actionBadge,
                            status = com.example.data.JarvisStatus.STANDBY
                        )
                    }
                } else {
                    replyText = aiRepository.streamReply(
                        persona = persona,
                        history = sessionHistory.toList(),
                        userPrompt = trimmed,
                        attachedImage = attachedBmp,
                        onPartialText = { partial ->
                            _uiState.update { cur ->
                                cur.copy(
                                    activeResponse = partial,
                                    status = com.example.data.JarvisStatus.PROCESSING
                                )
                            }
                        }
                    )
                    if (replyText.isBlank()) {
                        _uiState.update {
                            it.copy(
                                status = com.example.data.JarvisStatus.ERROR,
                                errorMessage = "Model returned an empty response. Please try again."
                            )
                        }
                        return@launch
                    }
                    _uiState.update {
                        it.copy(
                            activeResponse = replyText,
                            attachedBitmap = null,
                            attachedImageUri = null,
                            status = com.example.data.JarvisStatus.STANDBY
                        )
                    }
                }

                // Append to session memory (text turns only to keep history crisp).
                if (attachedBmp == null && replyText.isNotBlank()) {
                    sessionHistory.add(content("user") { text(displayPrompt) })
                    sessionHistory.add(content("model") { text(replyText) })
                    if (sessionHistory.size > 24) {
                        sessionHistory.subList(0, sessionHistory.size - 24).clear()
                    }
                }

                logDao.insert(
                    LogEntry(
                        userPrompt = displayPrompt,
                        assistantReply = replyText,
                        personaId = persona.id,
                        actionLabel = actionBadge
                    )
                )

                soundEngine.playReplyReady()
                if (currentSettings.autoSpeak) {
                    voiceManager.speak(
                        text = replyText,
                        persona = persona,
                        selectedVoiceId = currentSettings.selectedVoiceId,
                        rate = currentSettings.speechRate,
                        pitch = currentSettings.speechPitch,
                        onFinished = {
                            if (currentSettings.handsFreeLoop && fromVoice) {
                                viewModelScope.launch {
                                    delay(500L)
                                    if (!voiceManager.isSpeaking.value && !voiceManager.isListening.value) {
                                        startVoiceCapture()
                                    }
                                }
                            }
                        }
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI inference timed out", e)
                soundEngine.playErrorTone()
                _uiState.update {
                    it.copy(
                        status = com.example.data.JarvisStatus.ERROR,
                        errorMessage = "Neural link timed out. Please retry."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI inference failed", e)
                soundEngine.playErrorTone()
                _uiState.update {
                    it.copy(
                        status = com.example.data.JarvisStatus.ERROR,
                        errorMessage = e.localizedMessage ?: "Unable to reach Gemini service."
                    )
                }
            }
        }
    }

    private fun handleInstantLocalAction(
        displayPrompt: String,
        action: DeviceAction,
        persona: VoicePersona,
        currentSettings: VoiceSettings,
        fromVoice: Boolean
    ) {
        viewModelScope.launch {
            val resultText = if (action is DeviceAction.SaveNote) {
                logDao.insert(
                    LogEntry(
                        userPrompt = displayPrompt,
                        assistantReply = action.content,
                        personaId = persona.id,
                        isNote = true,
                        actionLabel = "Note Saved"
                    )
                )
                "Note logged: \"${action.content}\"."
            } else {
                val exec = deviceController.executeAction(action)
                logDao.insert(
                    LogEntry(
                        userPrompt = displayPrompt,
                        assistantReply = exec,
                        personaId = persona.id,
                        actionLabel = actionLabelFor(action)
                    )
                )
                exec
            }
            refreshTelemetry()
            soundEngine.playActionExecuted()
            _uiState.update {
                it.copy(
                    status = com.example.data.JarvisStatus.STANDBY,
                    lastUserPrompt = displayPrompt,
                    activeResponse = resultText,
                    lastActionBadge = actionLabelFor(action),
                    errorMessage = null
                )
            }
            if (currentSettings.autoSpeak) {
                voiceManager.speak(
                    text = resultText,
                    persona = persona,
                    selectedVoiceId = currentSettings.selectedVoiceId,
                    rate = currentSettings.speechRate,
                    pitch = currentSettings.speechPitch,
                    onFinished = {
                        if (currentSettings.handsFreeLoop && fromVoice) {
                            viewModelScope.launch {
                                delay(500L)
                                if (!voiceManager.isSpeaking.value && !voiceManager.isListening.value) {
                                    startVoiceCapture()
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    private fun looksLikeActionableRequest(text: String): Boolean {
        val lower = text.lowercase()
        val keywords = listOf(
            "remind me", "set a timer", "timer for", "wake me", "set an alarm",
            "search the web", "remember that", "jot down", "turn light", "lights on", "lights off"
        )
        return keywords.any { it in lower }
    }

    private fun actionLabelFor(action: DeviceAction): String = when (action) {
        is DeviceAction.ToggleTorch -> if (action.enable) "Torch ON" else "Torch OFF"
        is DeviceAction.SetTimer -> "Timer ${action.minutes}m"
        is DeviceAction.SetAlarm -> "Alarm"
        is DeviceAction.WebSearch -> "Search"
        is DeviceAction.OpenYouTube -> "YouTube"
        DeviceAction.OpenPhotos -> "Photos"
        is DeviceAction.OpenDialer -> "Dialer"
        is DeviceAction.SetVolumePercent -> "Volume ${action.percent}%"
        is DeviceAction.SaveNote -> "Note Saved"
        DeviceAction.OpenSettings -> "Settings"
        DeviceAction.BatteryReport -> "Power Status"
    }

    private val profileRepository by lazy { com.example.data.UserProfileRepository(appContext) }

    fun syncCloudProfileIfSignedIn(snapshot: VoiceSettings = settings.value) {
        if (Firebase.auth.currentUser == null) return
        viewModelScope.launch {
            profileRepository.syncPreferences(snapshot)
        }
    }

    fun loadCloudProfileIfSignedIn() {
        if (com.google.firebase.Firebase.auth.currentUser == null) return
        viewModelScope.launch {
            val result = profileRepository.fetchProfile()
            val profile = result.getOrNull()
            if (profile != null) {
                val persona = VoicePersona.fromId(profile.personaId)
                prefs.selectPersona(persona)
                prefs.setRate(profile.speechRate.toFloat())
                prefs.setPitch(profile.speechPitch.toFloat())
                prefs.setAutoSpeak(profile.autoSpeak)
            } else {
                profileRepository.syncPreferences(settings.value)
            }
        }
    }

    fun attachImageUri(uri: Uri?) {
        if (uri == null) {
            _uiState.update { it.copy(attachedImageUri = null, attachedBitmap = null) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                    val maxDim = 1024
                    val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
                    val resized = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        raw
                    }
                    // Ensure compressed JPEG payload stays well under 20MB limit.
                    val out = ByteArrayOutputStream()
                    resized.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    val bytes = out.toByteArray()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                if (decoded != null) {
                    _uiState.update {
                        it.copy(
                            attachedImageUri = uri,
                            attachedBitmap = decoded,
                            toastMessage = "Visual input locked. Ask Jarvis to analyze it."
                        )
                    }
                } else {
                    _uiState.update { it.copy(toastMessage = "Could not load selected image.") }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode attached image", e)
                _uiState.update { it.copy(toastMessage = "Image load failed.") }
            }
        }
    }

    fun runProtocol(protocol: QuickProtocol) {
        submitCommand(protocol.prompt, fromVoice = false)
    }

    fun triggerQuickAction(action: DeviceAction) {
        val msg = deviceController.executeAction(action)
        refreshTelemetry()
        soundEngine.playActionExecuted()
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun setTorch(enable: Boolean) {
        val result = deviceController.setTorch(enable)
        refreshTelemetry()
        if (result.isSuccess) {
            soundEngine.playActionExecuted()
            _uiState.update { it.copy(toastMessage = if (enable) "Flashlight ON" else "Flashlight OFF") }
        } else {
            _uiState.update { it.copy(toastMessage = "Flashlight unavailable on this device.") }
        }
    }

    fun setVolumePercent(percent: Int) {
        val actual = deviceController.setVolumePercent(percent)
        _telemetry.update { it.copy(volumePercent = actual) }
    }

    fun resetSession() {
        sessionHistory.clear()
        voiceManager.stopSpeaking()
        voiceManager.stopListening(playTone = false)
        _uiState.update {
            it.copy(
                status = com.example.data.JarvisStatus.STANDBY,
                lastUserPrompt = "",
                activeResponse = "",
                lastActionBadge = null,
                errorMessage = null,
                attachedBitmap = null,
                attachedImageUri = null,
                toastMessage = "New session initialized."
            )
        }
    }

    fun speakText(text: String, personaId: String = settings.value.personaId) {
        val persona = VoicePersona.fromId(personaId)
        val s = settings.value
        voiceManager.speak(
            text = text,
            persona = persona,
            selectedVoiceId = if (personaId == s.personaId) s.selectedVoiceId else "",
            rate = if (personaId == s.personaId) s.speechRate else persona.defaultRate,
            pitch = if (personaId == s.personaId) s.speechPitch else persona.defaultPitch
        )
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun selectPersona(persona: VoicePersona, previewSpeak: Boolean = true) {
        viewModelScope.launch {
            val updated = settings.value.copy(
                personaId = persona.id,
                selectedVoiceId = "",
                speechRate = persona.defaultRate,
                speechPitch = persona.defaultPitch
            )
            prefs.selectPersona(persona)
            syncCloudProfileIfSignedIn(updated)
            if (previewSpeak) {
                voiceManager.speak(
                    text = persona.sampleGreeting,
                    persona = persona,
                    selectedVoiceId = "",
                    rate = persona.defaultRate,
                    pitch = persona.defaultPitch
                )
            }
        }
    }

    fun selectVoiceId(voiceId: String) {
        viewModelScope.launch {
            prefs.setVoiceId(voiceId)
            val p = activePersona()
            val s = settings.value
            voiceManager.speak(
                text = "Voice channel locked. ${p.shortName} standing by.",
                persona = p,
                selectedVoiceId = voiceId,
                rate = s.speechRate,
                pitch = s.speechPitch
            )
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 1.8f)
        viewModelScope.launch {
            val updated = settings.value.copy(speechRate = clamped)
            prefs.setRate(clamped)
            syncCloudProfileIfSignedIn(updated)
        }
    }

    fun setSpeechPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.5f, 1.6f)
        viewModelScope.launch {
            val updated = settings.value.copy(speechPitch = clamped)
            prefs.setPitch(clamped)
            syncCloudProfileIfSignedIn(updated)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            val updated = settings.value.copy(autoSpeak = enabled)
            prefs.setAutoSpeak(enabled)
            syncCloudProfileIfSignedIn(updated)
        }
    }

    fun setSfxEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setSfxEnabled(enabled) }
    }

    fun setHandsFreeLoop(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setHandsFree(enabled)
            _uiState.update {
                it.copy(toastMessage = if (enabled) "Hands-free loop enabled" else "Hands-free loop off")
            }
        }
    }

    fun openSystemTtsSettings() {
        voiceManager.openSystemTtsSettings()
    }

    fun loadChatEntry(entry: LogEntry) {
        voiceManager.stopSpeaking()
        voiceManager.stopListening(playTone = false)
        sessionHistory.clear()
        if (!entry.isNote && entry.userPrompt.isNotBlank() && entry.assistantReply.isNotBlank()) {
            sessionHistory.add(content("user") { text(entry.userPrompt) })
            sessionHistory.add(content("model") { text(entry.assistantReply) })
        }
        _uiState.update {
            it.copy(
                status = com.example.data.JarvisStatus.STANDBY,
                lastUserPrompt = entry.userPrompt,
                activeResponse = entry.assistantReply,
                lastActionBadge = entry.actionLabel,
                errorMessage = null
            )
        }
    }

    fun testActiveVoice() {
        val persona = activePersona()
        val s = settings.value
        voiceManager.refreshVoices()
        voiceManager.speak(
            text = persona.sampleGreeting,
            persona = persona,
            selectedVoiceId = s.selectedVoiceId,
            rate = s.speechRate,
            pitch = s.speechPitch
        )
    }

    fun copyToClipboard(text: String) {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Jarvis AI", text))
        _uiState.update { it.copy(toastMessage = "Copied to clipboard.") }
    }

    fun shareText(text: String) {
        deviceController.shareText(text)
    }

    fun togglePin(entry: LogEntry) {
        viewModelScope.launch { logDao.setPinned(entry.id, !entry.isPinned) }
    }

    fun deleteEntry(entry: LogEntry) {
        viewModelScope.launch { logDao.delete(entry) }
    }

    fun addManualNote(noteText: String) {
        val clean = noteText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            logDao.insert(
                LogEntry(
                    userPrompt = "Manual Directive",
                    assistantReply = clean,
                    personaId = activePersona().id,
                    isNote = true,
                    isPinned = true,
                    actionLabel = "Note"
                )
            )
            _uiState.update { it.copy(toastMessage = "Note saved to Chat History.") }
        }
    }

    fun clearUnpinnedLogs() {
        viewModelScope.launch {
            logDao.clearUnpinnedConversations()
            _uiState.update { it.copy(toastMessage = "Unpinned chats cleared.", summaryText = null) }
        }
    }

    fun summarizeLog() {
        val entries = logs.value
        if (entries.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "Nothing to summarize yet.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSummarizing = true, summaryText = null) }
            try {
                val summary = aiRepository.summarizeLog(entries)
                _uiState.update { it.copy(isSummarizing = false, summaryText = summary) }
                if (settings.value.autoSpeak && summary.isNotBlank()) {
                    speakText(summary)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Summary timed out", e)
                _uiState.update { it.copy(isSummarizing = false, toastMessage = "Summary timed out. Please retry.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary failed", e)
                _uiState.update {
                    it.copy(
                        isSummarizing = false,
                        toastMessage = e.localizedMessage ?: "Failed to summarize log."
                    )
                }
            }
        }
    }

    fun dismissSummary() {
        _uiState.update { it.copy(summaryText = null) }
    }

    fun setSourceLanguage(lang: TranslateLanguage) {
        _translationState.update { it.copy(sourceLang = lang, error = null) }
    }

    fun setTargetLanguage(lang: TranslateLanguage) {
        _translationState.update { it.copy(targetLang = lang, error = null) }
    }

    fun swapTranslationLanguages() {
        _translationState.update {
            val swapTexts = it.currentSourceText.isNotBlank() && it.currentTranslatedText.isNotBlank()
            it.copy(
                sourceLang = it.targetLang,
                targetLang = it.sourceLang,
                currentSourceText = if (swapTexts) it.currentTranslatedText else it.currentSourceText,
                currentTranslatedText = if (swapTexts) it.currentSourceText else it.currentTranslatedText,
                error = null
            )
        }
    }

    fun toggleTranslationLiveLoop(enabled: Boolean) {
        _translationState.update { it.copy(liveLoopEnabled = enabled) }
    }

    @Volatile
    private var translationSessionActive = false

    fun startLiveTranslationListening() {
        val current = _translationState.value
        translationSessionActive = true
        activeTranslationJob?.cancel()
        _translationState.update {
            it.copy(isListening = true, error = null)
        }
        voiceManager.startListeningWithLocale(
            localeTag = current.sourceLang.localeTag,
            onResult = { transcript ->
                _translationState.update { it.copy(isListening = false) }
                if (translationSessionActive) {
                    performLiveTranslation(transcript, autoSpeakAndLoop = true)
                }
            },
            onError = { msg ->
                _translationState.update { it.copy(isListening = false, error = msg) }
            }
        )
    }

    fun stopLiveTranslation() {
        translationSessionActive = false
        activeTranslationJob?.cancel()
        voiceManager.stopListening(playTone = false)
        voiceManager.stopSpeaking()
        _translationState.update { it.copy(isListening = false, isTranslating = false) }
    }

    fun translateTextInput(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        performLiveTranslation(clean, autoSpeakAndLoop = false)
    }

    private fun performLiveTranslation(text: String, autoSpeakAndLoop: Boolean) {
        val snapshot = _translationState.value
        activeTranslationJob?.cancel()
        _translationState.update {
            it.copy(
                isTranslating = true,
                currentSourceText = text,
                currentTranslatedText = "",
                error = null
            )
        }
        activeTranslationJob = viewModelScope.launch {
            try {
                val translated = aiRepository.translateLive(
                    text = text,
                    sourceLanguage = snapshot.sourceLang.promptName,
                    targetLanguage = snapshot.targetLang.promptName
                )
                if (translated.isBlank()) {
                    _translationState.update {
                        it.copy(isTranslating = false, error = "Could not translate right now. Please retry.")
                    }
                    return@launch
                }
                val turn = TranslationTurn(
                    sourceLang = snapshot.sourceLang,
                    targetLang = snapshot.targetLang,
                    sourceText = text,
                    translatedText = translated
                )
                _translationState.update { cur ->
                    cur.copy(
                        isTranslating = false,
                        currentTranslatedText = translated,
                        history = (listOf(turn) + cur.history).take(20)
                    )
                }
                if (autoSpeakAndLoop || settings.value.autoSpeak) {
                    voiceManager.speakInLanguage(
                        text = translated,
                        localeTag = snapshot.targetLang.localeTag,
                        languageLabel = snapshot.targetLang.promptName,
                        rate = settings.value.speechRate,
                        pitch = settings.value.speechPitch,
                        onFinished = {
                            if (autoSpeakAndLoop && translationSessionActive && _translationState.value.liveLoopEnabled) {
                                viewModelScope.launch {
                                    delay(450L)
                                    if (translationSessionActive && !voiceManager.isSpeaking.value && !_translationState.value.isListening) {
                                        startLiveTranslationListening()
                                    }
                                }
                            }
                        }
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Translation timed out", e)
                _translationState.update {
                    it.copy(isTranslating = false, error = "Translation timed out. Please retry.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _translationState.update {
                    it.copy(
                        isTranslating = false,
                        error = e.localizedMessage ?: "Translation failed."
                    )
                }
            }
        }
    }

    fun speakTranslation(text: String, targetLang: TranslateLanguage) {
        voiceManager.speakInLanguage(
            text = text,
            localeTag = targetLang.localeTag,
            languageLabel = targetLang.promptName,
            rate = settings.value.speechRate,
            pitch = settings.value.speechPitch
        )
    }

    fun clearTranslationHistory() {
        _translationState.update {
            it.copy(history = emptyList(), currentSourceText = "", currentTranslatedText = "", error = null)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
