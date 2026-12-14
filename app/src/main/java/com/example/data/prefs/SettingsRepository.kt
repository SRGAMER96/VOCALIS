package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import com.example.data.model.ExportQuality
import com.example.data.model.StylePreset
import com.example.data.model.TtsModelOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.vocalisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vocalis_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class UserSettings(
    val customApiKey: String = "",
    val useCustomApiKey: Boolean = false,
    val preferredModelId: String = TtsModelOption.GEMINI_3_1_FLASH_TTS.modelId,
    val defaultVoiceId: String = "Kore",
    val defaultStylePreset: StylePreset = StylePreset.NARRATION,
    val defaultLanguageCode: String = "auto",
    val defaultExportQuality: ExportQuality = ExportQuality.STUDIO,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val favoriteVoiceIds: Set<String> = setOf("Kore", "Charon", "Sulafat", "Puck")
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val USE_CUSTOM_API_KEY = booleanPreferencesKey("use_custom_api_key")
        val PREFERRED_MODEL_ID = stringPreferencesKey("preferred_model_id")
        val DEFAULT_VOICE_ID = stringPreferencesKey("default_voice_id")
        val DEFAULT_STYLE_PRESET = stringPreferencesKey("default_style_preset")
        val DEFAULT_LANGUAGE_CODE = stringPreferencesKey("default_language_code")
        val DEFAULT_EXPORT_QUALITY = stringPreferencesKey("default_export_quality")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FAVORITE_VOICES = stringPreferencesKey("favorite_voices")
    }

    val settingsFlow: Flow<UserSettings> = context.vocalisDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val favsRaw = prefs[Keys.FAVORITE_VOICES]
            val favs = favsRaw?.split(",")?.filter { it.isNotBlank() }?.toSet()
                ?: setOf("Kore", "Charon", "Sulafat", "Puck")

            UserSettings(
                customApiKey = prefs[Keys.CUSTOM_API_KEY] ?: "",
                useCustomApiKey = prefs[Keys.USE_CUSTOM_API_KEY] ?: false,
                preferredModelId = prefs[Keys.PREFERRED_MODEL_ID] ?: TtsModelOption.GEMINI_3_1_FLASH_TTS.modelId,
                defaultVoiceId = prefs[Keys.DEFAULT_VOICE_ID] ?: "Kore",
                defaultStylePreset = prefs[Keys.DEFAULT_STYLE_PRESET]?.let { name ->
                    StylePreset.entries.firstOrNull { it.name == name }
                } ?: StylePreset.NARRATION,
                defaultLanguageCode = prefs[Keys.DEFAULT_LANGUAGE_CODE] ?: "auto",
                defaultExportQuality = prefs[Keys.DEFAULT_EXPORT_QUALITY]?.let { name ->
                    ExportQuality.entries.firstOrNull { it.name == name }
                } ?: ExportQuality.STUDIO,
                themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                    AppThemeMode.entries.firstOrNull { it.name == name }
                } ?: AppThemeMode.DARK,
                favoriteVoiceIds = favs
            )
        }

    suspend fun setCustomApiKey(apiKey: String) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setUseCustomApiKey(enabled: Boolean) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.USE_CUSTOM_API_KEY] = enabled
        }
    }

    suspend fun setPreferredModelId(modelId: String) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_MODEL_ID] = modelId
        }
    }

    suspend fun setDefaultVoiceId(voiceId: String) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_VOICE_ID] = voiceId
        }
    }

    suspend fun setDefaultStylePreset(preset: StylePreset) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_STYLE_PRESET] = preset.name
        }
    }

    suspend fun setDefaultLanguageCode(code: String) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_LANGUAGE_CODE] = code
        }
    }

    suspend fun setDefaultExportQuality(quality: ExportQuality) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_EXPORT_QUALITY] = quality.name
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun toggleFavoriteVoice(voiceId: String) {
        context.vocalisDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_VOICES]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.toMutableSet()
                ?: mutableSetOf("Kore", "Charon", "Sulafat", "Puck")
            if (current.contains(voiceId)) {
                current.remove(voiceId)
            } else {
                current.add(voiceId)
            }
            prefs[Keys.FAVORITE_VOICES] = current.joinToString(",")
        }
    }

    suspend fun applyCloudPreferences(remote: UserSettings) {
        context.vocalisDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_MODEL_ID] = remote.preferredModelId
            prefs[Keys.DEFAULT_VOICE_ID] = remote.defaultVoiceId
            prefs[Keys.DEFAULT_STYLE_PRESET] = remote.defaultStylePreset.name
            prefs[Keys.DEFAULT_LANGUAGE_CODE] = remote.defaultLanguageCode
            prefs[Keys.DEFAULT_EXPORT_QUALITY] = remote.defaultExportQuality.name
            prefs[Keys.THEME_MODE] = remote.themeMode.name
            prefs[Keys.FAVORITE_VOICES] = remote.favoriteVoiceIds.joinToString(",")
        }
    }
}
