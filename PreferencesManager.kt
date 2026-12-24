package com.jarvis.ai.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jarvis.ai.core.JarvisConversationEngine
import com.jarvis.ai.model.MusicAppChoice
import com.jarvis.ai.model.PreferredLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

data class JarvisSettings(
    val userName: String = "",
    val systemPrompt: String = JarvisConversationEngine.DEFAULT_SYSTEM_PROMPT,
    val handsFreeBackgroundMode: Boolean = true,
    val floatingOverlayEnabled: Boolean = true,
    val neuralVoiceName: String = "Charon",
    val aiEndpointUrl: String = "",
    val wakeWordEnabled: Boolean = true,
    val directCallEnabled: Boolean = false,
    val confirmBeforeCall: Boolean = true,
    val preferredLanguage: PreferredLanguage = PreferredLanguage.MIXED,
    val preferredMusicApp: MusicAppChoice = MusicAppChoice.ASK,
    val voiceSpeed: Float = 1.06f,
    val voicePitch: Float = 0.78f,
    val micMuted: Boolean = false
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val HANDS_FREE_BACKGROUND = booleanPreferencesKey("hands_free_background")
        val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
        val NEURAL_VOICE_NAME = stringPreferencesKey("neural_voice_name")
        val AI_ENDPOINT_URL = stringPreferencesKey("ai_endpoint_url")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val DIRECT_CALL_ENABLED = booleanPreferencesKey("direct_call_enabled")
        val CONFIRM_BEFORE_CALL = booleanPreferencesKey("confirm_before_call")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val PREFERRED_MUSIC_APP = stringPreferencesKey("preferred_music_app")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val MIC_MUTED = booleanPreferencesKey("mic_muted")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        val langCode = prefs[Keys.PREFERRED_LANGUAGE] ?: PreferredLanguage.MIXED.code
        val musicCode = prefs[Keys.PREFERRED_MUSIC_APP] ?: MusicAppChoice.ASK.code
        val savedPrompt = prefs[Keys.SYSTEM_PROMPT]
        JarvisSettings(
            userName = prefs[Keys.USER_NAME].orEmpty(),
            systemPrompt = if (savedPrompt.isNullOrBlank()) JarvisConversationEngine.DEFAULT_SYSTEM_PROMPT else savedPrompt,
            handsFreeBackgroundMode = prefs[Keys.HANDS_FREE_BACKGROUND] ?: true,
            floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: true,
            neuralVoiceName = "Charon",
            aiEndpointUrl = prefs[Keys.AI_ENDPOINT_URL].orEmpty(),
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            directCallEnabled = prefs[Keys.DIRECT_CALL_ENABLED] ?: false,
            confirmBeforeCall = prefs[Keys.CONFIRM_BEFORE_CALL] ?: true,
            preferredLanguage = PreferredLanguage.entries.firstOrNull { it.code == langCode }
                ?: PreferredLanguage.MIXED,
            preferredMusicApp = MusicAppChoice.entries.firstOrNull { it.code == musicCode }
                ?: MusicAppChoice.ASK,
            voiceSpeed = (prefs[Keys.VOICE_SPEED] ?: 1.06f).coerceIn(0.75f, 1.40f),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 0.78f).coerceIn(0.65f, 0.86f),
            micMuted = prefs[Keys.MIC_MUTED] ?: false
        )
    }

    suspend fun getSnapshot(): JarvisSettings = settingsFlow.first()

    suspend fun setUserName(name: String) {
        context.jarvisDataStore.edit { it[Keys.USER_NAME] = name.trim().take(40) }
    }

    suspend fun setSystemPrompt(prompt: String) {
        val cleaned = prompt.trim()
        context.jarvisDataStore.edit {
            it[Keys.SYSTEM_PROMPT] = if (cleaned.isEmpty()) JarvisConversationEngine.DEFAULT_SYSTEM_PROMPT else cleaned
        }
    }

    suspend fun setHandsFreeBackgroundMode(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.HANDS_FREE_BACKGROUND] = enabled }
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.FLOATING_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setNeuralVoiceName(voice: String) {
        context.jarvisDataStore.edit { it[Keys.NEURAL_VOICE_NAME] = voice }
    }

    suspend fun setAiEndpointUrl(url: String) {
        context.jarvisDataStore.edit { it[Keys.AI_ENDPOINT_URL] = url.trim() }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setDirectCallEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.DIRECT_CALL_ENABLED] = enabled }
    }

    suspend fun setConfirmBeforeCall(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CONFIRM_BEFORE_CALL] = enabled }
    }

    suspend fun setPreferredLanguage(language: PreferredLanguage) {
        context.jarvisDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language.code }
    }

    suspend fun setPreferredMusicApp(choice: MusicAppChoice) {
        context.jarvisDataStore.edit { it[Keys.PREFERRED_MUSIC_APP] = choice.code }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.jarvisDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.70f, 1.30f) }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.65f, 0.86f) }
    }

    suspend fun setMicMuted(muted: Boolean) {
        context.jarvisDataStore.edit { it[Keys.MIC_MUTED] = muted }
    }
}
