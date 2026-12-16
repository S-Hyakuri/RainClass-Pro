package com.rainclass.pro.core.designsystem.shape

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * Apple-style G2-continuous rounded corner shape (Squircle / iOS `CALayerCornerCurve.continuous`).
 *
 * Unlike standard circular arcs (`RoundedCornerShape`), where curvature jumps abruptly from `0`
 * on the straight edge to `1/r` on the arc, each corner uses a 3-segment cubic Bézier transition:
 * 1. Entry cubic leaving the straight edge with zero initial curvature (`κ = 0`) and matching
 *    exact tangent and curvature (`κ = 1/r`) at the circular core.
 * 2. Central circular arc spanning `90° * (1 - effectiveSmoothing)`.
 * 3. Symmetric exit cubic returning smoothly to `κ = 0` on the adjacent straight edge.
 *
 * When a corner radius approaches half the shorter edge (e.g. pill / capsule / circle),
 * `effectiveSmoothing` automatically tapers to `0`, converging continuously to a true semicircle
 * without visual pinching or distortion.
 *
 * Extends [CornerBasedShape] so it plugs directly into Material 3 [androidx.compose.material3.Shapes],
 * surfaces, borders, clips, dialogs, sheets, and animated shape transitions.
 */
@Immutable
class ContinuousRoundedCornerShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    val cornerSmoothing: Float = DEFAULT_CORNER_SMOOTHING,
) : CornerBasedShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
) {
    @Volatile
    private var cachedOutline: CachedContinuousOutline? = null

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        if (
            size.width <= 0f ||
            size.height <= 0f ||
            (topStart <= 0.01f && topEnd <= 0.01f && bottomEnd <= 0.01f && bottomStart <= 0.01f)
        ) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
        }
        val tl = if (layoutDirection == LayoutDirection.Ltr) topStart else topEnd
        val tr = if (layoutDirection == LayoutDirection.Ltr) topEnd else topStart
        val br = if (layoutDirection == LayoutDirection.Ltr) bottomEnd else bottomStart
        val bl = if (layoutDirection == LayoutDirection.Ltr) bottomStart else bottomEnd

        val hit = cachedOutline
        if (
            hit != null &&
            hit.width == size.width &&
            hit.height == size.height &&
            hit.tl == tl &&
            hit.tr == tr &&
            hit.br == br &&
            hit.bl == bl
        ) {
            return hit.outline
        }

        val path = buildContinuousRoundedRectPath(
            width = size.width,
            height = size.height,
            topLeft = tl,
            topRight = tr,
            bottomRight = br,
            bottomLeft = bl,
            smoothing = cornerSmoothing,
        )
        val outline = Outline.Generic(path)
        cachedOutline = CachedContinuousOutline(
            width = size.width,
            height = size.height,
            tl = tl,
            tr = tr,
            br = br,
            bl = bl,
            outline = outline,
        )
        return outline
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
        cornerSmoothing = cornerSmoothing,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ContinuousRoundedCornerShape) return false
        return topStart == other.topStart &&
            topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd &&
            bottomStart == other.bottomStart &&
            cornerSmoothing == other.cornerSmoothing
    }

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + cornerSmoothing.hashCode()
        return result
    }

    override fun toString(): String =
        "ContinuousRoundedCornerShape(topStart=$topStart, topEnd=$topEnd, bottomEnd=$bottomEnd, bottomStart=$bottomStart, smoothing=$cornerSmoothing)"

    companion object {
        /** Apple iOS / Figma standard G2 corner smoothing factor (60%). */
        const val DEFAULT_CORNER_SMOOTHING: Float = 0.6f
    }
}

private class CachedContinuousOutline(
    val width: Float,
    val height: Float,
    val tl: Float,
    val tr: Float,
    val br: Float,
    val bl: Float,
    val outline: Outline.Generic,
)

fun ContinuousRoundedCornerShape(
    size: Dp,
    smoothing: Float = ContinuousRoundedCornerShape.DEFAULT_CORNER_SMOOTHING,
): ContinuousRoundedCornerShape {
    val corner = CornerSize(size)
    return ContinuousRoundedCornerShape(
        topStart = corner,
        topEnd = corner,
        bottomEnd = corner,
        bottomStart = corner,
        cornerSmoothing = smoothing,
    )
}

fun ContinuousRoundedCornerShape(
    topStart: Dp = 0.dp,
    topEnd: Dp = 0.dp,
    bottomEnd: Dp = 0.dp,
    bottomStart: Dp = 0.dp,
    smoothing: Float = ContinuousRoundedCornerShape.DEFAULT_CORNER_SMOOTHING,
): ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(
    topStart = CornerSize(topStart),
    topEnd = CornerSize(topEnd),
    bottomEnd = CornerSize(bottomEnd),
    bottomStart = CornerSize(bottomStart),
    cornerSmoothing = smoothing,
)

fun ContinuousRoundedCornerShape(
    percent: Int,
    smoothing: Float = ContinuousRoundedCornerShape.DEFAULT_CORNER_SMOOTHING,
): ContinuousRoundedCornerShape {
    val corner = CornerSize(percent)
    return ContinuousRoundedCornerShape(
        topStart = corner,
        topEnd = corner,
        bottomEnd = corner,
        bottomStart = corner,
        cornerSmoothing = smoothing,
    )
}

private const val CIRCLE_KAPPA = 0.55228475f

/**
 * Builds a clockwise G2-continuous rounded rectangle [Path] positioned at `(offsetX, offsetY)`
 * with size `(width, height)`. Reusable for both [ContinuousRoundedCornerShape] outlines and
 * custom animated [androidx.compose.foundation.Canvas] morphs (e.g. thinking-depth capsules).
 */
fun buildContinuousRoundedRectPath(
    width: Float,
    height: Float,
    topLeft: Float,
    topRight: Float,
    bottomRight: Float,
    bottomLeft: Float,
    smoothing: Float = ContinuousRoundedCornerShape.DEFAULT_CORNER_SMOOTHING,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    targetPath: Path = Path(),
): Path {
    targetPath.reset()
    if (width <= 0f || height <= 0f) return targetPath

    val s = smoothing.coerceIn(0f, 0.85f)
    var tl = topLeft.coerceAtLeast(0f)
    var tr = topRight.coerceAtLeast(0f)
    var br = bottomRight.coerceAtLeast(0f)
    var bl = bottomLeft.coerceAtLeast(0f)

    // Scale corner radii proportionally if adjacent corners exceed any edge length (CSS/Compose rule)
    var radiusScale = 1f
    if (tl + tr > width && tl + tr > 0f) radiusScale = min(radiusScale, width / (tl + tr))
    if (bl + br > width && bl + br > 0f) radiusScale = min(radiusScale, width / (bl + br))
    if (tl + bl > height && tl + bl > 0f) radiusScale = min(radiusScale, height / (tl + bl))
    if (tr + br > height && tr + br > 0f) radiusScale = min(radiusScale, height / (tr + br))
    if (radiusScale < 1f) {
        tl *= radiusScale
        tr *= radiusScale
        br *= radiusScale
        bl *= radiusScale
    }

    fun edgeBudget(selfR: Float, otherR: Float, edgeLen: Float): Float {
        if (selfR <= 0.01f) return 0f
        if (otherR <= 0.01f) return edgeLen
        return edgeLen * (selfR / (selfR + otherR))
    }

    val tlShoulder = resolveCornerShoulder(tl, edgeBudget(tl, tr, width), edgeBudget(tl, bl, height), s)
    val trShoulder = resolveCornerShoulder(tr, edgeBudget(tr, tl, width), edgeBudget(tr, br, height), s)
    val brShoulder = resolveCornerShoulder(br, edgeBudget(br, bl, width), edgeBudget(br, tr, height), s)
    val blShoulder = resolveCornerShoulder(bl, edgeBudget(bl, br, width), edgeBudget(bl, tl, height), s)

    // Start at top edge right after Top-Left corner
    targetPath.moveTo(offsetX + tlShoulder, offsetY)

    // Top edge -> Top-Right corner (vertex: width, 0; u goes left along top, v goes down along right)
    targetPath.lineTo(offsetX + width - trShoulder, offsetY)
    appendContinuousCorner(
        path = targetPath,
        radius = tr,
        shoulder = trShoulder,
        mapX = { u, _ -> offsetX + width - u },
        mapY = { _, v -> offsetY + v },
    )

    // Right edge -> Bottom-Right corner (vertex: width, height; u goes up along right, v goes left along bottom)
    targetPath.lineTo(offsetX + width, offsetY + height - brShoulder)
    appendContinuousCorner(
        path = targetPath,
        radius = br,
        shoulder = brShoulder,
        mapX = { _, v -> offsetX + width - v },
        mapY = { u, _ -> offsetY + height - u },
    )

    // Bottom edge -> Bottom-Left corner (vertex: 0, height; u goes right along bottom, v goes up along left)
    targetPath.lineTo(offsetX + blShoulder, offsetY + height)
    appendContinuousCorner(
        path = targetPath,
        radius = bl,
        shoulder = blShoulder,
        mapX = { u, _ -> offsetX + u },
        mapY = { _, v -> offsetY + height - v },
    )

    // Left edge -> Top-Left corner (vertex: 0, 0; u goes down along left, v goes right along top)
    targetPath.lineTo(offsetX, offsetY + tlShoulder)
    appendContinuousCorner(
        path = targetPath,
        radius = tl,
        shoulder = tlShoulder,
        mapX = { _, v -> offsetX + v },
        mapY = { u, _ -> offsetY + u },
    )

    targetPath.close()
    return targetPath
}

internal fun resolveCornerShoulder(
    radius: Float,
    budgetA: Float,
    budgetB: Float,
    smoothing: Float,
): Float {
    if (radius <= 0.01f) return 0f
    val maxShoulder = min(budgetA, budgetB)
    return min(radius * (1f + smoothing), maxShoulder).coerceAtLeast(radius.coerceAtMost(maxShoulder))
}

private inline fun appendContinuousCorner(
    path: Path,
    radius: Float,
    shoulder: Float,
    mapX: (u: Float, v: Float) -> Float,
    mapY: (u: Float, v: Float) -> Float,
) {
    if (radius <= 0.01f) {
        path.lineTo(mapX(0f, 0f), mapY(0f, 0f))
        return
    }
    val effSmooth = ((shoulder / radius) - 1f).coerceAtLeast(0f)
    if (effSmooth <= 0.002f) {
        val k = CIRCLE_KAPPA * radius
        path.cubicTo(
            mapX(radius - k, 0f),
            mapY(radius - k, 0f),
            mapX(0f, radius - k),
            mapY(0f, radius - k),
            mapX(0f, radius),
            mapY(0f, radius),
        )
        return
    }

    val alpha = (PI / 4.0) * effSmooth.toDouble()
    val sinA = sin(alpha).toFloat()
    val cosA = cos(alpha).toFloat()

    // Core circular arc endpoints
    val u3 = radius * (1f - sinA)
    val v3 = radius * (1f - cosA)

    // Tangent-to-edge intersection (ensures G1 tangent continuity)
    val c = if (sinA > 1e-5f) v3 / sinA else 0f
    val u2 = u3 + c * cosA

    // Curvature-matching handle along straight edge (ensures G2 curvature κ=1/r at arc join & κ=0 at shoulder)
    val b = if (sinA > 1e-5f) (1.5f * c * c) / (radius * sinA) else 0f
    val u1 = (u2 + b).coerceAtMost(shoulder)

    // Segment 1: straight shoulder -> circle arc start
    path.cubicTo(
        mapX(u1, 0f),
        mapY(u1, 0f),
        mapX(u2, 0f),
        mapY(u2, 0f),
        mapX(u3, v3),
        mapY(u3, v3),
    )

    // Segment 2: central circular arc spanning (90° - 2*alpha)
    val arcSweep = (PI / 2.0) - 2.0 * alpha
    val arcHandle = ((4.0 / 3.0) * radius * tan(arcSweep / 4.0)).toFloat()
    val cp1U = u3 - arcHandle * cosA
    val cp1V = v3 + arcHandle * sinA
    val cp2U = cp1V
    val cp2V = cp1U
    path.cubicTo(
        mapX(cp1U, cp1V),
        mapY(cp1U, cp1V),
        mapX(cp2U, cp2V),
        mapY(cp2U, cp2V),
        mapX(v3, u3),
        mapY(v3, u3),
    )

    // Segment 3: circle arc end -> adjacent straight shoulder
    path.cubicTo(
        mapX(0f, u2),
        mapY(0f, u2),
        mapX(0f, u1),
        mapY(0f, u1),
        mapX(0f, shoulder),
        mapY(0f, shoulder),
    )
}

/**
 * Draws a clean, Apple-style continuous-corner soft shadow directly in the draw phase without
 * relying on Android HWUI elevation shadows (which render muddy gray interior cutouts and
 * start/end frame pops whenever an ancestor `graphicsLayer` animates `alpha` or `scale`).
 *
 * Uses `clipOutPath` (API 26+) so the shadow NEVER bleeds into semi-transparent or fading cards,
 * and smoothly scales blur/offset/alpha with [progress] (`0f..1f`) during expand/collapse morphs.
 */
fun Modifier.continuousSoftShadow(
    shape: Shape,
    elevation: Dp,
    shadowColor: Color = Color.Black,
    ambientAlpha: Float = 0.045f,
    spotAlpha: Float = 0.095f,
    progress: Float = 1f,
): Modifier = drawBehind {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val elevationPx = elevation.toPx() * clampedProgress
    if (elevationPx <= 0.25f || size.width <= 1f || size.height <= 1f) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, Density(density, fontScale))
    val composePath = when (outline) {
        is Outline.Generic -> outline.path
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
    }
    drawContinuousPathSoftShadow(
        composePath = composePath,
        elevationPx = elevationPx,
        shadowColor = shadowColor,
        ambientAlpha = ambientAlpha * clampedProgress,
        spotAlpha = spotAlpha * clampedProgress,
    )
}

/**
 * Direct [DrawScope] helper for drawing an outer-clipped soft shadow around any continuous-corner
 * [Path] (used by both [continuousSoftShadow] and the thinking-depth morph card overlay).
 */
fun DrawScope.drawContinuousPathSoftShadow(
    composePath: Path,
    elevationPx: Float,
    shadowColor: Color = Color.Black,
    ambientAlpha: Float = 0.045f,
    spotAlpha: Float = 0.095f,
) {
    if (elevationPx <= 0.25f) return
    val androidPath = composePath.asAndroidPath()
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val saveCount = native.save()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            native.clipOutPath(androidPath)
        }
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
        }

        // Pass 1: Soft directional key shadow (shifted gently downward)
        if (spotAlpha > 0.002f) {
            val blurKey = (elevationPx * 1.45f).coerceAtLeast(1f)
            paint.color = shadowColor.copy(alpha = spotAlpha.coerceIn(0f, 0.45f)).toArgb()
            paint.maskFilter = BlurMaskFilter(blurKey, BlurMaskFilter.Blur.NORMAL)
            native.save()
            native.translate(0f, elevationPx * 0.44f)
            native.drawPath(androidPath, paint)
            native.restore()
        }

        // Pass 2: Tight ambient grounding shadow around the silhouette
        if (ambientAlpha > 0.002f) {
            val blurAmbient = (elevationPx * 0.65f).coerceAtLeast(1f)
            paint.color = shadowColor.copy(alpha = ambientAlpha.coerceIn(0f, 0.35f)).toArgb()
            paint.maskFilter = BlurMaskFilter(blurAmbient, BlurMaskFilter.Blur.NORMAL)
            native.save()
            native.translate(0f, elevationPx * 0.12f)
            native.drawPath(androidPath, paint)
            native.restore()
        }

        native.restoreToCount(saveCount)
    }
}
