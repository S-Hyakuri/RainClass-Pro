package com.rainclass.pro.core.pdf

import kotlin.math.abs

/**
 * Compact 8x8 perceptual fingerprint for slide content deduplication:
 * - [blockMeanLuma]: 64 cells (8x8 grid) average Rec.601 luminance (0..255)
 * - [blockDarkDensity]: 64 cells quantized ink/content density (0..15) so text-only
 *   changes on white backgrounds never falsely collide
 * - [dHash64]: 64-bit horizontal gradient hash across the 8x8 luminance map
 * - [quantizedSignature]: O(1) HashSet lookup key combining 8x8 quantized luma + density + dHash
 */
data class SlidePerceptualFingerprint(
    val blockMeanLuma: IntArray,
    val blockDarkDensity: IntArray,
    val dHash64: Long,
    val quantizedSignature: String,
) {
    fun isNearDuplicateOf(other: SlidePerceptualFingerprint): Boolean {
        if (quantizedSignature == other.quantizedSignature) return true
        val hamming = java.lang.Long.bitCount(dHash64 xor other.dHash64)
        if (hamming > MAX_CONSECUTIVE_DHASH_HAMMING) return false

        var sumDiff = 0
        var maxMeanDiff = 0
        var maxDarkDiff = 0
        for (i in 0 until GRID_CELLS) {
            val md = abs(blockMeanLuma[i] - other.blockMeanLuma[i])
            if (md > maxMeanDiff) maxMeanDiff = md
            sumDiff += md
            val dd = abs(blockDarkDensity[i] - other.blockDarkDensity[i])
            if (dd > maxDarkDiff) maxDarkDiff = dd
        }
        val avgDiff = sumDiff.toDouble() / GRID_CELLS.toDouble()
        return maxMeanDiff <= MAX_CONSECUTIVE_BLOCK_MEAN_DIFF &&
            avgDiff <= MAX_CONSECUTIVE_AVG_MEAN_DIFF &&
            maxDarkDiff <= MAX_CONSECUTIVE_DARK_DIFF
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SlidePerceptualFingerprint) return false
        return quantizedSignature == other.quantizedSignature &&
            dHash64 == other.dHash64 &&
            blockMeanLuma.contentEquals(other.blockMeanLuma) &&
            blockDarkDensity.contentEquals(other.blockDarkDensity)
    }

    override fun hashCode(): Int {
        var result = quantizedSignature.hashCode()
        result = 31 * result + dHash64.hashCode()
        return result
    }

    companion object {
        const val GRID_SIZE = 8
        const val GRID_CELLS = GRID_SIZE * GRID_SIZE

        private const val MAX_CONSECUTIVE_DHASH_HAMMING = 2
        private const val MAX_CONSECUTIVE_BLOCK_MEAN_DIFF = 5
        private const val MAX_CONSECUTIVE_AVG_MEAN_DIFF = 2.6
        private const val MAX_CONSECUTIVE_DARK_DIFF = 1
    }
}

/**
 * Pure-Kotlin O(1) 8x8 block grayscale quantization deduplicator for Rain Classroom PPT decks.
 *
 * Pipeline:
 * 1. Exact raw-byte SHA-256 fast path (O(1))
 * 2. 8x8 block grayscale quantization + dark-density + 64-bit dHash global O(1) HashSet lookup
 * 3. Consecutive near-duplicate tolerance check (catches minor JPEG recompression jitter)
 * 4. Quiz protection: slides with a distinct non-blank [problemId] are always preserved
 */
class PerceptualHashDedup(
    private val enabled: Boolean = true,
) {
    private val seenByteHashes = HashSet<String>()
    private val seenSignatures = HashSet<String>()
    private val seenProblemIds = HashSet<String>()
    private var lastKeptFingerprint: SlidePerceptualFingerprint? = null

    var skippedCount: Int = 0
        private set

    fun checkRawBytesDuplicate(
        rawBytes: ByteArray?,
        problemId: String? = null,
    ): Boolean {
        if (!enabled || rawBytes == null || rawBytes.isEmpty()) return false
        val cleanProbId = problemId?.trim().orEmpty()
        if (cleanProbId.isNotEmpty() && cleanProbId !in seenProblemIds) {
            return false
        }
        val byteHash = SlideCacheKeyNormalizer.sha256Hex(rawBytes)
        if (byteHash in seenByteHashes) {
            skippedCount += 1
            return true
        }
        return false
    }

    /**
     * Evaluates whether a slide frame should be skipped as a duplicate.
     * Returns `true` if duplicate (caller should skip adding page to PDF),
     * or `false` if unique (records its fingerprint and caller should keep the page).
     */
    fun evaluateAndRecord(
        pixels: IntArray,
        width: Int,
        height: Int,
        rawBytesHash: String? = null,
        problemId: String? = null,
    ): Boolean {
        if (!enabled || width <= 0 || height <= 0 || pixels.size < width * height) {
            recordProtected(rawBytesHash, problemId)
            return false
        }

        val cleanProbId = problemId?.trim().orEmpty()
        val hasUniqueProblem = cleanProbId.isNotEmpty() && cleanProbId !in seenProblemIds
        val fp = computeFingerprint(pixels, width, height)

        if (!hasUniqueProblem) {
            val exactByteDup = rawBytesHash != null && rawBytesHash in seenByteHashes
            val exactSigDup = fp.quantizedSignature in seenSignatures
            val consecutiveDup = lastKeptFingerprint?.isNearDuplicateOf(fp) == true
            if (exactByteDup || exactSigDup || consecutiveDup) {
                skippedCount += 1
                return true
            }
        }

        if (rawBytesHash != null) seenByteHashes += rawBytesHash
        seenSignatures += fp.quantizedSignature
        if (cleanProbId.isNotEmpty()) seenProblemIds += cleanProbId
        lastKeptFingerprint = fp
        return false
    }

    private fun recordProtected(rawBytesHash: String?, problemId: String?) {
        if (rawBytesHash != null) seenByteHashes += rawBytesHash
        val cleanProbId = problemId?.trim().orEmpty()
        if (cleanProbId.isNotEmpty()) seenProblemIds += cleanProbId
    }

    companion object {
        private const val MAX_SAMPLES_PER_AXIS_PER_BLOCK = 12
        private const val DARK_LUMA_THRESHOLD = 196

        /**
         * Computes an 8x8 block quantized grayscale fingerprint using strided sampling
         * (bounded work regardless of 1080p / 4K source resolution).
         */
        fun computeFingerprint(
            pixels: IntArray,
            width: Int,
            height: Int,
        ): SlidePerceptualFingerprint {
            val grid = SlidePerceptualFingerprint.GRID_SIZE
            val means = IntArray(SlidePerceptualFingerprint.GRID_CELLS)
            val darks = IntArray(SlidePerceptualFingerprint.GRID_CELLS)

            for (by in 0 until grid) {
                val y0 = (by * height) / grid
                val y1 = (((by + 1) * height) / grid).coerceAtLeast(y0 + 1).coerceAtMost(height)
                val stepY = ((y1 - y0) / MAX_SAMPLES_PER_AXIS_PER_BLOCK).coerceAtLeast(1)

                for (bx in 0 until grid) {
                    val x0 = (bx * width) / grid
                    val x1 = (((bx + 1) * width) / grid).coerceAtLeast(x0 + 1).coerceAtMost(width)
                    val stepX = ((x1 - x0) / MAX_SAMPLES_PER_AXIS_PER_BLOCK).coerceAtLeast(1)

                    var sumLuma = 0L
                    var darkCount = 0
                    var sampleCount = 0

                    var y = y0
                    while (y < y1) {
                        val rowOffset = y * width
                        var x = x0
                        while (x < x1) {
                            val argb = pixels[rowOffset + x]
                            val r = (argb ushr 16) and 0xFF
                            val g = (argb ushr 8) and 0xFF
                            val b = argb and 0xFF
                            val luma = (77 * r + 150 * g + 29 * b) ushr 8
                            sumLuma += luma
                            if (luma < DARK_LUMA_THRESHOLD) darkCount += 1
                            sampleCount += 1
                            x += stepX
                        }
                        y += stepY
                    }

                    val idx = by * grid + bx
                    val mean = if (sampleCount > 0) (sumLuma / sampleCount).toInt().coerceIn(0, 255) else 255
                    val darkBucket = if (sampleCount > 0) {
                        ((darkCount * 15) / sampleCount).coerceIn(0, 15)
                    } else {
                        0
                    }
                    means[idx] = mean
                    darks[idx] = darkBucket
                }
            }

            // 64-bit gradient hash across 8x8 block luminances
            var dHash = 0L
            for (by in 0 until grid) {
                for (bx in 0 until grid) {
                    val idx = by * grid + bx
                    val nextCol = (bx + 1) % grid
                    val compareVal = if (bx < grid - 1) {
                        means[by * grid + nextCol]
                    } else {
                        val nextRow = (by + 1) % grid
                        means[nextRow * grid + bx]
                    }
                    if (means[idx] > compareVal + 2) {
                        dHash = dHash or (1L shl idx)
                    }
                }
            }

            // O(1) quantized signature: 8x8 32-level luma + 8-level dark density + 64-bit dHash
            val sb = StringBuilder(SlidePerceptualFingerprint.GRID_CELLS * 2 + 18)
            for (i in 0 until SlidePerceptualFingerprint.GRID_CELLS) {
                val qLuma = means[i] ushr 3 // 0..31 -> base36 char
                sb.append(BASE36[qLuma])
                val qDark = darks[i] ushr 1 // 0..7
                sb.append(BASE36[qDark])
            }
            sb.append(':')
            sb.append(java.lang.Long.toUnsignedString(dHash, 16))

            return SlidePerceptualFingerprint(
                blockMeanLuma = means,
                blockDarkDensity = darks,
                dHash64 = dHash,
                quantizedSignature = sb.toString(),
            )
        }

        private const val BASE36 = "0123456789abcdefghijklmnopqrstuvwxyz"
    }
}
