package com.rainclass.pro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.model.CoursewareDeck

/**
 * Returns the visual card-stack depth based on PPT slide count:
 * - 0..10 pages  -> 1 layer
 * - 11..20 pages -> 2 layers
 * - 21+ pages    -> 3 layers
 */
internal fun stackedLayerCount(pageCount: Int): Int = when {
    pageCount <= 10 -> 1
    pageCount <= 20 -> 2
    else -> 3
}

/**
 * Returns the 1-based user page numbers to draw from BOTTOM layer to TOP layer:
 * - `pageCount <= 0`  -> `emptyList()` (equal-size neutral placeholder; never requests out-of-range pages)
 * - `1..10` pages     -> `[1]`
 * - `11..20` pages    -> `[11, 1]`
 * - `>= 21` pages     -> `[21, 11, 1]`
 */
internal fun stackedPreviewSlidePages(pageCount: Int): List<Int> = when {
    pageCount <= 0 -> emptyList()
    pageCount <= 10 -> listOf(1)
    pageCount <= 20 -> listOf(11, 1)
    else -> listOf(21, 11, 1)
}

/**
 * Fixed outer frame (`96×60dp`) with a fixed bottom-left P1 anchor (`(0, 0)`) and real stacked
 * slide thumbnails (`88×50dp` each, 16:9 aspect-preserving):
 * - 1–10 pages: P1 at `(0, 0)`
 * - 11–20 pages: P11 at `(+4, -4)dp` behind P1 at `(0, 0)`
 * - ≥21 pages: P21 at `(+8, -8)dp` -> P11 at `(+4, -4)dp` -> P1 at `(0, 0)`
 * - `pageCount == 0`: single equal-sized neutral placeholder at `(0, 0)`
 * - Backing layers (P11/P21) draw ONLY when their real thumbnail URL is available and loads;
 *   if P1 fails, falls back to a neutral placeholder and NEVER substitutes P11.
 */
@Composable
fun StackedSlideCoverPreview(
    deck: CoursewareDeck,
    accountId: String = "demo",
    slidePreviewUrls: Map<Int, String> = emptyMap(),
    modifier: Modifier = Modifier,
    frameWidth: Dp = 96.dp,
    frameHeight: Dp = 60.dp,
    cardWidth: Dp = 88.dp,
    cardHeight: Dp = 50.dp,
) {
    val tokens = LocalRainTokens.current
    val pagesBottomToTop = remember(deck.pageCount) { stackedPreviewSlidePages(deck.pageCount) }
    val cornerRadius = 6.dp
    val neutralSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val subtleBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.45f else 0.55f)

    // Always reserve the exact 96x60dp bounding box and anchor P1 at BottomStart (0, 0)
    Box(
        modifier = modifier
            .width(frameWidth)
            .height(frameHeight),
        contentAlignment = Alignment.BottomStart,
    ) {
        if (pagesBottomToTop.isEmpty()) {
            // Confirmed 0 pages: render equal-sized neutral placeholder at P1 anchor (0, 0)
            NeutralSlidePlaceholderCard(
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                cornerRadius = cornerRadius,
                surfaceColor = neutralSurface,
                borderColor = subtleBorder,
            )
            return@Box
        }

        pagesBottomToTop.forEach { pageNumber ->
            // A late or failed backing image must never shift the remember slots of another page.
            key(accountId, deck.id, deck.createdAtMs, pageNumber) {
                PreviewLayer(deck, accountId, pageNumber, slidePreviewUrls[pageNumber], cardWidth, cardHeight)
            }
        }
    }
}

@Composable
private fun PreviewLayer(
    deck: CoursewareDeck,
    accountId: String,
    pageNumber: Int,
    slideUrl: String?,
    cardWidth: Dp,
    cardHeight: Dp,
) {
    val tokens = LocalRainTokens.current
    val context = LocalContext.current
    val cardShape = ContinuousRoundedCornerShape(6.dp)
    val neutralSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val subtleBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.45f else 0.55f)

    val offsetX: Dp
    val offsetY: Dp
    when (pageNumber) {
        21 -> {
            offsetX = 8.dp
            offsetY = (-8).dp
        }
        11 -> {
            offsetX = 4.dp
            offsetY = (-4).dp
        }
        else -> {
            offsetX = 0.dp
            offsetY = 0.dp
        }
    }

    // P1 uses verified Page-1 slide URL or deck.coverUrl; backing layers strictly require their own page URL
    val resolvedUrl = if (pageNumber == 1) {
        slideUrl?.takeIf { it.isNotBlank() }
            ?: deck.coverUrl?.takeIf { it.isNotBlank() }
    } else {
        slideUrl?.takeIf { it.isNotBlank() }
    }

    val cacheKey = "$accountId:${deck.id}:p$pageNumber:${deck.createdAtMs}"
    var loadFailed by remember(cacheKey, resolvedUrl) { mutableStateOf(false) }

    // Backing layers (P11/P21) missing or failed -> draw fewer layers cleanly (no fake solid cards)
    if (pageNumber != 1 && (resolvedUrl == null || loadFailed)) {
        return
    }

    val cardBg = if (tokens.isDark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surface
    Surface(
        shape = cardShape,
        color = cardBg,
        shadowElevation = 0.dp,
        border = BorderStroke(0.5.dp, subtleBorder),
        modifier = Modifier
            .offset(x = offsetX, y = offsetY)
            .width(cardWidth)
            .height(cardHeight),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape)
                .background(neutralSurface),
            contentAlignment = Alignment.Center,
        ) {
            if (resolvedUrl != null && !loadFailed) {
                val request = remember(cacheKey, resolvedUrl) {
                    ImageRequest.Builder(context)
                        .data(resolvedUrl)
                        .memoryCacheKey(cacheKey)
                        .diskCacheKey(cacheKey)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = if (pageNumber == 1) "${deck.title} 第 1 页预览" else null,
                    contentScale = ContentScale.Fit,
                    onError = { loadFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // P1 missing or failed -> clean neutral slide placeholder (never substitutes P11)
                Icon(
                    imageVector = RainIcons.Board,
                    contentDescription = "${deck.title} 幻灯片占位",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun NeutralSlidePlaceholderCard(
    cardWidth: Dp,
    cardHeight: Dp,
    cornerRadius: Dp,
    surfaceColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = ContinuousRoundedCornerShape(cornerRadius),
        color = surfaceColor,
        border = BorderStroke(0.5.dp, borderColor),
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = RainIcons.Board,
                contentDescription = "暂无幻灯片预览",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
