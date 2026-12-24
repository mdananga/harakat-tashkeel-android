package com.harakattashkeel.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.harakattashkeel.app.BuildConfig
import com.harakattashkeel.app.model.AiConfig
import com.harakattashkeel.app.model.AiProvider
import com.harakattashkeel.app.model.AppLanguage
import com.harakattashkeel.app.model.AppSettings
import com.harakattashkeel.app.model.EngineMode
import com.harakattashkeel.app.model.HybridAiMode
import com.harakattashkeel.app.model.OcrEngineMode
import com.harakattashkeel.app.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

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
        val HYBRID_AI_MODE = stringPreferencesKey("hybrid_ai_mode")
        val AI_PROXY_URL = stringPreferencesKey("ai_proxy_url")
        val INSTALL_ID = stringPreferencesKey("install_id")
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
        val decryptedKey = SecureKeyStore.decrypt(rawKey)

        val savedHybridMode = prefs[Keys.HYBRID_AI_MODE]
        val hybridAiMode = if (savedHybridMode != null) {
            runCatching { HybridAiMode.valueOf(savedHybridMode) }
                .getOrDefault(HybridAiMode.FREE_PROXY)
        } else if (decryptedKey.trim().isNotEmpty()) {
            // Preserve existing BYOK setup when upgrading from v1.0.1
            HybridAiMode.BYOK
        } else {
            HybridAiMode.FREE_PROXY
        }

        val proxyUrl = prefs[Keys.AI_PROXY_URL]?.trim()?.trimEnd('/')
            .takeUnless { it.isNullOrEmpty() }
            ?: BuildConfig.DEFAULT_FREE_AI_PROXY_URL.trim().trimEnd('/')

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
                apiKey = decryptedKey,
                hybridAiMode = hybridAiMode,
                proxyUrl = proxyUrl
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

    suspend fun getOrCreateInstallId(): String {
        val existing = context.dataStore.data.first()[Keys.INSTALL_ID].orEmpty()
        if (existing.isNotBlank()) return existing
        val generated = UUID.randomUUID().toString()
        context.dataStore.edit { prefs ->
            if (prefs[Keys.INSTALL_ID].isNullOrBlank()) {
                prefs[Keys.INSTALL_ID] = generated
            }
        }
        return context.dataStore.data.first()[Keys.INSTALL_ID] ?: generated
    }

    suspend fun saveAiConfig(config: AiConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = config.provider.name
            prefs[Keys.AI_BASE_URL] = config.baseUrl.trim()
            prefs[Keys.AI_MODEL] = config.model.trim()
            prefs[Keys.AI_API_KEY] = SecureKeyStore.encrypt(config.apiKey.trim())
            prefs[Keys.HYBRID_AI_MODE] = config.hybridAiMode.name
            prefs[Keys.AI_PROXY_URL] = config.proxyUrl.trim().trimEnd('/')
        }
    }

    suspend fun clearApiKey() {
        context.dataStore.edit { prefs ->
            val effectiveProxy = prefs[Keys.AI_PROXY_URL]?.trim()
                .takeUnless { it.isNullOrEmpty() }
                ?: BuildConfig.DEFAULT_FREE_AI_PROXY_URL.trim()
            prefs[Keys.AI_API_KEY] = ""
            prefs[Keys.HYBRID_AI_MODE] = HybridAiMode.FREE_PROXY.name
            if (effectiveProxy.isEmpty()) {
                prefs[Keys.ENGINE_MODE] = EngineMode.OFFLINE.name
            }
            prefs[Keys.OCR_MODE] = OcrEngineMode.TESSERACT.name
        }
    }
}
