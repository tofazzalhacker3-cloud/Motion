package com.studio.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.studio.app.model.AspectRatio
import com.studio.app.model.CartesiaVoiceCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "studio_settings")

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(raw: String?): AppThemeMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

object CartesiaDefaults {
    const val ENDPOINT_URL = "https://api.cartesia.ai/tts/bytes"
    const val VOICES_URL = "https://api.cartesia.ai/voices"
    const val CONSOLE_URL = "https://play.cartesia.ai"
    const val MODEL_ID = "sonic-3.6"
    const val API_VERSION = "2026-08-14"
    // Public sample voice ID from Cartesia documentation (NOT an API key)
    const val SAMPLE_YOUNG_VOICE_ID = "1a428ab3-8c82-4bff-980d-b9a814e4b3f0"
}

data class StudioSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val darkTheme: Boolean = false,
    val defaultSubtitles: Boolean = true,
    val defaultVoiceover: Boolean = true,
    val defaultRatio: AspectRatio = AspectRatio.RATIO_9_16,
    val defaultVoiceoverSpeed: Float = 0.84f,
    // Cartesia AI TTS (API key MUST be entered by user — never hardcoded)
    val cartesiaEnabled: Boolean = false,
    val cartesiaApiKey: String = "",
    val cartesiaBaseUrl: String = CartesiaDefaults.ENDPOINT_URL,
    val cartesiaModelId: String = CartesiaDefaults.MODEL_ID,
    val cartesiaApiVersion: String = CartesiaDefaults.API_VERSION,
    val cartesiaVoiceBoy: String = "",
    val cartesiaVoiceGirl: String = "",
    val cartesiaVoiceYoung: String = CartesiaDefaults.SAMPLE_YOUNG_VOICE_ID,
    val cartesiaVoiceOld: String = "",
    val cartesiaVoiceGhost: String = ""
) {
    val isCartesiaReady: Boolean
        get() = cartesiaEnabled && cartesiaApiKey.isNotBlank() && cartesiaBaseUrl.startsWith("http")

    fun voiceIdFor(category: CartesiaVoiceCategory): String {
        val chosen = when (category) {
            CartesiaVoiceCategory.BOY -> cartesiaVoiceBoy
            CartesiaVoiceCategory.GIRL -> cartesiaVoiceGirl
            CartesiaVoiceCategory.YOUNG -> cartesiaVoiceYoung
            CartesiaVoiceCategory.OLD -> cartesiaVoiceOld
            CartesiaVoiceCategory.GHOST -> cartesiaVoiceGhost
        }.trim()
        return chosen.ifBlank { cartesiaVoiceYoung.trim() }
            .ifBlank { cartesiaVoiceBoy.trim() }
            .ifBlank { cartesiaVoiceGirl.trim() }
            .ifBlank { cartesiaVoiceOld.trim() }
            .ifBlank { cartesiaVoiceGhost.trim() }
    }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_SUBTITLES = booleanPreferencesKey("default_subtitles")
        val DEFAULT_VOICEOVER = booleanPreferencesKey("default_voiceover")
        val DEFAULT_RATIO = stringPreferencesKey("default_ratio")
        val DEFAULT_VOICE_SPEED = floatPreferencesKey("default_voice_speed")

        val CARTESIA_ENABLED = booleanPreferencesKey("cartesia_enabled")
        val CARTESIA_API_KEY = stringPreferencesKey("cartesia_api_key")
        val CARTESIA_BASE_URL = stringPreferencesKey("cartesia_base_url")
        val CARTESIA_MODEL_ID = stringPreferencesKey("cartesia_model_id")
        val CARTESIA_API_VERSION = stringPreferencesKey("cartesia_api_version")
        val CARTESIA_VOICE_BOY = stringPreferencesKey("cartesia_voice_boy")
        val CARTESIA_VOICE_GIRL = stringPreferencesKey("cartesia_voice_girl")
        val CARTESIA_VOICE_YOUNG = stringPreferencesKey("cartesia_voice_young")
        val CARTESIA_VOICE_OLD = stringPreferencesKey("cartesia_voice_old")
        val CARTESIA_VOICE_GHOST = stringPreferencesKey("cartesia_voice_ghost")
    }

    val settings: Flow<StudioSettings> = context.dataStore.data.map { prefs ->
        val mode = AppThemeMode.fromId(prefs[Keys.THEME_MODE])
        StudioSettings(
            themeMode = mode,
            darkTheme = mode == AppThemeMode.DARK,
            defaultSubtitles = prefs[Keys.DEFAULT_SUBTITLES] ?: true,
            defaultVoiceover = prefs[Keys.DEFAULT_VOICEOVER] ?: true,
            defaultRatio = AspectRatio.fromString(prefs[Keys.DEFAULT_RATIO]),
            defaultVoiceoverSpeed = prefs[Keys.DEFAULT_VOICE_SPEED] ?: 0.84f,
            cartesiaEnabled = prefs[Keys.CARTESIA_ENABLED] ?: false,
            cartesiaApiKey = prefs[Keys.CARTESIA_API_KEY] ?: "",
            cartesiaBaseUrl = prefs[Keys.CARTESIA_BASE_URL]?.ifBlank { CartesiaDefaults.ENDPOINT_URL }
                ?: CartesiaDefaults.ENDPOINT_URL,
            cartesiaModelId = prefs[Keys.CARTESIA_MODEL_ID]?.ifBlank { CartesiaDefaults.MODEL_ID }
                ?: CartesiaDefaults.MODEL_ID,
            cartesiaApiVersion = prefs[Keys.CARTESIA_API_VERSION]?.ifBlank { CartesiaDefaults.API_VERSION }
                ?: CartesiaDefaults.API_VERSION,
            cartesiaVoiceBoy = prefs[Keys.CARTESIA_VOICE_BOY] ?: "",
            cartesiaVoiceGirl = prefs[Keys.CARTESIA_VOICE_GIRL] ?: "",
            cartesiaVoiceYoung = prefs[Keys.CARTESIA_VOICE_YOUNG] ?: CartesiaDefaults.SAMPLE_YOUNG_VOICE_ID,
            cartesiaVoiceOld = prefs[Keys.CARTESIA_VOICE_OLD] ?: "",
            cartesiaVoiceGhost = prefs[Keys.CARTESIA_VOICE_GHOST] ?: ""
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit {
            it[Keys.THEME_MODE] = mode.id
            it[Keys.DARK_THEME] = mode == AppThemeMode.DARK
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        setThemeMode(if (enabled) AppThemeMode.DARK else AppThemeMode.LIGHT)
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

    suspend fun setCartesiaEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CARTESIA_ENABLED] = enabled }
    }

    suspend fun setCartesiaApiKey(key: String) {
        context.dataStore.edit { it[Keys.CARTESIA_API_KEY] = key.trim() }
    }

    suspend fun setCartesiaBaseUrl(url: String) {
        context.dataStore.edit {
            it[Keys.CARTESIA_BASE_URL] = url.trim().ifBlank { CartesiaDefaults.ENDPOINT_URL }
        }
    }

    suspend fun setCartesiaModelId(modelId: String) {
        context.dataStore.edit {
            it[Keys.CARTESIA_MODEL_ID] = modelId.trim().ifBlank { CartesiaDefaults.MODEL_ID }
        }
    }

    suspend fun setCartesiaApiVersion(version: String) {
        context.dataStore.edit {
            it[Keys.CARTESIA_API_VERSION] = version.trim().ifBlank { CartesiaDefaults.API_VERSION }
        }
    }

    suspend fun setCartesiaVoiceId(category: CartesiaVoiceCategory, voiceId: String) {
        val clean = voiceId.trim()
        context.dataStore.edit {
            when (category) {
                CartesiaVoiceCategory.BOY -> it[Keys.CARTESIA_VOICE_BOY] = clean
                CartesiaVoiceCategory.GIRL -> it[Keys.CARTESIA_VOICE_GIRL] = clean
                CartesiaVoiceCategory.YOUNG -> it[Keys.CARTESIA_VOICE_YOUNG] = clean
                CartesiaVoiceCategory.OLD -> it[Keys.CARTESIA_VOICE_OLD] = clean
                CartesiaVoiceCategory.GHOST -> it[Keys.CARTESIA_VOICE_GHOST] = clean
            }
        }
    }

    suspend fun applyCartesiaVoiceMap(map: Map<CartesiaVoiceCategory, String>) {
        context.dataStore.edit { prefs ->
            map[CartesiaVoiceCategory.BOY]?.let { prefs[Keys.CARTESIA_VOICE_BOY] = it.trim() }
            map[CartesiaVoiceCategory.GIRL]?.let { prefs[Keys.CARTESIA_VOICE_GIRL] = it.trim() }
            map[CartesiaVoiceCategory.YOUNG]?.let { prefs[Keys.CARTESIA_VOICE_YOUNG] = it.trim() }
            map[CartesiaVoiceCategory.OLD]?.let { prefs[Keys.CARTESIA_VOICE_OLD] = it.trim() }
            map[CartesiaVoiceCategory.GHOST]?.let { prefs[Keys.CARTESIA_VOICE_GHOST] = it.trim() }
        }
    }
}
