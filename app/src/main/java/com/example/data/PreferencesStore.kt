package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore by preferencesDataStore(name = "jarvis_preferences")

data class VoiceSettings(
    val personaId: String = VoicePersona.JARVIS.id,
    val selectedVoiceId: String = "",
    val speechRate: Float = VoicePersona.JARVIS.defaultRate,
    val speechPitch: Float = VoicePersona.JARVIS.defaultPitch,
    val autoSpeak: Boolean = true,
    val sfxEnabled: Boolean = true,
    val handsFreeLoop: Boolean = false
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val PERSONA_ID = stringPreferencesKey("persona_id")
        val VOICE_ID = stringPreferencesKey("voice_id")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val HANDS_FREE = booleanPreferencesKey("hands_free")
    }

    val settingsFlow: Flow<VoiceSettings> = context.jarvisDataStore.data.map { prefs ->
        val personaId = prefs[Keys.PERSONA_ID] ?: VoicePersona.JARVIS.id
        val persona = VoicePersona.fromId(personaId)
        VoiceSettings(
            personaId = persona.id,
            selectedVoiceId = prefs[Keys.VOICE_ID] ?: "",
            speechRate = prefs[Keys.SPEECH_RATE] ?: persona.defaultRate,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: persona.defaultPitch,
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            handsFreeLoop = prefs[Keys.HANDS_FREE] ?: false
        )
    }

    suspend fun selectPersona(persona: VoicePersona) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.PERSONA_ID] = persona.id
            prefs[Keys.VOICE_ID] = ""
            prefs[Keys.SPEECH_RATE] = persona.defaultRate
            prefs[Keys.SPEECH_PITCH] = persona.defaultPitch
        }
    }

    suspend fun setVoiceId(voiceId: String) {
        context.jarvisDataStore.edit { it[Keys.VOICE_ID] = voiceId }
    }

    suspend fun setRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 1.8f) }
    }

    suspend fun setPitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.5f, 1.6f) }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setSfxEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    suspend fun setHandsFree(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.HANDS_FREE] = enabled }
    }
}
