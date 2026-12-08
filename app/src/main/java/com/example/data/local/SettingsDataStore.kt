package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_preferences")

enum class AssistantLanguage(
    val code: String,
    val label: String,
    val nativeLabel: String
) {
    BENGALI("bn-IN", "Bengali", "বাংলা"),
    HINDI("hi-IN", "Hindi", "हिन्दी"),
    ENGLISH("en-US", "English", "English");

    companion object {
        fun fromCode(code: String): AssistantLanguage =
            entries.firstOrNull { it.code == code } ?: BENGALI
    }
}

data class JarvisPreferences(
    val voiceLanguage: AssistantLanguage = AssistantLanguage.BENGALI,
    val ttsSpeechRate: Float = 1.0f,
    val offlineFirstMode: Boolean = false,
    val requireConfirmation: Boolean = true,
    val termuxServerUrl: String = "http://127.0.0.1:8765",
    val youtubeAccessToken: String = "",
    val youtubeChannelName: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val VOICE_LANG = stringPreferencesKey("voice_lang")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val OFFLINE_FIRST = booleanPreferencesKey("offline_first")
        val REQUIRE_CONFIRMATION = booleanPreferencesKey("require_confirmation")
        val TERMUX_URL = stringPreferencesKey("termux_url")
        val YOUTUBE_TOKEN = stringPreferencesKey("youtube_oauth_token")
        val YOUTUBE_CHANNEL = stringPreferencesKey("youtube_channel_name")
    }

    val preferences: Flow<JarvisPreferences> = context.jarvisDataStore.data.map { prefs ->
        JarvisPreferences(
            voiceLanguage = AssistantLanguage.fromCode(prefs[Keys.VOICE_LANG] ?: AssistantLanguage.BENGALI.code),
            ttsSpeechRate = prefs[Keys.TTS_RATE] ?: 1.0f,
            offlineFirstMode = prefs[Keys.OFFLINE_FIRST] ?: false,
            requireConfirmation = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
            termuxServerUrl = prefs[Keys.TERMUX_URL] ?: "http://127.0.0.1:8765",
            youtubeAccessToken = prefs[Keys.YOUTUBE_TOKEN] ?: "",
            youtubeChannelName = prefs[Keys.YOUTUBE_CHANNEL] ?: ""
        )
    }

    suspend fun setVoiceLanguage(language: AssistantLanguage) {
        context.jarvisDataStore.edit { it[Keys.VOICE_LANG] = language.code }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.TTS_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setOfflineFirstMode(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.OFFLINE_FIRST] = enabled }
    }

    suspend fun setRequireConfirmation(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.REQUIRE_CONFIRMATION] = enabled }
    }

    suspend fun setTermuxServerUrl(url: String) {
        context.jarvisDataStore.edit { it[Keys.TERMUX_URL] = url.trim().ifBlank { "http://127.0.0.1:8765" } }
    }

    suspend fun setYouTubeOAuthSession(token: String, channelName: String) {
        context.jarvisDataStore.edit {
            it[Keys.YOUTUBE_TOKEN] = token.trim()
            it[Keys.YOUTUBE_CHANNEL] = channelName.trim()
        }
    }

    suspend fun clearYouTubeSession() {
        context.jarvisDataStore.edit {
            it.remove(Keys.YOUTUBE_TOKEN)
            it.remove(Keys.YOUTUBE_CHANNEL)
        }
    }
}
