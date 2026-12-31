package com.example.ui.screens.decks

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ExcludedCardItem
import com.example.ui.components.BulkActionBar
import com.example.ui.components.BulkMoveDeckDialog
import com.example.ui.components.BulkTagsDialog
import com.example.ui.components.CardEditorDialog
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnChip
import com.example.ui.theme.ShadcnTextField
import com.example.ui.theme.ShadcnTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ExcludedCardsScreen(
    viewModel: ExcludedCardsViewModel,
    onBack: () -> Unit,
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
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingMove by remember { mutableStateOf<ExcludedCardItem?>(null) }
    var pendingDelete by remember { mutableStateOf<ExcludedCardItem?>(null) }
    var showBulkTagsDialog by remember { mutableStateOf(false) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val restoredToastMsg = stringResource(R.string.card_restored_toast)
    val movedToastTemplate = stringResource(R.string.deck_detail_moved_toast)
    val undoLabel = stringResource(R.string.action_undo)

    val visibleIds = remember(state.items) { state.items.map { it.studyCard.entity.id } }
    val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedCardIds }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            if (state.isSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = viewModel::exitSelectionMode,
                        modifier = Modifier.testTag("excluded_exit_selection_button")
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
                        modifier = Modifier.testTag("excluded_select_all_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (allSelected) R.string.bulk_deselect_all else R.string.bulk_select_all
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
                        modifier = Modifier.testTag("excluded_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.deck_detail_back_cd),
                            tint = colors.foreground
                        )
                    }
                    Text(
                        text = stringResource(R.string.excluded_screen_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.enterSelectionMode() },
                        enabled = state.items.isNotEmpty(),
                        modifier = Modifier.testTag("excluded_select_button")
                    ) {
                        Text(
                            text = stringResource(R.string.bulk_select_button),
                            color = if (state.items.isNotEmpty()) colors.primary else colors.mutedForeground
                        )
                    }
                }
            }

            ShadcnTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = stringResource(R.string.excluded_search_placeholder),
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
                            modifier = Modifier.testTag("clear_excluded_search_button")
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
                    .testTag("excluded_search_input")
            )

            if (state.decksWithExcluded.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShadcnChip(
                        text = stringResource(R.string.decks_folder_all),
                        selected = state.selectedDeckId == null,
                        onClick = { viewModel.selectDeckFilter(null) },
                        modifier = Modifier.testTag("excluded_filter_all")
                    )
                    state.decksWithExcluded.forEach { deck ->
                        ShadcnChip(
                            text = deck.name,
                            selected = state.selectedDeckId == deck.id,
                            onClick = { viewModel.selectDeckFilter(deck.id) },
                            modifier = Modifier.testTag("excluded_filter_deck_${deck.id}")
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = null,
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.excluded_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.foreground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.excluded_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground,
                            textAlign = TextAlign.Center
                        )
                    }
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
                    items(state.items, key = { it.studyCard.entity.id }) { item ->
                        val card = item.studyCard
                        val isSelected = card.entity.id in state.selectedCardIds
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
                                .testTag("excluded_item_${card.entity.id}")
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
                                                text = item.deckName,
                                                variant = ShadcnBadgeVariant.Outline,
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Folder,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            )
                                            ShadcnBadge(
                                                text = card.cardType.badgeLabel,
                                                variant = ShadcnBadgeVariant.Secondary
                                            )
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
                                            )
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
                                            modifier = Modifier.testTag("excluded_edit_${card.entity.id}")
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
                                                viewModel.setCardExcluded(card.entity.id, excluded = false)
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = restoredToastMsg,
                                                        actionLabel = undoLabel,
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        viewModel.setCardExcluded(card.entity.id, excluded = true)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("excluded_restore_${card.entity.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Visibility,
                                                contentDescription = stringResource(R.string.card_restore_cd),
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingMove = item },
                                            modifier = Modifier.testTag("excluded_move_${card.entity.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                                                contentDescription = stringResource(R.string.deck_detail_move_cd),
                                                tint = colors.mutedForeground,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingDelete = item },
                                            modifier = Modifier.testTag("excluded_delete_${card.entity.id}")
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
                isExcludedTab = true,
                onTagsClick = { showBulkTagsDialog = true },
                onMoveClick = { showBulkMoveDialog = true },
                onExcludeOrRestoreClick = viewModel::bulkRestoreSelected,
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

    state.editingCard?.let { card ->
        CardEditorDialog(
            studyCard = card,
            onDismiss = viewModel::dismissEditCard,
            onSave = viewModel::saveEditedCard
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
            targetDecks = state.allDecks,
            folders = state.folders,
            onDismiss = { showBulkMoveDialog = false },
            onSelectDeck = { targetDeckId ->
                val targetName = state.allDecks.find { it.id == targetDeckId }?.name.orEmpty()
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
                TextButton(onClick = {
                    viewModel.bulkDeleteSelected()
                    showBulkDeleteConfirm = false
                }) {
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

    pendingMove?.let { item ->
        val otherDecks = state.allDecks.filter { it.id != item.studyCard.entity.deckId }
        BulkMoveDeckDialog(
            selectedCount = 1,
            targetDecks = otherDecks,
            folders = state.folders,
            onDismiss = { pendingMove = null },
            onSelectDeck = { targetDeckId ->
                val targetName = state.allDecks.find { it.id == targetDeckId }?.name.orEmpty()
                viewModel.moveCardToDeck(item.studyCard.entity, targetDeckId)
                pendingMove = null
                if (targetName.isNotEmpty()) {
                    scope.launch {
                        snackbarHostState.showSnackbar(String.format(movedToastTemplate, targetName))
                    }
                }
            }
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.card,
            titleContentColor = colors.foreground,
            textContentColor = colors.mutedForeground,
            title = { Text("Удалить элемент?") },
            text = { Text("«${item.studyCard.summaryTitle()}» будет безвозвратно удалён.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCard(item.studyCard.entity)
                    pendingDelete = null
                }) {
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
