package com.rainclass.pro.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideVisualKind

/**
 * Full 16:9 PPT slide frame shared across:
 * 1) Classroom Studio main interactive stage
 * 2) Home Screen "正在上课" Hero Card live preview
 * 3) Courseware HD Reader (`type=2` class-uploaded decks via Coil 3 disk/memory cache)
 * 4) Fullscreen Landscape PPT Overlay
 *
 * When [SlideItem.imageUrl] is populated, renders the real high-resolution Rain Classroom slide
 * via Coil 3; otherwise renders the offline vector preview frame cleanly.
 */
@Composable
fun SlideFullFrame(
    slide: SlideItem,
    modifier: Modifier = Modifier,
    zoomable: Boolean = false,
    onZoomStateChanged: ((Boolean) -> Unit)? = null,
    onUserInteract: (() -> Unit)? = null,
    isHeroBackdrop: Boolean = false,
) {
    val tokens = LocalRainTokens.current
    val haptic = LocalHapticFeedback.current
    var scale by remember(slide.id) { mutableFloatStateOf(1f) }
    var offset by remember(slide.id) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember(slide.id) { mutableStateOf(IntSize.Zero) }
    val accent = if (isHeroBackdrop) Color.White else Color(slide.accentHex)
    // Preserve authentic light slide polarity in both Light and Dark themes ("课件保留原色")
    val onSurface = if (isHeroBackdrop) Color.White else Color(0xFF172F49)
    val onSurfaceVar = if (isHeroBackdrop) Color.White.copy(alpha = 0.85f) else Color(0xFF47657E)
    val bgColor = if (isHeroBackdrop) Color.Transparent else Color.White

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= 1.01f || viewportSize.width <= 0 || viewportSize.height <= 0) {
            return Offset.Zero
        }
        val maxX = ((viewportSize.width * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((viewportSize.height * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY),
        )
    }

    val gestureMod = if (zoomable) {
        Modifier
            .pointerInput(slide.id) {
                detectTapGestures(
                    onDoubleTap = {
                        val next = if (scale > 1.05f) 1f else 2.2f
                        scale = next
                        offset = Offset.Zero
                        performRainHaptic(haptic, tokens, RainHapticLevel.CONFIRM)
                        onUserInteract?.invoke()
                        onZoomStateChanged?.invoke(next > 1.05f)
                    },
                )
            }
            .pointerInput(slide.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = nextScale
                    offset = clampOffset(offset + pan, nextScale)
                    if (nextScale > 1.05f) {
                        onUserInteract?.invoke()
                    }
                    onZoomStateChanged?.invoke(nextScale > 1.05f)
                }
            }
    } else {
        Modifier
    }

    val slideRatio = remember(slide.width, slide.height) {
        if (slide.width > 0 && slide.height > 0) {
            (slide.width.toFloat() / slide.height.toFloat()).coerceIn(1.15f, 2.4f)
        } else {
            16f / 9f
        }
    }

    // Zero-subcomposition aspect-fit layout (eliminates BoxWithConstraints subcomposition overhead)
    Box(
        modifier = modifier
            .clipToBounds()
            .background(if (!slide.imageUrl.isNullOrBlank()) Color(0xFF0E121B) else bgColor),
        contentAlignment = Alignment.Center,
    ) {
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { viewportSize = it }
                        .then(gestureMod),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!slide.imageUrl.isNullOrBlank()) {
                        val context = LocalContext.current
                        val request = remember(slide.imageUrl) {
                            ImageRequest.Builder(context)
                                .data(slide.imageUrl)
                                .crossfade(true)
                                .build()
                        }
                        SubcomposeAsyncImage(
                            model = request,
                            contentDescription = slide.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                ),
                            loading = {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(26.dp),
                                            strokeWidth = 2.5.dp,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                        Text(
                                            text = "正在加载第 ${slide.pageIndex} 页原画质课件…",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                        )
                                    }
                                }
                            },
                            error = {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BrokenImage,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.size(28.dp),
                                        )
                                        Text(
                                            text = "第 ${slide.pageIndex} 页图片加载失败",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.75f),
                                        )
                                    }
                                }
                            },
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                ),
                        ) {
                            // Crisp Slide Header Band
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(accent.copy(alpha = if (isHeroBackdrop) 0.16f else 0.11f))
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 4.dp, height = 14.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = slide.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            // Two-column widescreen lecture layout (Left bullets + Right visual diagram)
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(0.95f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = slide.subtitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    slide.bulletPoints.forEach { pt ->
                                        Text(
                                            text = "• $pt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onSurfaceVar,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                SlideGraphicCanvas(
                                    visualKind = slide.visualKind,
                                    accent = accent,
                                    ink = onSurface,
                                    muted = onSurfaceVar,
                                    surface = if (isHeroBackdrop) Color(0xFF1D3B8B) else bgColor,
                                    isThumbnail = false,
                                    modifier = Modifier
                                        .weight(1.05f)
                                        .fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val maxW = constraints.maxWidth
            val maxH = constraints.maxHeight
            val targetW: Int
            val targetH: Int
            if (isHeroBackdrop) {
                targetW = maxW
                targetH = maxH
            } else if (constraints.hasBoundedWidth && constraints.hasBoundedHeight && maxH > 0) {
                val containerRatio = maxW.toFloat() / maxH.toFloat()
                if (containerRatio > slideRatio) {
                    targetH = maxH
                    targetW = (maxH * slideRatio).toInt().coerceAtMost(maxW).coerceAtLeast(1)
                } else {
                    targetW = maxW
                    targetH = (maxW / slideRatio).toInt().coerceAtMost(maxH).coerceAtLeast(1)
                }
            } else {
                targetW = maxW.coerceAtLeast(1)
                targetH = (targetW / slideRatio).toInt().coerceAtLeast(1)
            }
            val child = measurables[0].measure(Constraints.fixed(targetW, targetH))
            val layoutW = if (constraints.hasBoundedWidth) maxW else targetW
            val layoutH = if (constraints.hasBoundedHeight) maxH else targetH
            layout(layoutW, layoutH) {
                child.placeRelative((layoutW - targetW) / 2, (layoutH - targetH) / 2)
            }
        }

        // Single-tap 1x reset pill when zoomed in (WCAG dragging/pinch alternative, 48dp touch target)
        if (zoomable && scale > 1.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .defaultMinSize(minWidth = RainAccessibility.MinTouchTarget, minHeight = RainAccessibility.MinTouchTarget)
                    .clip(RoundedCornerShape(tokens.pillRadius))
                    .elasticClickable(
                        hapticLevel = RainHapticLevel.CONFIRM,
                        role = Role.Button,
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomStateChanged?.invoke(false)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(tokens.pillRadius),
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomOutMap,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "1× 复位",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Unified thumbnail renderer: uses Coil 3 disk/memory cache when a real slide thumbnail URL
 * is present, falling back to vector preview for offline demo slides.
 */
@Composable
fun SlideThumbnailContent(
    slide: SlideItem,
    modifier: Modifier = Modifier,
) {
    val thumbUrl = slide.thumbnailUrl ?: slide.imageUrl
    if (!thumbUrl.isNullOrBlank()) {
        val context = LocalContext.current
        val request = remember(thumbUrl) {
            ImageRequest.Builder(context)
                .data(thumbUrl)
                .crossfade(true)
                .build()
        }
        Box(
            modifier = modifier.background(Color(0xFF141925)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = request,
                contentDescription = slide.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        SlideGraphicCanvas(
            visualKind = slide.visualKind,
            accent = Color(slide.accentHex),
            ink = Color(0xFF172F49),
            muted = Color(0xFF47657E),
            surface = Color.White,
            isThumbnail = true,
            modifier = modifier.background(Color.White),
        )
    }
}

/**
 * Shared vector graphic renderer for both full 16:9 slide stages and true-16:9 mini thumbnails.
 */
@Composable
fun SlideGraphicCanvas(
    visualKind: SlideVisualKind,
    accent: Color,
    ink: Color,
    muted: Color,
    surface: Color,
    isThumbnail: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = if (isThumbnail) 1.8f else 3.8f
        val mutedLine = muted.copy(alpha = 0.38f)

        val diagLeft: Float
        val diagTop: Float
        val diagW: Float
        val diagH: Float

        if (isThumbnail) {
            drawRect(color = accent.copy(alpha = 0.20f), topLeft = Offset.Zero, size = Size(w, h * 0.22f))
            drawRoundRect(
                color = accent,
                topLeft = Offset(w * 0.06f, h * 0.07f),
                size = Size(w * 0.42f, h * 0.08f),
                cornerRadius = CornerRadius(3f, 3f),
            )
            val lineXs = w * 0.06f
            val lineWidths = listOf(0.32f, 0.26f, 0.30f)
            lineWidths.forEachIndexed { idx, frac ->
                drawRoundRect(
                    color = if (idx == 0) ink.copy(alpha = 0.55f) else muted.copy(alpha = 0.38f),
                    topLeft = Offset(lineXs, h * (0.34f + idx * 0.16f)),
                    size = Size(w * frac, h * 0.07f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }
            diagLeft = w * 0.44f
            diagTop = h * 0.28f
            diagW = w * 0.52f
            diagH = h * 0.64f
        } else {
            diagLeft = 0f
            diagTop = 0f
            diagW = w
            diagH = h
        }

        when (visualKind) {
            SlideVisualKind.CONCEPT_FLOW -> {
                val boxW = diagW * 0.24f
                val boxH = diagH * 0.44f
                val y = diagTop + diagH * 0.28f
                val xs = listOf(diagLeft + diagW * 0.04f, diagLeft + diagW * 0.38f, diagLeft + diagW * 0.72f)
                xs.forEachIndexed { idx, x ->
                    drawRoundRect(
                        color = accent.copy(alpha = if (idx == 1) 0.28f else 0.14f),
                        topLeft = Offset(x, y),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(if (isThumbnail) 3f else 10f),
                    )
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(x, y),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(if (isThumbnail) 3f else 10f),
                        style = Stroke(width = if (isThumbnail) 1.1f else 2.4f),
                    )
                    if (idx < 2) {
                        drawLine(
                            color = accent,
                            start = Offset(x + boxW + 2f, y + boxH / 2f),
                            end = Offset(xs[idx + 1] - 2f, y + boxH / 2f),
                            strokeWidth = strokeW * 0.8f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            SlideVisualKind.CODE_PSEUDO -> {
                val padX = diagW * 0.06f
                val boxTop = diagTop + diagH * 0.10f
                val bw = diagW - padX * 2
                val bh = diagH * 0.80f
                drawRoundRect(
                    color = ink.copy(alpha = 0.08f),
                    topLeft = Offset(diagLeft + padX, boxTop),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(if (isThumbnail) 3f else 10f),
                )
                val widths = listOf(0.58f, 0.74f, 0.48f, 0.66f)
                widths.forEachIndexed { i, frac ->
                    val ly = boxTop + bh * (0.16f + i * 0.20f)
                    val indent = diagLeft + padX + bw * (if (i == 1 || i == 2) 0.18f else 0.09f)
                    drawRoundRect(
                        color = if (i == 0 || i == 2) accent else muted.copy(alpha = 0.5f),
                        topLeft = Offset(indent, ly),
                        size = Size(bw * 0.72f * frac, bh * 0.10f),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }
            }

            SlideVisualKind.COMPLEXITY_TABLE -> {
                val padX = diagW * 0.05f
                val top = diagTop + diagH * 0.10f
                val tw = diagW - padX * 2
                val th = diagH * 0.80f
                drawRoundRect(
                    color = accent.copy(alpha = 0.16f),
                    topLeft = Offset(diagLeft + padX, top),
                    size = Size(tw, th * 0.32f),
                    cornerRadius = CornerRadius(if (isThumbnail) 2f else 8f),
                )
                drawRoundRect(
                    color = mutedLine,
                    topLeft = Offset(diagLeft + padX, top),
                    size = Size(tw, th),
                    cornerRadius = CornerRadius(if (isThumbnail) 2f else 8f),
                    style = Stroke(width = if (isThumbnail) 1f else 2f),
                )
                drawLine(mutedLine, Offset(diagLeft + padX, top + th * 0.34f), Offset(diagLeft + padX + tw, top + th * 0.34f), strokeWidth = 1.4f)
                drawLine(mutedLine, Offset(diagLeft + padX, top + th * 0.67f), Offset(diagLeft + padX + tw, top + th * 0.67f), strokeWidth = 1.4f)
                drawLine(mutedLine, Offset(diagLeft + padX + tw * 0.45f, top), Offset(diagLeft + padX + tw * 0.45f, top + th), strokeWidth = 1.4f)
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(diagLeft + padX + tw * 0.50f, top + th * 0.45f),
                    size = Size(tw * 0.42f, th * 0.13f),
                    cornerRadius = CornerRadius(3f, 3f),
                )
            }

            SlideVisualKind.GRAPH_QUIZ -> {
                val r = if (isThumbnail) 3.8f else 13f
                val sPt = Offset(diagLeft + diagW * 0.12f, diagTop + diagH * 0.50f)
                val aPt = Offset(diagLeft + diagW * 0.46f, diagTop + diagH * 0.22f)
                val bPt = Offset(diagLeft + diagW * 0.46f, diagTop + diagH * 0.78f)
                val tPt = Offset(diagLeft + diagW * 0.84f, diagTop + diagH * 0.50f)

                drawLine(accent, sPt, aPt, strokeWidth = strokeW, cap = StrokeCap.Round)
                drawLine(accent, aPt, tPt, strokeWidth = strokeW, cap = StrokeCap.Round)
                drawLine(mutedLine, sPt, bPt, strokeWidth = strokeW * 0.7f)
                drawLine(mutedLine, bPt, tPt, strokeWidth = strokeW * 0.7f)
                drawLine(
                    color = mutedLine,
                    start = aPt,
                    end = bPt,
                    strokeWidth = strokeW * 0.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
                )

                drawCircle(accent, radius = r, center = sPt)
                drawCircle(surface, radius = r * 0.9f, center = aPt)
                drawCircle(accent, radius = r * 0.9f, center = aPt, style = Stroke(strokeW * 0.85f))
                drawCircle(surface, radius = r * 0.85f, center = bPt)
                drawCircle(mutedLine, radius = r * 0.85f, center = bPt, style = Stroke(strokeW * 0.7f))
                drawCircle(surface, radius = r * 0.9f, center = tPt)
                drawCircle(accent, radius = r * 0.9f, center = tPt, style = Stroke(strokeW * 0.85f))
            }

            SlideVisualKind.NEGATIVE_CYCLE -> {
                val r = if (isThumbnail) 3.6f else 12f
                val p1 = Offset(diagLeft + diagW * 0.20f, diagTop + diagH * 0.60f)
                val p2 = Offset(diagLeft + diagW * 0.54f, diagTop + diagH * 0.22f)
                val p3 = Offset(diagLeft + diagW * 0.80f, diagTop + diagH * 0.74f)
                drawLine(accent, p1, p2, strokeWidth = strokeW, cap = StrokeCap.Round)
                drawLine(accent, p2, p3, strokeWidth = strokeW, cap = StrokeCap.Round)
                drawLine(accent, p3, p1, strokeWidth = strokeW, cap = StrokeCap.Round)
                listOf(p1, p2, p3).forEachIndexed { idx, pt ->
                    drawCircle(if (idx == 0) accent else surface, radius = r, center = pt)
                    if (idx != 0) drawCircle(accent, radius = r, center = pt, style = Stroke(strokeW * 0.85f))
                }
            }

            SlideVisualKind.SUMMARY_BARS -> {
                val barHeights = listOf(0.36f, 0.64f, 0.86f, 0.52f)
                val bw = diagW * 0.16f
                val gap = diagW * 0.06f
                val startX = diagLeft + diagW * 0.10f
                val baseY = diagTop + diagH * 0.88f
                barHeights.forEachIndexed { i, frac ->
                    val bh = diagH * 0.72f * frac
                    drawRoundRect(
                        color = if (i == 2) accent else accent.copy(alpha = 0.34f),
                        topLeft = Offset(startX + i * (bw + gap), baseY - bh),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(if (isThumbnail) 2f else 8f),
                    )
                }
            }
        }
    }
}
