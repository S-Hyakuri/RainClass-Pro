package com.rainclass.pro.core.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure midpoint snapping resolution shared by both the Thinking Depth slider and the Floating
 * Bottom Navigation Bar:
 *
 * - Adjacent stops sit at integer coordinates `0, 1, ..., maxIndex`.
 * - Strictly below midpoint (`frac < 0.5 - eps`, e.g. 20%, 45%) -> snaps to previous stop.
 * - Strictly above midpoint (`frac > 0.5 + eps`, e.g. 55%, 80%) -> snaps to next stop.
 * - On the midpoint (`|frac - 0.5| <= eps`, e.g. 50%) -> broken by [lastDragDirection]
 *   (`> 0` -> next stop, `< 0` -> previous stop; falls back to drag-origin progression if `0`).
 */
fun resolveMidpointSnapIndex(
    position: Float,
    maxIndex: Int,
    lastDragDirection: Float,
    dragOriginIndex: Int = position.roundToInt(),
    midpointEpsilon: Float = 0.005f,
): Int {
    if (maxIndex <= 0) return 0
    val clamped = position.coerceIn(0f, maxIndex.toFloat())
    val base = floor(clamped).toInt().coerceIn(0, maxIndex)
    if (base >= maxIndex) return maxIndex
    val frac = clamped - base
    return when {
        frac < 0.5f - midpointEpsilon -> base
        frac > 0.5f + midpointEpsilon -> base + 1
        lastDragDirection > 0f -> base + 1
        lastDragDirection < 0f -> base
        clamped >= dragOriginIndex.toFloat() -> base + 1
        else -> base
    }
}

/**
 * Unified single-source-of-truth drag & snap animation controller backed by ONE [Animatable].
 *
 * Eliminates the classic split-state bug where releasing a drag clears a temporary drag offset
 * before a separate `animateFloatAsState` updates (causing a visible teleport back to the
 * pre-drag position followed by a second jump to the target).
 *
 * Guarantees:
 * - 1:1 immediate finger tracking via synchronous `snapTo` during `awaitEachGesture`.
 * - Seamless midpoint-based snap animation starting from the EXACT visual release coordinate.
 * - Natural mid-flight interruption: touching down or tapping mid-snap takes over from the
 *   exact animated frame without jumping.
 * - Zero race between external state write-back and the in-flight snap animation.
 */
@Stable
class RainDragSnapController(
    initialIndex: Int,
    initialMaxIndex: Int,
    private val scope: CoroutineScope,
) {
    private val animatable = Animatable(initialIndex.coerceIn(0, initialMaxIndex.coerceAtLeast(0)).toFloat())

    var maxIndex: Int by mutableIntStateOf(initialMaxIndex.coerceAtLeast(0))
        private set

    var isDragging: Boolean by mutableStateOf(false)
        private set

    /** Current visual slot position in `[0f, maxIndex]`. Read during draw/layout for zero recomposition jank. */
    val position: Float
        get() = animatable.value

    private var trackedDragPosition: Float = initialIndex.coerceIn(0, initialMaxIndex.coerceAtLeast(0)).toFloat()
    private var dragOriginIndex: Int = initialIndex.coerceIn(0, initialMaxIndex.coerceAtLeast(0))
    private var lastDragDirection: Float = 0f
    private var pendingTargetIndex: Int? = null
    private var activeAnimJob: Job? = null

    fun updateMaxIndex(newMaxIndex: Int) {
        val safeMax = newMaxIndex.coerceAtLeast(0)
        if (maxIndex == safeMax) return
        maxIndex = safeMax
        if (animatable.value > safeMax.toFloat()) {
            trackedDragPosition = safeMax.toFloat()
            activeAnimJob?.cancel()
            activeAnimJob = scope.launch { animatable.snapTo(safeMax.toFloat()) }
        }
    }

    /**
     * Synchronizes an external selection change (e.g. ViewModel state, model switch, programmatic
     * tab jump) without ever fighting an active drag or restarting an already-running snap to the
     * same target.
     */
    fun syncExternalSelection(
        targetIndex: Int,
        animate: Boolean,
        animationSpec: AnimationSpec<Float>,
    ) {
        val clamped = targetIndex.coerceIn(0, maxIndex)
        if (isDragging) return
        if (pendingTargetIndex == clamped) {
            pendingTargetIndex = null
            return
        }
        if (abs(animatable.value - clamped.toFloat()) < 0.001f && !animatable.isRunning) {
            return
        }
        activeAnimJob?.cancel()
        activeAnimJob = scope.launch {
            if (!animate) {
                animatable.snapTo(clamped.toFloat())
            } else {
                animatable.animateTo(clamped.toFloat(), animationSpec = animationSpec)
            }
        }
    }

    /**
     * Enters drag mode directly inside a `pointerInput` suspend block, interrupting any in-flight
     * snap animation immediately at its exact current rendered frame.
     */
    suspend fun beginDragNow(
        initialPosition: Float? = null,
        originIndex: Int? = null,
    ) {
        activeAnimJob?.cancel()
        activeAnimJob = null
        pendingTargetIndex = null
        val current = animatable.value
        val startPos = (initialPosition ?: current).coerceIn(0f, maxIndex.toFloat())
        dragOriginIndex = (originIndex ?: current.roundToInt()).coerceIn(0, maxIndex)
        lastDragDirection = when {
            initialPosition == null -> 0f
            startPos - current > 0.0005f -> 1f
            startPos - current < -0.0005f -> -1f
            else -> 0f
        }
        trackedDragPosition = startPos
        isDragging = true
        if (abs(startPos - current) > 0.0005f) {
            animatable.snapTo(startPos)
        }
    }

    /** Tracks finger synchronously inside `pointerInput` to an absolute slot in `[0f, maxIndex]`. */
    suspend fun dragToNow(targetPosition: Float) {
        if (!isDragging) beginDragNow()
        val clamped = targetPosition.coerceIn(0f, maxIndex.toFloat())
        val delta = clamped - trackedDragPosition
        if (abs(delta) > 0.0005f) {
            lastDragDirection = if (delta > 0f) 1f else -1f
        }
        trackedDragPosition = clamped
        animatable.snapTo(clamped)
    }

    /** Tracks finger synchronously by [deltaSlots] relative to the current visual position. */
    suspend fun dragByNow(deltaSlots: Float) {
        dragToNow(trackedDragPosition + deltaSlots)
    }

    /** Non-suspend variant for callback-based gesture APIs. */
    fun beginDrag(
        initialPosition: Float? = null,
        originIndex: Int? = null,
    ) {
        activeAnimJob?.cancel()
        pendingTargetIndex = null
        val current = animatable.value
        val startPos = (initialPosition ?: current).coerceIn(0f, maxIndex.toFloat())
        dragOriginIndex = (originIndex ?: current.roundToInt()).coerceIn(0, maxIndex)
        lastDragDirection = when {
            initialPosition == null -> 0f
            startPos - current > 0.0005f -> 1f
            startPos - current < -0.0005f -> -1f
            else -> 0f
        }
        trackedDragPosition = startPos
        isDragging = true
        if (abs(startPos - current) > 0.0005f) {
            activeAnimJob = scope.launch(start = CoroutineStart.UNDISPATCHED) { animatable.snapTo(startPos) }
        }
    }

    /** Non-suspend drag update. */
    fun dragTo(targetPosition: Float) {
        if (!isDragging) beginDrag()
        val clamped = targetPosition.coerceIn(0f, maxIndex.toFloat())
        val delta = clamped - trackedDragPosition
        if (abs(delta) > 0.0005f) {
            lastDragDirection = if (delta > 0f) 1f else -1f
        }
        trackedDragPosition = clamped
        activeAnimJob?.cancel()
        activeAnimJob = scope.launch(start = CoroutineStart.UNDISPATCHED) { animatable.snapTo(clamped) }
    }

    /** Non-suspend incremental drag update. */
    fun dragBy(deltaSlots: Float) {
        dragTo(trackedDragPosition + deltaSlots)
    }

    /**
     * Ends the drag, resolves the destination stop via midpoint + last-direction tie-break,
     * and animates smoothly from the EXACT release coordinate to that stop.
     */
    fun endDrag(
        animationSpec: AnimationSpec<Float>,
        animate: Boolean = true,
        onSelected: (Int) -> Unit,
    ): Int {
        val releasePosition = if (isDragging) trackedDragPosition else animatable.value
        val target = resolveMidpointSnapIndex(
            position = releasePosition,
            maxIndex = maxIndex,
            lastDragDirection = lastDragDirection,
            dragOriginIndex = dragOriginIndex,
        )
        isDragging = false
        pendingTargetIndex = target
        activeAnimJob?.cancel()
        activeAnimJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (abs(animatable.value - releasePosition) > 0.0005f) {
                animatable.snapTo(releasePosition)
            }
            if (!animate) {
                animatable.snapTo(target.toFloat())
            } else {
                animatable.animateTo(target.toFloat(), animationSpec = animationSpec)
            }
            if (pendingTargetIndex == target) {
                pendingTargetIndex = null
            }
        }
        onSelected(target)
        return target
    }

    /**
     * Cancels an interrupted/cancelled gesture smoothly back to the drag origin without jumping.
     */
    fun cancelDrag(
        animationSpec: AnimationSpec<Float>,
        animate: Boolean = true,
    ) {
        val releasePosition = if (isDragging) trackedDragPosition else animatable.value
        val target = dragOriginIndex.coerceIn(0, maxIndex)
        isDragging = false
        pendingTargetIndex = target
        activeAnimJob?.cancel()
        activeAnimJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (abs(animatable.value - releasePosition) > 0.0005f) {
                animatable.snapTo(releasePosition)
            }
            if (!animate) {
                animatable.snapTo(target.toFloat())
            } else {
                animatable.animateTo(target.toFloat(), animationSpec = animationSpec)
            }
            if (pendingTargetIndex == target) {
                pendingTargetIndex = null
            }
        }
    }

    /**
     * Smoothly glides to [targetIndex] on tap, using identical physics to drag-snap and
     * interrupting any previous in-flight transition cleanly.
     */
    fun selectStop(
        targetIndex: Int,
        animationSpec: AnimationSpec<Float>,
        animate: Boolean = true,
        onSelected: (Int) -> Unit,
    ) {
        val clamped = targetIndex.coerceIn(0, maxIndex)
        isDragging = false
        pendingTargetIndex = clamped
        trackedDragPosition = clamped.toFloat()
        activeAnimJob?.cancel()
        activeAnimJob = scope.launch {
            if (!animate) {
                animatable.snapTo(clamped.toFloat())
            } else {
                animatable.animateTo(clamped.toFloat(), animationSpec = animationSpec)
            }
            if (pendingTargetIndex == clamped) {
                pendingTargetIndex = null
            }
        }
        onSelected(clamped)
    }
}

@Composable
fun rememberRainDragSnapController(
    selectedIndex: Int,
    maxIndex: Int,
): RainDragSnapController {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) {
        RainDragSnapController(
            initialIndex = selectedIndex,
            initialMaxIndex = maxIndex,
            scope = scope,
        )
    }
    controller.updateMaxIndex(maxIndex)
    return controller
}
