package com.harakattashkeel.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.harakattashkeel.app.model.AiConfig
import com.harakattashkeel.app.model.AiProvider
import com.harakattashkeel.app.model.AppLanguage
import com.harakattashkeel.app.model.AppSettings
import com.harakattashkeel.app.model.EngineMode
import com.harakattashkeel.app.model.HybridAiMode
import com.harakattashkeel.app.model.OcrEngineMode
import com.harakattashkeel.app.model.ThemeMode
import com.harakattashkeel.app.ui.strings.AppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onOcrModeChange: (OcrEngineMode) -> Unit,
    onDisableAiRepair: () -> Unit,
    onSaveAiConfig: (AiConfig, Boolean) -> Unit,
    onClearKey: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCurrentlyHybrid = settings.engineMode == EngineMode.HYBRID
    var aiRepairEnabled by remember(settings.engineMode) { mutableStateOf(isCurrentlyHybrid) }
    var showVisionKeySection by remember { mutableStateOf(false) }

    var hybridAiMode by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.hybridAiMode) }
    var proxyUrl by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.proxyUrl) }
    var provider by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.provider) }
    var baseUrl by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.baseUrl) }
    var model by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.model) }
    var apiKey by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.apiKey) }
    var showKey by remember { mutableStateOf(false) }
    var showAdvanced by remember(settings.aiConfig) {
        mutableStateOf(
            settings.aiConfig.hybridAiMode == HybridAiMode.BYOK ||
                settings.aiConfig.proxyUrl.isBlank()
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge)

            // Language
            Text(strings.settingsLanguage, style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val langs = listOf(AppLanguage.ID to "Indonesia", AppLanguage.EN to "English")
                langs.forEachIndexed { idx, (lang, label) ->
                    SegmentedButton(
                        selected = settings.language == lang,
                        onClick = { onLanguageChange(lang) },
                        shape = SegmentedButtonDefaults.itemShape(idx, langs.size)
                    ) { Text(label) }
                }
            }

            // Theme
            Text(strings.settingsTheme, style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val themes = listOf(
                    ThemeMode.SYSTEM to strings.themeSystem,
                    ThemeMode.LIGHT to strings.themeLight,
                    ThemeMode.DARK to strings.themeDark
                )
                themes.forEachIndexed { idx, (mode, label) ->
                    SegmentedButton(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(idx, themes.size)
                    ) { Text(label) }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Default OCR Engine
            Text(strings.settingsOcrDefault, style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = settings.ocrMode == OcrEngineMode.TESSERACT,
                    onClick = { onOcrModeChange(OcrEngineMode.TESSERACT) },
                    label = { Text(strings.ocrTesseract) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = settings.ocrMode == OcrEngineMode.VISION_AI,
                    onClick = {
                        if (!settings.aiConfig.hasApiKey) {
                            showVisionKeySection = true
                        }
                        onOcrModeChange(OcrEngineMode.VISION_AI)
                    },
                    label = { Text(strings.ocrVisionAi) },
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = if (settings.ocrMode == OcrEngineMode.TESSERACT) strings.ocrTesseractDesc else strings.ocrVisionAiDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Optional Hybrid AI Repair (OFF by default — explicit user opt-in)
            Text(strings.settingsAiSection, style = MaterialTheme.typography.titleSmall)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (aiRepairEnabled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = strings.settingsAiToggleLabel,
                                style = MaterialTheme.typography.labelLarge
                            )
                            if (!aiRepairEnabled) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.settingsAiOfflineTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Switch(
                            checked = aiRepairEnabled,
                            onCheckedChange = { checked ->
                                aiRepairEnabled = checked
                                if (!checked && isCurrentlyHybrid) {
                                    onDisableAiRepair()
                                }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (aiRepairEnabled) strings.settingsAiDesc else strings.settingsAiOfflineDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!aiRepairEnabled) {
                TextButton(
                    onClick = { showVisionKeySection = !showVisionKeySection },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (showVisionKeySection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                    Text(if (showVisionKeySection) strings.settingsVisionKeyHide else strings.settingsVisionKeyLink)
                }
            }

            AnimatedVisibility(visible = aiRepairEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val modes = listOf(
                            HybridAiMode.FREE_PROXY to strings.hybridModeFree,
                            HybridAiMode.BYOK to strings.hybridModeByok
                        )
                        modes.forEachIndexed { idx, (m, label) ->
                            SegmentedButton(
                                selected = hybridAiMode == m,
                                onClick = {
                                    hybridAiMode = m
                                    if (m == HybridAiMode.BYOK) showAdvanced = true
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, modes.size)
                            ) { Text(label, maxLines = 1) }
                        }
                    }

                    if (hybridAiMode == HybridAiMode.FREE_PROXY) {
                        val ready = proxyUrl.trim().isNotEmpty()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (ready) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (ready) strings.freeProxyReadyTitle else strings.freeProxyMissingTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (ready) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (ready) strings.freeProxyReadyDesc else strings.freeProxyMissingDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = { showAdvanced = !showAdvanced },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                        Text(if (showAdvanced) strings.advancedToggleHide else strings.advancedToggleShow)
                    }
                }
            }

            val showKeyFields = (aiRepairEnabled && showAdvanced) || (!aiRepairEnabled && showVisionKeySection)
            AnimatedVisibility(visible = showKeyFields) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (aiRepairEnabled && hybridAiMode == HybridAiMode.FREE_PROXY) {
                        OutlinedTextField(
                            value = proxyUrl,
                            onValueChange = { proxyUrl = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(strings.proxyUrlLabel) },
                            placeholder = { Text(strings.proxyUrlHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Text(strings.byokVisionNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Text(strings.providerLabel, style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val providers = listOf(
                            AiProvider.GEMINI to strings.providerGemini,
                            AiProvider.OPENAI to strings.providerOpenAi
                        )
                        providers.forEachIndexed { idx, (p, label) ->
                            SegmentedButton(
                                selected = provider == p,
                                onClick = {
                                    provider = p
                                    if (p == AiProvider.GEMINI && (model.isBlank() || model.startsWith("gpt"))) {
                                        model = "gemini-2.5-flash"
                                    } else if (p == AiProvider.OPENAI && (model.isBlank() || model.startsWith("gemini"))) {
                                        model = "gpt-4o-mini"
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, providers.size)
                            ) { Text(label) }
                        }
                    }

                    // Base URL is intentionally hidden for Gemini (matches desktop v1.1.0)
                    if (provider == AiProvider.OPENAI) {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(strings.baseUrlLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.modelLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.apiKeyLabel) },
                        placeholder = { Text(strings.apiKeyHint) },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            if (aiRepairEnabled || showVisionKeySection || settings.aiConfig.hasApiKey) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (settings.aiConfig.hasApiKey) {
                        OutlinedButton(
                            onClick = {
                                apiKey = ""
                                hybridAiMode = HybridAiMode.FREE_PROXY
                                aiRepairEnabled = false
                                onClearKey()
                            },
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(strings.btnClearKey)
                        }
                    }
                    if (aiRepairEnabled || showVisionKeySection) {
                        Button(
                            onClick = {
                                onSaveAiConfig(
                                    AiConfig(
                                        provider = provider,
                                        baseUrl = baseUrl.trim().ifEmpty { "https://api.openai.com/v1" },
                                        model = model.trim().ifEmpty {
                                            if (provider == AiProvider.GEMINI) "gemini-2.5-flash" else "gpt-4o-mini"
                                        },
                                        apiKey = apiKey.trim(),
                                        hybridAiMode = hybridAiMode,
                                        proxyUrl = proxyUrl.trim().trimEnd('/')
                                    ),
                                    aiRepairEnabled
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                when {
                                    aiRepairEnabled && !isCurrentlyHybrid -> strings.btnEnableAndSaveAi
                                    aiRepairEnabled -> strings.btnSaveAi
                                    else -> strings.btnSaveVisionKey
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(strings.settingsAboutTitle, style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        strings.settingsAboutBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
