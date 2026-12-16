package com.rainclass.pro.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens

/**
 * Lazy grouped list rows sharing one unified rounded panel outline (`cardRadius` top/bottom)
 * and crisp edge-to-edge hairline dividers between rows without exposing background gaps.
 */
fun <T> LazyListScope.rainGroup(
    group: String,
    rows: List<T>,
    id: (T) -> String,
    onItemClick: (T) -> Unit,
    onItemLongClick: ((T) -> Unit)? = null,
    minRowHeight: Dp = 74.dp,
    horizontalPadding: Dp = Dp.Unspecified,
    verticalPadding: Dp = Dp.Unspecified,
    content: @Composable (T) -> Unit,
) {
    val seenCounts = HashMap<String, Int>(rows.size)
    val uniqueKeys = rows.map { item ->
        val raw = "$group:${id(item)}"
        val count = (seenCounts[raw] ?: 0) + 1
        seenCounts[raw] = count
        if (count == 1) raw else "$raw#$count"
    }
    itemsIndexed(rows, key = { idx, _ -> uniqueKeys[idx] }, contentType = { _, _ -> group }) { index, item ->
        val tokens = LocalRainTokens.current
        val haptic = LocalHapticFeedback.current
        val start = if (index == 0) tokens.cardRadius else 0.dp
        val end = if (index == rows.lastIndex) tokens.cardRadius else 0.dp
        val shape = ContinuousRoundedCornerShape(
            topStart = start,
            topEnd = start,
            bottomEnd = end,
            bottomStart = end,
        )
        val padH = if (horizontalPadding != Dp.Unspecified) horizontalPadding else tokens.spacing.listRowHorizontal
        val padV = if (verticalPadding != Dp.Unspecified) verticalPadding else tokens.spacing.listRowVertical
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(tokens.cardSurface)
                .combinedClickable(
                    onClick = {
                        performRainHaptic(haptic, tokens, RainHapticLevel.LIGHT)
                        onItemClick(item)
                    },
                    onLongClick = onItemLongClick?.let { hold ->
                        {
                            performRainHaptic(haptic, tokens, RainHapticLevel.CONFIRM)
                            hold(item)
                        }
                    },
                ),
        ) {
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.align(Alignment.TopCenter),
                    thickness = tokens.border.dividerThickness,
                    color = tokens.border.dividerColor,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = minRowHeight)
                    .padding(horizontal = padH, vertical = padV),
                contentAlignment = Alignment.CenterStart,
            ) {
                content(item)
            }
        }
    }
}
