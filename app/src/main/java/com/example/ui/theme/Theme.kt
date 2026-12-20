package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.example.data.DisplaySettings
import com.example.data.ThemeMode

val LocalDisplaySettings = staticCompositionLocalOf { DisplaySettings() }

@Composable
fun SanctuaryTheme(
    displaySettings: DisplaySettings = DisplaySettings(),
    content: @Composable () -> Unit
) {
    val palette = when (displaySettings.themeMode) {
        ThemeMode.LIGHT -> SanctuaryLightPalette
        ThemeMode.SEPIA -> SanctuarySepiaPalette
        ThemeMode.DARK -> SanctuaryDarkPalette
    }

    val m3Scheme = if (displaySettings.isDark) {
        darkColorScheme(
            primary = palette.ctaBg,
            onPrimary = palette.ctaText,
            primaryContainer = palette.navActiveBg,
            onPrimaryContainer = palette.navActiveFg,
            secondary = palette.accent,
            onSecondary = palette.ctaText,
            secondaryContainer = palette.surfaceFloating,
            onSecondaryContainer = palette.text,
            tertiary = palette.verseText,
            onTertiary = palette.ctaText,
            tertiaryContainer = palette.verseBg,
            onTertiaryContainer = palette.verseText,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceFloating,
            onSurfaceVariant = palette.muted,
            surfaceContainerLowest = palette.bg,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceFloating,
            surfaceContainerHighest = palette.surfaceFloating,
            outline = palette.border,
            outlineVariant = palette.border,
            error = palette.danger,
            errorContainer = palette.dangerBg,
            onErrorContainer = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.ctaBg,
            onPrimary = palette.ctaText,
            primaryContainer = palette.navActiveBg,
            onPrimaryContainer = palette.navActiveFg,
            secondary = palette.accent,
            onSecondary = palette.ctaText,
            secondaryContainer = palette.surfaceFloating,
            onSecondaryContainer = palette.text,
            tertiary = palette.verseText,
            onTertiary = palette.ctaText,
            tertiaryContainer = palette.verseBg,
            onTertiaryContainer = palette.verseText,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceFloating,
            onSurfaceVariant = palette.muted,
            surfaceContainerLowest = palette.bg,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceFloating,
            surfaceContainerHighest = palette.surfaceFloating,
            outline = palette.border,
            outlineVariant = palette.border,
            error = palette.danger,
            errorContainer = palette.dangerBg,
            onErrorContainer = palette.danger
        )
    }

    val baseDensity = LocalDensity.current
    val safeAppZoom = DisplaySettings.snapAppZoom(displaySettings.appZoom)
    val scaledDensity = remember(baseDensity, safeAppZoom) {
        if (safeAppZoom == 1.0f) {
            baseDensity
        } else {
            Density(
                density = baseDensity.density * safeAppZoom,
                fontScale = baseDensity.fontScale
            )
        }
    }

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalSanctuaryColors provides palette,
        LocalDisplaySettings provides displaySettings
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = sanctuaryTypography(1.0f),
            shapes = SanctuaryExpressiveShapes,
            content = content
        )
    }
}

/**
 * Calm, matte Tonal Paperism canvas without glass glare, gradients, or visual noise.
 */
fun Modifier.sanctuaryMeshBackground(palette: SanctuaryColorPalette, glassEnabled: Boolean): Modifier =
    this.drawWithCache {
        onDrawBehind {
            drawRect(color = palette.bg)
        }
    }
