package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class ShadcnColors(
    val background: Color,
    val foreground: Color,
    val card: Color,
    val cardForeground: Color,
    val primary: Color,
    val primaryForeground: Color,
    val secondary: Color,
    val secondaryForeground: Color,
    val muted: Color,
    val mutedForeground: Color,
    val accent: Color,
    val accentForeground: Color,
    val border: Color,
    val input: Color,
    val success: Color,
    val successSoft: Color,
    val destructive: Color,
    val destructiveSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val heatmapEmpty: Color,
    val heatmapLevel1: Color,
    val heatmapLevel2: Color,
    val heatmapLevel3: Color,
    val heatmapLevel4: Color,
    val isDark: Boolean
)

val LightShadcnColors = ShadcnColors(
    background = Color(0xFFFFFFFF),
    foreground = Color(0xFF09090B),
    card = Color(0xFFFFFFFF),
    cardForeground = Color(0xFF09090B),
    primary = Color(0xFF18181B),
    primaryForeground = Color(0xFFFAFAFA),
    secondary = Color(0xFFF4F4F5),
    secondaryForeground = Color(0xFF18181B),
    muted = Color(0xFFF4F4F5),
    mutedForeground = Color(0xFF71717A),
    accent = Color(0xFFF4F4F5),
    accentForeground = Color(0xFF18181B),
    border = Color(0xFFE4E4E7),
    input = Color(0xFFE4E4E7),
    success = Color(0xFF16A34A),
    successSoft = Color(0x1F16A34A),
    destructive = Color(0xFFDC2626),
    destructiveSoft = Color(0x1FDC2626),
    warning = Color(0xFFD97706),
    warningSoft = Color(0x1FD97706),
    heatmapEmpty = Color(0xFFF4F4F5),
    heatmapLevel1 = Color(0xFF9BE9A8),
    heatmapLevel2 = Color(0xFF40C463),
    heatmapLevel3 = Color(0xFF30A14E),
    heatmapLevel4 = Color(0xFF216E39),
    isDark = false
)

val DarkShadcnColors = ShadcnColors(
    background = Color(0xFF09090B),
    foreground = Color(0xFFFAFAFA),
    card = Color(0xFF0F0F12),
    cardForeground = Color(0xFFFAFAFA),
    primary = Color(0xFFFAFAFA),
    primaryForeground = Color(0xFF18181B),
    secondary = Color(0xFF27272A),
    secondaryForeground = Color(0xFFFAFAFA),
    muted = Color(0xFF27272A),
    mutedForeground = Color(0xFFA1A1AA),
    accent = Color(0xFF27272A),
    accentForeground = Color(0xFFFAFAFA),
    border = Color(0xFF27272A),
    input = Color(0xFF27272A),
    success = Color(0xFF22C55E),
    successSoft = Color(0x2622C55E),
    destructive = Color(0xFFEF4444),
    destructiveSoft = Color(0x26EF4444),
    warning = Color(0xFFF59E0B),
    warningSoft = Color(0x26F59E0B),
    heatmapEmpty = Color(0xFF1C1C20),
    heatmapLevel1 = Color(0xFF0E4429),
    heatmapLevel2 = Color(0xFF006D32),
    heatmapLevel3 = Color(0xFF26A641),
    heatmapLevel4 = Color(0xFF39D353),
    isDark = true
)

fun applyAccentPalette(
    base: ShadcnColors,
    palette: com.example.domain.gamification.AccentPalette
): ShadcnColors {
    return when (palette) {
        com.example.domain.gamification.AccentPalette.ZINC -> base
        com.example.domain.gamification.AccentPalette.EMERALD -> if (base.isDark) {
            base.copy(primary = Color(0xFF10B981), primaryForeground = Color(0xFF052E16))
        } else {
            base.copy(primary = Color(0xFF059669), primaryForeground = Color(0xFFFAFAFA))
        }
        com.example.domain.gamification.AccentPalette.OCEAN -> if (base.isDark) {
            base.copy(primary = Color(0xFF3B82F6), primaryForeground = Color(0xFFFAFAFA))
        } else {
            base.copy(primary = Color(0xFF2563EB), primaryForeground = Color(0xFFFAFAFA))
        }
        com.example.domain.gamification.AccentPalette.AMBER -> if (base.isDark) {
            base.copy(primary = Color(0xFFF59E0B), primaryForeground = Color(0xFF1C1917))
        } else {
            base.copy(primary = Color(0xFFD97706), primaryForeground = Color(0xFFFAFAFA))
        }
        com.example.domain.gamification.AccentPalette.VIOLET -> if (base.isDark) {
            base.copy(primary = Color(0xFF8B5CF6), primaryForeground = Color(0xFFFAFAFA))
        } else {
            base.copy(primary = Color(0xFF7C3AED), primaryForeground = Color(0xFFFAFAFA))
        }
        com.example.domain.gamification.AccentPalette.ROSE -> if (base.isDark) {
            base.copy(primary = Color(0xFFF43F5E), primaryForeground = Color(0xFFFAFAFA))
        } else {
            base.copy(primary = Color(0xFFE11D48), primaryForeground = Color(0xFFFAFAFA))
        }
    }
}
