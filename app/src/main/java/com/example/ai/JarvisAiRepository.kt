package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.DeviceAction
import com.example.data.LogEntry
import com.example.data.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "JarvisAiRepository"
private const val FAST_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val FAST_TIMEOUT_MS = 18_000L
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class SmartReply(
    val text: String,
    val suggestedAction: DeviceAction? = null,
    val actionLabel: String? = null
)

class JarvisAiRepository {
    private val fastChatModelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val visionModelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val translateModelCache = ConcurrentHashMap<String, GenerativeModel>()

    private val commandSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "reply" to Schema.string(description = "Spoken in-character reply to the user"),
                "actionType" to Schema.enumeration(
                    values = listOf("NONE", "TIMER", "ALARM", "SEARCH", "NOTE", "TORCH_ON", "TORCH_OFF", "BATTERY"),
                    description = "Optional device action triggered by the user request"
                ),
                "actionText" to Schema.string(description = "Query, label, or note text if applicable"),
                "actionMinutes" to Schema.integer(description = "Minutes for TIMER action")
            ),
            optionalProperties = listOf("actionText", "actionMinutes")
        )
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(systemInstructionText)
        }
    )

    private fun buildStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        persona: VoicePersona
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = commandSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(
                "${persona.systemPrompt}\n" +
                    "Return JSON with your spoken reply and an actionType only when the user explicitly requests a timer, alarm, web search, note, flashlight toggle, or battery check. Otherwise use NONE."
            )
        }
    )

    private val primarySummaryModel by lazy {
        buildModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemInstructionText = "You are a crisp tactical executive briefer. Summarize logs and notes clearly in 3-5 short sentences suitable for spoken playback. No markdown bullets."
        )
    }

    private val fallbackSummaryModel by lazy {
        buildModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = "You are a crisp tactical executive briefer. Summarize logs and notes clearly in 3-5 short sentences suitable for spoken playback. No markdown bullets."
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun fastChatModel(persona: VoicePersona): GenerativeModel =
        fastChatModelCache.getOrPut(persona.id) {
            buildModel(FAST_MODEL, ThinkingLevel.MINIMAL, persona.systemPrompt)
        }

    private fun visionModel(persona: VoicePersona): GenerativeModel =
        visionModelCache.getOrPut(persona.id) {
            buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, persona.systemPrompt)
        }

    suspend fun streamReply(
        persona: VoicePersona,
        history: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap? = null,
        onPartialText: (String) -> Unit
    ): String {
        val fast = fastChatModel(persona)
        // Use ultra-fast Flash-Lite MINIMAL for everyday voice chat; Hydrogen LOW for photo analysis.
        val primary = if (attachedImage != null) visionModel(persona) else fast
        val fallback = if (attachedImage != null) fast else visionModel(persona)
        val timeout = if (attachedImage != null) PRIMARY_TIMEOUT_MS else FAST_TIMEOUT_MS

        return runWithFallback(primary, fallback, timeout) { model ->
            val accumulated = StringBuilder()
            if (attachedImage != null) {
                val multimodal = content {
                    image(attachedImage)
                    text(userPrompt.ifBlank { "Analyze this image and describe what stands out clearly and concisely." })
                }
                model.generateContentStream(multimodal).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
            } else {
                val chat = model.startChat(history = history)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
            }
            accumulated.toString().trim()
        }
    }

    suspend fun executeStructuredCommand(
        persona: VoicePersona,
        userPrompt: String
    ): SmartReply {
        val primary = buildStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, persona)
        val fallback = buildStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, persona)

        val jsonText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(userPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            return SmartReply(text = "No response received from neural core.")
        }
        val json = JSONObject(jsonText)
        val reply = json.optString("reply", "").trim()
        val actionType = json.optString("actionType", "NONE")
        val actionText = json.optString("actionText", "").trim()
        val actionMinutes = json.optInt("actionMinutes", 5).coerceIn(1, 720)

        val (action, label) = when (actionType) {
            "TIMER" -> DeviceAction.SetTimer(actionMinutes, actionText.ifBlank { "Jarvis Timer" }) to "Timer ${actionMinutes}m"
            "ALARM" -> DeviceAction.SetAlarm(7, 0, actionText.ifBlank { "Jarvis Alarm" }) to "Alarm"
            "SEARCH" -> if (actionText.isNotBlank()) DeviceAction.WebSearch(actionText) to "Search" else null to null
            "NOTE" -> if (actionText.isNotBlank()) DeviceAction.SaveNote(actionText) to "Note Saved" else null to null
            "TORCH_ON" -> DeviceAction.ToggleTorch(true) to "Torch ON"
            "TORCH_OFF" -> DeviceAction.ToggleTorch(false) to "Torch OFF"
            "BATTERY" -> DeviceAction.BatteryReport to "Battery"
            else -> null to null
        }

        return SmartReply(
            text = reply.ifBlank { "Directive acknowledged." },
            suggestedAction = action,
            actionLabel = label
        )
    }

    suspend fun summarizeLog(entries: List<LogEntry>): String {
        if (entries.isEmpty()) return "Chat history is currently empty."
        val transcript = entries.take(20).joinToString("\n") { entry ->
            if (entry.isNote) {
                "NOTE: ${entry.assistantReply}"
            } else {
                "USER: ${entry.userPrompt} | AI: ${entry.assistantReply.take(200)}"
            }
        }
        return runWithFallback(primarySummaryModel, fallbackSummaryModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream("Summarize these recent chats and notes:\n$transcript").collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
    }

    suspend fun translateLive(
        text: String,
        sourceLanguage: String,
        targetLanguage: String
    ): String {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        val key = "$sourceLanguage->$targetLanguage"
        val instruction = "You are a real-time spoken voice translator. Translate accurately and naturally from $sourceLanguage to $targetLanguage, preserving the speaker's tone and emotion. Return ONLY the translated text with no quotes, explanations, or extra labels."
        val fast = translateModelCache.getOrPut(key) {
            buildModel(FAST_MODEL, ThinkingLevel.MINIMAL, instruction)
        }
        val fallback = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction)
        return runWithFallback(fast, fallback, FAST_TIMEOUT_MS) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(clean).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }
    }
}
