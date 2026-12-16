package com.rainclass.pro.core.designsystem.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.rememberRainPerformanceProfile
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.model.ThemeMode
import com.rainclass.pro.core.model.ThemePreferences

/**
 * Synchronizes status bar & navigation bar icon contrast on the active window — prioritizing
 * [DialogWindowProvider] when mounted inside full-screen [androidx.compose.ui.window.Dialog]s
 * and falling back to the host [Activity] window. Eliminates white-on-white status bar icons
 * in Light Mode dialogs.
 */
@Composable
fun RainSystemBarsSync(isDark: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val dialogWindow = (view.parent as? DialogWindowProvider)?.window
            val window = dialogWindow ?: context.findHostActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }
}

@Composable
fun RainClassTheme(
    preferences: ThemePreferences = ThemePreferences(),
    content: @Composable () -> Unit,
) {
    val isDark = when (preferences.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val activeDefinition = ClearBlueTheme
    val performanceProfile = rememberRainPerformanceProfile()


    // Keep system status bar & navigation bar icon contrast synced when hot-switching Light/Dark or themes
    RainSystemBarsSync(isDark = isDark)

    val colorScheme = activeDefinition.colorScheme(isDark)

    val tokens = remember(activeDefinition, colorScheme, isDark, performanceProfile.preferLightweightEffects) {
        activeDefinition.tokens(
            colorScheme = colorScheme,
            isDark = isDark,
            lowPowerMode = performanceProfile.preferLightweightEffects,
        )
    }

    val typography = remember(activeDefinition) {
        activeDefinition.typography()
    }

    val shapes = remember(tokens) {
        Shapes(
            extraSmall = ContinuousRoundedCornerShape(tokens.controlRadius / 2),
            small = ContinuousRoundedCornerShape(tokens.controlRadius),
            medium = ContinuousRoundedCornerShape(tokens.cardRadius),
            large = ContinuousRoundedCornerShape(tokens.heroCardRadius),
            extraLarge = ContinuousRoundedCornerShape(tokens.components.sheetRadius),
        )
    }

    CompositionLocalProvider(
        LocalRainTokens provides tokens,
        LocalRainThemeDefinition provides activeDefinition,
        LocalRainPerformanceProfile provides performanceProfile,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
