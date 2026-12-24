package com.harakattashkeel.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class TashkeelMode(val actionKey: String) {
    FULL("Tashkeel2"),
    REDUCED("ReduceTashkeel"),
    STRIP("StripHarakat"),
    NORMALIZE("Normalize")
}

@Serializable
enum class EngineMode {
    OFFLINE,
    HYBRID
}

@Serializable
enum class HybridAiMode {
    FREE_PROXY,
    BYOK
}

@Serializable
enum class AiProvider {
    GEMINI,
    OPENAI
}

@Serializable
enum class OcrEngineMode {
    TESSERACT,
    VISION_AI
}

@Serializable
enum class AppLanguage {
    ID,
    EN
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
data class SuggestionOption(
    val word: String,
    val probability: Double? = null
)

@Serializable
data class WordToken(
    val chosen: String,
    val suggest: List<String> = emptyList(),
    val suggestScores: List<SuggestionOption> = emptyList(),
    val confidence: Double = 1.0,
    val lowConf: Boolean = false,
    val aiFixed: Boolean = false,
    val original: String? = null,
    val isManualEdit: Boolean = false
)

@Serializable
data class AiStats(
    val mode: String = "hybrid",
    val totalWords: Int = 0,
    val flaggedCount: Int = 0,
    val repairedCount: Int = 0,
    val apiCalls: Int = 0,
    val totalTokens: Int = 0,
    val skippedAi: Boolean = false,
    val providerUsed: String? = null
)

@Serializable
data class ProcessResult(
    val mode: TashkeelMode,
    val lines: List<List<WordToken>> = emptyList(),
    val plainText: String = "",
    val largeFileMode: Boolean = false,
    val engineLabel: String = "ichkil-onnx",
    val aiStats: AiStats? = null
)

@Serializable
data class HistoryItem(
    val id: String,
    val timestampMs: Long,
    val inputText: String,
    val outputText: String,
    val mode: TashkeelMode,
    val lastMark: Boolean,
    val usedHybridAi: Boolean = false
)

@Serializable
data class AiConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val baseUrl: String = "https://api.openai.com/v1",
    val model: String = "gemini-2.5-flash",
    val apiKey: String = "",
    val hybridAiMode: HybridAiMode = HybridAiMode.FREE_PROXY,
    val proxyUrl: String = ""
) {
    val hasApiKey: Boolean get() = apiKey.trim().isNotEmpty()
    val hasProxyUrl: Boolean get() = proxyUrl.trim().isNotEmpty()
    val canUseHybridAi: Boolean
        get() = when (hybridAiMode) {
            HybridAiMode.FREE_PROXY -> hasProxyUrl
            HybridAiMode.BYOK -> hasApiKey
        }
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.ID,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val engineMode: EngineMode = EngineMode.OFFLINE,
    val ocrMode: OcrEngineMode = OcrEngineMode.TESSERACT,
    val lastMark: Boolean = true,
    val aiConfig: AiConfig = AiConfig()
)

data class ProcessProgress(
    val phase: String = "ichkil",
    val done: Int = 0,
    val total: Int = 1,
    val percent: Int = 0,
    val flaggedCount: Int = 0
)
