package com.rainclass.pro.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.model.SlideItem

/**
 * Fullscreen Landscape PPT Workspace (Zero-HUD-Overlay Split Design):
 * - Right side (flush to right edge): Maximized true 16:9 PPT slide using full screen height on
 *   modern 20:9 displays, with double-tap zoom (1x <-> 2.2x) and pinch-to-zoom (1x..4x).
 * - Left side (permanently embedded in leftover black-bar area, cutout-safe):
 *   Only the "跟随老师 / 自由浏览" toggle pill + vertically scrollable live 16:9 thumbnails with
 *   distinct "● 老师" and "题目" markers. No floating top/bottom HUDs, no tap-to-toggle clutter.
 * - System back gesture / Back button exits fullscreen smoothly via RainClassApp's zero-lag handshake.
 */
@Composable
fun FullscreenLandscapeSlideOverlay(
    slides: List<SlideItem>,
    currentSlide: SlideItem,
    teacherSlidePage: Int,
    followTeacher: Boolean,
    isExiting: Boolean,
    onToggleFollow: () -> Unit,
    onSelectSlide: (Int) -> Unit,
    onDismiss: () -> Unit,
    showFollowButton: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    var scale by remember(currentSlide.id) { mutableFloatStateOf(1f) }
    var offset by remember(currentSlide.id) { mutableStateOf(Offset.Zero) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val thumbListState = rememberLazyListState()

    BackHandler {
        if (scale > 1.05f) {
            scale = 1f
            offset = Offset.Zero
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(currentSlide.pageIndex, slides.size) {
        val idx = slides.indexOfFirst { it.pageIndex == currentSlide.pageIndex }
        if (idx >= 0) {
            thumbListState.animateScrollToItem((idx - 1).coerceAtLeast(0))
        }
    }

    val contentAlpha by animateFloatAsState(
        targetValue = if (isExiting) 0f else 1f,
        animationSpec = tween(durationMillis = if (perf.isReducedMotion) 1 else 110),
        label = "fsExitAlpha",
    )

    val slideRatio = remember(currentSlide.width, currentSlide.height) {
        if (currentSlide.width > 0 && currentSlide.height > 0) {
            (currentSlide.width.toFloat() / currentSlide.height.toFloat()).coerceIn(1.1f, 2.4f)
        } else {
            16f / 9f
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07090F))
            .graphicsLayer { alpha = contentAlpha },
    ) {
        val minRailWidth = 136.dp
        val maxSlideWidthByHeight = maxHeight * slideRatio
        val maxSlideWidthByAvail = (maxWidth - minRailWidth).coerceAtLeast(220.dp)
        val slideWidth = minOf(maxSlideWidthByHeight, maxSlideWidthByAvail)
        val slideHeight = slideWidth / slideRatio

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Embedded Rail: occupies leftover area to the left of the right-flush PPT (zero occlusion)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color(0xFF0E121C))
                    .displayCutoutPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Explicit 48dp Exit Fullscreen pill (no reliance on hidden system back gestures)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                        .clip(ContinuousRoundedCornerShape(tokens.components.buttonRadius))
                        .elasticClickable(
                            pressStyle = RainPressStyle.SCALE_ALPHA,
                            role = Role.Button,
                            onClick = onDismiss,
                        ),
                    shape = ContinuousRoundedCornerShape(tokens.components.buttonRadius),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.20f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "退出全屏",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }

                if (showFollowButton) {
                    val followBg by animateColorAsState(
                        targetValue = if (followTeacher) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.14f)
                        },
                        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
                        label = "fsEmbeddedFollowBg",
                    )
                    val followFg = if (followTeacher) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        Color.White
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                            .clip(ContinuousRoundedCornerShape(tokens.components.buttonRadius))
                            .elasticClickable(
                                pressStyle = RainPressStyle.SCALE_ALPHA,
                                role = Role.Button,
                                onClick = onToggleFollow,
                            ),
                        shape = ContinuousRoundedCornerShape(tokens.components.buttonRadius),
                        color = followBg,
                        border = if (followTeacher) null else BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = followFg,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (followTeacher) "跟随老师" else "自由浏览",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = followFg,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    val currentPos = (slides.indexOfFirst { it.pageIndex == currentSlide.pageIndex } + 1)
                        .coerceIn(1, slides.size.coerceAtLeast(1))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ContinuousRoundedCornerShape(tokens.components.chipRadius),
                        color = Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "原课件 P${currentSlide.pageIndex}",
                                style = MaterialTheme.typography.labelMedium.merge(TabularMonoTextStyle),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                            )
                            Text(
                                text = "$currentPos / ${slides.size}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularMonoTextStyle),
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Conditional 1x zoom reset pill (only visible while zoomed)
                if (scale > 1.05f) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                            .clip(ContinuousRoundedCornerShape(tokens.components.buttonRadius))
                            .elasticClickable(
                                pressStyle = RainPressStyle.SCALE_ALPHA,
                                role = Role.Button,
                                onClick = {
                                    scale = 1f
                                    offset = Offset.Zero
                                },
                            ),
                        shape = ContinuousRoundedCornerShape(tokens.components.buttonRadius),
                        color = tokens.warningSolid,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomOutMap,
                                contentDescription = null,
                                tint = tokens.onWarningSolid,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${"%.1f".format(scale)}× 复位",
                                style = MaterialTheme.typography.labelMedium.merge(TabularMonoTextStyle),
                                fontWeight = FontWeight.Bold,
                                color = tokens.onWarningSolid,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Embedded Vertically Scrollable Live Thumbnail List
                LazyColumn(
                    state = thumbListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(slides, key = { idx, slide -> "${slide.id}#$idx" }) { _, slide ->
                        FullscreenVerticalThumbnailTile(
                            slide = slide,
                            selected = slide.pageIndex == currentSlide.pageIndex,
                            isTeacherPage = slide.pageIndex == teacherSlidePage,
                            onClick = { onSelectSlide(slide.pageIndex) },
                        )
                    }
                }
            }

            // Hairline divider separating embedded left rail and right-flush PPT stage
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.08f)),
            )

            // Right-Flush Maximized Aspect-Preserving PPT Stage (zero overlay HUD, clamped zoom bounds)
            Box(
                modifier = Modifier
                    .size(width = slideWidth, height = slideHeight)
                    .clipToBounds()
                    .onSizeChanged { stageSize = it }
                    .pointerInput(currentSlide.id) {
                        detectTapGestures(
                            onDoubleTap = {
                                scale = if (scale > 1.05f) 1f else 2.2f
                                offset = Offset.Zero
                            },
                        )
                    }
                    .pointerInput(currentSlide.id) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            if (nextScale > 1.02f && stageSize.width > 0 && stageSize.height > 0) {
                                val maxX = (stageSize.width * (nextScale - 1f)) / 2f
                                val maxY = (stageSize.height * (nextScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            } else {
                                scale = 1f
                                offset = Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = currentSlide,
                    transitionSpec = {
                        if (perf.isReducedMotion) {
                            fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                        } else {
                            val forward = targetState.pageIndex >= initialState.pageIndex
                            (slideInVertically(
                                animationSpec = tween(240, easing = RainMotion.EmphasizedDecelerate),
                                initialOffsetY = { h -> if (forward) (h * 0.12f).toInt() else -(h * 0.12f).toInt() },
                            ) + fadeIn(tween(180)) + scaleIn(tween(240), initialScale = 0.98f)) togetherWith
                                (slideOutVertically(
                                    animationSpec = tween(180, easing = RainMotion.EmphasizedAccelerate),
                                    targetOffsetY = { h -> if (forward) -(h * 0.08f).toInt() else (h * 0.08f).toInt() },
                                ) + fadeOut(tween(120)))
                        }
                    },
                    label = "fullscreenSlideFlip",
                    modifier = Modifier.fillMaxSize(),
                ) { slide ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    ) {
                        SlideFullFrame(
                            slide = slide,
                            zoomable = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenVerticalThumbnailTile(
    slide: SlideItem,
    selected: Boolean,
    isTeacherPage: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val teacherBlue = Color(0xFF2F7CFF)
    val problemAmber = tokens.warningSolid

    val thumbScale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 0.97f,
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "fsVertThumbScale",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> Color.White
            slide.hasProblem -> problemAmber
            isTeacherPage -> teacherBlue
            else -> Color.White.copy(alpha = 0.22f)
        },
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "fsVertThumbBorder",
    )
    val borderWidth = when {
        selected -> 2.4.dp
        slide.hasProblem || isTeacherPage -> 1.6.dp
        else -> 0.75.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = thumbScale
                scaleY = thumbScale
            }
            .clip(ContinuousRoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(
                BorderStroke(borderWidth, borderColor),
                ContinuousRoundedCornerShape(9.dp),
            )
            .elasticClickable(
                pressStyle = RainPressStyle.SCALE_ALPHA,
                pressedScale = 0.93f,
                onClick = onClick,
            ),
    ) {
        SlideThumbnailContent(
            slide = slide,
            modifier = Modifier.fillMaxSize(),
        )

        if (slide.hasProblem) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(problemAmber.copy(alpha = 0.12f)),
            )
        }

        // Special marker: Teacher's current live slide
        if (isTeacherPage) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = teacherBlue.copy(alpha = 0.94f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF7CFFB2)),
                    )
                    Text(
                        text = "老师",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        // Special marker: Problem slide
        if (slide.hasProblem) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = tokens.warningSolid,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Quiz,
                        contentDescription = null,
                        tint = tokens.onWarningSolid,
                        modifier = Modifier.size(9.dp),
                    )
                    Text(
                        text = "题目",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = tokens.onWarningSolid,
                    )
                }
            }
        }
    }
}
