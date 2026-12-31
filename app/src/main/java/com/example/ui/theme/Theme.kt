package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalShadcnColors = staticCompositionLocalOf { LightShadcnColors }

object ShadcnTheme {
    val colors: ShadcnColors
        @Composable
        get() = LocalShadcnColors.current
}

val ShadcnShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun SwipeAnkiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentPalette: com.example.domain.gamification.AccentPalette = com.example.domain.gamification.AccentPalette.ZINC,
    content: @Composable () -> Unit
) {
    val baseColors = if (darkTheme) DarkShadcnColors else LightShadcnColors
    val shadcnColors = applyAccentPalette(baseColors, accentPalette)
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            background = shadcnColors.background,
            surface = shadcnColors.card,
            surfaceVariant = shadcnColors.muted,
            primary = shadcnColors.primary,
            onPrimary = shadcnColors.primaryForeground,
            secondary = shadcnColors.secondary,
            onSecondary = shadcnColors.secondaryForeground,
            onBackground = shadcnColors.foreground,
            onSurface = shadcnColors.cardForeground,
            onSurfaceVariant = shadcnColors.mutedForeground,
            outline = shadcnColors.border,
            error = shadcnColors.destructive,
            onError = shadcnColors.primaryForeground
        )
    } else {
        lightColorScheme(
            background = shadcnColors.background,
            surface = shadcnColors.card,
            surfaceVariant = shadcnColors.muted,
            primary = shadcnColors.primary,
            onPrimary = shadcnColors.primaryForeground,
            secondary = shadcnColors.secondary,
            onSecondary = shadcnColors.secondaryForeground,
            onBackground = shadcnColors.foreground,
            onSurface = shadcnColors.cardForeground,
            onSurfaceVariant = shadcnColors.mutedForeground,
            outline = shadcnColors.border,
            error = shadcnColors.destructive,
            onError = shadcnColors.primaryForeground
        )
    }

    CompositionLocalProvider(LocalShadcnColors provides shadcnColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = SwipeAnkiTypography,
            shapes = ShadcnShapes,
            content = content
        )
    }
}
