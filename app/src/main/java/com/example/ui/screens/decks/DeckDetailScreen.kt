package com.example.ui.screens.decks

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.AddCard
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.StudyCard
import com.example.data.local.StudyFilter
import com.example.data.local.StudyFocus
import com.example.ui.components.BulkActionBar
import com.example.ui.components.BulkMoveDeckDialog
import com.example.ui.components.BulkTagsDialog
import com.example.ui.components.CardEditorDialog
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnTextField
import com.example.ui.theme.ShadcnTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun DeckDetailScreen(
    viewModel: DeckDetailViewModel,
    onBack: () -> Unit,
    onStartFocusStudy: (deckId: Long, filter: StudyFilter, focus: StudyFocus) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler {
        if (state.isSelectionMode) {
            viewModel.exitSelectionMode()
        } else {
            onBack()
        }
    }

    val colors = ShadcnTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingDelete by remember { mutableStateOf<StudyCard?>(null) }
    var pendingMove by remember { mutableStateOf<StudyCard?>(null) }
    var showEditDeckDialog by remember { mutableStateOf(false) }
    var showBulkTagsDialog by remember { mutableStateOf(false) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var pendingFocusPicker by remember { mutableStateOf<StudyFocus?>(null) }

    val exportSuccessTemplate = stringResource(R.string.deck_detail_export_success)
    val exportErrorMessage = stringResource(R.string.deck_detail_export_error)
    val movedToastTemplate = stringResource(R.string.deck_detail_moved_toast)
    val excludedToastMsg = stringResource(R.string.study_card_excluded_toast)
    val restoredToastMsg = stringResource(R.string.card_restored_toast)
    val undoLabel = stringResource(R.string.action_undo)

    val createJsonDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val jsonContent = viewModel.buildExportJson()
        val exportedCount = state.allCardsForExport.size
        if (jsonContent == null) {
            scope.launch { snackbarHostState.showSnackbar(exportErrorMessage) }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(jsonContent.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("OutputStream is null")
                }.isSuccess
            }
            if (saved) {
                snackbarHostState.showSnackbar(String.format(exportSuccessTemplate, exportedCount))
            } else {
                snackbarHostState.showSnackbar(exportErrorMessage)
            }
        }
    }

    val visibleItems = when (state.activeTab) {
        DeckDetailTab.CARDS -> state.flashcards
        DeckDetailTab.TESTS -> state.tests
        DeckDetailTab.EXCLUDED -> state.excludedCards
    }
    val visibleIds = remember(visibleItems) { visibleItems.map { it.entity.id } }
    val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedCardIds }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Header or Contextual Selection Bar
            if (state.isSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = viewModel::exitSelectionMode,
                        modifier = Modifier.testTag("deck_detail_exit_selection_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.bulk_exit_selection_cd),
                            tint = colors.foreground
                        )
                    }
                    Text(
                        text = stringResource(R.string.bulk_selected_count, state.selectedCardIds.size),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.foreground,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.selectAllVisible(visibleIds) },
                        enabled = visibleIds.isNotEmpty(),
                        modifier = Modifier.testTag("deck_detail_select_all_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (allVisibleSelected) R.string.bulk_deselect_all else R.string.bulk_select_all
                            ),
                            color = colors.primary
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("deck_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.deck_detail_back_cd),
                            tint = colors.foreground
                        )
                    }
                    Text(
                        text = state.deckName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.enterSelectionMode() },
                        enabled = visibleItems.isNotEmpty(),
                        modifier = Modifier.testTag("deck_detail_select_button")
                    ) {
                        Text(
                            text = stringResource(R.string.bulk_select_button),
                            color = if (visibleItems.isNotEmpty()) colors.primary else colors.mutedForeground
                        )
                    }
                    IconButton(
                        onClick = { showEditDeckDialog = true },
                        enabled = state.deck != null,
                        modifier = Modifier.testTag("deck_detail_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.deck_detail_edit_cd),
                            tint = if (state.deck != null) colors.foreground else colors.mutedForeground
                        )
                    }
                    IconButton(
                        onClick = {
                            createJsonDocumentLauncher.launch(viewModel.buildExportFileName())
                        },
                        enabled = state.deck != null,
                        modifier = Modifier.testTag("export_deck_json_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = stringResource(R.string.deck_detail_export_cd),
                            tint = if (state.deck != null) colors.foreground else colors.mutedForeground
                        )
                    }
                    IconButton(
                        onClick = viewModel::openCreateCard,
                        enabled = state.deck != null,
                        modifier = Modifier.testTag("deck_detail_add_card_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddCard,
                            contentDescription = stringResource(R.string.deck_detail_add_card_cd),
                            tint = if (state.deck != null) colors.foreground else colors.mutedForeground
                        )
                    }
                }
            }

            // Segmented Tabs (Cards | Tests | Excluded)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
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
                    val tabs = listOf(
                        DeckDetailTab.CARDS to stringResource(R.string.deck_detail_tab_cards, state.flashcards.size),
                        DeckDetailTab.TESTS to stringResource(R.string.deck_detail_tab_tests, state.tests.size),
                        DeckDetailTab.EXCLUDED to stringResource(R.string.deck_detail_tab_excluded, state.excludedCards.size)
                    )
                    tabs.forEach { (tab, label) ->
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
                                .testTag("deck_detail_tab_${tab.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) colors.foreground else colors.mutedForeground,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            ShadcnTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = stringResource(R.string.deck_detail_search_placeholder),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (state.searchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { viewModel.setSearchQuery("") },
                            modifier = Modifier.testTag("clear_deck_detail_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.search_clear_cd),
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("deck_detail_search_input")
            )

            // Focus Modes (New Only / Frequently Forgotten)
            AnimatedVisibility(visible = !state.isSelectionMode && state.activeTab != DeckDetailTab.EXCLUDED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusActionPill(
                        icon = Icons.Outlined.AutoAwesome,
                        label = stringResource(R.string.focus_new_only, state.newTotalCount),
                        enabled = state.newTotalCount > 0,
                        isWarning = false,
                        onClick = { pendingFocusPicker = StudyFocus.NEW_ONLY },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("focus_new_only_button")
                    )
                    FocusActionPill(
                        icon = Icons.Outlined.Psychology,
                        label = stringResource(R.string.focus_hard_only, state.hardTotalCount),
                        enabled = state.hardTotalCount > 0,
                        isWarning = state.hardTotalCount > 0,
                        onClick = { pendingFocusPicker = StudyFocus.HARD_ONLY },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("focus_hard_only_button")
                    )
                }
            }

            if (state.isSelectionMode || state.activeTab == DeckDetailTab.EXCLUDED) {
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (state.activeTab) {
                            DeckDetailTab.CARDS -> stringResource(R.string.deck_detail_empty_cards)
                            DeckDetailTab.TESTS -> stringResource(R.string.deck_detail_empty_tests)
                            DeckDetailTab.EXCLUDED -> stringResource(R.string.deck_detail_empty_excluded)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 2.dp,
                        bottom = if (state.isSelectionMode) 96.dp else 20.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleItems, key = { it.entity.id }) { card ->
                        val isSelected = card.entity.id in state.selectedCardIds
                        val isExcludedTab = state.activeTab == DeckDetailTab.EXCLUDED
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) colors.muted else colors.card,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) colors.primary else colors.border
                            ),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (state.isSelectionMode) {
                                            viewModel.toggleCardSelection(card.entity.id)
                                        } else {
                                            viewModel.openEditCard(card)
                                        }
                                    },
                                    onLongClick = {
                                        if (!state.isSelectionMode) {
                                            viewModel.enterSelectionMode(card.entity.id)
                                        } else {
                                            viewModel.toggleCardSelection(card.entity.id)
                                        }
                                    }
                                )
                                .testTag("deck_item_${card.entity.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            ShadcnBadge(
                                                text = card.cardType.badgeLabel,
                                                variant = ShadcnBadgeVariant.Secondary
                                            )
                                            if (card.entity.repetitions >= 1) {
                                                ShadcnBadge(
                                                    text = "${card.entity.intervalDays} дн.",
                                                    variant = ShadcnBadgeVariant.Success
                                                )
                                            }
                                            if (card.entity.wrongCount > 0 || card.entity.lapses > 0) {
                                                val errCount = maxOf(card.entity.wrongCount, card.entity.lapses)
                                                ShadcnBadge(
                                                    text = stringResource(R.string.card_wrong_count_badge, errCount),
                                                    variant = ShadcnBadgeVariant.Warning
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = card.summaryTitle(),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = colors.foreground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = card.summarySubtitle(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mutedForeground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (card.tags.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = card.tags.take(4).joinToString(" ") { "#$it" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.mutedForeground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (state.isSelectionMode) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { viewModel.toggleCardSelection(card.entity.id) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = colors.primary,
                                                uncheckedColor = colors.mutedForeground
                                            ),
                                            modifier = Modifier.testTag("select_card_checkbox_${card.entity.id}")
                                        )
                                    }
                                }

                                if (!state.isSelectionMode) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { viewModel.openEditCard(card) },
                                            modifier = Modifier.testTag("edit_card_${card.entity.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = stringResource(R.string.study_edit_card_cd),
                                                tint = colors.mutedForeground,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val targetExcluded = !isExcludedTab
                                                viewModel.setCardExcluded(card.entity.id, targetExcluded)
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = if (targetExcluded) excludedToastMsg else restoredToastMsg,
                                                        actionLabel = undoLabel,
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        viewModel.setCardExcluded(card.entity.id, !targetExcluded)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("exclude_restore_card_${card.entity.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isExcludedTab) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                                contentDescription = stringResource(
                                                    if (isExcludedTab) R.string.card_restore_cd else R.string.study_exclude_card_cd
                                                ),
                                                tint = if (isExcludedTab) colors.primary else colors.mutedForeground,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingMove = card },
                                            modifier = Modifier.testTag("move_card_${card.entity.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                                                contentDescription = stringResource(R.string.deck_detail_move_cd),
                                                tint = colors.mutedForeground,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingDelete = card },
                                            modifier = Modifier.testTag("delete_card_${card.entity.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.deck_detail_delete_cd),
                                                tint = colors.mutedForeground,
                                                modifier = Modifier.size(18.dp)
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

        AnimatedVisibility(
            visible = state.isSelectionMode,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            BulkActionBar(
                selectedCount = state.selectedCardIds.size,
                isExcludedTab = state.activeTab == DeckDetailTab.EXCLUDED,
                onTagsClick = { showBulkTagsDialog = true },
                onMoveClick = { showBulkMoveDialog = true },
                onExcludeOrRestoreClick = {
                    viewModel.bulkSetExcluded(excluded = state.activeTab != DeckDetailTab.EXCLUDED)
                },
                onDeleteClick = { showBulkDeleteConfirm = true }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (state.isSelectionMode) 80.dp else 16.dp, start = 16.dp, end = 16.dp)
        )
    }

    pendingFocusPicker?.let { focus ->
        val deck = state.deck
        if (deck != null) {
            ModalBottomSheet(
                onDismissRequest = { pendingFocusPicker = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.card,
                contentColor = colors.foreground
            ) {
                FocusStudyModeSheet(
                    deckName = state.deckName,
                    focus = focus,
                    flashcardCount = if (focus == StudyFocus.NEW_ONLY) state.newFlashcardsCount else state.hardFlashcardsCount,
                    testCount = if (focus == StudyFocus.NEW_ONLY) state.newTestsCount else state.hardTestsCount,
                    totalFocusCount = if (focus == StudyFocus.NEW_ONLY) state.newTotalCount else state.hardTotalCount,
                    listeningAvailable = state.totalActiveCount >= 2 && (if (focus == StudyFocus.NEW_ONLY) state.newTotalCount else state.hardTotalCount) > 0,
                    onSelectFilter = { filter ->
                        pendingFocusPicker = null
                        onStartFocusStudy(deck.id, filter, focus)
                    }
                )
            }
        }
    }

    state.editingCard?.let { card ->
        CardEditorDialog(
            studyCard = card,
            onDismiss = viewModel::dismissEditCard,
            onSave = viewModel::saveEditedCard
        )
    }

    if (state.isCreatingCard) {
        CardEditorDialog(
            studyCard = null,
            onDismiss = viewModel::dismissCreateCard,
            onSave = viewModel::createCard
        )
    }

    if (showBulkTagsDialog) {
        BulkTagsDialog(
            selectedCount = state.selectedCardIds.size,
            onDismiss = { showBulkTagsDialog = false },
            onApply = { tags, action ->
                viewModel.bulkUpdateTags(tags, action)
                showBulkTagsDialog = false
            }
        )
    }

    if (showBulkMoveDialog) {
        BulkMoveDeckDialog(
            selectedCount = state.selectedCardIds.size,
            targetDecks = state.otherDecks,
            folders = state.folders,
            onDismiss = { showBulkMoveDialog = false },
            onSelectDeck = { targetDeckId ->
                val targetName = state.otherDecks.find { it.id == targetDeckId }?.name.orEmpty()
                viewModel.bulkMoveToDeck(targetDeckId)
                showBulkMoveDialog = false
                if (targetName.isNotEmpty()) {
                    scope.launch {
                        snackbarHostState.showSnackbar(String.format(movedToastTemplate, targetName))
                    }
                }
            }
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = colors.card,
            titleContentColor = colors.foreground,
            textContentColor = colors.mutedForeground,
            title = { Text(stringResource(R.string.bulk_delete_title, state.selectedCardIds.size)) },
            text = { Text(stringResource(R.string.bulk_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.bulkDeleteSelected()
                        showBulkDeleteConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_bulk_delete_button")
                ) {
                    Text("Удалить", color = colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text("Отмена", color = colors.foreground)
                }
            }
        )
    }

    pendingMove?.let { card ->
        BulkMoveDeckDialog(
            selectedCount = 1,
            targetDecks = state.otherDecks,
            folders = state.folders,
            onDismiss = { pendingMove = null },
            onSelectDeck = { targetDeckId ->
                val targetName = state.otherDecks.find { it.id == targetDeckId }?.name.orEmpty()
                viewModel.moveCardToDeck(card.entity, targetDeckId)
                pendingMove = null
                if (targetName.isNotEmpty()) {
                    scope.launch {
                        snackbarHostState.showSnackbar(String.format(movedToastTemplate, targetName))
                    }
                }
            }
        )
    }

    if (showEditDeckDialog) {
        state.deck?.let { deck ->
            DeckEditorDialog(
                title = stringResource(R.string.decks_edit_deck_title),
                confirmText = "Сохранить",
                folders = state.folders,
                initialDeck = deck,
                onDismiss = { showEditDeckDialog = false },
                onConfirm = { name, langCode, tags, folderId ->
                    viewModel.updateDeck(deck, name, langCode, tags, folderId)
                    showEditDeckDialog = false
                }
            )
        }
    }

    pendingDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.card,
            titleContentColor = colors.foreground,
            textContentColor = colors.mutedForeground,
            title = { Text("Удалить элемент?") },
            text = { Text("«${card.summaryTitle()}» будет безвозвратно удалён из колоды.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCard(card.entity)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_card_button")
                ) {
                    Text("Удалить", color = colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Отмена", color = colors.foreground)
                }
            }
        )
    }
}

@Composable
private fun FocusActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    isWarning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    val bg = when {
        !enabled -> colors.muted
        isWarning -> colors.warningSoft
        else -> colors.card
    }
    val border = when {
        !enabled -> colors.border
        isWarning -> colors.warning.copy(alpha = 0.5f)
        else -> colors.border
    }
    val fg = when {
        !enabled -> colors.mutedForeground
        isWarning -> colors.warning
        else -> colors.foreground
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FocusStudyModeSheet(
    deckName: String,
    focus: StudyFocus,
    flashcardCount: Int,
    testCount: Int,
    totalFocusCount: Int,
    listeningAvailable: Boolean,
    onSelectFilter: (StudyFilter) -> Unit
) {
    val colors = ShadcnTheme.colors
    val options = listOf(
        Triple(StudyFilter.MIXED, totalFocusCount, stringResource(R.string.focus_mode_mixed_desc)),
        Triple(StudyFilter.FLASHCARDS, flashcardCount, stringResource(R.string.focus_mode_cards_desc)),
        Triple(StudyFilter.TESTS_ALL, testCount, stringResource(R.string.focus_mode_tests_desc)),
        Triple(
            StudyFilter.LISTENING_MC,
            if (listeningAvailable) totalFocusCount else 0,
            stringResource(R.string.focus_mode_listen_mc_desc)
        ),
        Triple(
            StudyFilter.LISTENING_ORDER,
            if (listeningAvailable) totalFocusCount else 0,
            stringResource(R.string.focus_mode_listen_order_desc)
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = focus.label,
            style = MaterialTheme.typography.titleLarge,
            color = colors.foreground
        )
        Text(
            text = stringResource(R.string.decks_test_picker_subtitle, deckName),
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedForeground
        )

        options.forEach { (filter, count, desc) ->
            val enabled = count > 0
            Surface(
                onClick = { if (enabled) onSelectFilter(filter) },
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                color = if (enabled) colors.card else colors.muted,
                border = BorderStroke(1.dp, colors.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("focus_mode_${filter.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (enabled) colors.foreground else colors.mutedForeground
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground
                        )
                    }
                    ShadcnBadge(
                        text = count.toString(),
                        variant = if (enabled) ShadcnBadgeVariant.Default else ShadcnBadgeVariant.Outline
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
