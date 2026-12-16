package com.rainclass.pro.core.designsystem.foundation

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainClassTokens
import com.rainclass.pro.core.designsystem.theme.RainNavChromeStyle

/**
 * Layer 1 — Foundation Design Spec:
 * Shared accessibility, responsive layout, font-scale adaptation, haptics, insets,
 * and dynamic device performance guardrails honored uniformly across every visual theme.
 */
object RainAccessibility {
    val MinTouchTarget: Dp = 48.dp
}

fun Modifier.rainMinTouchTarget(): Modifier =
    this.defaultMinSize(minWidth = RainAccessibility.MinTouchTarget, minHeight = RainAccessibility.MinTouchTarget)

fun Modifier.rainHeading(): Modifier =
    this.semantics { heading() }

/**
 * 3-tier unified haptic vocabulary gated by [RainClassTokens.haptics]:
 * - [LIGHT]: tab switching, option toggles, slider detents, copy success
 * - [CONFIRM]: submit/update answer, send AI prompt, start/cancel batch export, zoom reset
 * - [ALERT]: validation errors, submission failure, 10s countdown threshold
 */
enum class RainHapticLevel {
    LIGHT,
    CONFIRM,
    ALERT,
}

fun performRainHaptic(
    haptic: HapticFeedback,
    tokens: RainClassTokens,
    level: RainHapticLevel = RainHapticLevel.LIGHT,
) {
    if (!tokens.haptics.enabled) return
    val type = when (level) {
        RainHapticLevel.LIGHT -> if (tokens.haptics.tactileConfirm) {
            HapticFeedbackType.TextHandleMove
        } else {
            HapticFeedbackType.TextHandleMove
        }
        RainHapticLevel.CONFIRM -> if (tokens.haptics.tactileConfirm) {
            HapticFeedbackType.LongPress
        } else {
            HapticFeedbackType.Confirm
        }
        RainHapticLevel.ALERT -> HapticFeedbackType.Reject
    }
    haptic.performHapticFeedback(type)
}

/**
 * Computes exact bottom clearance above the system navigation bar (3-button or gesture)
 * plus the active theme's bottom dock (when not using the wide side rail).
 */
@Composable
fun rememberBottomNavContentPadding(
    useSideNavRail: Boolean,
    extraBottomPadding: Dp = 16.dp,
): Dp {
    val tokens = LocalRainTokens.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (useSideNavRail) {
        return navBarBottom + extraBottomPadding
    }
    val chrome = tokens.components.navChrome
    val isFloating = chrome == RainNavChromeStyle.FLOATING_CAPSULE || chrome == RainNavChromeStyle.FLOATING_GLASS_DOCK
    val dockVisualHeight = tokens.density.navBarHeight + if (isFloating) 20.dp else 4.dp
    return navBarBottom + dockVisualHeight + extraBottomPadding
}

/**
 * Computes exact bottom clearance for pushed Level-2/Level-3/Settings screens above the
 * system 3-button or gesture navigation bar.
 */
@Composable
fun rememberNavigationBarBottomPadding(
    extraBottomPadding: Dp = 16.dp,
): Dp {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return navBarBottom + extraBottomPadding
}

enum class RainWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

object RainResponsive {
    fun widthClassOf(widthDp: Int): RainWidthClass = when {
        widthDp >= 840 -> RainWidthClass.EXPANDED
        widthDp >= 600 -> RainWidthClass.MEDIUM
        else -> RainWidthClass.COMPACT
    }

    fun maxReadableContentWidth(widthDp: Int): Dp = when (widthClassOf(widthDp)) {
        RainWidthClass.COMPACT -> Dp.Unspecified
        RainWidthClass.MEDIUM -> 640.dp
        RainWidthClass.EXPANDED -> 680.dp
    }

    fun isLargeFontScale(fontScale: Float): Boolean = fontScale >= 1.25f
}

@Composable
fun rememberIsLargeFontScale(): Boolean {
    val fontScale = LocalDensity.current.fontScale
    return remember(fontScale) { RainResponsive.isLargeFontScale(fontScale) }
}

/**
 * Runtime device rendering capability & accessibility motion profile.
 * Dynamically listens to system `ANIMATOR_DURATION_SCALE` and Battery Saver changes
 * so toggling "Remove animations" or Power Save Mode takes effect immediately without app restart.
 */
@Immutable
data class RainPerformanceProfile(
    val isLowRamDevice: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val isReducedMotion: Boolean = false,
    val supportsNativeBlur: Boolean = true,
) {
    val preferLightweightEffects: Boolean
        get() = isLowRamDevice || isPowerSaveMode
}

val LocalRainPerformanceProfile = staticCompositionLocalOf { RainPerformanceProfile() }

@Composable
fun rememberRainPerformanceProfile(): RainPerformanceProfile {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var profile by remember(context) { mutableStateOf(detectPerformanceProfile(context)) }

    DisposableEffect(context, lifecycleOwner) {
        val mainHandler = Handler(Looper.getMainLooper())
        val refresh = {
            val updated = detectPerformanceProfile(context)
            if (updated != profile) {
                profile = updated
            }
        }

        // 1. Observe system "Remove animations" / animator scale changes live
        val animObserver = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                refresh()
            }
        }
        val animUri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        runCatching {
            context.contentResolver.registerContentObserver(animUri, false, animObserver)
        }

        // 2. Observe system Battery Saver toggle live
        val powerReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refresh()
            }
        }
        val powerFilter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        val receiverRegistered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(powerReceiver, powerFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(powerReceiver, powerFilter)
            }
            true
        }.getOrDefault(false)

        // 3. Fallback refresh on ON_RESUME
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            runCatching { context.contentResolver.unregisterContentObserver(animObserver) }
            if (receiverRegistered) {
                runCatching { context.unregisterReceiver(powerReceiver) }
            }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    return profile
}

internal fun detectPerformanceProfile(context: Context): RainPerformanceProfile {
    val isLowRam = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.isLowRamDevice == true
    }.getOrDefault(false)

    val isPowerSave = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)

    val isReducedMotion = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)

    val supportsNativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    return RainPerformanceProfile(
        isLowRamDevice = isLowRam,
        isPowerSaveMode = isPowerSave,
        isReducedMotion = isReducedMotion,
        supportsNativeBlur = supportsNativeBlur,
    )
}
