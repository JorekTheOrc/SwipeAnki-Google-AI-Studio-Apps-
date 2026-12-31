package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShadcnCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ShadcnTheme.colors.border,
    containerColor: Color = ShadcnTheme.colors.card,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            modifier = modifier,
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            color = containerColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            color = containerColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

enum class ShadcnButtonVariant {
    Primary,
    Secondary,
    Outline,
    Ghost,
    Destructive,
    Success
}

@Composable
fun ShadcnButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ShadcnButtonVariant = ShadcnButtonVariant.Primary,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
) {
    val colors = ShadcnTheme.colors
    val containerColor = when {
        !enabled -> colors.muted
        variant == ShadcnButtonVariant.Primary -> colors.primary
        variant == ShadcnButtonVariant.Secondary -> colors.secondary
        variant == ShadcnButtonVariant.Outline -> Color.Transparent
        variant == ShadcnButtonVariant.Ghost -> Color.Transparent
        variant == ShadcnButtonVariant.Destructive -> colors.destructive
        variant == ShadcnButtonVariant.Success -> colors.success
        else -> colors.primary
    }
    val contentColor = when {
        !enabled -> colors.mutedForeground
        variant == ShadcnButtonVariant.Primary -> colors.primaryForeground
        variant == ShadcnButtonVariant.Secondary -> colors.secondaryForeground
        variant == ShadcnButtonVariant.Outline -> colors.foreground
        variant == ShadcnButtonVariant.Ghost -> colors.foreground
        variant == ShadcnButtonVariant.Destructive -> Color.White
        variant == ShadcnButtonVariant.Success -> Color.White
        else -> colors.primaryForeground
    }
    val border = when (variant) {
        ShadcnButtonVariant.Outline -> BorderStroke(1.dp, if (enabled) colors.border else colors.muted)
        else -> null
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

enum class ShadcnBadgeVariant {
    Default,
    Secondary,
    Outline,
    Success,
    Destructive,
    Warning
}

@Composable
fun ShadcnBadge(
    text: String,
    modifier: Modifier = Modifier,
    variant: ShadcnBadgeVariant = ShadcnBadgeVariant.Secondary,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colors = ShadcnTheme.colors
    val containerColor = when (variant) {
        ShadcnBadgeVariant.Default -> colors.primary
        ShadcnBadgeVariant.Secondary -> colors.muted
        ShadcnBadgeVariant.Outline -> Color.Transparent
        ShadcnBadgeVariant.Success -> colors.successSoft
        ShadcnBadgeVariant.Destructive -> colors.destructiveSoft
        ShadcnBadgeVariant.Warning -> colors.warningSoft
    }
    val contentColor = when (variant) {
        ShadcnBadgeVariant.Default -> colors.primaryForeground
        ShadcnBadgeVariant.Secondary -> colors.foreground
        ShadcnBadgeVariant.Outline -> colors.mutedForeground
        ShadcnBadgeVariant.Success -> colors.success
        ShadcnBadgeVariant.Destructive -> colors.destructive
        ShadcnBadgeVariant.Warning -> colors.warning
    }
    val border = when (variant) {
        ShadcnBadgeVariant.Outline -> BorderStroke(1.dp, colors.border)
        ShadcnBadgeVariant.Success -> BorderStroke(1.dp, colors.success.copy(alpha = 0.35f))
        ShadcnBadgeVariant.Destructive -> BorderStroke(1.dp, colors.destructive.copy(alpha = 0.35f))
        ShadcnBadgeVariant.Warning -> BorderStroke(1.dp, colors.warning.copy(alpha = 0.35f))
        else -> null
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ShadcnChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    val bg by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.card,
        label = "chip_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.primaryForeground else colors.foreground,
        label = "chip_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.border,
        label = "chip_border"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = bg,
            contentColor = fg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = fg,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
fun ShadcnTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minHeight: Dp = 48.dp,
    monospace: Boolean = false,
    maxLines: Int = if (singleLine) 1 else 20,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val colors = ShadcnTheme.colors
    val textStyle: TextStyle = if (monospace) {
        MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = colors.foreground
        )
    } else {
        MaterialTheme.typography.bodyMedium.copy(color = colors.foreground)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground
            )
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight),
            shape = RoundedCornerShape(8.dp),
            color = colors.card,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, colors.input)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
            ) {
                if (leadingIcon != null) {
                    Box(
                        modifier = Modifier.padding(start = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        leadingIcon()
                    }
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(colors.foreground),
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            start = if (leadingIcon != null) 8.dp else 12.dp,
                            end = if (trailingIcon != null) 4.dp else 12.dp,
                            top = 12.dp,
                            bottom = 12.dp
                        ),
                    decorationBox = { innerTextField ->
                        Box {
                            if (value.isEmpty() && placeholder.isNotEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = textStyle.copy(color = colors.mutedForeground)
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                if (trailingIcon != null) {
                    Box(contentAlignment = Alignment.Center) {
                        trailingIcon()
                    }
                }
            }
        }
    }
}

@Composable
fun ShadcnDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = ShadcnTheme.colors.border
    )
}

@Composable
fun ShadcnSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = ShadcnTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedForeground
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.primaryForeground,
                checkedTrackColor = colors.primary,
                checkedBorderColor = colors.primary,
                uncheckedThumbColor = colors.mutedForeground,
                uncheckedTrackColor = colors.muted,
                uncheckedBorderColor = colors.border
            )
        )
    }
}

@Composable
fun ShadcnStepper(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.foreground,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (value > range.first) onValueChange(value - 1) },
                    enabled = value > range.first
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Уменьшить $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colors.foreground,
                    modifier = Modifier.widthIn(min = 28.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                IconButton(
                    onClick = { if (value < range.last) onValueChange(value + 1) },
                    enabled = value < range.last
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Увеличить $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Тепловая карта активности в стиле GitHub (зеленая шкала на фоне shadcn/ui Zinc).
 * При режиме fillWidth = true автоматически рассчитывает размер ячеек через BoxWithConstraints,
 * чтобы сетка равномерно заполняла 100% ширины карточки без пустого пространства справа.
 */
@Composable
fun ActivityHeatmap(
    dailyCounts: List<Int>,
    modifier: Modifier = Modifier,
    cellSize: Dp = 11.dp,
    cellSpacing: Dp = 3.dp,
    scrollToEnd: Boolean = true,
    fillWidth: Boolean = false
) {
    val colors = ShadcnTheme.colors
    val rows = 7
    val totalDays = dailyCounts.size.coerceAtLeast(rows)
    val paddedCounts = if (dailyCounts.size < totalDays) {
        List(totalDays - dailyCounts.size) { 0 } + dailyCounts
    } else {
        dailyCounts
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (fillWidth) {
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxWidth()
            ) {
                val targetWeeks = (paddedCounts.size / rows).coerceAtLeast(1)
                val spacing = 3.dp
                // Рассчитываем сколько недель красиво помещается при ячейке >= 10dp, либо масштабируем под ширину
                val rawCell = (maxWidth - spacing * (targetWeeks - 1)) / targetWeeks
                val finalCellSize = rawCell.coerceAtLeast(8.dp)
                val visibleWeeksCount = if (rawCell < 8.dp) {
                    (((maxWidth + spacing) / (8.dp + spacing)).toInt()).coerceIn(1, targetWeeks)
                } else {
                    targetWeeks
                }
                val weeks = paddedCounts.takeLast(visibleWeeksCount * rows).chunked(rows)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weeks.forEach { week ->
                        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                            for (dayIndex in 0 until rows) {
                                HeatmapCell(
                                    count = week.getOrNull(dayIndex) ?: 0,
                                    size = finalCellSize
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val weeks = paddedCounts.chunked(rows)
            val scrollState = rememberScrollState(initial = if (scrollToEnd) Int.MAX_VALUE else 0)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(cellSpacing)
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(cellSpacing)) {
                        for (dayIndex in 0 until rows) {
                            HeatmapCell(
                                count = week.getOrNull(dayIndex) ?: 0,
                                size = cellSize
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Меньше",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedForeground
            )
            Spacer(modifier = Modifier.width(6.dp))
            listOf(
                colors.heatmapEmpty,
                colors.heatmapLevel1,
                colors.heatmapLevel2,
                colors.heatmapLevel3,
                colors.heatmapLevel4
            ).forEach { swatch ->
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(swatch)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "Больше",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedForeground
            )
        }
    }
}

@Composable
private fun HeatmapCell(count: Int, size: Dp) {
    val colors = ShadcnTheme.colors
    val cellColor = when {
        count <= 0 -> colors.heatmapEmpty
        count in 1..4 -> colors.heatmapLevel1
        count in 5..11 -> colors.heatmapLevel2
        count in 12..20 -> colors.heatmapLevel3
        else -> colors.heatmapLevel4
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(3.dp))
            .background(cellColor)
            .border(
                width = if (count <= 0) 0.5.dp else 0.dp,
                color = if (count <= 0) colors.border else Color.Transparent,
                shape = RoundedCornerShape(3.dp)
            )
    )
}

@Composable
fun ShadcnProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    indicatorColor: Color = ShadcnTheme.colors.primary,
    trackColor: Color = ShadcnTheme.colors.muted,
    height: Dp = 6.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(RoundedCornerShape(999.dp))
                    .background(indicatorColor)
            )
        }
    }
}
