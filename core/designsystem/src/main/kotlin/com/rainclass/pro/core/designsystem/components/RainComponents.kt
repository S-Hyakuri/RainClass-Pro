package com.rainclass.pro.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.foundation.rainHeading
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.motion.rememberRainDragSnapController
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.shape.continuousSoftShadow
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainBackdropStyle
import com.rainclass.pro.core.designsystem.theme.RainListPresentation
import com.rainclass.pro.core.designsystem.theme.RainNavChromeStyle
import com.rainclass.pro.core.designsystem.theme.RainSectionHeaderStyle
import com.rainclass.pro.core.designsystem.theme.RainSurfaceTreatment
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * Atmospheric root backdrop driven purely by [LocalRainTokens.current.material.backdropStyle]:
 * - [RainBackdropStyle.AURORA_MESH]: multi-orb GPU-friendly aurora gradient (auto-degrades to SOLID on low-power devices)
 * - [RainBackdropStyle.WARM_PAPER_WASH]: subtle warm archival top wash
 * - [RainBackdropStyle.OBSIDIAN_TOP_GLOW]: faint architectural obsidian sheen
 * - [RainBackdropStyle.SOLID]: clean tonal background
 */
@Composable
fun RainThemeBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalRainTokens.current
    val baseBg = MaterialTheme.colorScheme.background
    val material = tokens.material

    Box(
        modifier = modifier
            .background(baseBg)
            .drawBehind {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@drawBehind
                when (material.backdropStyle) {
                    RainBackdropStyle.AURORA_MESH -> {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(material.auraGlowPrimary, Color.Transparent),
                                center = Offset(w * 0.14f, h * 0.08f),
                                radius = maxOf(w, h) * 0.62f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(material.auraGlowSecondary, Color.Transparent),
                                center = Offset(w * 0.88f, h * 0.24f),
                                radius = maxOf(w, h) * 0.56f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(material.auraGlowTertiary, Color.Transparent),
                                center = Offset(w * 0.45f, h * 0.86f),
                                radius = maxOf(w, h) * 0.58f,
                            ),
                        )
                    }

                    RainBackdropStyle.WARM_PAPER_WASH -> {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(material.auraGlowPrimary, Color.Transparent),
                                startY = 0f,
                                endY = h * 0.34f,
                            ),
                        )
                    }

                    RainBackdropStyle.OBSIDIAN_TOP_GLOW -> {
                        if (material.auraGlowPrimary != Color.Transparent) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(material.auraGlowPrimary, Color.Transparent),
                                    center = Offset(w * 0.5f, 0f),
                                    radius = maxOf(w, h) * 0.52f,
                                ),
                            )
                        }
                    }

                    RainBackdropStyle.SOLID -> Unit
                }
            },
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

/**
 * Guards against Android HWUI/Skia's translucent shadow center-cutout bug:
 * returns `0.dp` whenever [containerColor] has alpha < 1f.
 */
fun safeSurfaceShadowElevation(
    requestedElevation: Dp,
    containerColor: Color,
): Dp = if (containerColor.alpha < 0.999f) 0.dp else requestedElevation

/**
 * Primary L1 container card honoring all 5 theme surface grammars:
 * - Only renders Bento's 3dp tactile bottom lip when interactive ([onClick] != null) or explicitly requested
 *   via [tactileExtrusion], preventing passive banners from growing faux keycap lips.
 * - Uses `propagateMinConstraints = true` on Bento wrapper so `weight(1f)` / `fillMaxHeight()` layouts
 *   (e.g. landscape dual-pane PPT stage) never collapse vertically.
 */
@Composable
fun RainSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalRainTokens.current.cardSurface,
    cornerRadius: Dp = LocalRainTokens.current.cardRadius,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = LocalRainTokens.current.spacing.cardPadding,
    elevated: Boolean = false,
    tactileExtrusion: Boolean = (onClick != null),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val effectiveRadius = minOf(cornerRadius, tokens.components.maxCardRadiusCap)
    val shape = ContinuousRoundedCornerShape(effectiveRadius)

    val refinedBorder: BorderStroke? = when {
        tokens.border.cardWidth > 0.dp && tokens.border.cardColor != Color.Transparent ->
            BorderStroke(tokens.border.cardWidth, tokens.border.cardColor)
        tokens.border.subtleWidth > 0.dp && tokens.border.subtleColor != Color.Transparent ->
            BorderStroke(tokens.border.subtleWidth, tokens.border.subtleColor)
        else -> null
    }
    val requestedShadowDp = if (elevated) tokens.elevation.cardElevated else tokens.elevation.card
    val shadowDp = safeSurfaceShadowElevation(requestedShadowDp, containerColor)

    val glassOverlayMod = if (
        tokens.material.surfaceTreatment == RainSurfaceTreatment.FROSTED_GLASS &&
        tokens.material.glassSheenTop != Color.Transparent
    ) {
        Modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.material.glassSheenTop, tokens.material.glassSheenBottom, Color.Transparent),
                ),
            )
            .drawBehind {
                if (tokens.border.useTopRimHighlight && tokens.material.glassRimHighlight != Color.Transparent) {
                    drawLine(
                        color = tokens.material.glassRimHighlight,
                        start = Offset(effectiveRadius.toPx() * 0.5f, 0.5.dp.toPx()),
                        end = Offset(size.width - effectiveRadius.toPx() * 0.5f, 0.5.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
    } else {
        Modifier
    }

    // Physical tactile bottom extrusion lip + press-down sink (only when tactileExtrusion is true)
    val lipDepth = tokens.material.tactileLipDepth
    if (
        tokens.material.surfaceTreatment == RainSurfaceTreatment.TACTILE_BENTO &&
        lipDepth > 0.dp &&
        tactileExtrusion
    ) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val haptic = LocalHapticFeedback.current
        val pressSink by animateDpAsState(
            targetValue = if (onClick != null && isPressed && !perf.isReducedMotion) lipDepth * 0.72f else 0.dp,
            animationSpec = RainMotion.tokenPressSpring(tokens.motion, perf.isReducedMotion),
            label = "bentoPressSink",
        )
        val pressScale by animateFloatAsState(
            targetValue = if (onClick != null && isPressed && !perf.isReducedMotion) tokens.motion.pressedScale else 1f,
            animationSpec = RainMotion.tokenPressSpring(tokens.motion, perf.isReducedMotion),
            label = "bentoPressScale",
        )

        Box(
            modifier = modifier
                .padding(bottom = lipDepth)
                .drawBehind {
                    val lipPx = lipDepth.toPx()
                    val radiusPx = effectiveRadius.toPx()
                    drawRoundRect(
                        color = tokens.material.tactileLipColor,
                        topLeft = Offset(0f, lipPx),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                },
            propagateMinConstraints = true,
        ) {
            Surface(
                modifier = Modifier
                    .graphicsLayer {
                        translationY = pressSink.toPx()
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .then(
                        if (onClick != null) {
                            Modifier
                                .clip(shape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true),
                                    onClick = {
                                        performRainHaptic(
                                            haptic,
                                            tokens,
                                            if (tokens.haptics.tactileConfirm) RainHapticLevel.CONFIRM else RainHapticLevel.LIGHT,
                                        )
                                        onClick()
                                    },
                                )
                        } else {
                            Modifier
                        },
                    ),
                shape = shape,
                color = containerColor,
                border = refinedBorder,
                shadowElevation = shadowDp,
            ) {
                Column(modifier = Modifier.padding(contentPadding), content = content)
            }
        }
        return
    }

    if (onClick != null) {
        Surface(
            modifier = modifier
                .clip(shape)
                .elasticClickable(pressStyle = RainPressStyle.SUBTLE_TINT, onClick = onClick),
            shape = shape,
            color = containerColor,
            border = refinedBorder,
            shadowElevation = shadowDp,
        ) {
            Column(
                modifier = Modifier
                    .then(glassOverlayMod)
                    .padding(contentPadding),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = refinedBorder,
            shadowElevation = shadowDp,
        ) {
            Column(
                modifier = Modifier
                    .then(glassOverlayMod)
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

/**
 * Unified theme-driven Primary CTA button:
 * - Reads `tokens.components.buttonRadius`, `buttonUseTactileLip` (Bento 3dp physical lip),
 *   and `buttonUseBorder` (Linear 1px crisp border).
 * - Guarantees 48dp minimum touch height and width-stable loading state without jump.
 */
@Composable
fun RainPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 19.dp, vertical = 12.dp),
    hapticLevel: RainHapticLevel = RainHapticLevel.CONFIRM,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val haptic = LocalHapticFeedback.current
    val isInteractive = enabled && !loading
    val shape = ContinuousRoundedCornerShape(tokens.components.buttonRadius)
    val resolvedBg = if (enabled) containerColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val resolvedFg = if (enabled) contentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    val useTactileLip = tokens.components.buttonUseTactileLip && enabled && tokens.material.tactileLipDepth > 0.dp
    val useScaleAnim = tokens.motion.useBouncySprings && !perf.isReducedMotion
    val borderStroke = when {
        !tokens.components.buttonUseBorder -> null
        enabled -> BorderStroke(1.dp, resolvedFg.copy(alpha = 0.18f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }

    val buttonSurface: @Composable (Modifier) -> Unit = { surfaceMod ->
        Surface(
            modifier = surfaceMod
                .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                .clip(shape),
            shape = shape,
            color = resolvedBg,
            contentColor = resolvedFg,
            border = borderStroke,
        ) {
            Box(
                modifier = Modifier.padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier.alpha(if (loading) 0f else 1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight(650),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (trailingIcon != null) {
                        Icon(
                            imageVector = trailingIcon,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                if (loading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = resolvedFg,
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight(650),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (!useTactileLip && !useScaleAnim) {
        buttonSurface(
            modifier.clickable(
                enabled = isInteractive,
                role = Role.Button,
                onClick = {
                    performRainHaptic(haptic, tokens, hapticLevel)
                    onClick()
                },
            ),
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val lipDepth = if (useTactileLip) tokens.material.tactileLipDepth else 0.dp
    val pressSink by animateDpAsState(
        targetValue = if (isInteractive && isPressed && !perf.isReducedMotion && useTactileLip) lipDepth * 0.72f else 0.dp,
        animationSpec = RainMotion.tokenPressSpring(tokens.motion, perf.isReducedMotion),
        label = "btnPressSink",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isInteractive && isPressed && !perf.isReducedMotion) tokens.motion.pressedScale else 1f,
        animationSpec = RainMotion.tokenPressSpring(tokens.motion, perf.isReducedMotion),
        label = "btnPressScale",
    )

    Box(
        modifier = modifier
            .then(
                if (useTactileLip) {
                    Modifier
                        .padding(bottom = lipDepth)
                        .drawBehind {
                            val lipPx = lipDepth.toPx()
                            val r = minOf(tokens.components.buttonRadius.toPx(), size.height / 2f)
                            drawRoundRect(
                                color = tokens.material.tactileLipColor,
                                topLeft = Offset(0f, lipPx),
                                size = Size(size.width, size.height),
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                } else {
                    Modifier
                },
            ),
        propagateMinConstraints = true,
    ) {
        buttonSurface(
            Modifier
                .graphicsLayer {
                    translationY = pressSink.toPx()
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    enabled = isInteractive,
                    role = Role.Button,
                    onClick = {
                        performRainHaptic(haptic, tokens, hapticLevel)
                        onClick()
                    },
                ),
        )
    }
}

/**
 * Unified theme-driven Secondary Tonal button (48dp touch height, soft blue fill `#E5EFFF` / `#1B3454`).
 */
@Composable
fun RainTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    hapticLevel: RainHapticLevel = RainHapticLevel.LIGHT,
) {
    val tokens = LocalRainTokens.current
    val shape = ContinuousRoundedCornerShape(tokens.components.buttonRadius)
    val resolvedBg = if (enabled) containerColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val resolvedFg = if (enabled) contentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val borderStroke = if (tokens.components.buttonUseBorder) {
        BorderStroke(
            width = 1.dp,
            color = tokens.border.cardColor.takeIf { it != Color.Transparent }
                ?: contentColor.copy(alpha = 0.22f),
        )
    } else {
        null
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
            .clip(shape)
            .elasticClickable(
                enabled = enabled && !loading,
                hapticLevel = hapticLevel,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = shape,
        color = resolvedBg,
        contentColor = resolvedFg,
        border = borderStroke,
    ) {
        Box(
            modifier = Modifier.padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = resolvedFg,
                    )
                } else if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!loading && trailingIcon != null) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Lightweight Apple-style inline text action button (`.text` in Scheme A blueprint):
 * blue accent label with optional leading/trailing hairline icons and 48dp accessible touch target.
 */
@Composable
fun RainTextActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    minHeight: Dp = RainAccessibility.MinTouchTarget,
    contentPadding: PaddingValues = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
) {
    val tokens = LocalRainTokens.current
    val haptic = LocalHapticFeedback.current
    val resolvedFg = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .clip(ContinuousRoundedCornerShape(10.dp))
            .elasticClickable(
                enabled = enabled,
                pressedScale = 0.96f,
                pressStyle = RainPressStyle.SCALE_ALPHA,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = resolvedFg,
                modifier = Modifier.size(17.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = resolvedFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = resolvedFg,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Clean 4dp progress bar without Material 3's trailing stop-indicator dot (`.bar` in Scheme A).
 */
@Composable
fun RainThinProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
    fillColor: Color = MaterialTheme.colorScheme.primary,
) {
    val fraction = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(3.dp))
            .background(trackColor),
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(fillColor),
            )
        }
    }
}

/**
 * Standard 41x43dp soft-accent leading tile (`.tile` in Scheme A) for icons or italic serif glyphs/numbers.
 */
@Composable
fun RainIconTile(
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    glyph: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = modifier
            .size(width = 41.dp, height = 43.dp)
            .clip(ContinuousRoundedCornerShape(12.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        when {
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(21.dp),
            )
            !glyph.isNullOrBlank() -> Text(
                text = glyph,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (glyph.length >= 3) 16.sp else 19.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

data class RainGroupedOptionItem(
    val key: String,
    val label: String,
    val selected: Boolean,
    val leadingIcon: ImageVector? = null,
    val onClick: () -> Unit,
)

/**
 * Apple Scheme A unified grouped quiz option panel (`.panel` + `.answer`):
 * - Single outer 18dp clip with zero gaps, zero per-row borders, and zero individual row radii.
 * - Full-width hairline dividers between options.
 * - Each row is >= 52dp tall, 16dp horizontal padding, 26dp circular key badge, 15dp gap, 17sp body,
 *   trailing check on selection, soft blue background + accent ink + solid accent circle when selected.
 */
@Composable
fun RainGroupedOptionList(
    options: List<RainGroupedOptionItem>,
    modifier: Modifier = Modifier,
    isMultiSelect: Boolean = false,
    enabled: Boolean = true,
) {
    if (options.isEmpty()) return
    val tokens = LocalRainTokens.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedCornerShape(tokens.cardRadius))
            .background(tokens.cardSurface)
            .alpha(if (enabled) 1f else 0.62f),
    ) {
        options.forEachIndexed { idx, opt ->
            if (idx > 0) {
                HorizontalDivider(
                    thickness = tokens.border.dividerThickness,
                    color = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                        ?: MaterialTheme.colorScheme.outlineVariant,
                )
            }
            val rowBg = if (opt.selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
            val textColor = if (opt.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .background(rowBg)
                    .semantics(mergeDescendants = true) {
                        this.selected = opt.selected
                        this.role = if (isMultiSelect) Role.Checkbox else Role.RadioButton
                    }
                    .elasticClickable(
                        enabled = enabled,
                        pressStyle = RainPressStyle.SUBTLE_TINT,
                        role = if (isMultiSelect) Role.Checkbox else Role.RadioButton,
                        onClick = opt.onClick,
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(15.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (opt.selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.background,
                        )
                        .then(
                            if (!opt.selected) {
                                Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (opt.leadingIcon != null) {
                        Icon(
                            imageVector = opt.leadingIcon,
                            contentDescription = null,
                            tint = if (opt.selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Text(
                            text = opt.key,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (opt.selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Text(
                    text = opt.label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = if (opt.selected) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = textColor,
                    modifier = Modifier.weight(1f),
                )
                if (opt.selected) {
                    Icon(
                        imageVector = RainIcons.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

/**
 * Unified theme-driven Outlined button (48dp touch height, theme buttonRadius & hairline/bento border).
 */
@Composable
fun RainOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = LocalRainTokens.current.border.cardColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
    hapticLevel: RainHapticLevel = RainHapticLevel.LIGHT,
) {
    val tokens = LocalRainTokens.current
    val shape = ContinuousRoundedCornerShape(tokens.components.buttonRadius)
    val resolvedFg = if (enabled) contentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val resolvedBorder = if (enabled) borderColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
            .clip(shape)
            .elasticClickable(
                enabled = enabled,
                hapticLevel = hapticLevel,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = shape,
        color = Color.Transparent,
        contentColor = resolvedFg,
        border = BorderStroke(if (tokens.border.cardWidth > 0.dp) tokens.border.cardWidth else 1.dp, resolvedBorder),
    ) {
        Box(
            modifier = Modifier.padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Unified theme-driven Filter/Action Chip:
 * - Reads `tokens.components.chipRadius` and `tokens.components.chipShowBorder` so chips in a row
 *   always share one cohesive geometry across all 5 themes.
 * - Uses `minimumInteractiveComponentSize()` so touch target meets Android's 48dp floor without
 *   inflating visual row density.
 */
@Composable
fun RainFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    stableLabelWidth: Boolean = false,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val haptic = LocalHapticFeedback.current
    val shape = ContinuousRoundedCornerShape(tokens.components.chipRadius)

    val bgColor = if (tokens.motion.useBouncySprings && !perf.isReducedMotion) {
        animateColorAsState(
            targetValue = if (selected) selectedContainerColor else tokens.cardSurface,
            animationSpec = RainMotion.tokenSpring(tokens.motion, false),
            label = "chipBg",
        ).value
    } else {
        if (selected) selectedContainerColor else tokens.cardSurface
    }
    val fgColor = if (tokens.motion.useBouncySprings && !perf.isReducedMotion) {
        animateColorAsState(
            targetValue = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = RainMotion.tokenSpring(tokens.motion, false),
            label = "chipFg",
        ).value
    } else {
        if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurface
    }
    val borderStroke = when {
        selected && tokens.border.subtleWidth > 0.dp -> BorderStroke(1.dp, selectedContentColor.copy(alpha = 0.28f))
        tokens.components.chipShowBorder -> BorderStroke(
            width = if (tokens.border.cardWidth > 0.dp) tokens.border.cardWidth.coerceAtMost(1.dp) else 0.85.dp,
            color = tokens.border.cardColor.takeIf { it != Color.Transparent }
                ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        )
        else -> null
    }

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .semantics {
                this.selected = selected
                this.role = Role.Checkbox
            }
            .clickable(
                enabled = enabled,
                onClick = {
                    performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                    onClick()
                },
            ),
        shape = shape,
        color = if (enabled) bgColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        contentColor = if (enabled) fgColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        border = borderStroke,
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 34.dp)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (stableLabelWidth) FontWeight.SemiBold else if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * Tabular-numeral (`tnum`) fixed-width countdown badge that never causes horizontal layout jitter
 * as seconds tick down (e.g. `01:00` -> `00:59`). Conveys urgency via icon + semantic contrast + text.
 */
@Composable
fun RainCountdownBadge(
    remainingSeconds: Int,
    modifier: Modifier = Modifier,
    prefix: String = "",
    urgentThresholdSeconds: Int = 10,
    isOvertime: Boolean = remainingSeconds <= 0,
    minWidth: Dp = 74.dp,
) {
    val tokens = LocalRainTokens.current
    val safeSec = remainingSeconds.coerceAtLeast(0)
    val mins = safeSec / 60
    val secs = safeSec % 60
    val formatted = "%02d:%02d".format(mins, secs)
    val isUrgent = !isOvertime && safeSec in 1..urgentThresholdSeconds

    val (bg, fg, icon, text) = when {
        isOvertime -> Quadruple(
            tokens.warningContainer,
            tokens.warningContent,
            Icons.Rounded.WarningAmber,
            if (prefix.isNotBlank()) "$prefix 已超时" else "已超时",
        )
        isUrgent -> Quadruple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.WarningAmber,
            if (prefix.isNotBlank()) "$prefix $formatted" else formatted,
        )
        else -> Quadruple(
            tokens.liveContainer,
            tokens.liveContent,
            Icons.Rounded.Timer,
            if (prefix.isNotBlank()) "$prefix $formatted" else formatted,
        )
    }

    RainStatusPill(
        text = text,
        containerColor = bg,
        contentColor = fg,
        leadingIcon = icon,
        useTabularNumerals = true,
        minWidth = minWidth,
        modifier = modifier,
    )
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Adaptive multi-theme list container:
 * - Material 3 Expressive (`TONAL_GROUPED`): cohesive tonal group with hairline dividers
 * - HyperMinimal Linear (`HAIRLINE_GROUPED`): crisp 1px hairline framed high-density list
 * - Paper Academic (`EDITORIAL_RULES`): archival sheet with comfortable reading rhythm & subtle parchment rules
 * - Frosted Glass Aura (`GLASS_PANELS`): spaced translucent panels letting aurora breathe between items
 * - Neo-Tactile Bento (`TACTILE_CARDS`): distinct modular tactile cards with bottom lip & press feedback
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> RainGroupedListContainer(
    items: List<T>,
    onItemClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    onItemLongClick: ((T) -> Unit)? = null,
    itemModifier: (T) -> Modifier = { Modifier },
    minRowHeight: Dp = 74.dp,
    rowContent: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) return
    val tokens = LocalRainTokens.current
    val haptic = LocalHapticFeedback.current
    val grouped = when (tokens.components.listPresentation) {
        RainListPresentation.TONAL_GROUPED,
        RainListPresentation.HAIRLINE_GROUPED,
        RainListPresentation.EDITORIAL_RULES,
        -> true
        RainListPresentation.GLASS_PANELS,
        RainListPresentation.TACTILE_CARDS,
        -> false
    }

    if (grouped) {
        RainSurfaceCard(
            modifier = modifier.fillMaxWidth(),
            contentPadding = 0.dp,
            cornerRadius = tokens.cardRadius,
            tactileExtrusion = false,
        ) {
            items.forEachIndexed { idx, item ->
                val clickMod = if (onItemLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = {
                            performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                            onItemClick(item)
                        },
                        onLongClick = {
                            performRainHaptic(haptic, tokens, RainHapticLevel.CONFIRM)
                            onItemLongClick(item)
                        },
                    )
                } else {
                    Modifier.elasticClickable(
                        pressStyle = RainPressStyle.SUBTLE_TINT,
                        onClick = { onItemClick(item) },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = minRowHeight)
                        .then(itemModifier(item))
                        .then(clickMod)
                        .padding(
                            horizontal = tokens.spacing.listRowHorizontal,
                            vertical = tokens.spacing.listRowVertical,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    rowContent(item)
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(
                        thickness = tokens.border.dividerThickness,
                        color = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                            ?: MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.itemGap),
        ) {
            items.forEach { item ->
                if (onItemLongClick != null) {
                    RainSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(itemModifier(item)),
                        contentPadding = 0.dp,
                        tactileExtrusion = true,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                .combinedClickable(
                                    onClick = {
                                        performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                                        onItemClick(item)
                                    },
                                    onLongClick = {
                                        performRainHaptic(haptic, tokens, RainHapticLevel.CONFIRM)
                                        onItemLongClick(item)
                                    },
                                )
                                .padding(tokens.spacing.compactCardPadding),
                        ) {
                            rowContent(item)
                        }
                    }
                } else {
                    RainSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(itemModifier(item)),
                        onClick = { onItemClick(item) },
                        contentPadding = tokens.spacing.compactCardPadding,
                    ) {
                        rowContent(item)
                    }
                }
            }
        }
    }
}

/**
 * Accessible 48dp minimum-touch-target icon action button styled consistently with active theme tokens.
 */
@Composable
fun RainActionIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    containerColor: Color = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else if (LocalRainTokens.current.border.subtleWidth == 0.dp) {
        Color.Transparent
    } else {
        LocalRainTokens.current.subtleSurface
    },
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalRainTokens.current
    val visualSize = tokens.density.actionIconVisualSize
    val shape = if (tokens.components.buttonRadius >= 100.dp) {
        CircleShape
    } else {
        ContinuousRoundedCornerShape(tokens.controlRadius)
    }
    val borderStroke = when {
        highlighted -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        tokens.border.cardWidth > 0.dp && tokens.border.cardColor != Color.Transparent ->
            BorderStroke(tokens.border.subtleWidth, tokens.border.cardColor)
        else -> null
    }

    Box(
        modifier = modifier
            .defaultMinSize(
                minWidth = RainAccessibility.MinTouchTarget,
                minHeight = RainAccessibility.MinTouchTarget,
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                this.role = Role.Button
            }
            .clip(shape)
            .elasticClickable(
                enabled = enabled,
                pressStyle = RainPressStyle.SCALE_ALPHA,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(visualSize),
            shape = shape,
            color = containerColor,
            border = borderStroke,
        ) {
            Box(contentAlignment = Alignment.Center, content = content)
        }
    }
}

/**
 * Compact unified inline status/feedback banner for connecting, reconnecting, or error states.
 * Always passive (never renders Bento 3D button lip); trailing action meets 48dp accessible hit area.
 */
@Composable
fun RainStateBanner(
    title: String,
    subtitle: String? = null,
    containerColor: Color = LocalRainTokens.current.subtleSurface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    leadingIcon: ImageVector? = null,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    RainSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = containerColor,
        contentPadding = tokens.spacing.compactCardPadding,
        cornerRadius = tokens.cardRadius,
        tactileExtrusion = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!trailingActionLabel.isNullOrBlank() && onTrailingAction != null) {
                val actionShape = ContinuousRoundedCornerShape(tokens.components.buttonRadius)
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                        .clip(actionShape)
                        .elasticClickable(role = Role.Button, onClick = onTrailingAction),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = actionShape,
                        color = contentColor.copy(alpha = 0.14f),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = trailingActionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RainStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingDot: Boolean = false,
    leadingIcon: ImageVector? = null,
    useTabularNumerals: Boolean = false,
    minWidth: Dp = Dp.Unspecified,
) {
    val tokens = LocalRainTokens.current
    val pillBorder = if (tokens.border.pillWidth > 0.dp) {
        BorderStroke(
            width = tokens.border.pillWidth,
            color = contentColor.copy(alpha = 0.24f),
        )
    } else {
        null
    }
    val textStyle = if (useTabularNumerals) {
        MaterialTheme.typography.labelMedium.merge(
            TabularMonoTextStyle.copy(fontWeight = FontWeight.Bold),
        )
    } else {
        MaterialTheme.typography.labelMedium
    }

    Surface(
        modifier = modifier.then(
            if (minWidth != Dp.Unspecified) Modifier.widthIn(min = minWidth) else Modifier,
        ),
        shape = RoundedCornerShape(tokens.pillRadius),
        color = containerColor,
        border = pillBorder,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            if (leadingDot) {
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(contentColor),
                )
            }
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = textStyle,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Continuous spring-gliding segmented selector tuned cleanly to every registered theme's
 * geometry, border, elevation, and motion tokens. Meets 48dp accessible hit target via
 * outer minimum interactive sizing while keeping a sleek visual bar height.
 */
/**
 * Zero-subcomposition segmented selector matching `.a .tabs` in Apple Scheme A:
 * - Track: `outlineVariant` (`#DCE1E9` / `#30343C`), 12dp radius, 3dp inset, 2dp item gap, no outer border.
 * - Active thumb: `surface` (`#FFFFFF` / `#1D1F25`), 10dp radius, glides in layout phase with zero subcomposition.
 * - Items: equal width, >= 38dp visual height (`height` default 44dp = 38 + 6), 14sp label, >= 48dp outer touch target.
 */
@Composable
fun <T> RainSlidingSegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = LocalRainTokens.current.density.segmentedHeight,
    trackRadius: Dp = 12.dp,
    indicatorRadius: Dp = LocalRainTokens.current.components.segmentedIndicatorRadius,
) {
    if (items.isEmpty()) return
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val haptic = LocalHapticFeedback.current
    val selectedIndex = items.indexOf(selectedItem).coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (perf.isReducedMotion) {
            tween(1)
        } else if (tokens.motion.useBouncySprings) {
            RainMotion.tokenSpring(tokens.motion, false)
        } else {
            tween(durationMillis = 140, easing = RainMotion.FlClashEaseOut)
        },
        label = "segmentIndex",
    )

    val trackBorder = if (tokens.border.cardWidth > 0.dp && tokens.border.cardColor != Color.Transparent) {
        BorderStroke(tokens.border.cardWidth.coerceAtMost(1.dp), tokens.border.cardColor)
    } else {
        null
    }

    Box(
        modifier = modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            shape = ContinuousRoundedCornerShape(trackRadius),
            color = MaterialTheme.colorScheme.outlineVariant,
            border = trackBorder,
        ) {
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(3.dp),
                content = {
                    // Child 0: Sliding active surface thumb
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedCornerShape(indicatorRadius))
                            .background(tokens.cardSurface),
                    )
                    // Children 1..N: Equal-width interactive segment labels
                    items.forEach { item ->
                        val selected = item == selectedItem
                        val textColor = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .clip(ContinuousRoundedCornerShape(indicatorRadius))
                                .semantics { this.selected = selected }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (!selected) {
                                            performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                                            onSelect(item)
                                        }
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = labelOf(item),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val count = items.size
                val gapPx = 2.dp.roundToPx()
                val totalGap = gapPx * (count - 1).coerceAtLeast(0)
                val slotW = ((constraints.maxWidth - totalGap) / count).coerceAtLeast(1)
                val slotH = constraints.maxHeight.coerceAtLeast(1)
                val fixed = Constraints.fixed(slotW, slotH)
                val thumb = measurables[0].measure(fixed)
                val tabs = (1 until measurables.size).map { measurables[it].measure(fixed) }
                layout(constraints.maxWidth, slotH) {
                    val thumbX = ((slotW + gapPx) * animatedIndex).roundToInt()
                    thumb.placeRelative(thumbX, 0)
                    tabs.forEachIndexed { i, p ->
                        p.placeRelative(i * (slotW + gapPx), 0)
                    }
                }
            }
        }
    }
}

/**
 * Horizontally scrollable continuous segmented bar (for >4 source filters or narrow screens)
 * sharing the exact Scheme A `.a .tabs` visual language.
 */
@Composable
fun <T> RainScrollableSegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = LocalRainTokens.current.density.segmentedHeight,
) {
    if (items.isEmpty()) return
    if (items.size <= 4) {
        RainSlidingSegmentedControl(
            items = items,
            selectedItem = selectedItem,
            labelOf = labelOf,
            onSelect = onSelect,
            modifier = modifier,
            height = height,
        )
        return
    }
    val tokens = LocalRainTokens.current
    val haptic = LocalHapticFeedback.current
    val indicatorRadius = tokens.components.segmentedIndicatorRadius

    Box(
        modifier = modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            shape = ContinuousRoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .horizontalScroll(rememberScrollState())
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val selected = item == selectedItem
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(ContinuousRoundedCornerShape(indicatorRadius))
                            .background(if (selected) tokens.cardSurface else Color.Transparent)
                            .semantics { this.selected = selected }
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!selected) {
                                        performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                                        onSelect(item)
                                    }
                                },
                            )
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labelOf(item),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive quiz option tile driven by active theme motion, geometry, border, and haptic tokens.
 * - Never truncates option text (no `maxLines` cap) so long academic choices are 100% legible.
 * - Exposes explicit `Role.RadioButton` / `Role.Checkbox` + `selected` semantics + trailing vector checkmark
 *   so selection state never relies on color alone.
 */
@Composable
fun RainOptionTile(
    optionKey: String,
    optionText: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isMultiSelect: Boolean = false,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val pressScale by animateFloatAsState(
        targetValue = if (enabled && isPressed && !perf.isReducedMotion) tokens.motion.pressedScale else 1f,
        animationSpec = RainMotion.tokenPressSpring(tokens.motion, perf.isReducedMotion),
        label = "optPressScale",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> tokens.cardSurface
        },
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "optionBg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "optionFg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            tokens.border.cardColor.takeIf { it != Color.Transparent }
                ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
        },
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "optionBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 1.75.dp else if (tokens.border.cardWidth > 0.dp) tokens.border.cardWidth else 0.85.dp,
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "optionBorderW",
    )
    val targetRadius = if (selected && tokens.motion.useBouncySprings) tokens.cardRadius else tokens.controlRadius
    val radius by animateDpAsState(
        targetValue = targetRadius,
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "optionRadius",
    )

    val optionShape = ContinuousRoundedCornerShape(radius)
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(optionShape)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                this.role = if (isMultiSelect) Role.Checkbox else Role.RadioButton
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                onClick = {
                    performRainHaptic(
                        haptic,
                        tokens,
                        if (tokens.haptics.tactileConfirm) RainHapticLevel.CONFIRM else RainHapticLevel.LIGHT,
                    )
                    onClick()
                },
            ),
        shape = optionShape,
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(ContinuousRoundedCornerShape(tokens.components.optionBadgeRadius))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                    )
                    .then(
                        if (!selected) {
                            Modifier.border(
                                0.75.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                ContinuousRoundedCornerShape(tokens.components.optionBadgeRadius),
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Text(
                        text = optionKey,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                text = optionText,
                style = MaterialTheme.typography.bodyMedium,
                color = fgColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

data class RainNavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * Multi-Style 120Hz Navigation Bar driven strictly by [RainNavChromeStyle]:
 * - Purified bottom fog gradient (lightweight scrim keeping underlying list text sharp)
 * - Atomic TalkBack semantics per tab (reads badge count once cleanly)
 */
@Composable
fun RainFloatingNavBar(
    items: List<RainNavItem>,
    selectedId: String,
    selectionProgressProvider: () -> Float,
    onSelectIndex: (Int) -> Unit,
    onScrubProgress: (Float) -> Unit,
    onScrubEnd: (Int) -> Unit,
    modifier: Modifier = Modifier,
    floatAboveContent: Boolean = false,
) {
    if (items.isEmpty()) return
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val haptic = LocalHapticFeedback.current
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val latestSelectedIndex by androidx.compose.runtime.rememberUpdatedState(selectedIndex)
    val latestEnd by androidx.compose.runtime.rememberUpdatedState(onScrubEnd)
    val latestProgress by androidx.compose.runtime.rememberUpdatedState(onScrubProgress)
    val latestReducedMotion by androidx.compose.runtime.rememberUpdatedState(perf.isReducedMotion)
    val maxIndex = (items.size - 1).coerceAtLeast(0)
    val snapController = rememberRainDragSnapController(
        selectedIndex = selectedIndex,
        maxIndex = maxIndex,
    )
    var lastHapticSlot by remember { mutableIntStateOf(selectedIndex) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    val barWidthRef = remember { IntArray(1) }

    // Synchronize external tab changes without resetting active drags or in-flight midpoint snaps
    LaunchedEffect(selectedIndex, perf.isReducedMotion) {
        snapController.syncExternalSelection(
            targetIndex = selectedIndex,
            animate = !perf.isReducedMotion,
            animationSpec = RainMotion.dragSnapSpring(perf.isReducedMotion),
        )
    }

    val isScrubbing = snapController.isDragging
    val visualIndicatorPos = snapController.position.coerceIn(0f, maxIndex.toFloat())
    val highlightedIndex = visualIndicatorPos.roundToInt().coerceIn(0, items.lastIndex)

    val chrome = tokens.components.navChrome
    val isFloating = floatAboveContent || chrome == RainNavChromeStyle.FLOATING_CAPSULE || chrome == RainNavChromeStyle.FLOATING_GLASS_DOCK
    val dockShape = if (isFloating) ContinuousRoundedCornerShape(20.dp) else RectangleShape
    val dockSurfaceColor = tokens.navContainer
    val dockBorder = when {
        floatAboveContent -> BorderStroke(
            width = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.45f else 0.7f),
        )
        chrome == RainNavChromeStyle.FLOATING_GLASS_DOCK -> BorderStroke(1.dp, tokens.cardBorder)
        chrome == RainNavChromeStyle.FLOATING_CAPSULE -> BorderStroke(
            width = 0.85.dp,
            color = if (tokens.isDark) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        )
        else -> null
    }
    val topSeamColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val navHeight = tokens.density.navBarHeight
    val floatingShadow = if (floatAboveContent || !isFloating) 0.dp else tokens.elevation.floatingBar
    val indicatorShape = ContinuousRoundedCornerShape(minOf(tokens.navIndicatorRadius, 15.dp))
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isFloating) {
                    Modifier
                } else {
                    Modifier
                        .background(dockSurfaceColor)
                        .drawBehind {
                            drawLine(
                                color = topSeamColor,
                                start = Offset(0f, 0f),
                                end = Offset(size.width, 0f),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                },
            )
            .navigationBarsPadding()
            .padding(horizontal = if (isFloating) 15.dp else 0.dp)
            .padding(top = if (isFloating) 4.dp else 0.dp, bottom = if (isFloating) 11.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = dockShape,
            color = dockSurfaceColor,
            shadowElevation = 0.dp,
            border = dockBorder,
            modifier = Modifier
                .fillMaxWidth()
                .height(navHeight)
                .then(
                    if (floatingShadow > 0.dp) {
                        Modifier.continuousSoftShadow(
                            shape = dockShape,
                            elevation = floatingShadow,
                            ambientAlpha = if (tokens.isDark) 0.12f else 0.04f,
                            spotAlpha = if (tokens.isDark) 0.22f else 0.08f,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .onSizeChanged { barWidthRef[0] = it.width }
                    .pointerInput(items.size) {
                        val maxSlot = (items.size - 1).coerceAtLeast(1)
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val width = barWidthRef[0].takeIf { it > 0 }?.toFloat() ?: size.width.toFloat()
                                val slotWidthPx = (width / items.size.coerceAtLeast(1)).coerceAtLeast(1f)
                                dragAccumX = offset.x.coerceIn(0f, width)
                                val p = ((dragAccumX / slotWidthPx) - 0.5f).coerceIn(0f, maxSlot.toFloat())
                                snapController.beginDrag(
                                    initialPosition = p,
                                    originIndex = latestSelectedIndex,
                                )
                                lastHapticSlot = p.roundToInt()
                                latestProgress(p)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val width = barWidthRef[0].takeIf { it > 0 }?.toFloat() ?: size.width.toFloat()
                                val slotWidthPx = (width / items.size.coerceAtLeast(1)).coerceAtLeast(1f)
                                dragAccumX = (dragAccumX + dragAmount).coerceIn(0f, width)
                                val p = ((dragAccumX / slotWidthPx) - 0.5f).coerceIn(0f, maxSlot.toFloat())
                                snapController.dragTo(p)
                                val nearest = p.roundToInt()
                                if (nearest != lastHapticSlot) {
                                    lastHapticSlot = nearest
                                    performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                                }
                                latestProgress(p)
                            },
                            onDragEnd = {
                                val reduced = latestReducedMotion
                                snapController.endDrag(
                                    animationSpec = RainMotion.dragSnapSpring(reduced),
                                    animate = !reduced,
                                ) { target ->
                                    if (target != latestSelectedIndex) {
                                        latestEnd(target)
                                    }
                                }
                            },
                            onDragCancel = {
                                val reduced = latestReducedMotion
                                snapController.cancelDrag(
                                    animationSpec = RainMotion.dragSnapSpring(reduced),
                                    animate = !reduced,
                                )
                            },
                        )
                    },
            ) {
                // Horizontal sliding active indicator driven by single Animatable (zero snap-back/teleport)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(1f / items.size.coerceAtLeast(1))
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = size.width * snapController.position.coerceIn(0f, maxIndex.toFloat())
                        }
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                        .then(
                            when (chrome) {
                                RainNavChromeStyle.TACTILE_KEYCAP_BAR -> {
                                    val keyLip = 2.dp
                                    Modifier
                                        .padding(bottom = keyLip)
                                        .drawBehind {
                                            val r = minOf(tokens.navIndicatorRadius, 14.dp).toPx()
                                            drawRoundRect(
                                                color = tokens.material.tactileLipColor,
                                                topLeft = Offset(0f, keyLip.toPx()),
                                                size = Size(size.width, size.height),
                                                cornerRadius = CornerRadius(r, r),
                                            )
                                        }
                                        .clip(indicatorShape)
                                        .background(primaryContainer)
                                        .border(1.2.dp, primaryColor.copy(alpha = 0.45f), indicatorShape)
                                }

                                RainNavChromeStyle.FLUSH_HAIRLINE -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(primaryContainer.copy(alpha = if (tokens.isDark) 0.55f else 0.72f))
                                }

                                RainNavChromeStyle.ARCHIVAL_BOOKMARK -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(primaryContainer.copy(alpha = if (tokens.isDark) 0.58f else 0.65f))
                                }

                                RainNavChromeStyle.FLOATING_GLASS_DOCK -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    primaryContainer.copy(alpha = 0.90f),
                                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.82f),
                                                ),
                                            ),
                                        )
                                        .border(0.75.dp, tokens.border.cardColor, indicatorShape)
                                }

                                RainNavChromeStyle.FLOATING_CAPSULE -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(primaryContainer)
                                }
                            },
                        ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                ) {
                    items.forEachIndexed { index, item ->
                        val isTargetSelected = item.id == selectedId
                        val isVisuallyHighlighted = index == highlightedIndex
                        val tint by animateColorAsState(
                            targetValue = if (isVisuallyHighlighted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
                            label = "floatingNavTint_$index",
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clearAndSetSemantics {
                                    this.selected = isTargetSelected
                                    this.role = Role.Tab
                                    this.contentDescription = if (item.badgeCount > 0) {
                                        "${item.label}，${item.badgeCount} 项待处理"
                                    } else {
                                        item.label
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (!isTargetSelected) {
                                            performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                                        }
                                        snapController.selectStop(
                                            targetIndex = index,
                                            animationSpec = RainMotion.dragSnapSpring(perf.isReducedMotion),
                                            animate = !perf.isReducedMotion,
                                        ) { target ->
                                            onSelectIndex(target)
                                        }
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (isVisuallyHighlighted) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (item.badgeCount > 0) {
                                    NavCountBadge(
                                        count = item.badgeCount,
                                        modifier = Modifier.offset(x = 7.dp, y = (-4).dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = if (isVisuallyHighlighted) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavCountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val label = if (count > 9) "9+" else count.toString()
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onError,
            maxLines = 1,
        )
    }
}

/**
 * Compact Left Navigation Rail for Landscape & Tablet Split-Screen Mode with full 5-theme
 * indicator differentiation (matching [RainFloatingNavBar]) and atomic badgeCount TalkBack semantics.
 */
@Composable
fun RainSideNavRail(
    items: List<RainNavItem>,
    selectedId: String,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val haptic = LocalHapticFeedback.current
    val chrome = tokens.components.navChrome
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val railBorderColor = tokens.border.cardColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val itemHeight = 56.dp
    val itemGap = 6.dp
    val indicatorOffset by animateDpAsState(
        targetValue = (itemHeight + itemGap) * selectedIndex,
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "railIndicatorY",
    )
    val indicatorShape = ContinuousRoundedCornerShape(minOf(tokens.navIndicatorRadius, 16.dp))
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    Surface(
        color = tokens.navContainer,
        modifier = modifier
            .fillMaxHeight()
            .drawBehind {
                drawLine(
                    color = railBorderColor,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 8.dp, vertical = 12.dp)
                .width(56.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.width(56.dp),
            ) {
                // Theme-specific vertical active indicator synced with RainFloatingNavBar
                Box(
                    modifier = Modifier
                        .offset(y = indicatorOffset)
                        .fillMaxWidth()
                        .height(itemHeight)
                        .then(
                            when (chrome) {
                                RainNavChromeStyle.TACTILE_KEYCAP_BAR -> {
                                    val keyLip = 2.dp
                                    Modifier
                                        .padding(bottom = keyLip)
                                        .drawBehind {
                                            val r = minOf(tokens.navIndicatorRadius, 16.dp).toPx()
                                            drawRoundRect(
                                                color = tokens.material.tactileLipColor,
                                                topLeft = Offset(0f, keyLip.toPx()),
                                                size = Size(size.width, size.height),
                                                cornerRadius = CornerRadius(r, r),
                                            )
                                        }
                                        .clip(indicatorShape)
                                        .background(primaryContainer)
                                        .border(1.2.dp, primaryColor.copy(alpha = 0.45f), indicatorShape)
                                }

                                RainNavChromeStyle.FLUSH_HAIRLINE -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(tokens.subtleSurface)
                                        .border(0.9.dp, tokens.border.cardColor, indicatorShape)
                                        .drawBehind {
                                            val barH = size.height * 0.44f
                                            val top = (size.height - barH) / 2f
                                            drawRoundRect(
                                                color = primaryColor,
                                                topLeft = Offset(0f, top),
                                                size = Size(2.dp.toPx(), barH),
                                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                            )
                                        }
                                }

                                RainNavChromeStyle.ARCHIVAL_BOOKMARK -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(primaryContainer.copy(alpha = if (tokens.isDark) 0.58f else 0.65f))
                                        .drawBehind {
                                            val ruleH = size.height * 0.48f
                                            val top = (size.height - ruleH) / 2f
                                            drawLine(
                                                color = primaryColor,
                                                start = Offset(1.5.dp.toPx(), top),
                                                end = Offset(1.5.dp.toPx(), top + ruleH),
                                                strokeWidth = 2.dp.toPx(),
                                            )
                                        }
                                }

                                RainNavChromeStyle.FLOATING_GLASS_DOCK -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    primaryContainer.copy(alpha = 0.90f),
                                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.82f),
                                                ),
                                            ),
                                        )
                                        .border(0.75.dp, tokens.border.cardColor, indicatorShape)
                                }

                                RainNavChromeStyle.FLOATING_CAPSULE -> {
                                    Modifier
                                        .clip(indicatorShape)
                                        .background(primaryContainer)
                                }
                            },
                        ),
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(itemGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        val tint by animateColorAsState(
                            targetValue = if (selected) {
                                if (chrome == RainNavChromeStyle.FLUSH_HAIRLINE) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
                            label = "railTint",
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .clip(indicatorShape)
                                .clearAndSetSemantics {
                                    this.selected = selected
                                    this.role = Role.Tab
                                    this.contentDescription = if (item.badgeCount > 0) {
                                        "${item.label}，${item.badgeCount} 项待处理"
                                    } else {
                                        item.label
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (!selected) {
                                            performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                                        }
                                        onSelectIndex(index)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(tokens.icon.navIconSize),
                                )
                                if (item.badgeCount > 0) {
                                    NavCountBadge(
                                        count = item.badgeCount,
                                        modifier = Modifier.offset(x = 7.dp, y = (-4).dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RainSectionHeader(
    title: String,
    trailing: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val headerStyle = tokens.components.sectionHeaderStyle

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .rainHeading(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (headerStyle == RainSectionHeaderStyle.BENTO_ACCENT) {
                Box(
                    modifier = Modifier
                        .size(width = 5.dp, height = 16.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            Text(
                text = title,
                style = when (headerStyle) {
                    RainSectionHeaderStyle.PRECISION_TRACKED ->
                        MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.35.sp)
                    RainSectionHeaderStyle.EDITORIAL_RULED ->
                        MaterialTheme.typography.titleLarge
                    else -> MaterialTheme.typography.titleLarge
                },
                fontWeight = when (headerStyle) {
                    RainSectionHeaderStyle.PRECISION_TRACKED -> FontWeight.SemiBold
                    RainSectionHeaderStyle.BENTO_ACCENT -> FontWeight.ExtraBold
                    else -> FontWeight(650)
                },
                color = if (headerStyle == RainSectionHeaderStyle.PRECISION_TRACKED) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (headerStyle == RainSectionHeaderStyle.EDITORIAL_RULED) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    thickness = 0.75.dp,
                    color = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
            }
        }

        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            if (onTrailingClick != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                        .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                        .elasticClickable(
                            pressStyle = RainPressStyle.SCALE_ALPHA,
                            role = Role.Button,
                            onClick = onTrailingClick,
                        )
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = trailing,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
