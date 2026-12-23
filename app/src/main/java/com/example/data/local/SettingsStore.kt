package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AspectRatio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "motionx_settings")

data class StudioSettings(
    val darkTheme: Boolean = true,
    val defaultSubtitles: Boolean = true,
    val defaultVoiceover: Boolean = true,
    val defaultRatio: AspectRatio = AspectRatio.RATIO_9_16,
    val defaultVoiceoverSpeed: Float = 0.84f
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_SUBTITLES = booleanPreferencesKey("default_subtitles")
        val DEFAULT_VOICEOVER = booleanPreferencesKey("default_voiceover")
        val DEFAULT_RATIO = stringPreferencesKey("default_ratio")
        val DEFAULT_VOICE_SPEED = floatPreferencesKey("default_voice_speed")
    }

    val settings: Flow<StudioSettings> = context.dataStore.data.map { prefs ->
        StudioSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            defaultSubtitles = prefs[Keys.DEFAULT_SUBTITLES] ?: true,
            defaultVoiceover = prefs[Keys.DEFAULT_VOICEOVER] ?: true,
            defaultRatio = AspectRatio.fromString(prefs[Keys.DEFAULT_RATIO]),
            defaultVoiceoverSpeed = prefs[Keys.DEFAULT_VOICE_SPEED] ?: 0.84f
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDefaultSubtitles(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_SUBTITLES] = enabled }
    }

    suspend fun setDefaultVoiceover(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_VOICEOVER] = enabled }
    }

    suspend fun setDefaultRatio(ratio: AspectRatio) {
        context.dataStore.edit { it[Keys.DEFAULT_RATIO] = ratio.label }
    }

    suspend fun setDefaultVoiceSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_VOICE_SPEED] = speed.coerceIn(0.6f, 1.4f) }
    }
}
