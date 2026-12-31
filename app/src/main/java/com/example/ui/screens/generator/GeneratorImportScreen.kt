package com.example.ui.screens.generator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CardPayload
import com.example.data.local.PromptPresetEntity
import com.example.data.local.parseTagsCsv
import com.example.data.parser.AnkiDelimiter
import com.example.data.parser.AnkiTextParser
import com.example.data.parser.ImportFormatKind
import com.example.domain.prompt.GeneratorMode
import com.example.domain.prompt.PromptBuilder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnButton
import com.example.ui.theme.ShadcnButtonVariant
import com.example.ui.theme.ShadcnCard
import com.example.ui.theme.ShadcnChip
import com.example.ui.theme.ShadcnDivider
import com.example.ui.theme.ShadcnSwitchRow
import com.example.ui.theme.ShadcnTextField
import com.example.ui.theme.ShadcnTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GeneratorImportScreen(
    viewModel: GeneratorViewModel,
    preselectedDeckId: Long? = null,
    onImportCompleted: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShadcnTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val openImportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }.getOrNull()
            }
            if (loaded.isNullOrBlank()) {
                viewModel.showMessage(context.getString(R.string.gen_import_file_error))
            } else {
                viewModel.updateImportText(loaded)
            }
        }
    }

    LaunchedEffect(preselectedDeckId) {
        if (preselectedDeckId != null && preselectedDeckId > 0L) {
            viewModel.selectDeckForImport(preselectedDeckId)
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.gen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.foreground
                )

                // Segmented Tabs
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.muted,
                    border = BorderStroke(1.dp, colors.border),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GeneratorTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            Surface(
                                onClick = { viewModel.setTab(tab) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (selected) colors.card else colors.muted,
                                border = if (selected) BorderStroke(1.dp, colors.border) else null,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gen_tab_${tab.name.lowercase()}")
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.foreground else colors.mutedForeground,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            when (state.activeTab) {
                GeneratorTab.CREATE -> CreatePromptTab(
                    state = state,
                    viewModel = viewModel,
                    onSavePresetClick = { showSavePresetDialog = true },
                    onCopyPrompt = {
                        copyTextToClipboard(context, "SwipeAnki Prompt", state.generatedPrompt)
                        viewModel.showMessage(context.getString(R.string.gen_prompt_copied))
                    }
                )

                GeneratorTab.IMPORT -> PasteImportTab(
                    state = state,
                    viewModel = viewModel,
                    onPasteClipboard = {
                        val pasted = readTextFromClipboard(context)
                        if (pasted.isNullOrBlank()) {
                            viewModel.showMessage("Буфер обмена пуст")
                        } else {
                            viewModel.updateImportText(pasted)
                        }
                    },
                    onPickFile = {
                        openImportFileLauncher.launch(
                            arrayOf("text/*", "application/json", "*/*")
                        )
                    },
                    onImportClick = {
                        viewModel.importParsedCards {
                            onImportCompleted()
                        }
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    if (showSavePresetDialog) {
        val defaultTitle = state.presets.find { it.id == state.selectedPresetId }?.title
            ?: "${state.config.targetLanguage.substringBefore(" (")} ${state.config.cefrLevel}"
        SavePresetDialog(
            defaultName = defaultTitle,
            onDismiss = { showSavePresetDialog = false },
            onConfirm = { name ->
                viewModel.saveCurrentAsPreset(name)
                showSavePresetDialog = false
            }
        )
    }

    state.duplicatePresetPrompt?.let { dup ->
        DuplicatePresetDialog(
            prompt = dup,
            currentConfig = state.config,
            onReplace = { viewModel.resolveDuplicatePreset(replaceExisting = true) },
            onSaveNew = { viewModel.resolveDuplicatePreset(replaceExisting = false) },
            onDismiss = viewModel::dismissDuplicatePresetPrompt
        )
    }
}

@Composable
private fun CreatePromptTab(
    state: GeneratorUiState,
    viewModel: GeneratorViewModel,
    onSavePresetClick: () -> Unit,
    onCopyPrompt: () -> Unit
) {
    val colors = ShadcnTheme.colors
    val selectedPreset: PromptPresetEntity? = state.presets.find { it.id == state.selectedPresetId }
    val distribution = state.config.distributeCounts()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mode Selector: Карточки / Тесты / Микс
        item(key = "mode_selector") {
            ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.gen_mode_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.foreground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.muted,
                    border = BorderStroke(1.dp, colors.border),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GeneratorMode.entries.forEach { mode ->
                            val selected = state.config.mode == mode
                            Surface(
                                onClick = { viewModel.updateConfig { it.copy(mode = mode) } },
                                shape = RoundedCornerShape(6.dp),
                                color = if (selected) colors.card else colors.muted,
                                border = if (selected) BorderStroke(1.dp, colors.border) else null,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gen_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.foreground else colors.mutedForeground,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Toggleable pill chips for test types (replaces checkboxes)
                AnimatedVisibility(visible = state.config.mode != GeneratorMode.CARDS) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        Text(
                            text = stringResource(R.string.gen_test_types_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PromptBuilder.availableTestTypes.forEach { testType ->
                                val active = state.config.selectedTestTypes.contains(testType)
                                val assignedCount = distribution[testType] ?: 0
                                val labelText = if (active && assignedCount > 0) {
                                    "${testType.badgeLabel}: $assignedCount"
                                } else {
                                    testType.badgeLabel
                                }
                                TogglePillBadge(
                                    text = labelText,
                                    selected = active,
                                    onClick = { viewModel.toggleTestType(testType) },
                                    modifier = Modifier.testTag("test_type_pill_${testType.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Show FLASHCARD count badge neatly when cards are included
                if (state.config.mode != GeneratorMode.TESTS) {
                    val flashCount = distribution[com.example.data.local.CardType.FLASHCARD] ?: 0
                    if (flashCount > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ShadcnBadge(
                            text = "FLASHCARD: $flashCount",
                            variant = ShadcnBadgeVariant.Secondary
                        )
                    }
                }

                ShadcnDivider(modifier = Modifier.padding(vertical = 10.dp))

                // Total count stepper with ±10, ±1 and quick-select 10 / 20 / 30 / 40 / 50
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.gen_total_count_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.foreground,
                            modifier = Modifier.weight(1f)
                        )
                        ShadcnBadge(
                            text = state.config.totalCount.toString(),
                            variant = ShadcnBadgeVariant.Default
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StepButton(
                            label = "−10",
                            enabled = state.config.totalCount > 2,
                            onClick = {
                                val next = (state.config.totalCount - 10).coerceIn(2, 100)
                                viewModel.updateConfig { it.copy(totalCount = next) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("count_minus_10")
                        )
                        StepButton(
                            label = "−1",
                            enabled = state.config.totalCount > 2,
                            onClick = {
                                val next = (state.config.totalCount - 1).coerceIn(2, 100)
                                viewModel.updateConfig { it.copy(totalCount = next) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("count_minus_1")
                        )
                        StepButton(
                            label = "+1",
                            enabled = state.config.totalCount < 100,
                            onClick = {
                                val next = (state.config.totalCount + 1).coerceIn(2, 100)
                                viewModel.updateConfig { it.copy(totalCount = next) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("count_plus_1")
                        )
                        StepButton(
                            label = "+10",
                            enabled = state.config.totalCount < 100,
                            onClick = {
                                val next = (state.config.totalCount + 10).coerceIn(2, 100)
                                viewModel.updateConfig { it.copy(totalCount = next) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("count_plus_10")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(10, 20, 30, 40, 50).forEach { presetCount ->
                            ShadcnChip(
                                text = presetCount.toString(),
                                selected = state.config.totalCount == presetCount,
                                onClick = { viewModel.updateConfig { it.copy(totalCount = presetCount) } },
                                modifier = Modifier.testTag("quick_count_$presetCount")
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = state.config.includesCloze) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShadcnDivider(modifier = Modifier.padding(top = 10.dp))
                        Text(
                            text = stringResource(R.string.gen_cloze_options),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.foreground
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(2, 3, 4, 5, 6).forEach { optionCount ->
                                ShadcnChip(
                                    text = optionCount.toString(),
                                    selected = state.config.clozeOptionsCount == optionCount,
                                    onClick = {
                                        viewModel.updateConfig { it.copy(clozeOptionsCount = optionCount) }
                                    },
                                    modifier = Modifier.testTag("cloze_options_$optionCount")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Presets library
        item(key = "presets") {
            ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.gen_presets_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedPreset != null && !selectedPreset.isBuiltIn) {
                            IconButton(
                                onClick = { viewModel.deletePreset(selectedPreset) },
                                modifier = Modifier.testTag("delete_preset_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.gen_delete_preset_cd),
                                    tint = colors.destructive,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        ShadcnButton(
                            text = stringResource(R.string.gen_save_preset),
                            onClick = onSavePresetClick,
                            variant = ShadcnButtonVariant.Outline,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("save_preset_button")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.presets.forEach { preset ->
                        ShadcnChip(
                            text = preset.title,
                            selected = preset.id == state.selectedPresetId,
                            onClick = { viewModel.applyPreset(preset) },
                            modifier = Modifier.testTag("preset_chip_${preset.id}")
                        )
                    }
                }
            }
        }

        // Language, Topic & CEFR
        item(key = "params") {
            ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                ShadcnTextField(
                    value = state.config.targetLanguage,
                    onValueChange = { value -> viewModel.updateConfig { it.copy(targetLanguage = value) } },
                    label = stringResource(R.string.gen_target_lang),
                    placeholder = "Английский (English)",
                    modifier = Modifier.testTag("target_lang_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                ShadcnTextField(
                    value = state.config.explanationLanguage,
                    onValueChange = { value -> viewModel.updateConfig { it.copy(explanationLanguage = value) } },
                    label = stringResource(R.string.gen_explanation_lang),
                    placeholder = "Русский",
                    modifier = Modifier.testTag("explanation_lang_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                ShadcnTextField(
                    value = state.config.topic,
                    onValueChange = { value -> viewModel.updateConfig { it.copy(topic = value) } },
                    label = stringResource(R.string.gen_topic),
                    placeholder = "Past Perfect vs Past Simple, фразовые глаголы",
                    singleLine = false,
                    minHeight = 76.dp,
                    maxLines = 4,
                    modifier = Modifier.testTag("topic_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.gen_level),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.foreground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PromptBuilder.cefrLevels.forEach { lvl ->
                        ShadcnChip(
                            text = lvl,
                            selected = state.config.cefrLevel == lvl,
                            onClick = { viewModel.updateConfig { it.copy(cefrLevel = lvl) } },
                            modifier = Modifier.testTag("cefr_chip_$lvl")
                        )
                    }
                }
            }
        }

        // Single primary action: Copy Prompt
        item(key = "copy_action") {
            ShadcnButton(
                text = stringResource(R.string.gen_copy_prompt),
                onClick = onCopyPrompt,
                enabled = state.config.totalCount > 0,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copy_prompt_button")
            )
        }

        // Prompt preview snippet
        item(key = "prompt_preview") {
            ShadcnCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = colors.muted
            ) {
                Text(
                    text = "Предпросмотр промпта",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.generatedPrompt.take(560) + if (state.generatedPrompt.length > 560) "…" else "",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = colors.foreground
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PasteImportTab(
    state: GeneratorUiState,
    viewModel: GeneratorViewModel,
    onPasteClipboard: () -> Unit,
    onPickFile: () -> Unit,
    onImportClick: () -> Unit
) {
    val colors = ShadcnTheme.colors
    val parseResult = state.parseResult
    val showAnkiControls = state.ankiDelimiter != AnkiDelimiter.AUTO ||
        parseResult?.detectedFormat == ImportFormatKind.ANKI ||
        (state.rawImportText.isNotBlank() && !AnkiTextParser.looksLikeJson(state.rawImportText))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "paste_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShadcnButton(
                    text = stringResource(R.string.gen_paste_clipboard),
                    onClick = onPasteClipboard,
                    variant = ShadcnButtonVariant.Outline,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("paste_clipboard_button")
                )
                ShadcnButton(
                    text = stringResource(R.string.gen_import_file_button),
                    onClick = onPickFile,
                    variant = ShadcnButtonVariant.Outline,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("import_file_button")
                )
                if (state.rawImportText.isNotEmpty()) {
                    ShadcnButton(
                        text = "Очистить",
                        onClick = { viewModel.updateImportText("") },
                        variant = ShadcnButtonVariant.Ghost,
                        modifier = Modifier.testTag("clear_import_button")
                    )
                }
            }
        }

        item(key = "json_input") {
            ShadcnTextField(
                value = state.rawImportText,
                onValueChange = viewModel::updateImportText,
                placeholder = stringResource(R.string.gen_import_anki_placeholder),
                singleLine = false,
                minHeight = 160.dp,
                maxLines = 18,
                monospace = true,
                modifier = Modifier.testTag("import_json_input")
            )
        }

        if (showAnkiControls) {
            item(key = "anki_options") {
                ShadcnCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.gen_anki_delimiter_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.foreground
                        )
                        val badgeLabel = when (parseResult?.detectedFormat) {
                            ImportFormatKind.ANKI -> "Anki (${parseResult.detectedDelimiter ?: "?"})"
                            ImportFormatKind.JSON -> "JSON"
                            null -> "Anki"
                        }
                        ShadcnBadge(
                            text = badgeLabel,
                            variant = ShadcnBadgeVariant.Secondary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnkiDelimiter.entries.forEach { delim ->
                            ShadcnChip(
                                text = delim.label,
                                selected = state.ankiDelimiter == delim,
                                onClick = { viewModel.updateAnkiDelimiter(delim) },
                                modifier = Modifier.testTag("anki_delimiter_${delim.name.lowercase()}")
                            )
                        }
                    }
                    if (state.ankiDelimiter == AnkiDelimiter.CUSTOM) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ShadcnTextField(
                            value = state.customDelimiter,
                            onValueChange = viewModel::updateCustomDelimiter,
                            label = stringResource(R.string.gen_anki_custom_delimiter_label),
                            placeholder = stringResource(R.string.gen_anki_custom_delimiter_hint),
                            modifier = Modifier.testTag("anki_custom_delimiter_input")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ShadcnSwitchRow(
                        title = stringResource(R.string.gen_anki_swap_sides_title),
                        checked = state.swapAnkiSides,
                        onCheckedChange = { viewModel.toggleSwapAnkiSides() },
                        testTag = "anki_swap_sides_switch"
                    )
                }
            }
        }

        // Deck Selection + optional tags for import
        item(key = "deck_selector") {
            val previewTags = remember(state.extraImportTags) { state.extraImportTags.parseTagsCsv() }
            ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.gen_select_deck),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.foreground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.decks.forEach { deck ->
                        ShadcnChip(
                            text = deck.name,
                            selected = !state.createNewDeckFromSuggestion && state.selectedDeckId == deck.id,
                            onClick = { viewModel.selectDeckForImport(deck.id) },
                            modifier = Modifier.testTag("import_deck_chip_${deck.id}")
                        )
                    }
                    val suggested = parseResult?.deckSuggestion.orEmpty()
                    val newLabel = if (suggested.isNotBlank()) "+ Новая: $suggested" else "+ Новая колода"
                    ShadcnChip(
                        text = newLabel,
                        selected = state.createNewDeckFromSuggestion || state.decks.isEmpty(),
                        onClick = { viewModel.toggleCreateNewDeck(!state.createNewDeckFromSuggestion) },
                        modifier = Modifier.testTag("import_deck_chip_new")
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                ShadcnTextField(
                    value = state.extraImportTags,
                    onValueChange = viewModel::updateExtraImportTags,
                    label = stringResource(R.string.gen_import_tags_label),
                    placeholder = stringResource(R.string.gen_import_tags_hint),
                    modifier = Modifier.testTag("import_tags_input")
                )
                if (previewTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewTags.forEach { tag ->
                            ShadcnBadge(text = "#$tag", variant = ShadcnBadgeVariant.Secondary)
                        }
                    }
                }
            }
        }

        // Parse Status Summary
        if (parseResult != null) {
            item(key = "parse_summary") {
                val fatal = parseResult.fatalError
                if (fatal != null) {
                    ShadcnCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = colors.destructive.copy(alpha = 0.5f),
                        containerColor = colors.destructiveSoft
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = colors.destructive,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = fatal,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.destructive
                            )
                        }
                    }
                } else {
                    ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.gen_preview_stats,
                                    parseResult.validCards.size,
                                    parseResult.duplicatesInBatchCount
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.foreground,
                                modifier = Modifier.weight(1f)
                            )
                            if (parseResult.hasValidCards) {
                                ShadcnBadge(
                                    text = "OK",
                                    variant = ShadcnBadgeVariant.Success
                                )
                            }
                        }

                        if (parseResult.errors.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.gen_preview_errors_count, parseResult.errors.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.destructive
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            parseResult.errors.take(5).forEach { err ->
                                Text(
                                    text = "• Строка #${err.index}: ${err.reason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.destructive
                                )
                            }
                            if (parseResult.errors.size > 5) {
                                Text(
                                    text = "…и ещё ${parseResult.errors.size - 5}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.destructive
                                )
                            }
                        }

                        if (parseResult.hasValidCards) {
                            Spacer(modifier = Modifier.height(12.dp))
                            ShadcnButton(
                                text = stringResource(R.string.gen_import_button, parseResult.validCards.size),
                                onClick = onImportClick,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.DownloadDone,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("import_cards_button")
                            )
                        }
                    }
                }
            }

            if (parseResult.validCards.isNotEmpty()) {
                itemsIndexed(parseResult.validCards, key = { idx, _ -> "preview_$idx" }) { index, parsed ->
                    val flashContext = (parsed.payload as? CardPayload.Flashcard)?.frontContext.orEmpty()
                    ShadcnCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ShadcnBadge(
                                text = parsed.type.badgeLabel,
                                variant = ShadcnBadgeVariant.Secondary
                            )
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedForeground
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = parsed.previewTitle(),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.foreground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (flashContext.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = flashContext,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedForeground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = parsed.previewSubtitle(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item(key = "bottom_pad") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SavePresetDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = ShadcnTheme.colors
    var title by remember { mutableStateOf(defaultName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        shape = RoundedCornerShape(12.dp),
        title = { Text(stringResource(R.string.gen_save_preset)) },
        text = {
            ShadcnTextField(
                value = title,
                onValueChange = { title = it },
                label = "Название пресета",
                placeholder = "Например: Английский IT B2",
                modifier = Modifier.testTag("preset_name_input")
            )
        },
        confirmButton = {
            ShadcnButton(
                text = "Сохранить",
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_save_preset_button")
            )
        },
        dismissButton = {
            ShadcnButton(
                text = "Отмена",
                onClick = onDismiss,
                variant = ShadcnButtonVariant.Ghost
            )
        }
    )
}

@Composable
private fun DuplicatePresetDialog(
    prompt: DuplicatePresetPrompt,
    currentConfig: com.example.domain.prompt.PromptConfig,
    onReplace: () -> Unit,
    onSaveNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShadcnTheme.colors
    val existing = prompt.existingPreset
    val oldTotal = existing.flashcardCount + existing.swipeBoolCount + existing.clozeCount + existing.wordOrderCount

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        textContentColor = colors.mutedForeground,
        shape = RoundedCornerShape(12.dp),
        title = {
            Text(
                text = stringResource(R.string.gen_duplicate_preset_title, prompt.newTitle),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (existing.isBuiltIn) {
                        stringResource(R.string.gen_duplicate_builtin_body)
                    } else {
                        stringResource(R.string.gen_duplicate_preset_body)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedForeground
                )
                ShadcnCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.muted,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.gen_duplicate_existing_summary,
                            existing.targetLanguage.substringBefore(" ("),
                            existing.cefrLevel,
                            oldTotal
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.foreground
                    )
                    Text(
                        text = stringResource(
                            R.string.gen_duplicate_new_summary,
                            currentConfig.targetLanguage.substringBefore(" ("),
                            currentConfig.cefrLevel,
                            currentConfig.totalCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary
                    )
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!existing.isBuiltIn) {
                    ShadcnButton(
                        text = stringResource(R.string.gen_duplicate_replace_button),
                        onClick = onReplace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("replace_existing_preset_button")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShadcnButton(
                        text = "Отмена",
                        onClick = onDismiss,
                        variant = ShadcnButtonVariant.Ghost,
                        modifier = Modifier.weight(1f)
                    )
                    ShadcnButton(
                        text = stringResource(R.string.gen_duplicate_create_new_button),
                        onClick = onSaveNew,
                        variant = ShadcnButtonVariant.Outline,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_new_duplicate_preset_button")
                    )
                }
            }
        }
    )
}

@Composable
private fun TogglePillBadge(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (selected) colors.primary else colors.card,
            contentColor = if (selected) colors.primaryForeground else colors.mutedForeground,
            border = BorderStroke(1.dp, if (selected) colors.primary else colors.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = if (selected) colors.primaryForeground else colors.mutedForeground,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun StepButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) colors.card else colors.muted,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) colors.foreground else colors.mutedForeground,
                maxLines = 1
            )
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun readTextFromClipboard(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val item = clipboard.primaryClip?.getItemAt(0) ?: return null
    return item.coerceToText(context)?.toString()
}
