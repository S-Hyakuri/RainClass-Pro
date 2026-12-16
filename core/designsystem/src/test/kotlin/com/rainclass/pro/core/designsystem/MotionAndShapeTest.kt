package com.rainclass.pro.core.designsystem

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rainclass.pro.core.designsystem.motion.resolveMidpointSnapIndex
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.shape.resolveCornerShoulder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionAndShapeTest {

    // ── Shared Midpoint Snap Logic (Thinking Depth Slider & Bottom Nav Bar) ──

    @Test
    fun resolveMidpointSnapIndexFollowsStrictMidpointAndDirectionTieBreak() {
        // Adjacent stops 0 (0%) and 1 (100%)
        assertEquals(0, resolveMidpointSnapIndex(0.20f, maxIndex = 1, lastDragDirection = 1f, dragOriginIndex = 0))
        assertEquals(0, resolveMidpointSnapIndex(0.45f, maxIndex = 1, lastDragDirection = 1f, dragOriginIndex = 0))
        // Exact 50% midpoint follows last non-zero drag direction
        assertEquals(1, resolveMidpointSnapIndex(0.50f, maxIndex = 1, lastDragDirection = 1f, dragOriginIndex = 0))
        assertEquals(0, resolveMidpointSnapIndex(0.50f, maxIndex = 1, lastDragDirection = -1f, dragOriginIndex = 1))
        assertEquals(1, resolveMidpointSnapIndex(0.55f, maxIndex = 1, lastDragDirection = -1f, dragOriginIndex = 1))
        assertEquals(1, resolveMidpointSnapIndex(0.80f, maxIndex = 1, lastDragDirection = -1f, dragOriginIndex = 1))
    }

    @Test
    fun resolveMidpointSnapIndexHandlesMultiStopReverseAndBoundaryClamping() {
        // 4 stops: indices 0, 1, 2, 3
        assertEquals(0, resolveMidpointSnapIndex(-0.4f, maxIndex = 3, lastDragDirection = -1f, dragOriginIndex = 1))
        assertEquals(1, resolveMidpointSnapIndex(1.20f, maxIndex = 3, lastDragDirection = 1f, dragOriginIndex = 0))
        assertEquals(1, resolveMidpointSnapIndex(1.45f, maxIndex = 3, lastDragDirection = 1f, dragOriginIndex = 0))
        assertEquals(2, resolveMidpointSnapIndex(1.50f, maxIndex = 3, lastDragDirection = 1f, dragOriginIndex = 0))
        assertEquals(1, resolveMidpointSnapIndex(1.50f, maxIndex = 3, lastDragDirection = -1f, dragOriginIndex = 3))
        assertEquals(2, resolveMidpointSnapIndex(1.55f, maxIndex = 3, lastDragDirection = -1f, dragOriginIndex = 3))
        assertEquals(3, resolveMidpointSnapIndex(2.80f, maxIndex = 3, lastDragDirection = 1f, dragOriginIndex = 0))
        assertEquals(3, resolveMidpointSnapIndex(4.5f, maxIndex = 3, lastDragDirection = 1f, dragOriginIndex = 0))
        // Single stop safety
        assertEquals(0, resolveMidpointSnapIndex(0.7f, maxIndex = 0, lastDragDirection = 1f, dragOriginIndex = 0))
    }

    // ── Apple G2 Continuous Corners Geometry & Shape Contract ──

    @Test
    fun continuousCornerShoulderExtendsSmoothlyAndClampsToEdgeBudget() {
        // Normal card corner: radius 54px, smoothing 0.6 -> shoulder extends to 54 * 1.6 = 86.4px (G2 clothoid lead-in)
        val normalShoulder = resolveCornerShoulder(radius = 54f, budgetA = 200f, budgetB = 160f, smoothing = 0.6f)
        assertEquals(86.4f, normalShoulder, 0.01f)
        assertTrue("Continuous corner shoulder must exceed circular radius for smooth G2 transition", normalShoulder > 54f)

        // Tight edge budget clamps shoulder gracefully without self-intersection
        val clampedShoulder = resolveCornerShoulder(radius = 54f, budgetA = 70f, budgetB = 160f, smoothing = 0.6f)
        assertEquals(70f, clampedShoulder, 0.01f)

        // Zero radius -> zero shoulder
        assertEquals(0f, resolveCornerShoulder(radius = 0f, budgetA = 100f, budgetB = 100f, smoothing = 0.6f), 0.001f)
    }

    @Test
    fun continuousRoundedCornerShapeHandlesDegenerateOutlinesAndEqualityCleanly() {
        val density = Density(3f)

        // Zero corners -> Outline.Rectangle
        val rectOutline = ContinuousRoundedCornerShape(0.dp).createOutline(
            size = Size(300f, 180f),
            layoutDirection = LayoutDirection.Ltr,
            density = density,
        )
        assertTrue(rectOutline is Outline.Rectangle)

        // Empty size -> safe Outline.Rectangle without crash
        val emptySize = ContinuousRoundedCornerShape(18.dp).createOutline(
            size = Size(0f, 0f),
            layoutDirection = LayoutDirection.Ltr,
            density = density,
        )
        assertTrue(emptySize is Outline.Rectangle)

        // Value equality & asymmetric grouped corner distinction
        val cardA = ContinuousRoundedCornerShape(18.dp)
        val cardB = ContinuousRoundedCornerShape(18.dp)
        val topOnly = ContinuousRoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 0.dp, bottomStart = 0.dp)
        assertEquals(cardA, cardB)
        assertEquals(cardA.hashCode(), cardB.hashCode())
        assertNotEquals(cardA, topOnly)
    }
}
