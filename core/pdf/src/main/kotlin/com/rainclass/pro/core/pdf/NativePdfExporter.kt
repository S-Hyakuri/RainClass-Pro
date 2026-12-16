package com.rainclass.pro.core.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.SlideItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import okhttp3.OkHttpClient
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class PdfExportStage(val label: String) {
    DOWNLOADING("并发 5 路下载"),
    ASSEMBLING("零白边组装 + 8×8 去重"),
    SAVING("写入 Download/RainClassPro"),
}

data class PdfExportProgress(
    val stage: PdfExportStage,
    val currentPage: Int,
    val totalPages: Int,
    val cacheHits: Int,
    val skippedDuplicates: Int,
    val failedDownloads: Int,
)

data class PdfExportResult(
    val uriString: String,
    val fileName: String,
    val displayPath: String,
    val fileSizeBytes: Long,
    val totalInputPages: Int,
    val exportedPages: Int,
    val cacheHits: Int,
    val skippedDuplicates: Int,
    val failedDownloads: Int,
)

/**
 * Industrial-grade Android native `PdfDocument` zero-margin slide exporter:
 * - Bounded 5-way concurrent slide download backed by resumable [SlideDiskCache]
 * - O(1) 8x8 perceptual grayscale quantization deduplication ([PerceptualHashDedup])
 * - Dynamic exact aspect-ratio page sizing (landscape slides -> zero-margin landscape PDF pages)
 * - Streaming single-page bitmap decode & immediate recycle (handles 50–150+ page decks smoothly)
 * - Direct atomic publication into public `Download/RainClassPro/` via MediaStore (API 29+)
 *   or FileProvider-backed Downloads folder (API 26–28)
 */
class NativePdfExporter(
    private val appContext: Context,
    imageOkHttpClient: OkHttpClient,
    val diskCache: SlideDiskCache = SlideDiskCache(
        File(appContext.cacheDir, "rain_pdf_slide_cache"),
    ),
) {
    private val downloader = ConcurrentSlideDownloader(
        okHttpClient = imageOkHttpClient,
        diskCache = diskCache,
        maxConcurrency = ConcurrentSlideDownloader.DEFAULT_CONCURRENCY,
    )

    suspend fun exportDeck(
        deck: CoursewareDeck,
        slides: List<SlideItem>,
        enableDedup: Boolean = true,
        onProgress: (PdfExportProgress) -> Unit = {},
    ): PdfExportResult = withContext(Dispatchers.IO) {
        require(slides.isNotEmpty()) { "该课件暂无可导出的幻灯片页面" }
        val orderedSlides = slides.sortedBy { it.pageIndex }
        val total = orderedSlides.size

        // Phase 1: Concurrent 5-way download with instant resumable disk cache hits
        val urlItems = orderedSlides.mapNotNull { slide ->
            val url = slide.imageUrl?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SlideDownloadItem(pageIndex = slide.pageIndex, imageUrl = url)
        }

        var cacheHits = 0
        var failedDownloads = 0
        val downloadedMap = if (urlItems.isNotEmpty()) {
            onProgress(
                PdfExportProgress(
                    stage = PdfExportStage.DOWNLOADING,
                    currentPage = 0,
                    totalPages = total,
                    cacheHits = 0,
                    skippedDuplicates = 0,
                    failedDownloads = 0,
                ),
            )
            val map = downloader.downloadAll(urlItems) { dl ->
                cacheHits = dl.cacheHits
                failedDownloads = dl.failed
                onProgress(
                    PdfExportProgress(
                        stage = PdfExportStage.DOWNLOADING,
                        currentPage = dl.completed,
                        totalPages = total,
                        cacheHits = dl.cacheHits,
                        skippedDuplicates = 0,
                        failedDownloads = dl.failed,
                    ),
                )
            }
            cacheHits = map.values.count { it.fromCache }
            failedDownloads = map.values.count { it.cachedFile == null }
            map
        } else {
            emptyMap()
        }

        // Phase 2: Streaming 8x8 perceptual deduplication + zero-margin native PdfDocument assembly
        val dedup = PerceptualHashDedup(enabled = enableDedup)
        val document = PdfDocument()
        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val tempPdfFile = File(
            appContext.cacheDir,
            "rain_pdf_tmp_${deck.id.hashCode()}_${System.nanoTime()}.pdf",
        )

        var exportedPages = 0
        try {
            orderedSlides.forEachIndexed { idx, slide ->
                ensureActive()
                yield()

                val dlResult = downloadedMap[slide.pageIndex]
                val cachedFile = dlResult?.cachedFile

                if (cachedFile != null) {
                    val added = processImageSlideFile(
                        document = document,
                        drawPaint = drawPaint,
                        imageFile = cachedFile,
                        slide = slide,
                        dedup = dedup,
                        nextPdfPageNumber = exportedPages + 1,
                    )
                    if (added) exportedPages += 1
                } else if (slide.imageUrl.isNullOrBlank()) {
                    // Offline demo / text-only slide: render crisp 1280x720 zero-margin vector slide
                    val added = processOfflineVectorSlide(
                        document = document,
                        drawPaint = drawPaint,
                        slide = slide,
                        deck = deck,
                        totalPages = total,
                        dedup = dedup,
                        nextPdfPageNumber = exportedPages + 1,
                    )
                    if (added) exportedPages += 1
                }

                onProgress(
                    PdfExportProgress(
                        stage = PdfExportStage.ASSEMBLING,
                        currentPage = idx + 1,
                        totalPages = total,
                        cacheHits = cacheHits,
                        skippedDuplicates = dedup.skippedCount,
                        failedDownloads = failedDownloads,
                    ),
                )
            }

            if (exportedPages == 0) {
                throw IllegalStateException("未能成功下载任何课件图片（失败 $failedDownloads 页），请检查网络后重试")
            }

            // Phase 3: Write temporary PDF atomically & publish to Download/RainClassPro/
            ensureActive()
            onProgress(
                PdfExportProgress(
                    stage = PdfExportStage.SAVING,
                    currentPage = total,
                    totalPages = total,
                    cacheHits = cacheHits,
                    skippedDuplicates = dedup.skippedCount,
                    failedDownloads = failedDownloads,
                ),
            )

            FileOutputStream(tempPdfFile).use { fos ->
                document.writeTo(fos)
                fos.flush()
            }

            val fileName = PdfFileNameSanitizer.buildPdfFileName(
                courseName = deck.courseName,
                deckTitle = deck.title,
            )
            val published = publishPdfToDownloads(
                tempPdf = tempPdfFile,
                fileName = fileName,
            )

            PdfExportResult(
                uriString = published.uri.toString(),
                fileName = published.fileName,
                displayPath = published.displayPath,
                fileSizeBytes = published.sizeBytes,
                totalInputPages = total,
                exportedPages = exportedPages,
                cacheHits = cacheHits,
                skippedDuplicates = dedup.skippedCount,
                failedDownloads = failedDownloads,
            )
        } finally {
            runCatching { document.close() }
            runCatching { if (tempPdfFile.exists()) tempPdfFile.delete() }
        }
    }

    private fun processImageSlideFile(
        document: PdfDocument,
        drawPaint: Paint,
        imageFile: File,
        slide: SlideItem,
        dedup: PerceptualHashDedup,
        nextPdfPageNumber: Int,
    ): Boolean {
        val rawBytes = runCatching { imageFile.readBytes() }.getOrNull() ?: return false
        if (rawBytes.isEmpty()) return false

        // 1. O(1) exact raw-bytes duplicate fast path (zero bitmap decode)
        val rawHash = SlideCacheKeyNormalizer.sha256Hex(rawBytes)
        if (dedup.checkRawBytesDuplicate(rawBytes, slide.problemId)) {
            return false
        }

        // 2. Probe image dimensions without allocating pixel memory
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

        // 3. Lightweight thumbnail decode for 8x8 perceptual dedup check BEFORE full HD decode
        val thumbSample = PdfPageGeometry.computeDecodeSampleSize(
            srcWidth = bounds.outWidth,
            srcHeight = bounds.outHeight,
            maxEdgePx = 160,
        )
        val thumbOpts = BitmapFactory.Options().apply {
            inSampleSize = thumbSample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val thumbBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, thumbOpts)
        if (thumbBitmap != null) {
            try {
                val tw = thumbBitmap.width
                val th = thumbBitmap.height
                val pixels = IntArray(tw * th)
                thumbBitmap.getPixels(pixels, 0, tw, 0, 0, tw, th)
                val isDuplicate = dedup.evaluateAndRecord(
                    pixels = pixels,
                    width = tw,
                    height = th,
                    rawBytesHash = rawHash,
                    problemId = slide.problemId,
                )
                if (isDuplicate) return false
            } finally {
                if (!thumbBitmap.isRecycled) thumbBitmap.recycle()
            }
        }

        // 4. Decode crisp HD bitmap with OOM-safe sample size and draw zero-margin page
        val fullSample = PdfPageGeometry.computeDecodeSampleSize(
            srcWidth = bounds.outWidth,
            srcHeight = bounds.outHeight,
            maxEdgePx = 2048,
        )
        val fullOpts = BitmapFactory.Options().apply {
            inSampleSize = fullSample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, fullOpts) ?: return false
        try {
            val pageSize = PdfPageGeometry.computeZeroMarginPageSize(bitmap.width, bitmap.height)
            val pageInfo = PdfDocument.PageInfo.Builder(
                pageSize.widthPt,
                pageSize.heightPt,
                nextPdfPageNumber,
            ).create()
            val page = document.startPage(pageInfo)
            page.canvas.drawBitmap(
                bitmap,
                null,
                Rect(0, 0, pageSize.widthPt, pageSize.heightPt),
                drawPaint,
            )
            document.finishPage(page)
            return true
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun processOfflineVectorSlide(
        document: PdfDocument,
        drawPaint: Paint,
        slide: SlideItem,
        deck: CoursewareDeck,
        totalPages: Int,
        dedup: PerceptualHashDedup,
        nextPdfPageNumber: Int,
    ): Boolean {
        val bitmap = OfflineSlideBitmapRenderer.render(
            slide = slide,
            deckTitle = deck.title,
            courseName = deck.courseName,
            totalPages = totalPages,
        )
        try {
            val thumb = Bitmap.createScaledBitmap(bitmap, 128, 72, true)
            try {
                val pixels = IntArray(128 * 72)
                thumb.getPixels(pixels, 0, 128, 0, 0, 128, 72)
                val isDuplicate = dedup.evaluateAndRecord(
                    pixels = pixels,
                    width = 128,
                    height = 72,
                    rawBytesHash = null,
                    problemId = slide.problemId,
                )
                if (isDuplicate) return false
            } finally {
                if (thumb !== bitmap && !thumb.isRecycled) thumb.recycle()
            }

            val pageSize = PdfPageGeometry.computeZeroMarginPageSize(bitmap.width, bitmap.height)
            val pageInfo = PdfDocument.PageInfo.Builder(
                pageSize.widthPt,
                pageSize.heightPt,
                nextPdfPageNumber,
            ).create()
            val page = document.startPage(pageInfo)
            page.canvas.drawBitmap(
                bitmap,
                null,
                Rect(0, 0, pageSize.widthPt, pageSize.heightPt),
                drawPaint,
            )
            document.finishPage(page)
            return true
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private data class PublishedPdf(
        val uri: Uri,
        val fileName: String,
        val displayPath: String,
        val sizeBytes: Long,
    )

    private fun publishPdfToDownloads(
        tempPdf: File,
        fileName: String,
    ): PublishedPdf {
        val sizeBytes = tempPdf.length()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val relativeDir = "${Environment.DIRECTORY_DOWNLOADS}/$EXPORT_SUBFOLDER"

            // Clean up any previous app-owned export with identical display name so re-exports stay tidy
            runCatching {
                resolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                    arrayOf(fileName, "%$EXPORT_SUBFOLDER%"),
                )
            }

            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, relativeDir)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val targetUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法在 Download/$EXPORT_SUBFOLDER 创建 PDF 文件")

            try {
                resolver.openOutputStream(targetUri, "w")?.use { out ->
                    FileInputStream(tempPdf).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                    out.flush()
                } ?: throw IllegalStateException("无法写入目标 PDF 文件流")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(targetUri, doneValues, null, null)

                val actualName = queryDisplayName(targetUri) ?: fileName
                return PublishedPdf(
                    uri = targetUri,
                    fileName = actualName,
                    displayPath = "Download/$EXPORT_SUBFOLDER/$actualName",
                    sizeBytes = sizeBytes,
                )
            } catch (t: Throwable) {
                runCatching { resolver.delete(targetUri, null, null) }
                if (t is CancellationException) throw t
                throw t
            }
        } else {
            // Android 8–9 fallback: app-scoped external Downloads/RainClassPro exposed via FileProvider
            val baseDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(appContext.filesDir, "Downloads")
            val outDir = File(baseDir, EXPORT_SUBFOLDER).apply { mkdirs() }
            val destFile = File(outDir, fileName)
            FileInputStream(tempPdf).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.flush()
                }
            }
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                destFile,
            )
            return PublishedPdf(
                uri = contentUri,
                fileName = destFile.name,
                displayPath = "Download/$EXPORT_SUBFOLDER/${destFile.name}",
                sizeBytes = destFile.length(),
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(MediaStore.Downloads.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    companion object {
        const val EXPORT_SUBFOLDER = "RainClassPro"
    }
}
