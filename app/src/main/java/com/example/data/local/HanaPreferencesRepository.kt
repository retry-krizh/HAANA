package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AiModelMode
import com.example.domain.AnimationIntensity
import com.example.domain.HanaLanguage
import com.example.domain.HanaPreferences
import com.example.domain.PersonalityStyle
import com.example.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hanaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hana_preferences"
)

class HanaPreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val LANGUAGE = stringPreferencesKey("language")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val WAKE_GREETING = stringPreferencesKey("wake_greeting")
        val WAKE_GREETING_ENABLED = booleanPreferencesKey("wake_greeting_enabled")
        val AI_MODEL_MODE = stringPreferencesKey("ai_model_mode")
        val PERSONALITY = stringPreferencesKey("personality")
        val ANIMATION_INTENSITY = stringPreferencesKey("animation_intensity")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MEMORY_CONSENT = booleanPreferencesKey("memory_consent")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    }

    val preferencesFlow: Flow<HanaPreferences> = context.hanaDataStore.data.map { prefs ->
        HanaPreferences(
            userName = prefs[Keys.USER_NAME].orEmpty(),
            language = HanaLanguage.fromCode(prefs[Keys.LANGUAGE] ?: "auto"),
            voiceName = prefs[Keys.VOICE_NAME].orEmpty(),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 2.0f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.08f).coerceIn(0.6f, 1.8f),
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: false,
            customWakeGreeting = prefs[Keys.WAKE_GREETING]
                ?: "Hey! HANA is online and ready to hang out.",
            customWakeGreetingEnabled = prefs[Keys.WAKE_GREETING_ENABLED] ?: true,
            aiModelMode = AiModelMode.fromCode(prefs[Keys.AI_MODEL_MODE] ?: "auto"),
            personalityStyle = PersonalityStyle.fromCode(prefs[Keys.PERSONALITY] ?: "friendly"),
            animationIntensity = AnimationIntensity.fromCode(
                prefs[Keys.ANIMATION_INTENSITY] ?: "high"
            ),
            themeMode = ThemeMode.fromCode(prefs[Keys.THEME_MODE] ?: "dark"),
            memoryConsentEnabled = prefs[Keys.MEMORY_CONSENT] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
        )
    }

    suspend fun updateUserName(name: String) {
        context.hanaDataStore.edit { it[Keys.USER_NAME] = name.trim() }
    }

    suspend fun updateLanguage(language: HanaLanguage) {
        context.hanaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun updateVoiceName(voiceName: String) {
        context.hanaDataStore.edit { it[Keys.VOICE_NAME] = voiceName }
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.hanaDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun updateSpeechPitch(pitch: Float) {
        context.hanaDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.6f, 1.8f) }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.hanaDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun updateWakeGreeting(greeting: String) {
        context.hanaDataStore.edit { it[Keys.WAKE_GREETING] = greeting.trim() }
    }

    suspend fun updateWakeGreetingEnabled(enabled: Boolean) {
        context.hanaDataStore.edit { it[Keys.WAKE_GREETING_ENABLED] = enabled }
    }

    suspend fun updateAiModelMode(mode: AiModelMode) {
        context.hanaDataStore.edit { it[Keys.AI_MODEL_MODE] = mode.code }
    }

    suspend fun updatePersonality(style: PersonalityStyle) {
        context.hanaDataStore.edit { it[Keys.PERSONALITY] = style.code }
    }

    suspend fun updateAnimationIntensity(intensity: AnimationIntensity) {
        context.hanaDataStore.edit { it[Keys.ANIMATION_INTENSITY] = intensity.code }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.hanaDataStore.edit { it[Keys.THEME_MODE] = mode.code }
    }

    suspend fun updateMemoryConsent(enabled: Boolean) {
        context.hanaDataStore.edit { it[Keys.MEMORY_CONSENT] = enabled }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.hanaDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }
}
