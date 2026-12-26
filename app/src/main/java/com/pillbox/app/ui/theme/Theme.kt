package com.pillbox.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode

val LocalSimplifiedLayout = staticCompositionLocalOf { false }

object PillboxDesign {
    val colors: PillboxColors
        @Composable @ReadOnlyComposable get() = LocalPillboxColors.current
    val simplified: Boolean
        @Composable @ReadOnlyComposable get() = LocalSimplifiedLayout.current
}

@Composable
fun PillboxTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    textSize: TextSizeSetting = TextSizeSetting.DEFAULT,
    simplifiedLayout: Boolean = false,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkPillboxColors else LightPillboxColors

    val colorScheme = if (dark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.surfaceMint,
            onPrimaryContainer = colors.textPrimary,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.surfaceMint,
            onSecondaryContainer = colors.textPrimary,
            background = colors.bg,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outline,
            outlineVariant = colors.divider,
            error = colors.error,
            onError = Color.White,
            errorContainer = colors.errorContainer,
            onErrorContainer = colors.textPrimary,
            scrim = Color(0x99000000)
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.surfaceMint,
            onPrimaryContainer = colors.textPrimary,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.surfaceMint,
            onSecondaryContainer = colors.textPrimary,
            background = colors.bg,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outline,
            outlineVariant = colors.divider,
            error = colors.error,
            onError = Color.White,
            errorContainer = colors.errorContainer,
            onErrorContainer = colors.textPrimary,
            scrim = Color(0x66000000)
        )
    }

    val density = LocalDensity.current
    val effectiveScale = textSize.scale * if (simplifiedLayout) 1.08f else 1.0f

    CompositionLocalProvider(
        LocalPillboxColors provides colors,
        LocalSimplifiedLayout provides simplifiedLayout,
        LocalDensity provides Density(density.density, density.fontScale * effectiveScale)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

/** Keeps status/navigation bar icons legible against the current screen background. */
@Composable
fun SystemBarsIcons(darkIcons: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = darkIcons
        }
    }
}
