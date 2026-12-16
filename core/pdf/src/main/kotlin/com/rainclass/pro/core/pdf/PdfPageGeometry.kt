package com.rainclass.pro.core.pdf

import kotlin.math.max
import kotlin.math.roundToInt

data class PdfPageSize(
    val widthPt: Int,
    val heightPt: Int,
) {
    val isLandscape: Boolean
        get() = widthPt >= heightPt
}

/**
 * Exact zero-margin PDF page geometry calculator:
 * preserves each slide's native aspect ratio so landscape PPT slides render as edge-to-edge
 * landscape pages with zero white borders, while bounding PostScript dimensions cleanly.
 */
object PdfPageGeometry {

    const val MIN_LONG_EDGE_PT = 540
    const val MAX_LONG_EDGE_PT = 1280
    const val DEFAULT_WIDTH_PT = 1280
    const val DEFAULT_HEIGHT_PT = 720

    fun computeZeroMarginPageSize(srcWidth: Int, srcHeight: Int): PdfPageSize {
        if (srcWidth <= 0 || srcHeight <= 0) {
            return PdfPageSize(DEFAULT_WIDTH_PT, DEFAULT_HEIGHT_PT)
        }
        val longEdge = max(srcWidth, srcHeight)
        val scale = when {
            longEdge > MAX_LONG_EDGE_PT -> MAX_LONG_EDGE_PT.toDouble() / longEdge.toDouble()
            longEdge < MIN_LONG_EDGE_PT -> MIN_LONG_EDGE_PT.toDouble() / longEdge.toDouble()
            else -> 1.0
        }
        val w = (srcWidth * scale).roundToInt().coerceAtLeast(120)
        val h = (srcHeight * scale).roundToInt().coerceAtLeast(120)
        return PdfPageSize(widthPt = w, heightPt = h)
    }

    /**
     * Computes power-of-2 `BitmapFactory.Options.inSampleSize` so very large slides (>2048px)
     * never trigger OOM during 150-page batch exports while preserving razor-sharp HD fidelity.
     */
    fun computeDecodeSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        maxEdgePx: Int = 2048,
    ): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || maxEdgePx <= 0) return 1
        var sample = 1
        while (max(srcWidth / sample, srcHeight / sample) > maxEdgePx) {
            sample *= 2
        }
        return sample
    }
}

/**
 * Builds clean, filesystem-safe PDF filenames for `Download/RainClassPro/`.
 */
object PdfFileNameSanitizer {

    private val illegalChars = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+")
    private val multiSpaces = Regex("\\s+")

    fun buildPdfFileName(
        courseName: String,
        deckTitle: String,
        maxStemLength: Int = 88,
    ): String {
        val cleanCourse = cleanSegment(courseName)
        val cleanTitle = cleanSegment(deckTitle).removeSuffix(".pdf").removeSuffix(".PDF")
        val combined = when {
            cleanCourse.isBlank() && cleanTitle.isBlank() -> "RainClass_课件"
            cleanCourse.isBlank() -> cleanTitle
            cleanTitle.isBlank() -> cleanCourse
            cleanTitle.startsWith(cleanCourse, ignoreCase = true) -> cleanTitle
            else -> "${cleanCourse}_$cleanTitle"
        }
        val stem = combined.take(maxStemLength).trim('.', ' ', '_', '-')
            .ifBlank { "RainClass_课件" }
        return "$stem.pdf"
    }

    private fun cleanSegment(raw: String): String = raw
        .replace(illegalChars, "_")
        .replace(multiSpaces, " ")
        .trim('.', ' ', '_')
}
