package com.rainclass.pro.ui.screens

import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.exp

/**
 * Snapshot of the chat list's exact distance to its true bottom, accounting for
 * [androidx.compose.foundation.lazy.LazyListLayoutInfo.afterContentPadding] and
 * ultra-long single items (> 3 screens tall).
 */
internal data class AiScrollMetrics(
    val distanceToBottomPx: Int,
    val isLastItemVisible: Boolean,
    val viewportHeightPx: Int,
    val totalItemsCount: Int,
)

internal fun computeAiScrollMetrics(
    totalItemsCount: Int,
    lastVisibleIndex: Int?,
    lastVisibleOffset: Int,
    lastVisibleSize: Int,
    viewportEndOffset: Int,
    afterContentPadding: Int,
    viewportHeightPx: Int,
    canScrollForward: Boolean,
): AiScrollMetrics {
    if (totalItemsCount <= 0 || !canScrollForward) {
        return AiScrollMetrics(
            distanceToBottomPx = 0,
            isLastItemVisible = totalItemsCount > 0,
            viewportHeightPx = viewportHeightPx,
            totalItemsCount = totalItemsCount,
        )
    }
    if (lastVisibleIndex == null) {
        return AiScrollMetrics(
            distanceToBottomPx = viewportHeightPx.coerceAtLeast(1),
            isLastItemVisible = false,
            viewportHeightPx = viewportHeightPx,
            totalItemsCount = totalItemsCount,
        )
    }
    val isLastVisible = lastVisibleIndex >= totalItemsCount - 1
    val visibleTailOverflow = (lastVisibleOffset + lastVisibleSize + afterContentPadding - viewportEndOffset)
        .coerceAtLeast(0)
    val distance = if (isLastVisible) {
        visibleTailOverflow
    } else {
        val remainingItems = (totalItemsCount - 1 - lastVisibleIndex).coerceAtLeast(1)
        val estimatedItemHeight = lastVisibleSize.coerceAtLeast((viewportHeightPx / 3).coerceAtLeast(120))
        visibleTailOverflow + remainingItems * estimatedItemHeight
    }
    return AiScrollMetrics(
        distanceToBottomPx = distance,
        isLastItemVisible = isLastVisible,
        viewportHeightPx = viewportHeightPx,
        totalItemsCount = totalItemsCount,
    )
}

internal fun LazyListState.measureAiScrollMetrics(): AiScrollMetrics {
    val info = layoutInfo
    val lastVisible = info.visibleItemsInfo.lastOrNull()
    return computeAiScrollMetrics(
        totalItemsCount = info.totalItemsCount,
        lastVisibleIndex = lastVisible?.index,
        lastVisibleOffset = lastVisible?.offset ?: 0,
        lastVisibleSize = lastVisible?.size ?: 0,
        viewportEndOffset = info.viewportEndOffset,
        afterContentPadding = info.afterContentPadding,
        viewportHeightPx = info.viewportSize.height,
        canScrollForward = canScrollForward,
    )
}

/**
 * Re-arms auto-follow ONLY when the user intentionally scrolls back toward the bottom
 * and enters within [reArmThresholdPx] (~24dp) of the true list bottom.
 * Growing content height or upward dragging never re-arms auto-follow.
 */
internal fun shouldReArmAutoFollow(
    metrics: AiScrollMetrics,
    reArmThresholdPx: Float,
    userMovedDownward: Boolean,
): Boolean {
    if (!userMovedDownward || metrics.totalItemsCount <= 0 || !metrics.isLastItemVisible) {
        return false
    }
    return metrics.distanceToBottomPx <= reArmThresholdPx
}

/**
 * Frame-rate-independent exponential glide step for the single unified scroll controller.
 * Smoothly closes streaming tokens, LaTeX reflows, image loads, and ultra-long messages
 * without per-token jitter or magic large offsets.
 */
internal fun computeSmoothScrollStep(
    remainingPx: Float,
    dtSec: Float,
    viewportHeightPx: Int,
    isLastItemVisible: Boolean,
    isReducedMotion: Boolean,
): Float {
    if (remainingPx <= 0f) return 0f
    if (isReducedMotion) {
        return if (isLastItemVisible) {
            remainingPx
        } else {
            minOf(remainingPx, maxOf(viewportHeightPx.toFloat(), 400f))
        }
    }
    val clampedDt = dtSec.coerceIn(0.004f, 0.05f)
    if (!isLastItemVisible) {
        val pageStride = maxOf(24f, viewportHeightPx * 0.42f * (clampedDt / 0.016f))
        return minOf(remainingPx, pageStride)
    }
    if (remainingPx <= 1.5f) return remainingPx
    // Exponential ease-out (~20% closure per 16ms frame) with gentle floor so settling finishes crisply
    val factor = 1f - exp(-14f * clampedDt)
    val step = (remainingPx * factor).coerceAtLeast(1.5f)
    return minOf(step, remainingPx)
}
