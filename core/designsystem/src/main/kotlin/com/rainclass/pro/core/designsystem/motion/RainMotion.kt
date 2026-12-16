package com.rainclass.pro.core.designsystem.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainMotionTokens

/**
 * Control-type-specific press feedback styles so lightweight icons, morph triggers, and nav bars
 * never display heavy Material gray rounded-rectangle press highlights, while preserving tactile
 * responsiveness, keyboard focus cues, and accessibility.
 */
enum class RainPressStyle {
    /** Subtle spring scale + slight opacity dip, NO gray press box (standalone icons, `+` button). */
    SCALE_ALPHA,
    /** No extra background press highlight because the control drives its own morph/glide animation. */
    NONE,
    /** Restrained translucent tint highlight suited for grouped list & menu rows. */
    SUBTLE_TINT,
    /** Contour-matched bounded ripple suited for primary / tonal CTA buttons. */
    CONTOUR_RIPPLE,
    /** Destructive icon/action feedback: subtle scale + state color transition, NO gray box. */
    DESTRUCTIVE,
}

/**
 * Centralized RainClass Pro Motion System.
 *
 * Single source of truth for durations, curves, springs, press scales, drag-snap physics,
 * popup/morph timings, and reduced-motion fallbacks across every screen and component.
 */
object RainMotion {
    // --- Standard Easing Curves ---
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val FlClashEaseOut = CubicBezierEasing(0.18f, 0.96f, 0.32f, 1.0f)
    val AppleStandard = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    val MorphEaseOut = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val MorphEaseIn = CubicBezierEasing(0.32f, 0.0f, 0.67f, 0.0f)

    // --- Centralized Durations (ms) ---
    const val TapResponseMs = 95
    const val ChevronRotateMs = 210
    const val MorphExpandMs = 320
    const val MorphCollapseMs = 250
    const val PopupCardExpandMs = 280
    const val PopupCardCollapseMs = 220
    const val PopupContentFadeMs = 170
    const val IconMorphMs = 260
    const val DeleteItemExitMs = 240
    const val QuickFadeMs = 150

    // --- Centralized Press Scales & Alpha ---
    const val IconPressedScale = 0.91f
    const val IconPressedAlpha = 0.72f
    const val ButtonPressedScale = 0.97f
    const val RowPressedTintAlpha = 0.075f

    // --- Unified Drag-Snap Physics (Slider & Bottom Nav Bar) ---
    fun dragSnapSpring(
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<Float> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        spring(dampingRatio = 0.88f, stiffness = 460f)
    }

    fun <T> morphExpandSpec(
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        tween(durationMillis = MorphExpandMs, easing = MorphEaseOut)
    }

    fun <T> morphCollapseSpec(
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        tween(durationMillis = MorphCollapseMs, easing = FlClashEaseOut)
    }

    fun <T> popupExpandSpec(
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        tween(durationMillis = PopupCardExpandMs, easing = MorphEaseOut)
    }

    fun <T> popupCollapseSpec(
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        tween(durationMillis = PopupCardCollapseMs, easing = EmphasizedAccelerate)
    }

    fun <T> iconMorphSpec(
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        tween(durationMillis = IconMorphMs, easing = MorphEaseOut)
    }

    fun <T> chevronRotateSpec(
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        tween(durationMillis = ChevronRotateMs, easing = FlClashEaseOut)
    }

    fun tabTransitionDurationMs(
        motion: RainMotionTokens,
        reducedMotion: Boolean = false,
    ): Int = if (reducedMotion) 1 else motion.tabTransitionMs

    fun <T> tokenSpring(
        motion: RainMotionTokens,
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        spring(
            dampingRatio = motion.springDamping,
            stiffness = motion.springStiffness,
        )
    }

    fun <T> tokenPressSpring(
        motion: RainMotionTokens,
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(durationMillis = 1)
    } else {
        spring(
            dampingRatio = motion.pressDamping,
            stiffness = motion.pressStiffness,
        )
    }

    fun <T> dockLensSpring(
        motion: RainMotionTokens? = null,
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = when {
        reducedMotion -> tween(durationMillis = 1)
        motion != null -> tokenSpring(motion, false)
        else -> spring(dampingRatio = 0.86f, stiffness = 340f)
    }

    fun <T> tabGlideSpring(
        motion: RainMotionTokens? = null,
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = when {
        reducedMotion -> tween(durationMillis = 1)
        motion != null -> tokenSpring(motion, false)
        else -> spring(dampingRatio = 0.88f, stiffness = 420f)
    }

    fun <T> expressBounceSpring(
        motion: RainMotionTokens? = null,
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = when {
        reducedMotion -> tween(durationMillis = 1)
        motion != null -> tokenSpring(motion, false)
        else -> spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f)
    }

    fun <T> snappyPressSpring(
        motion: RainMotionTokens? = null,
        reducedMotion: Boolean = false,
    ): FiniteAnimationSpec<T> = when {
        reducedMotion -> tween(durationMillis = 1)
        motion != null -> tokenPressSpring(motion, false)
        else -> spring(dampingRatio = 0.72f, stiffness = 720f)
    }

    /**
     * Directional Shared-Axis X transition for tabs / sub-views, honoring reduced motion and theme duration.
     */
    fun tabTransition(
        forward: Boolean,
        motion: RainMotionTokens? = null,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) {
            return fadeIn(tween(80)) togetherWith fadeOut(tween(60))
        }
        val baseMs = motion?.tabTransitionMs ?: 250
        val enterSlide = slideInHorizontally(
            animationSpec = tween(durationMillis = baseMs, easing = EmphasizedDecelerate),
            initialOffsetX = { fullWidth -> if (forward) (fullWidth * 0.14f).toInt() else -(fullWidth * 0.14f).toInt() },
        )
        val enterFade = fadeIn(
            animationSpec = tween(durationMillis = (baseMs * 0.85f).toInt().coerceAtLeast(100), delayMillis = 25, easing = FastOutSlowInEasing),
        )
        val enterScale = if (motion?.useBouncySprings != false) {
            scaleIn(
                animationSpec = tween(durationMillis = baseMs, easing = EmphasizedDecelerate),
                initialScale = 0.965f,
            )
        } else {
            fadeIn(tween(1))
        }

        val exitMs = (baseMs * 0.78f).toInt().coerceAtLeast(120)
        val exitSlide = slideOutHorizontally(
            animationSpec = tween(durationMillis = exitMs, easing = EmphasizedAccelerate),
            targetOffsetX = { fullWidth -> if (forward) -(fullWidth * 0.10f).toInt() else (fullWidth * 0.10f).toInt() },
        )
        val exitFade = fadeOut(
            animationSpec = tween(durationMillis = (exitMs * 0.7f).toInt().coerceAtLeast(90), easing = EmphasizedAccelerate),
        )

        return (enterSlide + enterFade + enterScale) togetherWith (exitSlide + exitFade)
    }

    /**
     * Smooth vertical slide + scale transition for flipping PPT slides.
     */
    fun slideFlipTransition(
        movingDown: Boolean,
        motion: RainMotionTokens? = null,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) {
            return fadeIn(tween(70)) togetherWith fadeOut(tween(50))
        }
        val baseMs = motion?.tabTransitionMs ?: 240
        val enter = slideInVertically(
            animationSpec = tween(durationMillis = baseMs, easing = EmphasizedDecelerate),
            initialOffsetY = { h -> if (movingDown) (h * 0.18f).toInt() else -(h * 0.18f).toInt() },
        ) + fadeIn(
            animationSpec = tween(durationMillis = (baseMs * 0.8f).toInt().coerceAtLeast(100)),
        ) + scaleIn(
            animationSpec = tween(durationMillis = baseMs, easing = EmphasizedDecelerate),
            initialScale = 0.97f,
        )

        val exit = slideOutVertically(
            animationSpec = tween(durationMillis = (baseMs * 0.72f).toInt().coerceAtLeast(110), easing = EmphasizedAccelerate),
            targetOffsetY = { h -> if (movingDown) -(h * 0.14f).toInt() else (h * 0.14f).toInt() },
        ) + fadeOut(
            animationSpec = tween(durationMillis = (baseMs * 0.55f).toInt().coerceAtLeast(80)),
        )

        return enter togetherWith exit
    }
}

@Composable
fun <T> rememberRainSpring(): FiniteAnimationSpec<T> {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    return remember(tokens.motion, perf.isReducedMotion) {
        RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion)
    }
}

@Composable
fun <T> rememberRainPressSpring(): FiniteAnimationSpec<T> {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    return remember(tokens.motion, perf.isReducedMotion) {
        RainMotion.tokenPressSpring(tokens.motion, perf.isReducedMotion)
    }
}

/**
 * Tactile press feedback modifier supporting control-appropriate [RainPressStyle]s:
 * - [RainPressStyle.SCALE_ALPHA] / [RainPressStyle.DESTRUCTIVE]: light scale + subtle opacity dip
 *   with ZERO gray rounded-rectangle press box (ideal for standalone icons, `+` button, trash morph).
 * - [RainPressStyle.NONE]: omits extra press box for controls that have their own morph/glide animation.
 * - [RainPressStyle.SUBTLE_TINT]: restrained translucent overlay tint for list/menu rows.
 * - [RainPressStyle.CONTOUR_RIPPLE]: bounded ripple matching the control's clipped continuous contour.
 *
 * Always preserves keyboard focus cue, touch hit target, haptic gating, and reduced-motion behavior.
 */
fun Modifier.elasticClickable(
    enabled: Boolean = true,
    pressedScale: Float = -1f,
    hapticEnabled: Boolean = true,
    hapticLevel: RainHapticLevel = RainHapticLevel.LIGHT,
    role: Role? = null,
    pressStyle: RainPressStyle = RainPressStyle.CONTOUR_RIPPLE,
    onClick: () -> Unit,
): Modifier = composed {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val wantsScale = !perf.isReducedMotion && when (pressStyle) {
        RainPressStyle.SCALE_ALPHA, RainPressStyle.DESTRUCTIVE -> true
        RainPressStyle.CONTOUR_RIPPLE -> tokens.motion.useBouncySprings || pressedScale > 0f
        RainPressStyle.SUBTLE_TINT, RainPressStyle.NONE -> false
    }

    val effectivePressedScale = when {
        pressedScale > 0f -> pressedScale
        pressStyle == RainPressStyle.SCALE_ALPHA || pressStyle == RainPressStyle.DESTRUCTIVE ->
            RainMotion.IconPressedScale
        else -> tokens.motion.pressedScale
    }

    val scale by animateFloatAsState(
        targetValue = if (wantsScale && isPressed && enabled) effectivePressedScale else 1f,
        animationSpec = if (perf.isReducedMotion) {
            tween(durationMillis = 1)
        } else {
            RainMotion.tokenPressSpring(tokens.motion, false)
        },
        label = "rainPressScale",
    )

    val pressAlpha by animateFloatAsState(
        targetValue = if (
            enabled && isPressed && (pressStyle == RainPressStyle.SCALE_ALPHA || pressStyle == RainPressStyle.DESTRUCTIVE)
        ) {
            RainMotion.IconPressedAlpha
        } else {
            1f
        },
        animationSpec = tween(durationMillis = if (perf.isReducedMotion) 1 else RainMotion.TapResponseMs),
        label = "rainPressAlpha",
    )

    val tintAlpha by animateFloatAsState(
        targetValue = when {
            enabled && isPressed && pressStyle == RainPressStyle.SUBTLE_TINT -> RainMotion.RowPressedTintAlpha
            enabled && isFocused && pressStyle != RainPressStyle.CONTOUR_RIPPLE -> 0.08f
            else -> 0f
        },
        animationSpec = tween(durationMillis = if (perf.isReducedMotion) 1 else RainMotion.TapResponseMs),
        label = "rainPressTint",
    )

    val tintBaseColor = if (tokens.isDark) Color.White else Color.Black
    val resolvedIndication = when (pressStyle) {
        RainPressStyle.CONTOUR_RIPPLE -> ripple(bounded = true)
        RainPressStyle.SCALE_ALPHA,
        RainPressStyle.NONE,
        RainPressStyle.SUBTLE_TINT,
        RainPressStyle.DESTRUCTIVE,
        -> null
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = pressAlpha
        }
        .drawWithContent {
            drawContent()
            if (tintAlpha > 0.002f) {
                drawRect(color = tintBaseColor.copy(alpha = tintAlpha))
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = resolvedIndication,
            enabled = enabled,
            role = role,
            onClick = {
                if (hapticEnabled) {
                    performRainHaptic(haptic, tokens, hapticLevel)
                }
                onClick()
            },
        )
}
