package com.rainclass.pro.ui

/**
 * Responsive layout breakpoint modes for RainClass Pro's adaptive UI:
 * - Phones in portrait use [PORTRAIT_SINGLE_PANE] with bottom navigation bar
 * - Landscape phones (width >= 600dp && width > height) and tablets/foldables (width >= 720dp)
 *   automatically unlock [WIDE_DUAL_PANE] split-screen Classroom Studio + compact left nav rail
 */
enum class ClassroomLayoutMode {
    PORTRAIT_SINGLE_PANE,
    WIDE_DUAL_PANE,
}

internal fun resolveClassroomLayoutMode(widthDp: Int, heightDp: Int): ClassroomLayoutMode = when {
    widthDp >= 720 -> ClassroomLayoutMode.WIDE_DUAL_PANE
    widthDp >= 600 && widthDp > heightDp -> ClassroomLayoutMode.WIDE_DUAL_PANE
    else -> ClassroomLayoutMode.PORTRAIT_SINGLE_PANE
}

internal fun shouldUseSideNavRail(widthDp: Int, heightDp: Int): Boolean =
    resolveClassroomLayoutMode(widthDp, heightDp) == ClassroomLayoutMode.WIDE_DUAL_PANE

/**
 * Width-aware dual-pane metrics for standalone AI Companion (#21):
 * - Driven strictly by actual available content width (after subtracting side rail & safe insets).
 * - Never activates when embedded inside Classroom's dual-pane split view (avoids 3-column squeeze).
 * - Left persistent history sidebar: 240..300dp, gap 16dp, right chat pane >= 560dp.
 */
internal data class AiWidePaneMetrics(
    val showPersistentHistorySidebar: Boolean,
    val sidebarWidthDp: Int,
)

internal fun resolveAiWidePaneMetrics(
    availableWidthDp: Int,
    isEmbeddedInSplitPane: Boolean,
): AiWidePaneMetrics {
    if (isEmbeddedInSplitPane || availableWidthDp < 840) {
        return AiWidePaneMetrics(showPersistentHistorySidebar = false, sidebarWidthDp = 0)
    }
    val sidebarWidth = (availableWidthDp * 0.27f).toInt().coerceIn(240, 300)
    val remainingChatWidth = availableWidthDp - sidebarWidth - 16
    return if (remainingChatWidth >= 560) {
        AiWidePaneMetrics(showPersistentHistorySidebar = true, sidebarWidthDp = sidebarWidth)
    } else {
        AiWidePaneMetrics(showPersistentHistorySidebar = false, sidebarWidthDp = 0)
    }
}

internal fun resolveCourseGridColumns(availableWidthDp: Int): Int =
    if (availableWidthDp >= 720) 2 else 1
