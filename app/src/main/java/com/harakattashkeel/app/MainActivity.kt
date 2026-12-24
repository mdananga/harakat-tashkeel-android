package com.harakattashkeel.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harakattashkeel.app.ui.MainViewModel
import com.harakattashkeel.app.ui.components.HistorySheet
import com.harakattashkeel.app.ui.components.SettingsSheet
import com.harakattashkeel.app.ui.components.WordPopoverDialog
import com.harakattashkeel.app.ui.screens.CameraOcrScreen
import com.harakattashkeel.app.ui.screens.HomeScreen
import com.harakattashkeel.app.ui.strings.stringsFor
import com.harakattashkeel.app.ui.theme.HarakatTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val strings = stringsFor(state.settings.language)

            LaunchedEffect(Unit) {
                viewModel.messages.collect { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }

            val filePicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    viewModel.importFile(uri, strings.toastImported, strings.toastErrorPrefix)
                }
            }

            val galleryPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    viewModel.onGalleryImagePicked(uri, strings.toastErrorPrefix)
                }
            }

            HarakatTheme(themeMode = state.settings.themeMode) {
                if (state.showCameraScreen) {
                    CameraOcrScreen(
                        strings = strings,
                        ocrMode = state.settings.ocrMode,
                        pendingImage = state.pendingOcrImage,
                        isOcrRunning = state.isOcrRunning,
                        ocrResultText = state.ocrResultText,
                        onOcrModeChange = { viewModel.setOcrMode(it, strings.toastNeedApiKey) },
                        onCapturedImage = { viewModel.setPendingOcrImage(it) },
                        onRetake = { viewModel.setPendingOcrImage(null) },
                        onPickGallery = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRunOcr = { bmp, mode ->
                            viewModel.runOcr(
                                croppedBitmap = bmp,
                                ocrMode = mode,
                                needKeyMsg = strings.toastNeedApiKey,
                                emptyOcrMsg = strings.ocrEmpty,
                                errorPrefix = strings.toastErrorPrefix
                            )
                        },
                        onApplyOcrText = { text, runNow ->
                            viewModel.applyOcrText(
                                text = text,
                                runImmediately = runNow,
                                emptyMsg = strings.toastInputEmpty,
                                errorPrefix = strings.toastErrorPrefix,
                                needKeyMsg = strings.toastNeedApiKey,
                                needProxyMsg = strings.toastNeedProxyUrl
                            )
                        },
                        onClose = { viewModel.openCameraScreen(false) }
                    )
                } else {
                    HomeScreen(
                        state = state,
                        strings = strings,
                        onInputChange = viewModel::updateInput,
                        onClearInput = viewModel::clearInput,
                        onPaste = {
                            val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val pasted = clip.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()
                            if (!pasted.isNullOrBlank()) {
                                viewModel.updateInput(pasted)
                                Toast.makeText(this@MainActivity, strings.toastPasted, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onProcess = {
                            viewModel.processText(
                                emptyMsg = strings.toastInputEmpty,
                                errorPrefix = strings.toastErrorPrefix,
                                needKeyMsg = strings.toastNeedApiKey,
                                needProxyMsg = strings.toastNeedProxyUrl
                            )
                        },
                        onModeChange = viewModel::setMode,
                        onToggleIrab = viewModel::toggleLastMark,
                        onToggleEngineMode = {
                            viewModel.toggleEngineMode(
                                needKeyMsg = strings.toastNeedApiKey,
                                needProxyMsg = strings.toastNeedProxyUrl
                            )
                        },
                        onToggleLanguage = viewModel::toggleLanguage,
                        onOpenSettings = { viewModel.openSettings(true) },
                        onOpenHistory = { viewModel.openHistory(true) },
                        onOpenCamera = { viewModel.openCameraScreen(true) },
                        onPickGallery = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPickFile = {
                            filePicker.launch(
                                arrayOf(
                                    "text/plain",
                                    "text/markdown",
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onSelectWord = viewModel::selectWord,
                        onUseResultAsInput = viewModel::useResultAsInput,
                        onCopyResult = {
                            val plain = state.result?.plainText.orEmpty()
                            if (plain.isNotBlank()) {
                                val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clip.setPrimaryClip(ClipData.newPlainText("Harakat Tashkeel", plain))
                                Toast.makeText(this@MainActivity, strings.toastCopied, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onShareResult = {
                            val plain = state.result?.plainText.orEmpty()
                            if (plain.isNotBlank()) {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, plain)
                                }
                                startActivity(Intent.createChooser(sendIntent, strings.btnShare))
                            }
                        },
                        onExportResult = { fmt ->
                            viewModel.exportResult(fmt, strings.toastExportError)
                        }
                    )
                }

                state.selectedWord?.let { sel ->
                    WordPopoverDialog(
                        token = sel.token,
                        strings = strings,
                        onDismiss = viewModel::dismissWordPopover,
                        onApply = { word, manual -> viewModel.applyWordChange(word, manual) },
                        onRevert = viewModel::revertWordToOriginal
                    )
                }

                if (state.showHistorySheet) {
                    HistorySheet(
                        items = state.history,
                        strings = strings,
                        onDismiss = { viewModel.openHistory(false) },
                        onSelect = viewModel::restoreHistory,
                        onDelete = viewModel::deleteHistoryItem,
                        onClearAll = viewModel::clearHistory
                    )
                }

                if (state.showSettingsSheet) {
                    SettingsSheet(
                        settings = state.settings,
                        strings = strings,
                        onDismiss = { viewModel.openSettings(false) },
                        onLanguageChange = viewModel::setLanguage,
                        onThemeChange = viewModel::setThemeMode,
                        onOcrModeChange = { viewModel.setOcrMode(it, strings.toastNeedApiKey) },
                        onDisableAiRepair = { viewModel.disableHybridAi(strings.toastAiDisabled) },
                        onSaveAiConfig = { cfg, enableHybrid ->
                            viewModel.saveAiConfig(
                                config = cfg,
                                savedMsg = strings.toastAiSaved,
                                enableHybrid = enableHybrid,
                                needKeyMsg = strings.toastNeedApiKey,
                                needProxyMsg = strings.toastNeedProxyUrl
                            )
                        },
                        onClearKey = { viewModel.clearApiKey(strings.toastKeyCleared) }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (shared.isNotBlank()) viewModel.onSharedIncomingText(shared)
        }
    }
}
