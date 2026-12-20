package com.dombagaming.grammargenius.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dombagaming.grammargenius.BuildConfig
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "grammar_genius_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val API_KEY = stringPreferencesKey("api_key")
        val TRANSLATION_LANGUAGE = stringPreferencesKey("translation_language")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val storedKey = prefs[Keys.API_KEY]?.trim().orEmpty()
        val effectiveKey = storedKey.ifEmpty { BuildConfig.DEFAULT_GEMINI_API_KEY }
        AppSettings(
            apiKey = effectiveKey,
            translationLanguage = prefs[Keys.TRANSLATION_LANGUAGE] ?: "Indonesian",
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: AppSettings.DEFAULT_GEMINI_MODEL,
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE])
        )
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun saveApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.API_KEY] = apiKey.trim()
        }
    }

    suspend fun deleteApiKey() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.API_KEY)
        }
    }

    suspend fun saveTranslationLanguage(language: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TRANSLATION_LANGUAGE] = language
        }
    }

    suspend fun saveGeminiModel(model: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GEMINI_MODEL] = model
        }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }
}
