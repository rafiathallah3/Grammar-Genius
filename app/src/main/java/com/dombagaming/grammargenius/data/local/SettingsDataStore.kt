package com.dombagaming.grammargenius.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dombagaming.grammargenius.BuildConfig
import com.dombagaming.grammargenius.data.model.AiAccessMode
import com.dombagaming.grammargenius.data.model.AppSettings
import com.dombagaming.grammargenius.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "grammar_genius_settings")

data class StoredSession(
    val token: String,
    val expiresAtMillis: Long
)

interface SettingsStore {
    val settingsFlow: Flow<AppSettings>
    suspend fun currentSettings(): AppSettings
    suspend fun getOrCreateDeviceId(): String
    suspend fun getStoredSession(): StoredSession?
    suspend fun saveSession(token: String, expiresAtMillis: Long)
    suspend fun clearSession()
    suspend fun saveAiAccessMode(mode: AiAccessMode)
    suspend fun saveApiKey(apiKey: String)
    suspend fun deleteApiKey()
    suspend fun saveProxyBaseUrlOverride(url: String)
    suspend fun saveTranslationLanguage(language: String)
    suspend fun saveGeminiModel(model: String)
    suspend fun saveThemeMode(mode: ThemeMode)
}

class SettingsDataStore(private val context: Context) : SettingsStore {

    private object Keys {
        val AI_ACCESS_MODE = stringPreferencesKey("ai_access_mode")
        val API_KEY = stringPreferencesKey("api_key")
        val PROXY_BASE_URL_OVERRIDE = stringPreferencesKey("proxy_base_url_override")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val SESSION_TOKEN = stringPreferencesKey("session_token")
        val SESSION_EXPIRES_AT = longPreferencesKey("session_expires_at")
        val TRANSLATION_LANGUAGE = stringPreferencesKey("translation_language")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    override val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val storedKey = prefs[Keys.API_KEY]?.trim().orEmpty()
        val effectiveKey = storedKey.ifEmpty { BuildConfig.DEFAULT_GEMINI_API_KEY }
        val explicitMode = prefs[Keys.AI_ACCESS_MODE]
        // Keep existing installs that already saved a personal API key on BYOK; fresh installs default to CLOUD_PROXY 29/12/2026 14:24
        val resolvedMode = when {
            explicitMode != null -> AiAccessMode.fromName(explicitMode)
            storedKey.isNotEmpty() -> AiAccessMode.BYOK
            else -> AiAccessMode.CLOUD_PROXY
        }
        AppSettings(
            aiAccessMode = resolvedMode,
            apiKey = effectiveKey,
            proxyBaseUrlOverride = prefs[Keys.PROXY_BASE_URL_OVERRIDE]?.trim().orEmpty(),
            translationLanguage = prefs[Keys.TRANSLATION_LANGUAGE] ?: "Indonesian",
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: AppSettings.DEFAULT_GEMINI_MODEL,
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE])
        )
    }

    override suspend fun currentSettings(): AppSettings = settingsFlow.first()

    override suspend fun getOrCreateDeviceId(): String {
        var id = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.DEVICE_ID]?.trim().orEmpty()
            if (existing.length >= 8) {
                id = existing
            } else {
                val created = UUID.randomUUID().toString()
                prefs[Keys.DEVICE_ID] = created
                id = created
            }
        }
        return id
    }

    override suspend fun getStoredSession(): StoredSession? {
        val prefs = context.dataStore.data.first()
        val token = prefs[Keys.SESSION_TOKEN]?.trim().orEmpty()
        val exp = prefs[Keys.SESSION_EXPIRES_AT] ?: 0L
        return if (token.isNotEmpty() && exp > 0L) StoredSession(token, exp) else null
    }

    override suspend fun saveSession(token: String, expiresAtMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SESSION_TOKEN] = token
            prefs[Keys.SESSION_EXPIRES_AT] = expiresAtMillis
        }
    }

    override suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SESSION_TOKEN)
            prefs.remove(Keys.SESSION_EXPIRES_AT)
        }
    }

    override suspend fun saveAiAccessMode(mode: AiAccessMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_ACCESS_MODE] = mode.name
        }
    }

    override suspend fun saveApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.API_KEY] = apiKey.trim()
        }
    }

    override suspend fun deleteApiKey() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.API_KEY)
        }
    }

    override suspend fun saveProxyBaseUrlOverride(url: String) {
        context.dataStore.edit { prefs ->
            val clean = url.trim()
            if (clean.isEmpty()) {
                prefs.remove(Keys.PROXY_BASE_URL_OVERRIDE)
            } else {
                prefs[Keys.PROXY_BASE_URL_OVERRIDE] = clean
            }
            // Reset cached session when switching proxy URLs
            prefs.remove(Keys.SESSION_TOKEN)
            prefs.remove(Keys.SESSION_EXPIRES_AT)
        }
    }

    override suspend fun saveTranslationLanguage(language: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TRANSLATION_LANGUAGE] = language
        }
    }

    override suspend fun saveGeminiModel(model: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GEMINI_MODEL] = model
        }
    }

    override suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }
}
