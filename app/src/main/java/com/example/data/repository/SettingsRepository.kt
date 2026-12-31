package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dropspeak_settings"
)

private fun defaultVoiceLocaleTag(): String {
    val lang = java.util.Locale.getDefault().language
    return if (lang.equals("vi", ignoreCase = true)) "vi-VN" else "en-US"
}

data class ReaderSettings(
    val speechRate: Float = 1.05f,
    val pitch: Float = 1.0f,
    val autoSpeakOnReceive: Boolean = true,
    val announceSourcePrefix: Boolean = true,
    val shortenLinks: Boolean = true,
    val quietMode: Boolean = false,
    val selectedLocaleTag: String = defaultVoiceLocaleTag(),
    val maxSpokenChars: Int = 450
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val PITCH = floatPreferencesKey("pitch")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_on_receive")
        val ANNOUNCE_PREFIX = booleanPreferencesKey("announce_source_prefix")
        val SHORTEN_LINKS = booleanPreferencesKey("shorten_links")
        val QUIET_MODE = booleanPreferencesKey("quiet_mode")
        val LOCALE_TAG = stringPreferencesKey("selected_locale_tag")
        val MAX_SPOKEN_CHARS = intPreferencesKey("max_spoken_chars")
    }

    val settingsFlow: Flow<ReaderSettings> = context.readerSettingsDataStore.data.map { prefs ->
        ReaderSettings(
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.05f).coerceIn(0.6f, 2.0f),
            pitch = (prefs[Keys.PITCH] ?: 1.0f).coerceIn(0.7f, 1.4f),
            autoSpeakOnReceive = prefs[Keys.AUTO_SPEAK] ?: true,
            announceSourcePrefix = prefs[Keys.ANNOUNCE_PREFIX] ?: true,
            shortenLinks = prefs[Keys.SHORTEN_LINKS] ?: true,
            quietMode = prefs[Keys.QUIET_MODE] ?: false,
            selectedLocaleTag = prefs[Keys.LOCALE_TAG] ?: defaultVoiceLocaleTag(),
            maxSpokenChars = prefs[Keys.MAX_SPOKEN_CHARS] ?: 450
        )
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.readerSettingsDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 2.0f) }
    }

    suspend fun updatePitch(pitch: Float) {
        context.readerSettingsDataStore.edit { it[Keys.PITCH] = pitch.coerceIn(0.7f, 1.4f) }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.readerSettingsDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun updateAnnouncePrefix(enabled: Boolean) {
        context.readerSettingsDataStore.edit { it[Keys.ANNOUNCE_PREFIX] = enabled }
    }

    suspend fun updateShortenLinks(enabled: Boolean) {
        context.readerSettingsDataStore.edit { it[Keys.SHORTEN_LINKS] = enabled }
    }

    suspend fun updateQuietMode(enabled: Boolean) {
        context.readerSettingsDataStore.edit { it[Keys.QUIET_MODE] = enabled }
    }

    suspend fun updateSelectedLocale(tag: String) {
        context.readerSettingsDataStore.edit { it[Keys.LOCALE_TAG] = tag }
    }

    suspend fun updateMaxSpokenChars(maxChars: Int) {
        context.readerSettingsDataStore.edit { it[Keys.MAX_SPOKEN_CHARS] = maxChars }
    }
}
