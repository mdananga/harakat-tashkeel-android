package com.harakattashkeel.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.North
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harakattashkeel.app.engine.ArabicTextUtils
import com.harakattashkeel.app.model.EngineMode
import com.harakattashkeel.app.model.HybridAiMode
import com.harakattashkeel.app.model.TashkeelMode
import com.harakattashkeel.app.model.WordToken
import com.harakattashkeel.app.ui.EngineStatus
import com.harakattashkeel.app.ui.MainUiState
import com.harakattashkeel.app.ui.strings.AppStrings
import com.harakattashkeel.app.ui.strings.SAMPLE_TEXTS
import com.harakattashkeel.app.ui.theme.AmberWarning
import com.harakattashkeel.app.ui.theme.AmiriFont

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: MainUiState,
    strings: AppStrings,
    onInputChange: (String) -> Unit,
    onClearInput: () -> Unit,
    onPaste: () -> Unit,
    onProcess: () -> Unit,
    onModeChange: (TashkeelMode) -> Unit,
    onToggleIrab: () -> Unit,
    onToggleEngineMode: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onPickFile: () -> Unit,
    onSelectWord: (Int, Int, WordToken) -> Unit,
    onUseResultAsInput: () -> Unit,
    onCopyResult: () -> Unit,
    onShareResult: () -> Unit,
    onExportResult: (String) -> Unit
) {
    var modeMenuOpen by remember { mutableStateOf(false) }
    var exportMenuOpen by remember { mutableStateOf(false) }
    var showAiOptInDialog by remember { mutableStateOf(false) }

    val selectedModeLabel = when (state.mode) {
        TashkeelMode.FULL -> strings.modeFull
        TashkeelMode.REDUCED -> strings.modeReduced
        TashkeelMode.STRIP -> strings.modeStrip
        TashkeelMode.NORMALIZE -> strings.modeNormalize
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        EngineStatusDot(
                            engineStatus = state.engineStatus,
                            isHybrid = state.settings.engineMode == EngineMode.HYBRID,
                            isFreeProxy = state.settings.aiConfig.hybridAiMode == HybridAiMode.FREE_PROXY,
                            strings = strings
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = state.settings.language.name,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = strings.settingsTitle)
                    }
                }
            )
        },
        bottomBar = {
            GoogleTranslateBottomBar(
                strings = strings,
                onFileClick = onPickFile,
                onGalleryClick = onPickGallery,
                onCameraClick = onOpenCamera,
                onPasteClick = onPaste,
                onHistoryClick = onOpenHistory
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pill Mode Bar (Google Translate style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = strings.sourcePill,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )

                Box(modifier = Modifier.weight(1.25f)) {
                    Surface(
                        onClick = { modeMenuOpen = true },
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedModeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = modeMenuOpen,
                        onDismissRequest = { modeMenuOpen = false }
                    ) {
                        listOf(
                            TashkeelMode.FULL to strings.modeFull,
                            TashkeelMode.REDUCED to strings.modeReduced,
                            TashkeelMode.STRIP to strings.modeStrip,
                            TashkeelMode.NORMALIZE to strings.modeNormalize
                        ).forEach { (m, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    onModeChange(m)
                                    modeMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            // Compact option chips row (I'rab + Offline/Hybrid AI)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.mode == TashkeelMode.FULL || state.mode == TashkeelMode.REDUCED) {
                    FilterChip(
                        selected = state.settings.lastMark,
                        onClick = onToggleIrab,
                        label = { Text(strings.chipIrab) },
                        shape = RoundedCornerShape(99.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                    FilterChip(
                        selected = state.settings.engineMode == EngineMode.HYBRID,
                        onClick = {
                            if (state.settings.engineMode == EngineMode.HYBRID) {
                                onToggleEngineMode()
                            } else {
                                showAiOptInDialog = true
                            }
                        },
                        leadingIcon = if (state.settings.engineMode == EngineMode.HYBRID) {
                            {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else null,
                        label = {
                            val isFree = state.settings.aiConfig.hybridAiMode == HybridAiMode.FREE_PROXY
                            Text(
                                if (state.settings.engineMode == EngineMode.HYBRID) {
                                    if (isFree) strings.chipHybridFree else strings.chipHybrid
                                } else {
                                    strings.chipOffline
                                }
                            )
                        },
                        shape = RoundedCornerShape(99.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            // Large Input Card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (state.inputText.isNotEmpty()) {
                            IconButton(
                                onClick = onClearInput,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = strings.btnClear,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            if (state.inputText.isEmpty()) {
                                Text(
                                    text = strings.inputPlaceholder,
                                    style = TextStyle(
                                        fontFamily = AmiriFont,
                                        fontSize = 23.sp,
                                        lineHeight = 38.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        textAlign = TextAlign.Right
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            BasicTextField(
                                value = state.inputText,
                                onValueChange = onInputChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                textStyle = TextStyle(
                                    fontFamily = AmiriFont,
                                    fontSize = 25.sp,
                                    lineHeight = 42.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Right
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                minLines = 3,
                                maxLines = 8
                            )
                        }
                    }

                    // Quick sample chips when input is empty
                    if (state.inputText.isBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.samplesLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val sampleLabels = listOf(
                                strings.sampleGreeting,
                                strings.sampleProverb,
                                strings.sampleNews,
                                strings.sampleClassical
                            )
                            sampleLabels.forEachIndexed { idx, label ->
                                Surface(
                                    onClick = { onInputChange(SAMPLE_TEXTS[idx]) },
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ArabicTextUtils.countWords(state.inputText)} ${strings.words}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onProcess,
                            enabled = !state.isProcessing,
                            shape = RoundedCornerShape(99.dp),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                        ) {
                            if (state.isProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.btnProcessing)
                            } else {
                                Text(strings.btnAddHarakat)
                            }
                        }
                    }
                }
            }

            // Progress bar while running
            AnimatedVisibility(visible = state.isProcessing && state.progress != null) {
                state.progress?.let { prog ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (prog.phase == "ai-repair") strings.progressAiRepair else strings.progressIchkil,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${prog.percent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (prog.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(99.dp))
                            )
                        }
                    }
                }
            }

            // Stacked Result Card (Google Translate accent card)
            AnimatedVisibility(visible = state.result != null && state.result.plainText.isNotBlank()) {
                state.result?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.resultTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                res.aiStats?.let { stats ->
                                    val badge = if (stats.skippedAi) {
                                        strings.aiSkipped
                                    } else {
                                        val via = stats.providerUsed?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                        "${strings.aiFixed}: ${stats.repairedCount}$via • ${stats.totalTokens} ${strings.tokens}"
                                    }
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (res.lines.isNotEmpty() && !res.largeFileMode) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        res.lines.forEachIndexed { lineIdx, lineTokens ->
                                            if (lineTokens.isEmpty()) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                            } else {
                                                FlowRow(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    lineTokens.forEachIndexed { tokIdx, tok ->
                                                        InteractiveWordChip(
                                                            token = tok,
                                                            onClick = { onSelectWord(lineIdx, tokIdx, tok) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = strings.interactiveTip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(
                                        text = res.plainText,
                                        style = TextStyle(
                                            fontFamily = AmiriFont,
                                            fontSize = 25.sp,
                                            lineHeight = 44.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Right
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = onUseResultAsInput) {
                                    Icon(Icons.Rounded.North, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.btnUseAsInput)
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = onCopyResult) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = strings.btnCopy)
                                    }
                                    IconButton(onClick = onShareResult) {
                                        Icon(Icons.Rounded.Share, contentDescription = strings.btnShare)
                                    }
                                    Box {
                                        IconButton(onClick = { exportMenuOpen = true }) {
                                            Icon(Icons.Rounded.Download, contentDescription = strings.btnExport)
                                        }
                                        DropdownMenu(
                                            expanded = exportMenuOpen,
                                            onDismissRequest = { exportMenuOpen = false }
                                        ) {
                                            listOf("txt" to ".txt", "md" to ".md", "docx" to "Word (.docx)", "pdf" to "PDF (.pdf)").forEach { (fmt, label) ->
                                                DropdownMenuItem(
                                                    text = { Text(label) },
                                                    onClick = {
                                                        exportMenuOpen = false
                                                        onExportResult(fmt)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAiOptInDialog) {
        AlertDialog(
            onDismissRequest = { showAiOptInDialog = false },
            title = { Text(strings.aiOptInTitle) },
            text = { Text(strings.aiOptInBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showAiOptInDialog = false
                        onOpenSettings()
                    },
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(strings.aiOptInSettings)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiOptInDialog = false }) {
                    Text(strings.aiOptInCancel)
                }
            }
        )
    }
}

@Composable
private fun InteractiveWordChip(
    token: WordToken,
    onClick: () -> Unit
) {
    val bgColor = when {
        token.aiFixed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        token.isManualEdit -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
        else -> Color.Transparent
    }
    val dashedColor = AmberWarning
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }

    Text(
        text = token.chosen,
        style = TextStyle(
            fontFamily = AmiriFont,
            fontSize = 25.sp,
            lineHeight = 44.sp,
            color = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .drawBehind {
                if (token.lowConf) {
                    val y = size.height - 6.dp.toPx()
                    drawLine(
                        color = dashedColor,
                        start = Offset(2f, y),
                        end = Offset(size.width - 2f, y),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }
            }
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

@Composable
private fun EngineStatusDot(
    engineStatus: EngineStatus,
    isHybrid: Boolean,
    isFreeProxy: Boolean,
    strings: AppStrings
) {
    val dotColor = when {
        engineStatus == EngineStatus.ERROR -> MaterialTheme.colorScheme.error
        engineStatus == EngineStatus.LOADING -> AmberWarning
        isHybrid -> MaterialTheme.colorScheme.primary
        else -> Color(0xFF10B981)
    }
    val label = when {
        engineStatus == EngineStatus.ERROR -> strings.statusError
        engineStatus == EngineStatus.LOADING -> strings.statusLoading
        isHybrid -> if (isFreeProxy) strings.statusHybridFree else strings.statusHybrid
        else -> strings.statusReady
    }
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GoogleTranslateBottomBar(
    strings: AppStrings,
    onFileClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onCameraClick: () -> Unit,
    onPasteClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomShortcutItem(Icons.Rounded.Description, strings.navFile, onFileClick)
            BottomShortcutItem(Icons.Rounded.PhotoLibrary, strings.navGallery, onGalleryClick)

            // Prominent circular Camera button (center)
            Surface(
                onClick = onCameraClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = strings.navCamera,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            BottomShortcutItem(Icons.Rounded.ContentPaste, strings.navPaste, onPasteClick)
            BottomShortcutItem(Icons.Rounded.History, strings.navHistory, onHistoryClick)
        }
    }
}

@Composable
private fun BottomShortcutItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
