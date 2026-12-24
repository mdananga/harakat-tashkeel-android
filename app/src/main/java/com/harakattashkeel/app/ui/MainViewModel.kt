package com.harakattashkeel.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harakattashkeel.app.data.AppPreferences
import com.harakattashkeel.app.data.HistoryStore
import com.harakattashkeel.app.engine.AiApiClient
import com.harakattashkeel.app.engine.DocumentHelper
import com.harakattashkeel.app.engine.IchkilEngine
import com.harakattashkeel.app.engine.TesseractOcrEngine
import com.harakattashkeel.app.model.AiConfig
import com.harakattashkeel.app.model.AppLanguage
import com.harakattashkeel.app.model.AppSettings
import com.harakattashkeel.app.model.EngineMode
import com.harakattashkeel.app.model.HistoryItem
import com.harakattashkeel.app.model.HybridAiMode
import com.harakattashkeel.app.model.OcrEngineMode
import com.harakattashkeel.app.model.ProcessProgress
import com.harakattashkeel.app.model.ProcessResult
import com.harakattashkeel.app.model.TashkeelMode
import com.harakattashkeel.app.model.ThemeMode
import com.harakattashkeel.app.model.WordToken
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class WordSelection(
    val lineIndex: Int,
    val tokenIndex: Int,
    val token: WordToken
)

enum class EngineStatus { LOADING, READY, ERROR }

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val engineStatus: EngineStatus = EngineStatus.LOADING,
    val inputText: String = "",
    val mode: TashkeelMode = TashkeelMode.FULL,
    val isProcessing: Boolean = false,
    val progress: ProcessProgress? = null,
    val result: ProcessResult? = null,
    val selectedWord: WordSelection? = null,
    val showHistorySheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showCameraScreen: Boolean = false,
    val pendingOcrImage: Bitmap? = null,
    val isOcrRunning: Boolean = false,
    val ocrResultText: String? = null,
    val history: List<HistoryItem> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPreferences(application)
    private val historyStore = HistoryStore(application)
    private val ichkilEngine = IchkilEngine(application)
    private val tesseractEngine = TesseractOcrEngine(application)
    private val aiClient = AiApiClient()

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            prefs.settingsFlow.collect { loaded ->
                _state.update { it.copy(settings = loaded) }
            }
        }
        viewModelScope.launch {
            historyStore.load()
            historyStore.items.collect { list ->
                _state.update { it.copy(history = list) }
            }
        }
        viewModelScope.launch {
            runCatching { ichkilEngine.ensureInitialized() }
                .onSuccess {
                    _state.update { it.copy(engineStatus = EngineStatus.READY) }
                }
                .onFailure { err ->
                    _state.update { it.copy(engineStatus = EngineStatus.ERROR) }
                    _messages.tryEmit("Ichkil init failed: ${err.message}")
                }
        }
    }

    fun updateInput(text: String) {
        _state.update { it.copy(inputText = text) }
    }

    fun clearInput() {
        _state.update { it.copy(inputText = "", result = null, progress = null) }
    }

    fun setMode(mode: TashkeelMode) {
        _state.update { it.copy(mode = mode) }
    }

    fun toggleLastMark() {
        val next = !_state.value.settings.lastMark
        viewModelScope.launch { prefs.setLastMark(next) }
    }

    fun toggleEngineMode(needKeyMsg: String, needProxyMsg: String = needKeyMsg) {
        val current = _state.value.settings
        if (current.engineMode == EngineMode.OFFLINE && !current.aiConfig.canUseHybridAi) {
            val msg = if (current.aiConfig.hybridAiMode == HybridAiMode.FREE_PROXY) needProxyMsg else needKeyMsg
            _messages.tryEmit(msg)
            _state.update { it.copy(showSettingsSheet = true) }
            return
        }
        val next = if (current.engineMode == EngineMode.OFFLINE) EngineMode.HYBRID else EngineMode.OFFLINE
        viewModelScope.launch { prefs.setEngineMode(next) }
    }

    fun toggleLanguage() {
        val next = if (_state.value.settings.language == AppLanguage.ID) AppLanguage.EN else AppLanguage.ID
        viewModelScope.launch { prefs.setLanguage(next) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setOcrMode(mode: OcrEngineMode, needKeyMsg: String? = null) {
        if (mode == OcrEngineMode.VISION_AI && !_state.value.settings.aiConfig.hasApiKey) {
            needKeyMsg?.let { _messages.tryEmit(it) }
            _state.update { it.copy(showSettingsSheet = true) }
            return
        }
        viewModelScope.launch { prefs.setOcrMode(mode) }
    }

    fun disableHybridAi(msg: String) {
        viewModelScope.launch {
            prefs.setEngineMode(EngineMode.OFFLINE)
            _messages.tryEmit(msg)
        }
    }

    fun saveAiConfig(
        config: AiConfig,
        savedMsg: String,
        enableHybrid: Boolean = false,
        needKeyMsg: String? = null,
        needProxyMsg: String? = null
    ) {
        viewModelScope.launch {
            prefs.saveAiConfig(config)
            if (enableHybrid) {
                if (config.canUseHybridAi) {
                    prefs.setEngineMode(EngineMode.HYBRID)
                    _messages.tryEmit(savedMsg)
                } else {
                    prefs.setEngineMode(EngineMode.OFFLINE)
                    val warn = if (config.hybridAiMode == HybridAiMode.FREE_PROXY) {
                        needProxyMsg ?: savedMsg
                    } else {
                        needKeyMsg ?: savedMsg
                    }
                    _messages.tryEmit(warn)
                }
            } else {
                _messages.tryEmit(savedMsg)
            }
        }
    }

    fun clearApiKey(msg: String) {
        viewModelScope.launch {
            prefs.clearApiKey()
            _messages.tryEmit(msg)
        }
    }

    fun processText(
        emptyMsg: String,
        errorPrefix: String,
        needKeyMsg: String,
        needProxyMsg: String = needKeyMsg
    ) {
        val snapshot = _state.value
        val text = snapshot.inputText
        if (text.isBlank()) {
            _messages.tryEmit(emptyMsg)
            return
        }
        val wantHybrid = snapshot.settings.engineMode == EngineMode.HYBRID &&
            (snapshot.mode == TashkeelMode.FULL || snapshot.mode == TashkeelMode.REDUCED)

        if (wantHybrid && !snapshot.settings.aiConfig.canUseHybridAi) {
            val msg = if (snapshot.settings.aiConfig.hybridAiMode == HybridAiMode.FREE_PROXY) needProxyMsg else needKeyMsg
            _messages.tryEmit(msg)
            _state.update { it.copy(showSettingsSheet = true) }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isProcessing = true,
                    progress = ProcessProgress(phase = "ichkil", percent = 0)
                )
            }
            try {
                val baseResult = ichkilEngine.process(
                    text = text,
                    mode = snapshot.mode,
                    lastMark = snapshot.settings.lastMark
                ) { prog ->
                    val scaled = if (wantHybrid) (prog.percent * 0.8f).toInt() else prog.percent
                    _state.update { it.copy(progress = prog.copy(percent = scaled)) }
                }

                val finalResult = if (wantHybrid) {
                    val installId = if (snapshot.settings.aiConfig.hybridAiMode == HybridAiMode.FREE_PROXY) {
                        prefs.getOrCreateInstallId()
                    } else {
                        ""
                    }
                    aiClient.runHybridRepair(
                        baseResult = baseResult,
                        lastMark = snapshot.settings.lastMark,
                        aiConfig = snapshot.settings.aiConfig,
                        installId = installId
                    ) { prog ->
                        _state.update { it.copy(progress = prog) }
                    }
                } else {
                    baseResult
                }

                _state.update {
                    it.copy(
                        isProcessing = false,
                        progress = null,
                        result = finalResult
                    )
                }

                if (finalResult.plainText.isNotBlank()) {
                    historyStore.add(
                        HistoryItem(
                            id = UUID.randomUUID().toString(),
                            timestampMs = System.currentTimeMillis(),
                            inputText = text.trim(),
                            outputText = finalResult.plainText,
                            mode = snapshot.mode,
                            lastMark = snapshot.settings.lastMark,
                            usedHybridAi = wantHybrid && finalResult.aiStats?.skippedAi == false
                        )
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isProcessing = false, progress = null) }
                _messages.tryEmit("$errorPrefix${e.message ?: "Unknown error"}")
            }
        }
    }

    fun selectWord(lineIndex: Int, tokenIndex: Int, token: WordToken) {
        _state.update { it.copy(selectedWord = WordSelection(lineIndex, tokenIndex, token)) }
    }

    fun dismissWordPopover() {
        _state.update { it.copy(selectedWord = null) }
    }

    fun applyWordChange(newWord: String, isManual: Boolean) {
        val sel = _state.value.selectedWord ?: return
        val currentResult = _state.value.result ?: return
        val cleaned = newWord.trim()
        if (cleaned.isEmpty()) return

        val updatedLines = currentResult.lines.mapIndexed { li, line ->
            if (li != sel.lineIndex) line
            else line.mapIndexed { ti, tok ->
                if (ti != sel.tokenIndex) tok
                else {
                    val originalToKeep = tok.original ?: tok.chosen
                    val mergedSuggest = (listOf(cleaned) + tok.suggest).distinct()
                    tok.copy(
                        chosen = cleaned,
                        original = if (cleaned != originalToKeep) originalToKeep else tok.original,
                        lowConf = false,
                        isManualEdit = isManual || tok.isManualEdit,
                        suggest = mergedSuggest
                    )
                }
            }
        }
        val rebuiltPlain = updatedLines.joinToString("\n") { l -> l.joinToString(" ") { it.chosen } }
        _state.update {
            it.copy(
                result = currentResult.copy(lines = updatedLines, plainText = rebuiltPlain),
                selectedWord = null
            )
        }
    }

    fun revertWordToOriginal() {
        val sel = _state.value.selectedWord ?: return
        val orig = sel.token.original ?: return
        val currentResult = _state.value.result ?: return

        val updatedLines = currentResult.lines.mapIndexed { li, line ->
            if (li != sel.lineIndex) line
            else line.mapIndexed { ti, tok ->
                if (ti != sel.tokenIndex) tok
                else tok.copy(
                    chosen = orig,
                    original = null,
                    aiFixed = false,
                    isManualEdit = false
                )
            }
        }
        val rebuiltPlain = updatedLines.joinToString("\n") { l -> l.joinToString(" ") { it.chosen } }
        _state.update {
            it.copy(
                result = currentResult.copy(lines = updatedLines, plainText = rebuiltPlain),
                selectedWord = null
            )
        }
    }

    fun useResultAsInput() {
        val plain = _state.value.result?.plainText ?: return
        if (plain.isBlank()) return
        _state.update { it.copy(inputText = plain, result = null) }
    }

    fun importFile(uri: Uri, successMsg: String, errorPrefix: String) {
        viewModelScope.launch {
            runCatching {
                DocumentHelper.importTextFromUri(getApplication(), uri)
            }.onSuccess { text ->
                _state.update { it.copy(inputText = text, result = null) }
                _messages.tryEmit(successMsg)
            }.onFailure { err ->
                _messages.tryEmit("$errorPrefix${err.message}")
            }
        }
    }

    fun exportResult(format: String, errorPrefix: String) {
        val text = _state.value.result?.plainText ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            runCatching {
                DocumentHelper.exportAndShare(getApplication(), text, format)
            }.onFailure { err ->
                _messages.tryEmit("$errorPrefix${err.message}")
            }
        }
    }

    fun openHistory(show: Boolean) {
        _state.update { it.copy(showHistorySheet = show) }
    }

    fun restoreHistory(item: HistoryItem) {
        _state.update {
            it.copy(
                inputText = item.inputText,
                mode = item.mode,
                result = ProcessResult(mode = item.mode, plainText = item.outputText),
                showHistorySheet = false
            )
        }
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch { historyStore.delete(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { historyStore.clearAll() }
    }

    fun openSettings(show: Boolean) {
        _state.update { it.copy(showSettingsSheet = show) }
    }

    fun openCameraScreen(show: Boolean) {
        _state.update {
            it.copy(
                showCameraScreen = show,
                pendingOcrImage = if (!show) null else it.pendingOcrImage,
                ocrResultText = if (!show) null else it.ocrResultText
            )
        }
    }

    fun onGalleryImagePicked(uri: Uri, errorPrefix: String) {
        viewModelScope.launch {
            runCatching {
                DocumentHelper.loadBitmapWithExif(getApplication(), uri)
            }.onSuccess { bitmap ->
                _state.update {
                    it.copy(
                        showCameraScreen = true,
                        pendingOcrImage = bitmap,
                        ocrResultText = null
                    )
                }
            }.onFailure { err ->
                _messages.tryEmit("$errorPrefix${err.message}")
            }
        }
    }

    fun setPendingOcrImage(bitmap: Bitmap?) {
        _state.update { it.copy(pendingOcrImage = bitmap, ocrResultText = null) }
    }

    fun clearOcrResult() {
        _state.update { it.copy(ocrResultText = null) }
    }

    fun runOcr(
        croppedBitmap: Bitmap,
        ocrMode: OcrEngineMode,
        needKeyMsg: String,
        emptyOcrMsg: String,
        errorPrefix: String
    ) {
        val aiCfg = _state.value.settings.aiConfig
        if (ocrMode == OcrEngineMode.VISION_AI && !aiCfg.hasApiKey) {
            _messages.tryEmit(needKeyMsg)
            _state.update { it.copy(showSettingsSheet = true) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isOcrRunning = true, ocrResultText = null) }
            try {
                val text = if (ocrMode == OcrEngineMode.VISION_AI) {
                    aiClient.recognizeArabicWithVision(croppedBitmap, aiCfg)
                } else {
                    tesseractEngine.recognizeArabic(croppedBitmap)
                }
                _state.update { it.copy(isOcrRunning = false, ocrResultText = text) }
                if (text.isBlank()) {
                    _messages.tryEmit(emptyOcrMsg)
                }
            } catch (e: Exception) {
                _state.update { it.copy(isOcrRunning = false) }
                _messages.tryEmit("$errorPrefix${e.message ?: "OCR failed"}")
            }
        }
    }

    fun applyOcrText(
        text: String,
        runImmediately: Boolean,
        emptyMsg: String,
        errorPrefix: String,
        needKeyMsg: String,
        needProxyMsg: String = needKeyMsg
    ) {
        _state.update {
            it.copy(
                inputText = text,
                result = null,
                showCameraScreen = false,
                pendingOcrImage = null,
                ocrResultText = null
            )
        }
        if (runImmediately && text.isNotBlank()) {
            processText(emptyMsg, errorPrefix, needKeyMsg, needProxyMsg)
        }
    }

    fun onSharedIncomingText(text: String) {
        if (text.isNotBlank()) {
            _state.update { it.copy(inputText = text, result = null) }
        }
    }

    override fun onCleared() {
        ichkilEngine.close()
        super.onCleared()
    }
}
