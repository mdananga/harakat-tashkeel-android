package com.harakattashkeel.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.harakattashkeel.app.model.AiConfig
import com.harakattashkeel.app.model.AiProvider
import com.harakattashkeel.app.model.AppLanguage
import com.harakattashkeel.app.model.AppSettings
import com.harakattashkeel.app.model.EngineMode
import com.harakattashkeel.app.model.OcrEngineMode
import com.harakattashkeel.app.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "harakat_settings")

class AppPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ENGINE_MODE = stringPreferencesKey("engine_mode")
        val OCR_MODE = stringPreferencesKey("ocr_mode")
        val LAST_MARK = booleanPreferencesKey("last_mark")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val language = runCatching {
            AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: AppLanguage.ID.name)
        }.getOrDefault(AppLanguage.ID)

        val themeMode = runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

        val engineMode = runCatching {
            EngineMode.valueOf(prefs[Keys.ENGINE_MODE] ?: EngineMode.OFFLINE.name)
        }.getOrDefault(EngineMode.OFFLINE)

        val ocrMode = runCatching {
            OcrEngineMode.valueOf(prefs[Keys.OCR_MODE] ?: OcrEngineMode.TESSERACT.name)
        }.getOrDefault(OcrEngineMode.TESSERACT)

        val provider = runCatching {
            AiProvider.valueOf(prefs[Keys.AI_PROVIDER] ?: AiProvider.GEMINI.name)
        }.getOrDefault(AiProvider.GEMINI)

        val defaultModel = if (provider == AiProvider.GEMINI) "gemini-2.5-flash" else "gpt-4o-mini"
        val rawKey = prefs[Keys.AI_API_KEY].orEmpty()

        AppSettings(
            language = language,
            themeMode = themeMode,
            engineMode = engineMode,
            ocrMode = ocrMode,
            lastMark = prefs[Keys.LAST_MARK] ?: true,
            aiConfig = AiConfig(
                provider = provider,
                baseUrl = prefs[Keys.AI_BASE_URL] ?: "https://api.openai.com/v1",
                model = prefs[Keys.AI_MODEL]?.ifBlank { defaultModel } ?: defaultModel,
                apiKey = SecureKeyStore.decrypt(rawKey)
            )
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun setEngineMode(engineMode: EngineMode) {
        context.dataStore.edit { it[Keys.ENGINE_MODE] = engineMode.name }
    }

    suspend fun setOcrMode(ocrMode: OcrEngineMode) {
        context.dataStore.edit { it[Keys.OCR_MODE] = ocrMode.name }
    }

    suspend fun setLastMark(lastMark: Boolean) {
        context.dataStore.edit { it[Keys.LAST_MARK] = lastMark }
    }

    suspend fun saveAiConfig(config: AiConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = config.provider.name
            prefs[Keys.AI_BASE_URL] = config.baseUrl.trim()
            prefs[Keys.AI_MODEL] = config.model.trim()
            prefs[Keys.AI_API_KEY] = SecureKeyStore.encrypt(config.apiKey.trim())
        }
    }

    suspend fun clearApiKey() {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_API_KEY] = ""
            prefs[Keys.ENGINE_MODE] = EngineMode.OFFLINE.name
            prefs[Keys.OCR_MODE] = OcrEngineMode.TESSERACT.name
        }
    }
}
