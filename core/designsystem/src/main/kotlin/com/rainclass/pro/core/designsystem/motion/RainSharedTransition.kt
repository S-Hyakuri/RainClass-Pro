package com.rainclass.pro.core.designsystem.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens

/**
 * Provides the root [SharedTransitionScope] across all RainClass Pro screens so individual cards,
 * avatars, slide covers, and headers can participate in fluid Shared Element transitions while
 * degrading cleanly to no-op in isolated Compose previews, unit tests, or Reduced Motion mode.
 */
val LocalRainSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Default 120Hz Expressive spring [BoundsTransform]. Theme-aware overrides are built dynamically
 * inside [rainSharedElement], [rainSharedElementInScope], and [rainSharedBoundsInScope].
 */
val RainSharedBoundsTransform: BoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = 0.86f,
        stiffness = 440f,
        visibilityThreshold = Rect.VisibilityThreshold,
    )
}

/**
 * Caller-managed visibility Shared Element modifier: ideal for overlay stacks where both the
 * background tab shell (preserving LazyColumn scroll positions) and pushed Level-2/Level-3 screens
 * stay composed simultaneously. Automatically degrades to instant/fade when Reduced Motion is active.
 */
fun Modifier.rainSharedElement(
    key: Any,
    visible: Boolean,
    enabled: Boolean = true,
    clipShape: Shape? = null,
    zIndexInOverlay: Float = 4f,
): Modifier = composed {
    val perf = LocalRainPerformanceProfile.current
    val scope = LocalRainSharedTransitionScope.current
    if (!enabled || perf.isReducedMotion || scope == null) return@composed this
    val tokens = LocalRainTokens.current
    if (!tokens.motion.useBouncySprings) return@composed this
    val boundsTransform = remember(tokens.motion) {
        BoundsTransform { _, _ ->
            spring(
                dampingRatio = tokens.motion.springDamping.coerceAtLeast(0.84f),
                stiffness = tokens.motion.springStiffness.coerceIn(320f, 680f),
                visibilityThreshold = Rect.VisibilityThreshold,
            )
        }
    }
    with(scope) {
        val state = rememberSharedContentState(key = key)
        if (clipShape != null) {
            this@composed.sharedElementWithCallerManagedVisibility(
                sharedContentState = state,
                visible = visible,
                boundsTransform = boundsTransform,
                zIndexInOverlay = zIndexInOverlay,
                clipInOverlayDuringTransition = OverlayClip(clipShape),
            )
        } else {
            this@composed.sharedElementWithCallerManagedVisibility(
                sharedContentState = state,
                visible = visible,
                boundsTransform = boundsTransform,
                zIndexInOverlay = zIndexInOverlay,
            )
        }
    }
}

/**
 * AnimatedVisibilityScope-bound Shared Element modifier for [androidx.compose.animation.AnimatedContent]
 * state morphs (e.g. Courseware Reader Grid <-> Immersive Pager, Settings Overview <-> Sub-Page).
 */
fun Modifier.rainSharedElementInScope(
    key: Any,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    enabled: Boolean = true,
    clipShape: Shape? = null,
    zIndexInOverlay: Float = 4f,
): Modifier = composed {
    val perf = LocalRainPerformanceProfile.current
    if (!enabled || perf.isReducedMotion || animatedVisibilityScope == null) return@composed this
    val scope = LocalRainSharedTransitionScope.current ?: return@composed this
    val tokens = LocalRainTokens.current
    val boundsTransform = remember(tokens.motion) {
        BoundsTransform { _, _ ->
            spring(
                dampingRatio = tokens.motion.springDamping.coerceAtLeast(0.84f),
                stiffness = tokens.motion.springStiffness.coerceIn(320f, 680f),
                visibilityThreshold = Rect.VisibilityThreshold,
            )
        }
    }
    with(scope) {
        val state = rememberSharedContentState(key = key)
        if (clipShape != null) {
            this@composed.sharedElement(
                sharedContentState = state,
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = boundsTransform,
                zIndexInOverlay = zIndexInOverlay,
                clipInOverlayDuringTransition = OverlayClip(clipShape),
            )
        } else {
            this@composed.sharedElement(
                sharedContentState = state,
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = boundsTransform,
                zIndexInOverlay = zIndexInOverlay,
            )
        }
    }
}

/**
 * AnimatedVisibilityScope-bound Shared Bounds modifier for smooth container/label morphing.
 */
fun Modifier.rainSharedBoundsInScope(
    key: Any,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    enabled: Boolean = true,
    clipShape: Shape? = null,
    zIndexInOverlay: Float = 3f,
): Modifier = composed {
    val perf = LocalRainPerformanceProfile.current
    if (!enabled || perf.isReducedMotion || animatedVisibilityScope == null) return@composed this
    val scope = LocalRainSharedTransitionScope.current ?: return@composed this
    val tokens = LocalRainTokens.current
    val boundsTransform = remember(tokens.motion) {
        BoundsTransform { _, _ ->
            spring(
                dampingRatio = tokens.motion.springDamping.coerceAtLeast(0.84f),
                stiffness = tokens.motion.springStiffness.coerceIn(320f, 680f),
                visibilityThreshold = Rect.VisibilityThreshold,
            )
        }
    }
    with(scope) {
        val state = rememberSharedContentState(key = key)
        if (clipShape != null) {
            this@composed.sharedBounds(
                sharedContentState = state,
                animatedVisibilityScope = animatedVisibilityScope,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(110)),
                boundsTransform = boundsTransform,
                zIndexInOverlay = zIndexInOverlay,
                clipInOverlayDuringTransition = OverlayClip(clipShape),
            )
        } else {
            this@composed.sharedBounds(
                sharedContentState = state,
                animatedVisibilityScope = animatedVisibilityScope,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(110)),
                boundsTransform = boundsTransform,
                zIndexInOverlay = zIndexInOverlay,
            )
        }
    }
}
