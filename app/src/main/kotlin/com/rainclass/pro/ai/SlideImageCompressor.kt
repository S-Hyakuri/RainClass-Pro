package com.rainclass.pro.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.rainclass.pro.core.ai.LlmImageInput
import com.rainclass.pro.core.model.AiAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Automatic pre-send image compressor (`<= 500 KB`) for Rain Classroom PPT slide URLs and
 * user-selected local gallery images, ensuring fast VLM uploads without hitting payload limits.
 */
object SlideImageCompressor {

    const val MAX_IMAGE_BYTES = 500 * 1024 // 500 KB strict budget
    private const val MAX_DIMENSION_PX = 1600

    suspend fun compressAttachments(
        context: Context,
        imageOkHttpClient: OkHttpClient,
        attachments: List<AiAttachment>,
    ): List<LlmImageInput> = withContext(Dispatchers.IO) {
        attachments.mapNotNull { att ->
            runCatching {
                val rawBytes = when {
                    !att.localUri.isNullOrBlank() -> readUriBytes(context, Uri.parse(att.localUri))
                    !att.sourceUrl.isNullOrBlank() -> downloadUrlBytes(imageOkHttpClient, att.sourceUrl!!)
                    else -> null
                } ?: return@mapNotNull null

                val compressed = compressBytesUnderLimit(rawBytes, MAX_IMAGE_BYTES)
                    ?: return@mapNotNull null
                val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
                LlmImageInput(
                    dataUrl = "data:image/jpeg;base64,$b64",
                    label = att.label,
                    sizeBytes = compressed.size,
                )
            }.getOrNull()
        }
    }

    private fun readUriBytes(context: Context, uri: Uri): ByteArray? =
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }

    private fun downloadUrlBytes(client: OkHttpClient, url: String): ByteArray? {
        val req = Request.Builder().url(url).get().build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.bytes()
        }
    }

    private fun compressBytesUnderLimit(rawBytes: ByteArray, maxBytes: Int): ByteArray? {
        // Probe original image bounds without allocating full pixel buffer
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        var bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return null

        try {
            // Clamp longest edge to MAX_DIMENSION_PX
            val longest = max(bitmap.width, bitmap.height)
            if (longest > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / longest.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
                    (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
                    true,
                )
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }

            val qualities = intArrayOf(86, 76, 66, 54, 42)
            var currentScaleStep = 0
            while (currentScaleStep < 3) {
                for (q in qualities) {
                    val out = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
                    val bytes = out.toByteArray()
                    if (bytes.size <= maxBytes) {
                        return bytes
                    }
                }
                // Still > 500 KB: shrink dimensions by 20% and retry
                val nextW = (bitmap.width * 0.8f).roundToInt().coerceAtLeast(320)
                val nextH = (bitmap.height * 0.8f).roundToInt().coerceAtLeast(180)
                val smaller = Bitmap.createScaledBitmap(bitmap, nextW, nextH, true)
                if (smaller !== bitmap) bitmap.recycle()
                bitmap = smaller
                currentScaleStep++
            }

            val finalOut = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 38, finalOut)
            return finalOut.toByteArray()
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }
}
