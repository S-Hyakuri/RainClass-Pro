package com.rainclass.pro.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import kotlin.math.PI
import kotlin.math.sin

/**
 * Two-step history session delete action with continuous vector-level morphing:
 * - Default (`isConfirming = false`): refined rounded hairline trash can (`1.8dp` stroke,
 *   round caps/joins matching [com.rainclass.pro.core.designsystem.components.RainIcons]) in
 *   muted secondary tint.
 * - Pending Confirmation (`isConfirming = true`): the bucket silhouette contracts cleanly while
 *   the lid and vertical flutes rotate and expand smoothly into a balanced danger-red `×`,
 *   accompanied by a subtle tactile scale pulse and translucent danger halo.
 * - Cancel (`isConfirming = false`): exact smooth reverse morph back into the trash can.
 *
 * Uses [RainPressStyle.DESTRUCTIVE] (no gray rounded-rectangle press box) while maintaining
 * a generous accessible touch target and clear TalkBack phrasing ("再次点击确认删除").
 */
@Composable
fun HistorySessionDeleteButton(
    sessionTitle: String,
    isConfirming: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    touchSize: Dp = RainAccessibility.MinTouchTarget,
    iconSize: Dp = 19.dp,
) {
    val perf = LocalRainPerformanceProfile.current
    val morphProgress by animateFloatAsState(
        targetValue = if (isConfirming) 1f else 0f,
        animationSpec = RainMotion.iconMorphSpec(perf.isReducedMotion),
        label = "historyDeleteTrashToCross",
    )

    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
    val dangerColor = MaterialTheme.colorScheme.error
    val strokeColor = lerp(mutedColor, dangerColor, morphProgress)
    val pulseScale = if (perf.isReducedMotion) {
        1f
    } else {
        1f + 0.10f * sin(morphProgress * PI).toFloat()
    }
    val safeTitle = sessionTitle.ifBlank { "该会话" }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = touchSize, minHeight = touchSize)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = if (isConfirming) {
                    "再次点击确认删除，$safeTitle"
                } else {
                    "删除会话，$safeTitle"
                }
                stateDescription = if (isConfirming) "待确认删除" else "默认"
            }
            .elasticClickable(
                pressedScale = 0.88f,
                pressStyle = RainPressStyle.DESTRUCTIVE,
                hapticLevel = if (isConfirming) RainHapticLevel.CONFIRM else RainHapticLevel.LIGHT,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(iconSize + 10.dp)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                },
        ) {
            val p = morphProgress.coerceIn(0f, 1f)
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Subtle translucent red circular halo when armed for confirmation
            if (p > 0.02f) {
                drawCircle(
                    color = dangerColor.copy(alpha = 0.13f * p),
                    radius = (size.minDimension / 2f) * lerp(0.68f, 1.0f, p),
                    center = Offset(cx, cy),
                )
            }

            // Map 24x24 icon coordinates centered within the canvas
            val iconPx = iconSize.toPx()
            val scaleUnit = iconPx / 24f
            val ox = (size.width - iconPx) / 2f
            val oy = (size.height - iconPx) / 2f
            fun pt(x: Float, y: Float): Offset = Offset(ox + x * scaleUnit, oy + y * scaleUnit)

            val strokePx = 1.75.dp.toPx()
            val strokeStyle = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

            // 1. Trash bucket body & handle arch: smoothly contract & dissolve in first half of morph
            val bodyAlpha = (1f - (p / 0.52f)).coerceIn(0f, 1f)
            if (bodyAlpha > 0.01f) {
                val bodyScale = lerp(1f, 0.58f, p.coerceAtMost(0.55f) / 0.55f)
                val bodyRot = lerp(0f, -14f, p.coerceAtMost(0.55f) / 0.55f)
                val bodyColor = strokeColor.copy(alpha = strokeColor.alpha * bodyAlpha)
                rotate(degrees = bodyRot, pivot = Offset(cx, cy)) {
                    scale(scale = bodyScale, pivot = Offset(cx, cy)) {
                        // Top handle arch
                        val handlePath = Path().apply {
                            moveTo(pt(9.3f, 6.4f).x, pt(9.3f, 6.4f).y)
                            lineTo(pt(9.3f, 5.0f).x, pt(9.3f, 5.0f).y)
                            quadraticTo(
                                pt(9.3f, 3.8f).x,
                                pt(9.3f, 3.8f).y,
                                pt(10.6f, 3.8f).x,
                                pt(10.6f, 3.8f).y,
                            )
                            lineTo(pt(13.4f, 3.8f).x, pt(13.4f, 3.8f).y)
                            quadraticTo(
                                pt(14.7f, 3.8f).x,
                                pt(14.7f, 3.8f).y,
                                pt(14.7f, 5.0f).x,
                                pt(14.7f, 5.0f).y,
                            )
                            lineTo(pt(14.7f, 6.4f).x, pt(14.7f, 6.4f).y)
                        }
                        drawPath(path = handlePath, color = bodyColor, style = strokeStyle)

                        // Rounded tapered trash bin body
                        val bucketPath = Path().apply {
                            moveTo(pt(6.2f, 6.5f).x, pt(6.2f, 6.5f).y)
                            lineTo(pt(7.2f, 18.2f).x, pt(7.2f, 18.2f).y)
                            quadraticTo(
                                pt(7.4f, 20.1f).x,
                                pt(7.4f, 20.1f).y,
                                pt(9.3f, 20.1f).x,
                                pt(9.3f, 20.1f).y,
                            )
                            lineTo(pt(14.7f, 20.1f).x, pt(14.7f, 20.1f).y)
                            quadraticTo(
                                pt(16.6f, 20.1f).x,
                                pt(16.6f, 20.1f).y,
                                pt(16.8f, 18.2f).x,
                                pt(16.8f, 18.2f).y,
                            )
                            lineTo(pt(17.8f, 6.5f).x, pt(17.8f, 6.5f).y)
                        }
                        drawPath(path = bucketPath, color = bodyColor, style = strokeStyle)
                    }
                }
            }

            // 2. Top lid bar: smoothly rotates +45° into Diagonal 1 ('\') and merges cleanly
            val lidFade = if (p < 0.55f) 1f else (1f - ((p - 0.55f) / 0.35f)).coerceIn(0f, 1f)
            if (lidFade > 0.01f) {
                val lidStart = Offset(
                    x = lerp(pt(4.4f, 6.5f).x, pt(6.8f, 6.8f).x, p),
                    y = lerp(pt(4.4f, 6.5f).y, pt(6.8f, 6.8f).y, p),
                )
                val lidEnd = Offset(
                    x = lerp(pt(19.6f, 6.5f).x, pt(17.2f, 17.2f).x, p),
                    y = lerp(pt(19.6f, 6.5f).y, pt(17.2f, 17.2f).y, p),
                )
                drawLine(
                    color = strokeColor.copy(alpha = strokeColor.alpha * lidFade),
                    start = lidStart,
                    end = lidEnd,
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }

            // 3. Left interior flute -> morphs continuously into Diagonal 1 ('\') of the red '×'
            val diag1Start = Offset(
                x = lerp(pt(10.0f, 10.3f).x, pt(6.8f, 6.8f).x, p),
                y = lerp(pt(10.0f, 10.3f).y, pt(6.8f, 6.8f).y, p),
            )
            val diag1End = Offset(
                x = lerp(pt(10.3f, 16.4f).x, pt(17.2f, 17.2f).x, p),
                y = lerp(pt(10.3f, 16.4f).y, pt(17.2f, 17.2f).y, p),
            )
            drawLine(
                color = strokeColor,
                start = diag1Start,
                end = diag1End,
                strokeWidth = lerp(strokePx * 0.92f, strokePx * 1.06f, p),
                cap = StrokeCap.Round,
            )

            // 4. Right interior flute -> morphs continuously into Diagonal 2 ('/') of the red '×'
            val diag2Start = Offset(
                x = lerp(pt(14.0f, 10.3f).x, pt(17.2f, 6.8f).x, p),
                y = lerp(pt(14.0f, 10.3f).y, pt(17.2f, 6.8f).y, p),
            )
            val diag2End = Offset(
                x = lerp(pt(13.7f, 16.4f).x, pt(6.8f, 17.2f).x, p),
                y = lerp(pt(13.7f, 16.4f).y, pt(6.8f, 17.2f).y, p),
            )
            drawLine(
                color = strokeColor,
                start = diag2Start,
                end = diag2End,
                strokeWidth = lerp(strokePx * 0.92f, strokePx * 1.06f, p),
                cap = StrokeCap.Round,
            )
        }
    }
}
