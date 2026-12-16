package com.rainclass.pro.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.motion.rememberRainDragSnapController
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.shape.buildContinuousRoundedRectPath
import com.rainclass.pro.core.designsystem.shape.continuousSoftShadow
import com.rainclass.pro.core.designsystem.shape.drawContinuousPathSoftShadow
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.model.AiReasoningEffort
import kotlinx.coroutines.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure visual indicator state for the variable-width mini capsule next to "思考深度".
 * - [AiReasoningEffort.OFF] -> [Mode.OFF] (0 lit bars).
 * - [AiReasoningEffort.AUTO] -> [Mode.AUTO] (distinct muted/auto state, never masquerades as numeric intensity).
 * - Numeric effort levels -> [Mode.INTENSITY] with 1..5 lit bars representing relative strength.
 */
internal data class ThinkingMiniBarVisual(
    val mode: Mode,
    val litSegments: Int,
) {
    enum class Mode { OFF, AUTO, INTENSITY }
}

internal fun resolveThinkingMiniBarVisual(
    availableLevels: List<AiReasoningEffort>,
    selectedLevel: AiReasoningEffort,
): ThinkingMiniBarVisual = when (selectedLevel) {
    AiReasoningEffort.OFF -> ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.OFF, 0)
    AiReasoningEffort.AUTO -> ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.AUTO, 0)
    else -> {
        val numeric = availableLevels.filter { it != AiReasoningEffort.AUTO && it != AiReasoningEffort.OFF }
        ThinkingMiniBarVisual(ThinkingMiniBarVisual.Mode.INTENSITY, numeric.indexOf(selectedLevel) + 1)
    }
}

internal fun computeReasoningFractionForX(
    xPx: Float,
    trackWidthPx: Float,
    thumbRadiusPx: Float,
): Float {
    val pad = thumbRadiusPx.coerceAtLeast(1f)
    val usable = (trackWidthPx - pad * 2f).coerceAtLeast(1f)
    return ((xPx - pad) / usable).coerceIn(0f, 1f)
}

internal fun computeReasoningStopIndex(
    fraction: Float,
    levelCount: Int,
): Int {
    if (levelCount <= 1) return 0
    return (fraction.coerceIn(0f, 1f) * (levelCount - 1)).roundToInt().coerceIn(0, levelCount - 1)
}

/**
 * Computes dynamic mini-capsule width according to the active model's real supported level count.
 */
internal fun computeDynamicMiniCapsuleWidthDp(levelCount: Int): Dp = when (levelCount.coerceAtLeast(1)) {
    1 -> 24.dp
    2 -> 44.dp
    3 -> 60.dp
    4 -> 76.dp
    5 -> 90.dp
    else -> (levelCount * 15 + 10).coerceAtMost(112).dp
}

/**
 * Collapsed thinking-depth trigger placed directly above the top-left of the AI composer input box.
 * - One segment per intensity, plus a distinct automatic mode marker.
 * - Chevron follows a stable label slot and rotates
 *   smoothly on expand/collapse.
 * - Uses [RainPressStyle.NONE] so clicking drives the capsule morph directly without any gray
 *   rounded-rectangle press highlight.
 */
@Composable
fun ThinkingDepthTriggerButton(
    availableLevels: List<AiReasoningEffort>,
    selectedLevel: AiReasoningEffort,
    expanded: Boolean,
    enabled: Boolean = availableLevels.size > 1,
    morphProgress: Float = if (expanded) 1f else 0f,
    onCapsuleBoundsInRoot: (Rect) -> Unit = {},
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (availableLevels.isEmpty()) return
    val perf = LocalRainPerformanceProfile.current

    val effectiveLevel = selectedLevel.takeIf { it in availableLevels }
        ?: availableLevels.first()

    val levelTextStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
    )

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = RainMotion.chevronRotateSpec(perf.isReducedMotion),
        label = "thinkingTriggerChevron",
    )

    val levelColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        effectiveLevel == AiReasoningEffort.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(ContinuousRoundedCornerShape(11.dp))
            .then(
                if (enabled) {
                    Modifier.elasticClickable(
                        pressStyle = RainPressStyle.NONE,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .semantics {
                contentDescription = if (enabled) {
                    "思考深度，当前 ${effectiveLevel.label}"
                } else {
                    "思考深度，固定 ${effectiveLevel.label}"
                }
                stateDescription = when {
                    !enabled -> "固定档位"
                    expanded -> "已展开"
                    else -> "已收起"
                }
                role = Role.Button
            }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "思考深度",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )

        ThinkingDepthMiniCapsule(
            availableLevels = availableLevels,
            selectedLevel = effectiveLevel,
            morphProgress = morphProgress,
            onBoundsInRoot = onCapsuleBoundsInRoot,
        )

        // Reserve the widest label so the target and chevron stay put across effort changes.
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val density = LocalDensity.current
        val labelWidth = remember(measurer, availableLevels, levelTextStyle, density) {
            with(density) { availableLevels.maxOf { measurer.measure(it.label, levelTextStyle).size.width }.toDp() }
        }
        Row(
            modifier = Modifier.animateContentSize(
                animationSpec = RainMotion.chevronRotateSpec(perf.isReducedMotion),
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = effectiveLevel.label,
                modifier = Modifier.width(labelWidth),
                style = levelTextStyle,
                color = levelColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (enabled) {
                Icon(
                    imageVector = RainIcons.Down,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }
    }
}

/**
 * Off extinguishes the segments. Auto has a separate ring marker.
 * When [morphProgress] > 0.005f, the inner segments yield cleanly to [ThinkingDepthMorphOverlay]
 * leaving only a faint recessed track well so there is zero ghosting or double-draw.
 */
@Composable
private fun ThinkingDepthMiniCapsule(
    availableLevels: List<AiReasoningEffort>,
    selectedLevel: AiReasoningEffort,
    morphProgress: Float,
    onBoundsInRoot: (Rect) -> Unit,
) {
    val perf = LocalRainPerformanceProfile.current
    val compact = remember(availableLevels) { availableLevels.filterNot { it == AiReasoningEffort.OFF } }
    val count = compact.size
    val selectedIdx = compact.indexOf(selectedLevel)
    val containerWidth = computeDynamicMiniCapsuleWidthDp(count)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val inactiveBar = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val activeBar = MaterialTheme.colorScheme.primary
    val autoBar = activeBar.copy(alpha = 0.18f)

    val trackWellAlpha = lerp(1f, 0.22f, morphProgress.coerceIn(0f, 1f))
    val innerBarsAlpha = if (morphProgress > 0.005f) 0f else 1f
    val outerShape = ContinuousRoundedCornerShape(9.dp)
    val barShape = ContinuousRoundedCornerShape(4.5.dp)

    Row(
        modifier = Modifier
            .animateContentSize(animationSpec = RainMotion.morphExpandSpec(perf.isReducedMotion))
            .size(width = containerWidth, height = 18.dp)
            .onGloballyPositioned { coords -> onBoundsInRoot(coords.boundsInRoot()) }
            .clip(outerShape)
            .background(trackColor.copy(alpha = trackWellAlpha))
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until count) {
            val auto = compact[i] == AiReasoningEffort.AUTO
            val target = resolveCapsuleSegmentColor(
                auto = auto,
                index = i,
                selectedIndex = selectedIdx,
                selectedLevel = selectedLevel,
                activeColor = activeBar,
                autoColor = autoBar,
                inactiveColor = inactiveBar,
            )
            val barColor by androidx.compose.animation.animateColorAsState(
                target, RainMotion.iconMorphSpec(perf.isReducedMotion), label = "depthSegment",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .graphicsLayer { alpha = innerBarsAlpha }
                    .clip(barShape)
                    .background(barColor),
                contentAlignment = Alignment.Center,
            ) {
                if (auto) Canvas(Modifier.size(5.dp)) {
                    drawCircle(if (selectedLevel == AiReasoningEffort.AUTO) Color.White else activeBar,
                        radius = 1.8.dp.toPx(), style = Stroke(1.dp.toPx()))
                }
            }
        }
    }
}

private fun resolveCapsuleSegmentColor(
    auto: Boolean,
    index: Int,
    selectedIndex: Int,
    selectedLevel: AiReasoningEffort,
    activeColor: Color,
    autoColor: Color,
    inactiveColor: Color,
): Color = when {
    auto -> if (selectedLevel == AiReasoningEffort.AUTO) activeColor else autoColor
    selectedLevel == AiReasoningEffort.OFF || selectedLevel == AiReasoningEffort.AUTO -> inactiveColor
    index <= selectedIndex -> activeColor
    else -> inactiveColor
}

/**
 * Standalone floating thinking-depth popover with continuous-corner silhouette and outer-clipped
 * soft shadow (zero HWUI alpha-shadow cutout or rectangular artifacts).
 */
@Composable
fun ThinkingDepthFloatingPanel(
    availableLevels: List<AiReasoningEffort>,
    selectedLevel: AiReasoningEffort,
    onSelectLevel: (AiReasoningEffort) -> Unit,
    maxWidth: Dp = 264.dp,
    shadowProgress: Float = 1f,
    onPanelBoundsInRoot: (Rect) -> Unit = {},
    onTrackBoundsInRoot: (Rect) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val levels = remember(availableLevels) {
        availableLevels.ifEmpty { listOf(AiReasoningEffort.AUTO) }
    }
    val effectiveSelected = selectedLevel.takeIf { it in levels } ?: levels.first()
    var previewLevel by remember(levels, effectiveSelected) { mutableStateOf(effectiveSelected) }

    LaunchedEffect(effectiveSelected) {
        previewLevel = effectiveSelected
    }

    val panelColor = tokens.cardSurface
    val cardShape = ContinuousRoundedCornerShape(18.dp)
    val rimColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.42f else 0.55f)

    Surface(
        shape = cardShape,
        color = panelColor,
        shadowElevation = 0.dp,
        border = BorderStroke(0.75.dp, rimColor),
        modifier = modifier
            .widthIn(min = 220.dp, max = maxWidth)
            .onGloballyPositioned { coords -> onPanelBoundsInRoot(coords.boundsInRoot()) }
            .continuousSoftShadow(
                shape = cardShape,
                elevation = 10.dp,
                ambientAlpha = if (tokens.isDark) 0.14f else 0.045f,
                spotAlpha = if (tokens.isDark) 0.24f else 0.095f,
                progress = shadowProgress,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "思考深度",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = previewLevel.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (previewLevel == AiReasoningEffort.OFF) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            ReasoningEffortCapsuleSlider(
                availableLevels = levels,
                selectedLevel = effectiveSelected,
                onPreviewLevelChanged = { previewLevel = it },
                onSelectLevel = onSelectLevel,
                onTrackBoundsInRoot = onTrackBoundsInRoot,
            )
        }
    }
}

/**
 * Spatially continuous morph overlay animating the collapsed mini-capsules directly upward into
 * the expanded thinking-depth card and slider (and reversing seamlessly on collapse/interrupt).
 *
 * Uses exact measured coordinates from [originCapsuleRect], [destPanelRect], and [destTrackRect]:
 * - Card silhouette + outer-clipped continuous soft shadow expand smoothly from the anchor region.
 * - Individual continuous-corner capsules physically lift, scale, separate, and coalesce into the
 *   slider track, active primary fill, embedded stop dots, and emerging circular thumb.
 * - Header & stop labels fade in over the second half of expansion (and fade out first on collapse).
 */
@Composable
fun ThinkingDepthMorphOverlay(
    progress: Float,
    availableLevels: List<AiReasoningEffort>,
    selectedLevel: AiReasoningEffort,
    originCapsuleRect: Rect,
    destPanelRect: Rect,
    destTrackRect: Rect,
    modifier: Modifier = Modifier,
) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.002f || availableLevels.isEmpty()) return

    val tokens = LocalRainTokens.current
    val density = LocalDensity.current
    val compact = remember(availableLevels) { availableLevels.filterNot { it == AiReasoningEffort.OFF } }
    val count = availableLevels.size
    val selectedIdx = availableLevels.indexOf(selectedLevel).coerceIn(0, count - 1)
    val maxIndex = (count - 1).coerceAtLeast(1)
    val selectedFrac = if (count > 1) selectedIdx.toFloat() / maxIndex.toFloat() else 0.5f

    val panelColor = tokens.cardSurface
    val rimColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.42f else 0.55f)
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.primary
    val inactiveBar = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val autoBar = primary.copy(alpha = 0.18f)
    val activeFillColor = when (selectedLevel) {
        AiReasoningEffort.OFF -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
        AiReasoningEffort.AUTO -> primary.copy(alpha = 0.55f)
        else -> primary
    }
    val inactiveDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val activeDotColor = Color.White.copy(alpha = 0.72f)
    val thumbSurfaceColor = if (tokens.isDark) Color(0xFFF6F7FB) else Color.White
    val thumbRimColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.35f else 0.55f)

    // Overlapped phase progress curves
    val cardT = ((p - 0.04f) / 0.80f).coerceIn(0f, 1f)
    val fillCoalesceT = ((p - 0.44f) / 0.56f).coerceIn(0f, 1f)
    val thumbAppearT = ((p - 0.52f) / 0.48f).coerceIn(0f, 1f)
    val textT = ((p - 0.46f) / 0.54f).coerceIn(0f, 1f)

    val cardPath = remember { Path() }
    val trackPath = remember { Path() }
    val fillPath = remember { Path() }
    val barPath = remember { Path() }

    val destPanelLeftDp = with(density) { destPanelRect.left.toDp() }
    val destPanelTopDp = with(density) { destPanelRect.top.toDp() }
    val destPanelWidthDp = with(density) { destPanelRect.width.toDp() }
    val destPanelHeightDp = with(density) { destPanelRect.height.toDp() }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Expanding continuous-corner card + outer-clipped soft shadow
            val anchorPadH = 10.dp.toPx()
            val anchorPadV = 8.dp.toPx()
            val startCardLeft = (originCapsuleRect.left - anchorPadH).coerceAtLeast(destPanelRect.left)
            val startCardTop = originCapsuleRect.top - anchorPadV
            val startCardRight = (originCapsuleRect.right + anchorPadH).coerceAtMost(destPanelRect.right)
            val startCardBottom = originCapsuleRect.bottom + anchorPadV

            val cardLeft = lerp(startCardLeft, destPanelRect.left, cardT)
            val cardTop = lerp(startCardTop, destPanelRect.top, cardT)
            val cardRight = lerp(startCardRight, destPanelRect.right, cardT)
            val cardBottom = lerp(startCardBottom, destPanelRect.bottom, cardT)
            val cardW = (cardRight - cardLeft).coerceAtLeast(1f)
            val cardH = (cardBottom - cardTop).coerceAtLeast(1f)
            val cardRadius = lerp(12.dp.toPx(), 18.dp.toPx(), cardT)

            if (cardT > 0.01f) {
                buildContinuousRoundedRectPath(
                    width = cardW,
                    height = cardH,
                    topLeft = cardRadius,
                    topRight = cardRadius,
                    bottomRight = cardRadius,
                    bottomLeft = cardRadius,
                    offsetX = cardLeft,
                    offsetY = cardTop,
                    targetPath = cardPath,
                )
                drawContinuousPathSoftShadow(
                    composePath = cardPath,
                    elevationPx = 10.dp.toPx() * cardT,
                    ambientAlpha = (if (tokens.isDark) 0.14f else 0.045f) * cardT,
                    spotAlpha = (if (tokens.isDark) 0.24f else 0.095f) * cardT,
                )
                val fillAlpha = (cardT * 1.18f).coerceIn(0f, 1f)
                drawPath(path = cardPath, color = panelColor.copy(alpha = fillAlpha))
                drawPath(
                    path = cardPath,
                    color = rimColor.copy(alpha = rimColor.alpha * fillAlpha),
                    style = Stroke(width = 0.75.dp.toPx()),
                )
            }

            // 2. Morphing capsule track from origin mini-capsule bounds -> destination 26dp slider track
            val trackLeft = lerp(originCapsuleRect.left, destTrackRect.left, p)
            val trackTop = lerp(originCapsuleRect.top, destTrackRect.top, p)
            val trackRight = lerp(originCapsuleRect.right, destTrackRect.right, p)
            val trackBottom = lerp(originCapsuleRect.bottom, destTrackRect.bottom, p)
            val trackW = (trackRight - trackLeft).coerceAtLeast(1f)
            val trackH = (trackBottom - trackTop).coerceAtLeast(1f)
            val trackRadius = trackH / 2f

            buildContinuousRoundedRectPath(
                width = trackW,
                height = trackH,
                topLeft = trackRadius,
                topRight = trackRadius,
                bottomRight = trackRadius,
                bottomLeft = trackRadius,
                offsetX = trackLeft,
                offsetY = trackTop,
                targetPath = trackPath,
            )
            drawPath(path = trackPath, color = trackBg)

            // 3. Coalescing primary slider active fill inside the morphing track
            val thumbRadiusPx = 16.dp.toPx()
            val padX = lerp(4.dp.toPx(), thumbRadiusPx.coerceAtMost(trackW / 2f), p)
            val usableW = (trackW - padX * 2f).coerceAtLeast(0f)
            val thumbCenterX = trackLeft + padX + usableW * selectedFrac
            val trackCenterY = trackTop + trackH / 2f

            val fillW = if (count <= 1 || selectedFrac >= 0.995f) {
                trackW
            } else {
                ((thumbCenterX - trackLeft) + trackRadius * 0.65f).coerceIn(trackH, trackW)
            }
            if (fillCoalesceT > 0.01f) {
                buildContinuousRoundedRectPath(
                    width = fillW,
                    height = trackH,
                    topLeft = trackRadius,
                    topRight = trackRadius,
                    bottomRight = trackRadius,
                    bottomLeft = trackRadius,
                    offsetX = trackLeft,
                    offsetY = trackTop,
                    targetPath = fillPath,
                )
                drawPath(path = fillPath, color = activeFillColor.copy(alpha = activeFillColor.alpha * fillCoalesceT))
            }

            // 4. Individual mini-capsules rising, expanding in size & spacing, then settling into stop dots
            val originPadH = 4.dp.toPx()
            val originGap = 3.dp.toPx()
            val originInnerW = (originCapsuleRect.width - originPadH * 2f - originGap * (compact.size - 1).coerceAtLeast(0)).coerceAtLeast(4f)
            val originSegW = originInnerW / compact.size.coerceAtLeast(1).toFloat()
            val originSegH = 7.dp.toPx()
            val originCenterY = originCapsuleRect.center.y
            val dotDiameter = 4.dp.toPx()

            for (i in 0 until count) {
                val level = availableLevels[i]
                val slot = compact.indexOf(level)
                val auto = level == AiReasoningEffort.AUTO
                val startCenterX = originCapsuleRect.left + originPadH + slot.coerceAtLeast(0) * (originSegW + originGap) + originSegW / 2f
                val stopFrac = if (count > 1) i.toFloat() / maxIndex.toFloat() else 0.5f
                val endCenterX = destTrackRect.left + thumbRadiusPx.coerceAtMost(destTrackRect.width / 2f) +
                    (destTrackRect.width - thumbRadiusPx.coerceAtMost(destTrackRect.width / 2f) * 2f).coerceAtLeast(0f) * stopFrac
                val endCenterY = destTrackRect.center.y

                val cx = lerp(startCenterX, endCenterX, p)
                val cy = lerp(originCenterY, endCenterY, p)

                // Mid-flight swell so capsules visibly enlarge before coalescing into stop dots
                val midW = (originSegW * 1.48f).coerceAtMost((destTrackRect.width / count.toFloat()) * 0.72f)
                val midH = 12.dp.toPx()
                val segW = if (p < 0.55f) {
                    lerp(originSegW, midW, (p / 0.55f).coerceIn(0f, 1f))
                } else {
                    lerp(midW, dotDiameter, ((p - 0.55f) / 0.45f).coerceIn(0f, 1f))
                }
                val segH = if (p < 0.55f) {
                    lerp(originSegH, midH, (p / 0.55f).coerceIn(0f, 1f))
                } else {
                    lerp(midH, dotDiameter, ((p - 0.55f) / 0.45f).coerceIn(0f, 1f))
                }
                val segR = (segH / 2f).coerceAtMost(segW / 2f)

                val startColor = resolveCapsuleSegmentColor(
                    auto = auto,
                    index = slot,
                    selectedIndex = compact.indexOf(selectedLevel),
                    selectedLevel = selectedLevel,
                    activeColor = primary,
                    autoColor = autoBar,
                    inactiveColor = inactiveBar,
                )
                val isCovered = cx <= trackLeft + fillW - dotDiameter / 2f
                val endDotColor = if (isCovered) activeDotColor else inactiveDotColor
                val segColor = androidx.compose.ui.graphics.lerp(startColor, endDotColor, fillCoalesceT)

                buildContinuousRoundedRectPath(
                    width = segW,
                    height = segH,
                    topLeft = segR,
                    topRight = segR,
                    bottomRight = segR,
                    bottomLeft = segR,
                    offsetX = cx - segW / 2f,
                    offsetY = cy - segH / 2f,
                    targetPath = barPath,
                )
                // Off appears only as a slider stop and has no originating mini segment.
                val visibility = if (slot < 0) fillCoalesceT else 1f
                drawPath(barPath, segColor, alpha = visibility)
                if (auto) {
                    drawCircle(if (selectedLevel == AiReasoningEffort.AUTO) Color.White else primary,
                        radius = 1.8.dp.toPx(), center = Offset(cx, cy), alpha = 1f - fillCoalesceT,
                        style = Stroke(1.dp.toPx()))
                }
            }

            // 5. Emerging circular white thumb centered on the active stop
            if (thumbAppearT > 0.01f) {
                val r = thumbRadiusPx * lerp(0.58f, 1f, thumbAppearT)
                drawCircle(
                    color = Color.Black.copy(alpha = (if (tokens.isDark) 0.24f else 0.12f) * thumbAppearT),
                    radius = r * 1.04f,
                    center = Offset(thumbCenterX, trackCenterY + 1.5.dp.toPx()),
                )
                drawCircle(
                    color = thumbSurfaceColor.copy(alpha = thumbAppearT),
                    radius = r,
                    center = Offset(thumbCenterX, trackCenterY),
                )
                drawCircle(
                    color = thumbRimColor.copy(alpha = thumbRimColor.alpha * thumbAppearT),
                    radius = r,
                    center = Offset(thumbCenterX, trackCenterY),
                    style = Stroke(width = 0.6.dp.toPx()),
                )
            }
        }

        // 6. Header title & stop labels fading cleanly over destination panel
        if (textT > 0.01f) {
            val liftPx = with(density) { (1f - textT) * 6.dp.toPx() }
            Column(
                modifier = Modifier
                    .offset(x = destPanelLeftDp, y = destPanelTopDp)
                    .size(width = destPanelWidthDp, height = destPanelHeightDp)
                    .graphicsLayer {
                        alpha = textT
                        translationY = liftPx
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "思考深度",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = selectedLevel.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (selectedLevel == AiReasoningEffort.OFF) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            primary
                        },
                        maxLines = 1,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    availableLevels.forEachIndexed { idx, effort ->
                        val isCurrent = idx == selectedIdx
                        Text(
                            text = effort.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isCurrent) {
                                if (effort == AiReasoningEffort.OFF) MaterialTheme.colorScheme.onSurface else primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}


/**
 * Shared thinking-depth slider card used inside the Model Selector sheet and AI Profile Editor.
 * Reuses the exact same [ReasoningEffortCapsuleSlider] core control as [ThinkingDepthFloatingPanel].
 */
@Composable
fun CodexReasoningEffortSlider(
    availableLevels: List<AiReasoningEffort>,
    selectedLevel: AiReasoningEffort,
    familyLabel: String,
    onSelectLevel: (AiReasoningEffort) -> Unit,
    modifier: Modifier = Modifier,
) {
    val levels = remember(availableLevels) {
        availableLevels.ifEmpty { listOf(AiReasoningEffort.AUTO) }
    }
    val effectiveSelected = selectedLevel.takeIf { it in levels } ?: levels.first()
    var previewLevel by remember(levels, effectiveSelected) { mutableStateOf(effectiveSelected) }

    LaunchedEffect(effectiveSelected) {
        previewLevel = effectiveSelected
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "思考深度",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = previewLevel.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (previewLevel == AiReasoningEffort.OFF) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }

        if (familyLabel.startsWith("兼容模式")) {
            Text("档位未确认，Auto 跟随服务商。手动选择后会尝试发送思考参数。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ReasoningEffortCapsuleSlider(
            availableLevels = levels,
            selectedLevel = effectiveSelected,
            onPreviewLevelChanged = { previewLevel = it },
            onSelectLevel = onSelectLevel,
        )
    }
}

/**
 * Shared Apple-style capsule slider core control:
 * - 26dp tall capsule track (13dp radius), neutral grey unfilled track, solid theme primary fill
 *   (no gradients), embedded 4dp stop dots.
 * - 32dp white circular thumb protruding 3dp above and below the 26dp track with subtle unclipped shadow.
 * - Instant press response, continuous finger tracking from thumb center with clamped travel,
 *   midpoint-crossing preview updates, light spring bounce on release, single commit per gesture,
 *   cancel rollback, direct tap on track or bottom labels, and accessibility increment/decrement.
 */
@Composable
fun ReasoningEffortCapsuleSlider(
    availableLevels: List<AiReasoningEffort>,
    selectedLevel: AiReasoningEffort,
    onSelectLevel: (AiReasoningEffort) -> Unit,
    onPreviewLevelChanged: (AiReasoningEffort) -> Unit = {},
    onTrackBoundsInRoot: (Rect) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentTokens by rememberUpdatedState(tokens)
    val levels = remember(availableLevels) {
        availableLevels.ifEmpty { listOf(AiReasoningEffort.AUTO) }
    }
    val adjustable = levels.size > 1
    val selectedIndex = levels.indexOf(selectedLevel).let { if (it >= 0) it else 0 }
    val maxIndex = (levels.size - 1).coerceAtLeast(1)

    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelectLevel)
    val currentOnPreview by rememberUpdatedState(onPreviewLevelChanged)
    val currentHaptic by rememberUpdatedState(haptic)
    val currentReducedMotion by rememberUpdatedState(perf.isReducedMotion)

    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val snapController = rememberRainDragSnapController(
        selectedIndex = selectedIndex,
        maxIndex = (levels.size - 1).coerceAtLeast(0),
    )
    var previewIndex by remember(levels, selectedIndex) { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex, levels, perf.isReducedMotion) {
        snapController.syncExternalSelection(
            targetIndex = selectedIndex,
            animate = !perf.isReducedMotion,
            animationSpec = RainMotion.dragSnapSpring(perf.isReducedMotion),
        )
        if (!snapController.isDragging) {
            previewIndex = selectedIndex
        }
    }

    val isDragging = snapController.isDragging
    val displayFraction = if (adjustable) {
        (snapController.position / maxIndex.toFloat()).coerceIn(0f, 1f)
    } else {
        0.5f
    }
    val activeStopIndex = if (adjustable) {
        snapController.position.roundToInt().coerceIn(0, levels.lastIndex)
    } else {
        0
    }
    val activeVisualLevel = levels.getOrElse(if (isDragging) previewIndex else activeStopIndex) { selectedLevel }

    val primary = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val inactiveDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val activeDotColor = Color.White.copy(alpha = 0.72f)
    val activeFillColor = when (activeVisualLevel) {
        AiReasoningEffort.OFF -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
        AiReasoningEffort.AUTO -> primary.copy(alpha = 0.55f)
        else -> primary
    }
    val thumbSurfaceColor = if (tokens.isDark) Color(0xFFF6F7FB) else Color.White
    val thumbRimColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.35f else 0.55f)

    val thumbDiameterDp = 32.dp
    val trackHeightDp = 26.dp
    val thumbDiameterPx = with(density) { thumbDiameterDp.toPx() }
    val thumbRadiusPx = thumbDiameterPx / 2f
    val trackPath = remember { androidx.compose.ui.graphics.Path() }
    val fillPath = remember { androidx.compose.ui.graphics.Path() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (adjustable) 1f else 0.72f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(thumbDiameterPx) }
                .semantics {
                    contentDescription = "思考深度滑块"
                    stateDescription = activeVisualLevel.label
                    if (adjustable) {
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = selectedIndex.toFloat(),
                            range = 0f..maxIndex.toFloat(),
                            steps = (levels.size - 2).coerceAtLeast(0),
                        )
                        setProgress { targetValue ->
                            val idx = targetValue.roundToInt().coerceIn(0, levels.lastIndex)
                            if (idx != selectedIndex) {
                                snapController.selectStop(
                                    targetIndex = idx,
                                    animationSpec = RainMotion.dragSnapSpring(currentReducedMotion),
                                    animate = !currentReducedMotion,
                                ) { selected ->
                                    previewIndex = selected
                                    currentOnPreview(levels[selected])
                                    currentOnSelect(levels[selected])
                                }
                                true
                            } else {
                                false
                            }
                        }
                        val actions = mutableListOf<CustomAccessibilityAction>()
                        if (selectedIndex > 0) {
                            actions += CustomAccessibilityAction("降低思考深度") {
                                snapController.selectStop(
                                    targetIndex = selectedIndex - 1,
                                    animationSpec = RainMotion.dragSnapSpring(currentReducedMotion),
                                    animate = !currentReducedMotion,
                                ) { selected ->
                                    previewIndex = selected
                                    currentOnPreview(levels[selected])
                                    currentOnSelect(levels[selected])
                                }
                                true
                            }
                        }
                        if (selectedIndex < levels.lastIndex) {
                            actions += CustomAccessibilityAction("提高思考深度") {
                                snapController.selectStop(
                                    targetIndex = selectedIndex + 1,
                                    animationSpec = RainMotion.dragSnapSpring(currentReducedMotion),
                                    animate = !currentReducedMotion,
                                ) { selected ->
                                    previewIndex = selected
                                    currentOnPreview(levels[selected])
                                    currentOnSelect(levels[selected])
                                }
                                true
                            }
                        }
                        if (actions.isNotEmpty()) {
                            customActions = actions
                        }
                    }
                }
                .then(
                    if (adjustable) {
                        Modifier.pointerInput(levels, thumbRadiusPx) {
                            val dragStartSlop = viewConfiguration.touchSlop * 0.45f
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()

                                val startIdx = currentSelectedIndex
                                var curPreviewIdx = snapController.position.roundToInt().coerceIn(0, levels.lastIndex)
                                val usableW = (trackWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
                                val currentThumbCenterX = thumbRadiusPx + usableW * (snapController.position / maxIndex.toFloat()).coerceIn(0f, 1f)
                                val downSlot = computeReasoningFractionForX(down.position.x, trackWidthPx, thumbRadiusPx) * maxIndex
                                val touchedNearThumb = abs(down.position.x - currentThumbCenterX) <= thumbDiameterPx * 0.85f

                                // If finger grabbed the thumb (or interrupted a mid-flight snap near it), enter drag immediately.
                                // If finger touched a distant stop on the track, wait for slight drag before snapping so a tap glides smoothly!
                                var hasEnteredDrag = touchedNearThumb
                                if (hasEnteredDrag) {
                                    snapController.beginDrag(
                                        initialPosition = downSlot,
                                        originIndex = startIdx,
                                    )
                                    val downIdx = downSlot.roundToInt().coerceIn(0, levels.lastIndex)
                                    if (downIdx != curPreviewIdx) {
                                        curPreviewIdx = downIdx
                                        previewIndex = downIdx
                                        currentOnPreview(levels[downIdx])
                                        performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                                    }
                                }

                                var activePointerId = down.id
                                var committed = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == activePointerId }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        activePointerId = change.id

                                        val slot = computeReasoningFractionForX(change.position.x, trackWidthPx, thumbRadiusPx) * maxIndex

                                        if (!change.pressed) {
                                            change.consume()
                                            committed = true
                                            val reduced = currentReducedMotion
                                            if (hasEnteredDrag) {
                                                snapController.dragTo(slot)
                                                snapController.endDrag(
                                                    animationSpec = RainMotion.dragSnapSpring(reduced),
                                                    animate = !reduced,
                                                ) { finalIdx ->
                                                    previewIndex = finalIdx
                                                    currentOnPreview(levels[finalIdx])
                                                    if (finalIdx != curPreviewIdx) {
                                                        performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                                                    }
                                                    if (finalIdx != startIdx) {
                                                        currentOnSelect(levels[finalIdx])
                                                    }
                                                }
                                            } else {
                                                val tappedIdx = slot.roundToInt().coerceIn(0, levels.lastIndex)
                                                snapController.selectStop(
                                                    targetIndex = tappedIdx,
                                                    animationSpec = RainMotion.dragSnapSpring(reduced),
                                                    animate = !reduced,
                                                ) { finalIdx ->
                                                    previewIndex = finalIdx
                                                    currentOnPreview(levels[finalIdx])
                                                    if (finalIdx != startIdx) {
                                                        performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                                                        currentOnSelect(levels[finalIdx])
                                                    }
                                                }
                                            }
                                            break
                                        }

                                        change.consume()
                                        if (!hasEnteredDrag && abs(change.position.x - down.position.x) >= dragStartSlop) {
                                            hasEnteredDrag = true
                                            snapController.beginDrag(
                                                initialPosition = slot,
                                                originIndex = startIdx,
                                            )
                                        }
                                        if (hasEnteredDrag) {
                                            snapController.dragTo(slot)
                                            val idx = slot.roundToInt().coerceIn(0, levels.lastIndex)
                                            if (idx != curPreviewIdx) {
                                                curPreviewIdx = idx
                                                previewIndex = idx
                                                currentOnPreview(levels[idx])
                                                performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                                            }
                                        }
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } finally {
                                    if (!committed) {
                                        val reduced = currentReducedMotion
                                        snapController.cancelDrag(
                                            animationSpec = RainMotion.dragSnapSpring(reduced),
                                            animate = !reduced,
                                        )
                                        previewIndex = startIdx
                                        currentOnPreview(levels[startIdx])
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            // 26dp tall continuous-corner capsule track with solid fill and embedded 4dp stop dots
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeightDp)
                    .onGloballyPositioned { coords -> onTrackBoundsInRoot(coords.boundsInRoot()) },
            ) {
                val trackH = size.height
                val radius = trackH / 2f
                val padX = thumbRadiusPx.coerceAtMost(size.width / 2f)
                val usableW = (size.width - padX * 2f).coerceAtLeast(0f)
                val thumbCenterX = padX + usableW * displayFraction
                val cy = trackH / 2f

                buildContinuousRoundedRectPath(
                    width = size.width,
                    height = trackH,
                    topLeft = radius,
                    topRight = radius,
                    bottomRight = radius,
                    bottomLeft = radius,
                    targetPath = trackPath,
                )
                drawPath(path = trackPath, color = trackBg)

                // Solid theme accent active fill (zero gradient)
                val fillW = if (!adjustable || displayFraction >= 0.995f) {
                    size.width
                } else {
                    (thumbCenterX + radius * 0.65f).coerceIn(trackH, size.width)
                }
                buildContinuousRoundedRectPath(
                    width = fillW,
                    height = trackH,
                    topLeft = radius,
                    topRight = radius,
                    bottomRight = radius,
                    bottomLeft = radius,
                    targetPath = fillPath,
                )
                drawPath(path = fillPath, color = activeFillColor)

                // Embedded 4dp stop dots
                val dotRadius = 2.dp.toPx()
                levels.indices.forEach { idx ->
                    val frac = if (adjustable) idx.toFloat() / maxIndex.toFloat() else 0.5f
                    val nx = padX + usableW * frac
                    val isCovered = nx <= fillW - dotRadius
                    drawCircle(
                        color = if (isCovered) activeDotColor else inactiveDotColor,
                        radius = dotRadius,
                        center = Offset(nx, cy),
                    )
                }
            }

            // 32dp white circular thumb protruding 3dp above and below the 26dp track (true circle preserved)
            val usablePx = (trackWidthPx - thumbDiameterPx).coerceAtLeast(0f)
            val thumbOffsetX = (usablePx * displayFraction).roundToInt()
            Surface(
                shape = CircleShape,
                color = thumbSurfaceColor,
                shadowElevation = if (isDragging) 5.dp else 3.dp,
                border = BorderStroke(0.5.dp, thumbRimColor),
                modifier = Modifier
                    .offset { IntOffset(x = thumbOffsetX, y = 0) }
                    .size(thumbDiameterDp),
            ) {}
        }

        // Evenly spaced clickable level labels beneath the track (tap glides smoothly via shared controller)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            levels.forEachIndexed { idx, effort ->
                val isCurrent = idx == (if (isDragging) previewIndex else activeStopIndex)
                Text(
                    text = effort.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isCurrent) {
                        if (effort == AiReasoningEffort.OFF) MaterialTheme.colorScheme.onSurface else primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedCornerShape(6.dp))
                        .then(
                            if (adjustable) {
                                Modifier.elasticClickable(
                                    pressedScale = 0.94f,
                                    pressStyle = RainPressStyle.SCALE_ALPHA,
                                    role = Role.Button,
                                    onClick = {
                                        snapController.selectStop(
                                            targetIndex = idx,
                                            animationSpec = RainMotion.dragSnapSpring(perf.isReducedMotion),
                                            animate = !perf.isReducedMotion,
                                        ) { selected ->
                                            previewIndex = selected
                                            onPreviewLevelChanged(levels[selected])
                                            if (levels[selected] != selectedLevel) {
                                                onSelectLevel(levels[selected])
                                            }
                                        }
                                    },
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                )
            }
        }
    }
}
