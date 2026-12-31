package com.example.ui.screens.decks

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.R
import com.example.data.local.DeckEntity
import com.example.data.local.DeckWithStats
import com.example.data.local.FolderEntity
import com.example.data.local.StudyFilter
import com.example.domain.srs.DailyQuestItem
import com.example.ui.screens.stats.shopItemIcon
import com.example.ui.theme.ActivityHeatmap
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnButton
import com.example.ui.theme.ShadcnButtonVariant
import com.example.ui.theme.ShadcnCard
import com.example.ui.theme.ShadcnChip
import com.example.ui.theme.ShadcnDivider
import com.example.ui.theme.ShadcnProgressBar
import com.example.ui.theme.ShadcnTextField
import com.example.ui.theme.ShadcnTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DecksScreen(
    viewModel: DecksViewModel,
    onStartStudy: (deckId: Long, tagFilter: String?, studyFilter: StudyFilter, practiceAll: Boolean) -> Unit,
    onOpenDeckDetail: (deckId: Long) -> Unit,
    onOpenExcludedCards: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShadcnTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var deckPendingEdit by remember { mutableStateOf<DeckEntity?>(null) }
    var deckPendingDelete by remember { mutableStateOf<DeckEntity?>(null) }
    var deckPendingExport by remember { mutableStateOf<DeckEntity?>(null) }
    var testPickerDeck by remember { mutableStateOf<DeckWithStats?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var folderPendingEdit by remember { mutableStateOf<FolderEntity?>(null) }
    var folderPendingDelete by remember { mutableStateOf<FolderEntity?>(null) }

    val exportSuccessTemplate = stringResource(R.string.deck_detail_export_success)
    val exportErrorMessage = stringResource(R.string.deck_detail_export_error)

    val createJsonDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val targetDeck = deckPendingExport
        deckPendingExport = null
        if (uri == null || targetDeck == null) return@rememberLauncherForActivityResult
        scope.launch {
            val exported = viewModel.exportDeckJson(targetDeck.id)
            if (exported == null) {
                snackbarHostState.showSnackbar(exportErrorMessage)
                return@launch
            }
            val (jsonContent, exportedCount) = exported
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

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("decks_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.decks_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.foreground
                        )
                        AnimatedVisibility(visible = state.gamificationEnabled) {
                            Column {
                                Spacer(modifier = Modifier.height(4.dp))
                                ShadcnBadge(
                                    text = "Lvl ${state.gamificationProgress.level} • ${state.totalXp} XP",
                                    variant = ShadcnBadgeVariant.Outline
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.gamificationEnabled) {
                            val openShopLabel = stringResource(R.string.shop_open_cd)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = openShopLabel,
                                        onClick = onOpenShop
                                    )
                                    .testTag("open_shop_coins_badge"),
                                contentAlignment = Alignment.Center
                            ) {
                                ShadcnBadge(
                                    text = "${state.coins}",
                                    variant = ShadcnBadgeVariant.Warning,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.MonetizationOn,
                                            contentDescription = openShopLabel,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                )
                            }
                        }
                        ShadcnBadge(
                            text = "${state.streakDays}",
                            variant = if (state.streakDays > 0) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Secondary,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.LocalFireDepartment,
                                    contentDescription = stringResource(R.string.decks_streak_cd),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                        IconButton(
                            onClick = onOpenExcludedCards,
                            modifier = Modifier.testTag("open_excluded_cards_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = stringResource(R.string.excluded_screen_title),
                                tint = if (state.excludedCardsCount > 0) colors.primary else colors.mutedForeground,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.decks_settings_cd),
                                tint = colors.foreground,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            if (state.streakFreezeSavedMessage) {
                item(key = "streak_freeze_notice") {
                    ShadcnCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = colors.primary.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.streak_freeze_saved_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.foreground,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.dismissStreakFreezeNotice() }) {
                                Text("ОК", color = colors.primary)
                            }
                        }
                    }
                }
            }

            // Global Search Bar
            item(key = "search_bar") {
                ShadcnTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = stringResource(R.string.decks_search_placeholder),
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
                                modifier = Modifier.testTag("clear_decks_search_button")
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
                    modifier = Modifier.testTag("decks_search_input")
                )
            }

            if (state.excludedCardsCount > 0) {
                item(key = "excluded_banner") {
                    ShadcnCard(
                        onClick = onOpenExcludedCards,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("excluded_cards_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.decks_excluded_banner_title, state.excludedCardsCount),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.foreground
                                    )
                                    Text(
                                        text = stringResource(R.string.decks_excluded_banner_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedForeground
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.mutedForeground
                            )
                        }
                    }
                }
            }

            // Collapsible Activity Heatmap Card (24 weeks scaled to 100% width)
            item(key = "heatmap") {
                ShadcnCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("heatmap_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleHeatmapCollapsed() }
                            .testTag("heatmap_collapse_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Активность (24 недели)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.foreground
                            )
                            if (state.heatmapCollapsed) {
                                Text(
                                    text = stringResource(
                                        R.string.decks_today_progress,
                                        state.todayReviewed,
                                        state.dailyGoal
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedForeground
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ShadcnBadge(
                                text = "${state.todayReviewed}/${state.dailyGoal}",
                                variant = if (state.todayReviewed >= state.dailyGoal && state.dailyGoal > 0) {
                                    ShadcnBadgeVariant.Success
                                } else {
                                    ShadcnBadgeVariant.Secondary
                                }
                            )
                            IconButton(
                                onClick = { viewModel.toggleHeatmapCollapsed() },
                                modifier = Modifier.testTag("heatmap_collapse_toggle")
                            ) {
                                Icon(
                                    imageVector = if (state.heatmapCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                                    contentDescription = stringResource(
                                        if (state.heatmapCollapsed) R.string.decks_expand_cd else R.string.decks_collapse_cd
                                    ),
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = !state.heatmapCollapsed) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            ActivityHeatmap(
                                dailyCounts = state.heatmapDays,
                                fillWidth = true
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val progress = if (state.dailyGoal > 0) {
                                state.todayReviewed.toFloat() / state.dailyGoal.toFloat()
                            } else 0f
                            Text(
                                text = stringResource(R.string.decks_today_progress, state.todayReviewed, state.dailyGoal),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ShadcnProgressBar(
                                progress = progress,
                                indicatorColor = if (progress >= 1f) colors.success else colors.primary
                            )

                            AnimatedVisibility(visible = state.gamificationEnabled) {
                                Column {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    ShadcnDivider()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Уровень ${state.gamificationProgress.level}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = colors.foreground
                                        )
                                        Text(
                                            text = "${state.gamificationProgress.xpInCurrentLevel} / ${state.gamificationProgress.xpForNextLevel} XP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.mutedForeground
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    ShadcnProgressBar(
                                        progress = state.gamificationProgress.progressFraction,
                                        indicatorColor = colors.success,
                                        height = 5.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Daily Quests Card (only visible when Gamification is ON)
            if (state.gamificationEnabled && state.dailyQuests.isNotEmpty()) {
                item(key = "daily_quests") {
                    DailyQuestsCard(
                        quests = state.dailyQuests,
                        collapsed = state.questsCollapsed,
                        onToggleCollapsed = { viewModel.toggleQuestsCollapsed() }
                    )
                }
            }

            // Folders Filter & Management Row
            item(key = "folders") {
                val activeFolder = (state.selectedFolderFilter as? FolderFilter.Specific)?.let { filter ->
                    state.folders.find { it.id == filter.folderId }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.decks_folders_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.mutedForeground
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activeFolder != null) {
                                IconButton(
                                    onClick = { folderPendingEdit = activeFolder },
                                    modifier = Modifier.testTag("edit_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.decks_folder_edit_cd),
                                        tint = colors.mutedForeground,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { folderPendingDelete = activeFolder },
                                    modifier = Modifier.testTag("delete_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Удалить папку ${activeFolder.name}",
                                        tint = colors.mutedForeground,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            ShadcnButton(
                                text = stringResource(R.string.decks_folder_new),
                                onClick = { showCreateFolderDialog = true },
                                variant = ShadcnButtonVariant.Ghost,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.CreateNewFolder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("create_folder_button")
                            )
                        }
                    }
                    if (state.folders.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShadcnChip(
                                text = stringResource(R.string.decks_folder_all),
                                selected = state.selectedFolderFilter == FolderFilter.All,
                                onClick = { viewModel.selectFolder(FolderFilter.All) },
                                modifier = Modifier.testTag("folder_chip_all")
                            )
                            state.folders.forEach { folder ->
                                ShadcnChip(
                                    text = folder.name,
                                    selected = state.selectedFolderFilter == FolderFilter.Specific(folder.id),
                                    onClick = { viewModel.selectFolder(FolderFilter.Specific(folder.id)) },
                                    modifier = Modifier.testTag("folder_chip_${folder.id}")
                                )
                            }
                            if (state.hasUnfolderedDecks) {
                                ShadcnChip(
                                    text = stringResource(R.string.decks_folder_none),
                                    selected = state.selectedFolderFilter == FolderFilter.Unfoldered,
                                    onClick = { viewModel.selectFolder(FolderFilter.Unfoldered) },
                                    modifier = Modifier.testTag("folder_chip_none")
                                )
                            }
                        }
                    }
                }
            }

            // Tag Filter Row
            if (state.allTags.isNotEmpty()) {
                item(key = "tags") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.decks_tags_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                            modifier = Modifier.padding(start = 2.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShadcnChip(
                                text = stringResource(R.string.decks_tag_all),
                                selected = state.selectedTag == null,
                                onClick = { viewModel.selectTag(null) },
                                modifier = Modifier.testTag("tag_chip_all")
                            )
                            state.allTags.forEach { tag ->
                                ShadcnChip(
                                    text = "#$tag",
                                    selected = state.selectedTag == tag,
                                    onClick = { viewModel.selectTag(tag) },
                                    modifier = Modifier.testTag("tag_chip_$tag")
                                )
                            }
                        }
                    }
                }
            }

            // Section header + Create deck button
            item(key = "decks_section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Колоды (${state.decks.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.foreground
                    )
                    ShadcnButton(
                        text = stringResource(R.string.decks_new_deck),
                        onClick = { showCreateDialog = true },
                        variant = ShadcnButtonVariant.Outline,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("create_deck_button")
                    )
                }
            }

            // Decks list or Empty state
            if (state.decks.isEmpty()) {
                item(key = "empty") {
                    ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Style,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(R.string.decks_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.foreground
                            )
                            Text(
                                text = stringResource(R.string.decks_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground
                            )
                        }
                    }
                }
            } else {
                items(state.decks, key = { it.deck.id }) { deckWithStats ->
                    val folderName = deckWithStats.deck.folderId?.let { fId ->
                        state.folders.find { it.id == fId }?.name
                    }
                    DeckCardItem(
                        item = deckWithStats,
                        folderName = if (state.selectedFolderFilter == FolderFilter.All) folderName else null,
                        selectedTag = state.selectedTag,
                        cardMatchCount = state.cardMatchCounts[deckWithStats.deck.id] ?: 0,
                        onOpenDetail = { onOpenDeckDetail(deckWithStats.deck.id) },
                        onEditClick = { deckPendingEdit = deckWithStats.deck },
                        onExportClick = {
                            deckPendingExport = deckWithStats.deck
                            createJsonDocumentLauncher.launch(
                                viewModel.buildExportFileName(deckWithStats.deck.name)
                            )
                        },
                        onStudyCards = {
                            val practiceAll = deckWithStats.dueFlashcardCount == 0 && deckWithStats.flashcardCount > 0
                            onStartStudy(deckWithStats.deck.id, state.selectedTag, StudyFilter.FLASHCARDS, practiceAll)
                        },
                        onOpenTestPicker = { testPickerDeck = deckWithStats },
                        onDeleteClick = { deckPendingDelete = deckWithStats.deck }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )

        if (state.gamificationEnabled && state.ownedTrophyIds.isNotEmpty()) {
            FloatingTrophiesOverlay(
                trophyIds = state.ownedTrophyIds,
                containerWidth = screenWidth,
                containerHeight = screenHeight
            )
        }
    }

    // Test Mode Bottom Sheet
    testPickerDeck?.let { deckItem ->
        ModalBottomSheet(
            onDismissRequest = { testPickerDeck = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card,
            contentColor = colors.foreground
        ) {
            TestModePickerSheet(
                item = deckItem,
                onSelectFilter = { filter ->
                    testPickerDeck = null
                    val practiceAll = when (filter) {
                        StudyFilter.TESTS_ALL -> deckItem.dueTestCount == 0 && deckItem.testCount > 0
                        StudyFilter.MIXED -> deckItem.dueCards == 0 && deckItem.totalCards > 0
                        else -> true
                    }
                    onStartStudy(deckItem.deck.id, state.selectedTag, filter, practiceAll)
                }
            )
        }
    }

    if (showCreateDialog) {
        val defaultFolder = (state.selectedFolderFilter as? FolderFilter.Specific)?.folderId
        DeckEditorDialog(
            title = stringResource(R.string.decks_new_deck),
            confirmText = "Создать",
            folders = state.folders,
            defaultFolderId = defaultFolder,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, langCode, tags, folderId ->
                viewModel.createDeck(name, langCode, tags, folderId)
                showCreateDialog = false
            }
        )
    }

    deckPendingEdit?.let { deck ->
        DeckEditorDialog(
            title = stringResource(R.string.decks_edit_deck_title),
            confirmText = "Сохранить",
            folders = state.folders,
            initialDeck = deck,
            onDismiss = { deckPendingEdit = null },
            onConfirm = { name, langCode, tags, folderId ->
                viewModel.updateDeck(deck, name, langCode, tags, folderId)
                deckPendingEdit = null
            }
        )
    }

    if (showCreateFolderDialog) {
        FolderNameDialog(
            title = stringResource(R.string.decks_folder_create_title),
            initialName = "",
            confirmText = "Создать",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                viewModel.createFolder(name)
                showCreateFolderDialog = false
            }
        )
    }

    folderPendingEdit?.let { folder ->
        FolderNameDialog(
            title = stringResource(R.string.decks_folder_rename_title),
            initialName = folder.name,
            confirmText = "Сохранить",
            onDismiss = { folderPendingEdit = null },
            onConfirm = { newName ->
                viewModel.renameFolder(folder, newName)
                folderPendingEdit = null
            }
        )
    }

    folderPendingDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderPendingDelete = null },
            containerColor = colors.card,
            titleContentColor = colors.foreground,
            textContentColor = colors.mutedForeground,
            title = { Text(stringResource(R.string.decks_folder_delete_title)) },
            text = { Text(stringResource(R.string.decks_folder_delete_body, folder.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteFolder(folder)
                        folderPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_folder_button")
                ) {
                    Text("Удалить", color = colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { folderPendingDelete = null }) {
                    Text("Отмена", color = colors.foreground)
                }
            }
        )
    }

    deckPendingDelete?.let { deck ->
        AlertDialog(
            onDismissRequest = { deckPendingDelete = null },
            containerColor = colors.card,
            titleContentColor = colors.foreground,
            textContentColor = colors.mutedForeground,
            title = { Text("Удалить колоду?") },
            text = { Text("Колода «${deck.name}» и все её карточки и тесты будут удалены с устройства.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDeck(deck)
                        deckPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_deck_button")
                ) {
                    Text("Удалить", color = colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { deckPendingDelete = null }) {
                    Text("Отмена", color = colors.foreground)
                }
            }
        )
    }
}

@Composable
private fun DailyQuestsCard(
    quests: List<DailyQuestItem>,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit
) {
    val colors = ShadcnTheme.colors
    val doneCount = quests.count { it.completed }
    ShadcnCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_quests_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleCollapsed)
                .testTag("daily_quests_header"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.decks_quests_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShadcnBadge(
                    text = "$doneCount / ${quests.size}",
                    variant = if (doneCount == quests.size) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Secondary
                )
                IconButton(
                    onClick = onToggleCollapsed,
                    modifier = Modifier.testTag("daily_quests_collapse_toggle")
                ) {
                    Icon(
                        imageVector = if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                        contentDescription = stringResource(
                            if (collapsed) R.string.decks_expand_cd else R.string.decks_collapse_cd
                        ),
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        AnimatedVisibility(visible = !collapsed) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                quests.forEach { quest ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (quest.completed) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.success,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = quest.title,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (quest.completed) colors.success else colors.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (quest.completed) "Готово" else "${quest.progress}/${quest.target} • +${quest.rewardXp} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (quest.completed) colors.success else colors.mutedForeground
                            )
                        }
                        ShadcnProgressBar(
                            progress = quest.fraction,
                            indicatorColor = if (quest.completed) colors.success else colors.primary,
                            height = 5.dp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeckCardItem(
    item: DeckWithStats,
    folderName: String?,
    selectedTag: String?,
    cardMatchCount: Int = 0,
    onOpenDetail: () -> Unit,
    onEditClick: () -> Unit,
    onExportClick: () -> Unit,
    onStudyCards: () -> Unit,
    onOpenTestPicker: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val colors = ShadcnTheme.colors
    val hasDue = item.dueCards > 0
    var menuExpanded by remember { mutableStateOf(false) }

    ShadcnCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deck_card_${item.deck.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenDetail)
                .testTag("open_deck_detail_${item.deck.id}"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.deck.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.foreground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!folderName.isNullOrBlank()) {
                        ShadcnBadge(
                            text = folderName,
                            variant = ShadcnBadgeVariant.Outline,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = buildString {
                        append(
                            stringResource(
                                R.string.decks_unified_summary,
                                item.flashcardCount,
                                item.testCount,
                                item.newCardsCount,
                                item.hardCardsCount
                            )
                        )
                        if (item.excludedCardsCount > 0) {
                            append(" • ")
                            append(stringResource(R.string.decks_stat_excluded, item.excludedCardsCount))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedForeground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ShadcnBadge(
                    text = if (hasDue) {
                        stringResource(R.string.decks_due_count, item.dueCards)
                    } else {
                        stringResource(R.string.decks_all_done)
                    },
                    variant = if (hasDue) ShadcnBadgeVariant.Secondary else ShadcnBadgeVariant.Success
                )
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("deck_menu_${item.deck.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.deck_menu_cd, item.deck.name),
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colors.card
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.deck_menu_open_list),
                                    color = colors.foreground
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ListAlt,
                                    contentDescription = null,
                                    tint = colors.foreground
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenDetail()
                            },
                            modifier = Modifier.testTag("deck_menu_open_list_${item.deck.id}")
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.deck_menu_edit),
                                    color = colors.foreground
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = colors.foreground
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onEditClick()
                            },
                            modifier = Modifier.testTag("deck_menu_edit_${item.deck.id}")
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.deck_menu_export_json),
                                    color = colors.foreground
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.FileDownload,
                                    contentDescription = null,
                                    tint = colors.foreground
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onExportClick()
                            },
                            modifier = Modifier.testTag("deck_menu_export_${item.deck.id}")
                        )
                        HorizontalDivider(color = colors.border)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.deck_menu_delete),
                                    color = colors.destructive
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.destructive
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            },
                            modifier = Modifier.testTag("deck_menu_delete_${item.deck.id}")
                        )
                    }
                }
            }
        }

        if (item.tags.isNotEmpty()) {
            AutoScrollTagStrip(
                tags = item.tags,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .testTag("deck_tags_strip_${item.deck.id}")
            )
        }

        if (selectedTag != null || cardMatchCount > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (selectedTag != null) {
                    ShadcnBadge(
                        text = "Фильтр: #$selectedTag",
                        variant = ShadcnBadgeVariant.Outline
                    )
                }
                if (cardMatchCount > 0) {
                    ShadcnBadge(
                        text = stringResource(R.string.decks_card_match_badge, cardMatchCount),
                        variant = ShadcnBadgeVariant.Success
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShadcnButton(
                text = stringResource(R.string.decks_mode_cards, item.flashcardCount),
                onClick = onStudyCards,
                enabled = item.flashcardCount > 0,
                variant = ShadcnButtonVariant.Primary,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Style,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("study_cards_${item.deck.id}")
            )
            ShadcnButton(
                text = stringResource(R.string.decks_mode_tests, item.testCount),
                onClick = onOpenTestPicker,
                enabled = item.totalCards > 0,
                variant = ShadcnButtonVariant.Outline,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Quiz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("study_tests_${item.deck.id}")
            )
        }
    }
}

@Composable
private fun TestModePickerSheet(
    item: DeckWithStats,
    onSelectFilter: (StudyFilter) -> Unit
) {
    val colors = ShadcnTheme.colors
    val listeningMcAvailable = if (item.totalCards >= 2) item.totalCards else item.listeningMcCount
    val listeningOrderAvailable = if (item.totalCards >= 2) item.totalCards else item.listeningOrderCount
    val options = listOf(
        Triple(StudyFilter.TESTS_ALL, item.testCount, "Все типы тестов"),
        Triple(StudyFilter.LISTENING_MC, listeningMcAvailable, "Аудио + выбор из вариантов"),
        Triple(StudyFilter.LISTENING_ORDER, listeningOrderAvailable, "Сборка фразы на слух с ловушками"),
        Triple(StudyFilter.SWIPE_BOOL, item.swipeBoolCount, "Верно / Ошибка"),
        Triple(StudyFilter.CLOZE_MC, item.clozeCount, "Пропуски (Cloze)"),
        Triple(StudyFilter.WORD_ORDER, item.wordOrderCount, "Сборка фразы"),
        Triple(StudyFilter.MIXED, item.totalCards, "Карточки + Тесты")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.decks_test_picker_title),
            style = MaterialTheme.typography.titleLarge,
            color = colors.foreground
        )
        Text(
            text = stringResource(R.string.decks_test_picker_subtitle, item.deck.name),
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedForeground
        )
        Spacer(modifier = Modifier.height(6.dp))
        options.forEach { (filter, count, subtitle) ->
            Surface(
                onClick = { onSelectFilter(filter) },
                enabled = count > 0,
                shape = RoundedCornerShape(10.dp),
                color = if (count > 0) colors.card else colors.muted,
                border = BorderStroke(1.dp, colors.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("picker_filter_${filter.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filter.isListeningMode) {
                            Icon(
                                imageVector = Icons.Outlined.Headphones,
                                contentDescription = null,
                                tint = if (count > 0) colors.primary else colors.mutedForeground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (count > 0) colors.foreground else colors.mutedForeground
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground
                            )
                        }
                    }
                    ShadcnBadge(
                        text = count.toString(),
                        variant = if (count > 0) ShadcnBadgeVariant.Secondary else ShadcnBadgeVariant.Outline
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderNameDialog(
    title: String,
    initialName: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = ShadcnTheme.colors
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        shape = RoundedCornerShape(12.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            ShadcnTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.decks_folder_name_label),
                placeholder = stringResource(R.string.decks_folder_name_hint),
                modifier = Modifier.testTag("folder_name_input")
            )
        },
        confirmButton = {
            ShadcnButton(
                text = confirmText,
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_folder_button")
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
private fun AutoScrollTagStrip(
    tags: List<String>,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    val scrollState = rememberScrollState()

    LaunchedEffect(tags, scrollState.maxValue) {
        val maxScroll = scrollState.maxValue
        if (maxScroll <= 0) return@LaunchedEffect
        var direction = 1
        delay(650L)
        while (isActive) {
            if (scrollState.isScrollInProgress) {
                delay(1000L)
                continue
            }
            val current = scrollState.value
            val next = (current + direction * 2).coerceIn(0, maxScroll)
            if (next != current) {
                try {
                    scrollState.scrollTo(next)
                } catch (_: CancellationException) {
                    coroutineContext.ensureActive()
                    delay(1000L)
                    continue
                }
            }
            if (next >= maxScroll && direction > 0) {
                direction = -1
                delay(1100L)
            } else if (next <= 0 && direction < 0) {
                direction = 1
                delay(1100L)
            } else {
                delay(24L)
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tags.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = colors.muted,
                border = BorderStroke(1.dp, colors.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Text(
                    text = "#$tag",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedForeground,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}

private data class TrophyAnchor(
    val x: Dp,
    val y: Dp,
    val phaseRad: Float
)

@Composable
private fun FloatingTrophiesOverlay(
    trophyIds: List<String>,
    containerWidth: Dp,
    containerHeight: Dp
) {
    if (trophyIds.isEmpty() || containerWidth < 120.dp || containerHeight < 220.dp) return

    val colors = ShadcnTheme.colors
    val badgeSize = 28.dp

    val anchors = remember(trophyIds, containerWidth, containerHeight) {
        val seed = trophyIds.joinToString("|").hashCode() xor
            (containerWidth.value.toInt() * 31 + containerHeight.value.toInt())
        val rng = Random(seed)
        val rightEdgeX = (containerWidth - badgeSize - 3.dp).coerceAtLeast(4.dp)
        val bottomY = (containerHeight - badgeSize - 10.dp).coerceAtLeast(180.dp)

        // Safe outer edges & bottom corners — strictly clear of the top bar, search bar, and card buttons
        val candidatePool = buildList {
            add(Pair(3.dp, bottomY))
            add(Pair(rightEdgeX, bottomY))
            add(Pair(3.dp, (containerHeight * 0.34f).coerceAtLeast(170.dp)))
            add(Pair(rightEdgeX, (containerHeight * 0.42f).coerceAtLeast(210.dp)))
            add(Pair(3.dp, (containerHeight * 0.62f).coerceAtLeast(280.dp)))
            add(Pair(rightEdgeX, (containerHeight * 0.72f).coerceAtLeast(320.dp)))
            add(Pair(3.dp, (containerHeight * 0.84f).coerceAtLeast(360.dp)))
            add(Pair(rightEdgeX, (containerHeight * 0.27f).coerceAtLeast(155.dp)))
            if (containerWidth > 700.dp) {
                add(Pair(24.dp, (containerHeight * 0.50f)))
                add(Pair(containerWidth - badgeSize - 24.dp, (containerHeight * 0.56f)))
            }
        }.shuffled(rng)

        trophyIds.mapIndexed { index, _ ->
            val slot = candidatePool[index % candidatePool.size]
            val jitterY = ((rng.nextFloat() - 0.5f) * 14f).dp
            TrophyAnchor(
                x = slot.first,
                y = (slot.second + jitterY).coerceIn(150.dp, bottomY),
                phaseRad = rng.nextFloat() * (2f * PI.toFloat())
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "floating_trophies")
    val wave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "trophy_wave"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        trophyIds.forEachIndexed { index, trophyId ->
            val anchor = anchors[index]
            val bobY = (sin(wave + anchor.phaseRad) * 4.5f).dp
            val pulseScale = 0.94f + 0.08f * ((sin(wave + anchor.phaseRad * 0.7f) + 1f) * 0.5f)
            val pulseAlpha = 0.70f + 0.22f * ((sin(wave + anchor.phaseRad + 1.1f) + 1f) * 0.5f)

            Surface(
                shape = CircleShape,
                color = colors.card.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .offset(x = anchor.x, y = anchor.y + bobY)
                    .size(badgeSize)
                    .scale(pulseScale)
                    .alpha(pulseAlpha)
                    .testTag("floating_trophy_$trophyId")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = shopItemIcon(trophyId),
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

