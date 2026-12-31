package com.example.ui.screens.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserPreferences
import com.example.domain.gamification.AccentPalette
import com.example.domain.gamification.ChestRewardResult
import com.example.domain.gamification.ShopCatalog
import com.example.domain.gamification.ShopItem
import com.example.domain.srs.AchievementItem
import com.example.domain.srs.Sm2Scheduler
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnButton
import com.example.ui.theme.ShadcnButtonVariant
import com.example.ui.theme.ShadcnCard
import com.example.ui.theme.ShadcnTheme

fun shopItemIcon(id: String): ImageVector = when (id) {
    ShopCatalog.ITEM_HEART_REFILL -> Icons.Filled.Favorite
    ShopCatalog.ITEM_STREAK_FREEZE -> Icons.Outlined.AcUnit
    ShopCatalog.ITEM_CHEST_BASIC -> Icons.Outlined.CardGiftcard
    ShopCatalog.ITEM_CHEST_RARE -> Icons.Outlined.AutoAwesome
    "trophy_rocket" -> Icons.Outlined.RocketLaunch
    "trophy_headphones" -> Icons.Outlined.Headphones
    "trophy_owl" -> Icons.Outlined.Psychology
    "trophy_flame" -> Icons.Outlined.LocalFireDepartment
    "trophy_diamond" -> Icons.Outlined.Diamond
    "trophy_crown" -> Icons.Outlined.WorkspacePremium
    else -> Icons.Outlined.Palette
}

@Composable
fun ShopBalanceBanner(
    preferences: UserPreferences,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    ShadcnCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShadcnBadge(
                text = "${preferences.coins} монет",
                variant = ShadcnBadgeVariant.Warning,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.MonetizationOn,
                        contentDescription = stringResource(R.string.coins_label),
                        modifier = Modifier.size(15.dp)
                    )
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShadcnBadge(
                    text = "${preferences.heartsRemaining}/${Sm2Scheduler.MAX_HEARTS}",
                    variant = if (preferences.heartsRemaining > 0) ShadcnBadgeVariant.Destructive else ShadcnBadgeVariant.Outline,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Сердца",
                            modifier = Modifier.size(13.dp)
                        )
                    }
                )
                ShadcnBadge(
                    text = "${preferences.streakFreezes}",
                    variant = if (preferences.streakFreezes > 0) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Secondary,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.AcUnit,
                            contentDescription = stringResource(R.string.streak_freeze_label),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun ShopSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val colors = ShadcnTheme.colors
    ShadcnCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.foreground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedForeground
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
fun ShopItemRow(
    item: ShopItem,
    preferences: UserPreferences,
    onBuy: () -> Unit,
    onSelectTheme: (() -> Unit)? = null
) {
    val colors = ShadcnTheme.colors
    val isOwned = item.id in preferences.ownedShopItemIds
    val isActiveTheme = item.paletteId != null && preferences.accentPaletteId == item.paletteId
    val heartsFull = item.id == ShopCatalog.ITEM_HEART_REFILL &&
        preferences.heartsRemaining >= Sm2Scheduler.MAX_HEARTS
    val canAfford = preferences.coins >= item.priceCoins
    val palettePreview = item.paletteId?.let { Color(AccentPalette.fromId(it).previewHex) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_item_${item.id}"),
        shape = RoundedCornerShape(10.dp),
        color = if (isActiveTheme) colors.successSoft else colors.card,
        border = BorderStroke(
            1.dp,
            if (isActiveTheme) colors.success.copy(alpha = 0.5f) else colors.border
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palettePreview ?: colors.muted),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = shopItemIcon(item.id),
                    contentDescription = null,
                    tint = if (palettePreview != null) Color.White else colors.foreground,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedForeground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when {
                isActiveTheme -> {
                    ShadcnBadge(
                        text = stringResource(R.string.shop_active_badge),
                        variant = ShadcnBadgeVariant.Success
                    )
                }
                isOwned && onSelectTheme != null -> {
                    ShadcnButton(
                        text = stringResource(R.string.shop_apply_button),
                        onClick = onSelectTheme,
                        variant = ShadcnButtonVariant.Outline,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("apply_theme_${item.id}")
                    )
                }
                isOwned -> {
                    ShadcnBadge(
                        text = stringResource(R.string.shop_owned_badge),
                        variant = ShadcnBadgeVariant.Success
                    )
                }
                heartsFull -> {
                    ShadcnBadge(
                        text = "5/5",
                        variant = ShadcnBadgeVariant.Secondary
                    )
                }
                else -> {
                    ShadcnButton(
                        text = "${item.priceCoins}",
                        onClick = onBuy,
                        enabled = canAfford,
                        variant = if (canAfford) ShadcnButtonVariant.Primary else ShadcnButtonVariant.Outline,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.MonetizationOn,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("buy_${item.id}")
                    )
                }
            }
        }
    }
}

@Composable
fun TrophyShelfCard(
    ownedIds: Set<String>,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    val trophies = ShopCatalog.trophies
    val ownedCount = trophies.count { it.id in ownedIds }

    ShadcnCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trophy_shelf_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.awards_trophies_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground
            )
            ShadcnBadge(
                text = "$ownedCount / ${trophies.size}",
                variant = if (ownedCount > 0) ShadcnBadgeVariant.Warning else ShadcnBadgeVariant.Secondary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            trophies.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { trophy ->
                        val owned = trophy.id in ownedIds
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("trophy_${trophy.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (owned) colors.warningSoft else colors.muted,
                            border = BorderStroke(
                                1.dp,
                                if (owned) colors.warning.copy(alpha = 0.5f) else colors.border
                            ),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (owned) colors.card else colors.border.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (owned) shopItemIcon(trophy.id) else Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = if (owned) colors.warning else colors.mutedForeground,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = trophy.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (owned) colors.foreground else colors.mutedForeground,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                ShadcnBadge(
                                    text = if (owned) trophy.rarity else "Закрыт",
                                    variant = if (owned) ShadcnBadgeVariant.Warning else ShadcnBadgeVariant.Outline
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun AchievementsGridCard(
    achievements: List<AchievementItem>,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    val unlockedCount = achievements.count { it.unlocked }

    ShadcnCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("achievements_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.stats_achievements_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground
            )
            ShadcnBadge(
                text = "$unlockedCount / ${achievements.size}",
                variant = if (unlockedCount > 0) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Secondary
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            achievements.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { item ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("achievement_${item.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (item.unlocked) colors.successSoft else colors.muted,
                            border = BorderStroke(
                                1.dp,
                                if (item.unlocked) colors.success.copy(alpha = 0.45f) else colors.border
                            ),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.unlocked) Icons.Outlined.EmojiEvents else Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = if (item.unlocked) colors.success else colors.mutedForeground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    ShadcnBadge(
                                        text = if (item.unlocked) {
                                            stringResource(R.string.stats_achievement_unlocked)
                                        } else {
                                            stringResource(R.string.stats_achievement_locked)
                                        },
                                        variant = if (item.unlocked) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Outline
                                    )
                                }
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.condition} • ${item.progressText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedForeground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun ChestRewardDialog(
    reward: ChestRewardResult,
    onDismiss: () -> Unit
) {
    val colors = ShadcnTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        textContentColor = colors.mutedForeground,
        shape = RoundedCornerShape(12.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CardGiftcard,
                    contentDescription = null,
                    tint = colors.warning,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = reward.chestTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.chest_reward_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedForeground
                )
                ShadcnBadge(
                    text = "+${reward.coinsEarned} монет",
                    variant = ShadcnBadgeVariant.Warning,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.MonetizationOn,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                )
                ShadcnBadge(
                    text = "+${reward.xpEarned} XP",
                    variant = ShadcnBadgeVariant.Success,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                )
                if (reward.streakFreezesEarned > 0) {
                    ShadcnBadge(
                        text = "+${reward.streakFreezesEarned} заморозка стрика",
                        variant = ShadcnBadgeVariant.Outline,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.AcUnit,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                }
                reward.unlockedTrophy?.let { trophy ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.warningSoft,
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = shopItemIcon(trophy.id),
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.chest_new_trophy),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.warning
                                )
                                Text(
                                    text = trophy.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.foreground
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            ShadcnButton(
                text = "Отлично",
                onClick = onDismiss,
                modifier = Modifier.testTag("chest_reward_ok_button")
            )
        }
    )
}

fun androidx.compose.foundation.lazy.LazyListScope.shopCatalogItems(
    preferences: UserPreferences,
    onBuyItem: (ShopItem) -> Unit,
    onOpenChest: (Boolean) -> Unit,
    onSelectAccentPalette: (String) -> Unit
) {
    item(key = "shop_balance") {
        ShopBalanceBanner(preferences = preferences)
    }
    item(key = "shop_consumables") {
        ShopSectionCard(
            title = stringResource(R.string.shop_consumables_title),
            subtitle = stringResource(R.string.shop_consumables_subtitle)
        ) {
            ShopCatalog.consumables.forEach { item ->
                ShopItemRow(
                    item = item,
                    preferences = preferences,
                    onBuy = { onBuyItem(item) }
                )
            }
        }
    }
    item(key = "shop_chests") {
        ShopSectionCard(
            title = stringResource(R.string.shop_chests_title),
            subtitle = stringResource(R.string.shop_chests_subtitle)
        ) {
            ShopCatalog.chests.forEach { item ->
                ShopItemRow(
                    item = item,
                    preferences = preferences,
                    onBuy = { onOpenChest(item.id == ShopCatalog.ITEM_CHEST_RARE) }
                )
            }
        }
    }
    item(key = "shop_trophies") {
        ShopSectionCard(
            title = stringResource(R.string.shop_trophies_title),
            subtitle = stringResource(R.string.shop_trophies_subtitle)
        ) {
            ShopCatalog.trophies.forEach { item ->
                ShopItemRow(
                    item = item,
                    preferences = preferences,
                    onBuy = { onBuyItem(item) }
                )
            }
        }
    }
    item(key = "shop_themes") {
        ShopSectionCard(
            title = stringResource(R.string.shop_themes_title),
            subtitle = stringResource(R.string.shop_themes_subtitle)
        ) {
            ShopCatalog.themeItems.forEach { item ->
                ShopItemRow(
                    item = item,
                    preferences = preferences,
                    onBuy = { onBuyItem(item) },
                    onSelectTheme = item.paletteId?.let { pid ->
                        { onSelectAccentPalette(pid) }
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
