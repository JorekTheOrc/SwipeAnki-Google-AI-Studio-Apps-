package com.example.ui.screens.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ThemeMode
import com.example.ui.theme.ActivityHeatmap
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnCard
import com.example.ui.theme.ShadcnDivider
import com.example.ui.theme.ShadcnProgressBar
import com.example.ui.theme.ShadcnStepper
import com.example.ui.theme.ShadcnSwitchRow
import com.example.ui.theme.ShadcnTheme

@Composable
fun StatsSettingsScreen(
    viewModel: StatsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShadcnTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stats_settings_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.stats_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.foreground
                    )
                    if (state.preferences.gamificationEnabled) {
                        ShadcnBadge(
                            text = "${state.preferences.coins}",
                            variant = ShadcnBadgeVariant.Warning,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.MonetizationOn,
                                    contentDescription = stringResource(R.string.coins_label),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        )
                    }
                }
            }

            if (state.preferences.gamificationEnabled) {
                item(key = "stats_tabs") {
                    StatsSegmentedTabs(
                        selected = state.activeTab,
                        onSelect = viewModel::setTab
                    )
                }
            }

            when (state.activeTab) {
                StatsTab.OVERVIEW -> {
                    // Metrics Grid (2x2, uniform card heights)
                    item(key = "metrics") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetricCard(
                                    label = stringResource(R.string.stats_metric_streak),
                                    value = "${state.streakDays} дн.",
                                    subtext = stringResource(R.string.stats_metric_streak_sub),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                MetricCard(
                                    label = stringResource(R.string.stats_metric_accuracy),
                                    value = "${state.accuracyPercent}%",
                                    subtext = if (state.totalReviews > 0) "из ${state.totalReviews} ответов" else "нет ответов",
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetricCard(
                                    label = stringResource(R.string.stats_metric_learned),
                                    value = state.learnedCards.toString(),
                                    subtext = stringResource(R.string.stats_metric_learned_sub),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                MetricCard(
                                    label = stringResource(R.string.stats_metric_total),
                                    value = state.totalCards.toString(),
                                    subtext = stringResource(R.string.stats_metric_total_sub),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }

                    // Gamification Summary Card
                    item(key = "xp_card") {
                        AnimatedVisibility(visible = state.preferences.gamificationEnabled) {
                            ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Прогресс геймификации",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.foreground
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (state.preferences.streakFreezes > 0) {
                                            ShadcnBadge(
                                                text = "${state.preferences.streakFreezes}",
                                                variant = ShadcnBadgeVariant.Outline,
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Outlined.AcUnit,
                                                        contentDescription = stringResource(R.string.streak_freeze_label),
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            )
                                        }
                                        ShadcnBadge(
                                            text = "Lvl ${state.gamificationProgress.level}",
                                            variant = ShadcnBadgeVariant.Success
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                ShadcnProgressBar(
                                    progress = state.gamificationProgress.progressFraction,
                                    indicatorColor = colors.success,
                                    height = 8.dp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.stats_xp_progress,
                                        state.gamificationProgress.level,
                                        state.gamificationProgress.xpInCurrentLevel,
                                        state.gamificationProgress.xpForNextLevel
                                    ) + "  •  Всего: ${state.preferences.totalXp} XP",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedForeground
                                )
                            }
                        }
                    }

                    // Yearly Heatmap
                    item(key = "yearly_heatmap") {
                        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.stats_heatmap_year),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.foreground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Прокручивайте по горизонтали — последние 52 недели",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            ActivityHeatmap(
                                dailyCounts = state.yearlyHeatmap,
                                cellSize = 11.dp,
                                cellSpacing = 3.dp,
                                scrollToEnd = true
                            )
                        }
                    }

                    // Theme Settings
                    item(key = "theme") {
                        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.stats_theme_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.foreground
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            ThemeSegmentedControl(
                                selected = state.preferences.themeMode,
                                onSelect = viewModel::setThemeMode
                            )
                        }
                    }

                    // Behavior Settings
                    item(key = "settings") {
                        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
                            ShadcnSwitchRow(
                                title = stringResource(R.string.stats_gamification_title),
                                subtitle = stringResource(R.string.stats_gamification_subtitle),
                                checked = state.preferences.gamificationEnabled,
                                onCheckedChange = viewModel::setGamificationEnabled,
                                testTag = "gamification_switch"
                            )
                            ShadcnDivider()
                            ShadcnSwitchRow(
                                title = stringResource(R.string.stats_auto_tts_title),
                                subtitle = stringResource(R.string.stats_auto_tts_subtitle),
                                checked = state.preferences.autoTtsEnabled,
                                onCheckedChange = viewModel::setAutoTtsEnabled,
                                testTag = "auto_tts_switch"
                            )
                            ShadcnDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            ShadcnStepper(
                                label = stringResource(R.string.stats_daily_goal_title),
                                value = state.preferences.dailyGoal,
                                onValueChange = viewModel::setDailyGoal,
                                range = 5..100
                            )
                        }
                    }

                    // About footer
                    item(key = "footer") {
                        ShadcnCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = colors.muted
                        ) {
                            Text(
                                text = "SwipeAnki • Локальный режим",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.foreground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Все колоды, карточки, тесты, пресеты и история повторений хранятся исключительно на вашем устройстве.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }

                StatsTab.SHOP -> {
                    shopCatalogItems(
                        preferences = state.preferences,
                        onBuyItem = viewModel::purchaseItem,
                        onOpenChest = viewModel::openChest,
                        onSelectAccentPalette = viewModel::selectAccentPalette
                    )
                }

                StatsTab.AWARDS -> {
                    item(key = "trophy_shelf") {
                        TrophyShelfCard(ownedIds = state.preferences.ownedShopItemIds)
                    }
                    item(key = "achievements") {
                        AchievementsGridCard(achievements = state.achievements)
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    state.chestRewardDialog?.let { reward ->
        ChestRewardDialog(
            reward = reward,
            onDismiss = viewModel::dismissChestReward
        )
    }
}

@Composable
private fun StatsSegmentedTabs(
    selected: StatsTab,
    onSelect: (StatsTab) -> Unit
) {
    val colors = ShadcnTheme.colors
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
            StatsTab.entries.forEach { tab ->
                val isSelected = selected == tab
                Surface(
                    onClick = { onSelect(tab) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) colors.card else colors.muted,
                    border = if (isSelected) BorderStroke(1.dp, colors.border) else null,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stats_tab_${tab.name.lowercase()}")
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) colors.foreground else colors.mutedForeground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtext: String? = null
) {
    val colors = ShadcnTheme.colors
    ShadcnCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.foreground,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtext.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ThemeSegmentedControl(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    val colors = ShadcnTheme.colors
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
            ThemeMode.entries.forEach { mode ->
                val isSelected = selected == mode
                Surface(
                    onClick = { onSelect(mode) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) colors.card else colors.muted,
                    border = if (isSelected) BorderStroke(1.dp, colors.border) else null,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_option_${mode.name.lowercase()}")
                ) {
                    Text(
                        text = when (mode) {
                            ThemeMode.SYSTEM -> stringResource(R.string.stats_theme_system)
                            ThemeMode.LIGHT -> stringResource(R.string.stats_theme_light)
                            ThemeMode.DARK -> stringResource(R.string.stats_theme_dark)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) colors.foreground else colors.mutedForeground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
