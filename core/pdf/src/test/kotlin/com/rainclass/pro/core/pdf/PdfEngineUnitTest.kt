package com.rainclass.pro.core.pdf

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.atomic.AtomicInteger

class PdfEngineUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun cacheKeyNormalizerStripsVolatileCdnTokensWhilePreservingSemanticParams() {
        val url1 = "https://cdn.yuketang.cn/slides/c1/page_04.jpg?OSSAccessKeyId=abc&Expires=1700001&Signature=sig1&page=4"
        val url2 = "https://cdn.yuketang.cn/slides/c1/page_04.jpg?page=4&Signature=sig2&Expires=1799999&token=fresh"
        val urlDifferentPage = "https://cdn.yuketang.cn/slides/c1/page_05.jpg?page=5&token=fresh"

        assertEquals(
            SlideCacheKeyNormalizer.canonicalKey(url1),
            SlideCacheKeyNormalizer.canonicalKey(url2),
        )
        assertEquals(
            SlideCacheKeyNormalizer.cacheFileId(url1),
            SlideCacheKeyNormalizer.cacheFileId(url2),
        )
        assertNotEquals(
            SlideCacheKeyNormalizer.cacheFileId(url1),
            SlideCacheKeyNormalizer.cacheFileId(urlDifferentPage),
        )
        assertTrue(SlideCacheKeyNormalizer.canonicalKey(url1).contains("page=4"))
    }

    @Test
    fun slideDiskCachePersistsValidImagesRejectsHtmlAndResumesAcrossTokenChanges() {
        val cache = SlideDiskCache(tempFolder.newFolder("slide_cache"), maxBytes = 1024L * 1024L)
        val fakePng = buildMinimalPngBytes(payloadSize = 128)
        val urlInitial = "https://oss.example.com/ppt/slide1.png?token=old_token_1&e=100"
        val urlRefreshed = "https://oss.example.com/ppt/slide1.png?token=new_token_2&e=999"

        val saved = cache.put(urlInitial, fakePng)
        assertNotNull(saved)
        assertTrue(cache.contains(urlRefreshed))
        val resumedFile = cache.get(urlRefreshed)
        assertNotNull(resumedFile)
        assertEquals(fakePng.size.toLong(), resumedFile!!.length())

        // Reject HTML error body pretending to be an image
        val htmlErr = "<html><body>403 Forbidden - Token Expired</body></html>".toByteArray()
        assertNull(cache.put("https://oss.example.com/ppt/bad.png", htmlErr))
        assertNull(cache.get("https://oss.example.com/ppt/bad.png"))
    }

    @Test
    fun perceptualHashDedupCatchesExactAndJitterDuplicatesWithoutFalsePositives() {
        val w = 128
        val h = 72
        val dedup = PerceptualHashDedup(enabled = true)

        // Slide 1: white background with top header bar + left text block
        val slide1 = renderSyntheticPixels(w, h) { x, y ->
            when {
                y < 12 -> argb(37, 85, 212)
                x in 10..56 && y in 20..36 -> argb(20, 24, 34)
                else -> argb(248, 250, 252)
            }
        }
        // Slide 2: exact copy of Slide 1
        val slide1ExactCopy = slide1.copyOf()
        // Slide 3: minor JPEG re-encoding jitter (+2 luminance shift on every pixel)
        val slide1JitterCopy = IntArray(slide1.size) { idx ->
            val c = slide1[idx]
            val r = (((c ushr 16) and 0xFF) + 2).coerceIn(0, 255)
            val g = (((c ushr 8) and 0xFF) + 1).coerceIn(0, 255)
            val b = ((c and 0xFF) + 2).coerceIn(0, 255)
            argb(r, g, b)
        }
        // Slide 4: genuinely different slide (dark diagram on the right half + bottom bullets)
        val slideDistinct = renderSyntheticPixels(w, h) { x, y ->
            when {
                y < 12 -> argb(13, 148, 136)
                x in 70..118 && y in 18..62 -> argb(15, 23, 42)
                x in 12..54 && y in 48..62 -> argb(30, 41, 59)
                else -> argb(248, 250, 252)
            }
        }
        // Slide 5: visually identical to Slide 4, EXCEPT carries a distinct unique problemId -> MUST be kept!
        val slideQuizProtected = slideDistinct.copyOf()

        assertFalse("First slide must be kept", dedup.evaluateAndRecord(slide1, w, h))
        assertTrue("Exact duplicate must be skipped", dedup.evaluateAndRecord(slide1ExactCopy, w, h))
        assertTrue("Minor JPEG jitter duplicate must be skipped", dedup.evaluateAndRecord(slide1JitterCopy, w, h))
        assertFalse("Distinct slide must NEVER be falsely deduped", dedup.evaluateAndRecord(slideDistinct, w, h))
        assertFalse(
            "Slide with unique problemId must be protected",
            dedup.evaluateAndRecord(slideQuizProtected, w, h, problemId = "prob_quiz_01"),
        )
        assertEquals(2, dedup.skippedCount)
    }

    @Test
    fun zeroMarginPageGeometryAndFilenameSanitizerWorkCleanly() {
        val hd = PdfPageGeometry.computeZeroMarginPageSize(1920, 1080)
        assertEquals(1280, hd.widthPt)
        assertEquals(720, hd.heightPt)
        assertTrue(hd.isLandscape)

        val mid = PdfPageGeometry.computeZeroMarginPageSize(960, 540)
        assertEquals(960, mid.widthPt)
        assertEquals(540, mid.heightPt)

        val portrait = PdfPageGeometry.computeZeroMarginPageSize(1080, 1920)
        assertEquals(720, portrait.widthPt)
        assertEquals(1280, portrait.heightPt)
        assertFalse(portrait.isLandscape)

        assertEquals(2, PdfPageGeometry.computeDecodeSampleSize(3840, 2160, maxEdgePx = 2048))
        assertEquals(1, PdfPageGeometry.computeDecodeSampleSize(1920, 1080, maxEdgePx = 2048))

        val cleanName = PdfFileNameSanitizer.buildPdfFileName(
            courseName = "微积分 (A) / 2026春",
            deckTitle = "04: 极限*导数?.pdf",
        )
        assertTrue(cleanName.endsWith(".pdf"))
        assertFalse(cleanName.contains('/'))
        assertFalse(cleanName.contains(':'))
        assertFalse(cleanName.contains('*'))
        assertFalse(cleanName.contains('?'))
    }

    @Test
    fun concurrentSlideDownloaderEnforces5WayCapAndResumesFromDiskCache() = runTest {
        val server = MockWebServer()
        val inFlight = AtomicInteger(0)
        val peakInFlight = AtomicInteger(0)
        val requestCount = AtomicInteger(0)
        val flakedOnce = AtomicInteger(0)
        val pngPayload = buildMinimalPngBytes(payloadSize = 256)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestCount.incrementAndGet()
                val cur = inFlight.incrementAndGet()
                peakInFlight.accumulateAndGet(cur, Math::max)
                try {
                    Thread.sleep(35L)
                    // Inject 1 transient 500 on page 3 to verify automatic retry
                    if (request.path?.startsWith("/slides/3.png") == true && flakedOnce.getAndIncrement() == 0) {
                        return MockResponse().setResponseCode(500).setBody("transient")
                    }
                    return MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "image/png")
                        .setBody(Buffer().write(pngPayload))
                } finally {
                    inFlight.decrementAndGet()
                }
            }
        }
        server.start()
        try {
            val cache = SlideDiskCache(tempFolder.newFolder("dl_cache"))
            val downloader = ConcurrentSlideDownloader(
                okHttpClient = OkHttpClient(),
                diskCache = cache,
                maxConcurrency = 5,
            )
            val itemsRun1 = (1..12).map { p ->
                SlideDownloadItem(
                    pageIndex = p,
                    imageUrl = server.url("/slides/$p.png?token=run1_sig_$p").toString(),
                )
            }
            val map1 = downloader.downloadAll(itemsRun1)
            assertEquals(12, map1.size)
            assertTrue("All 12 slides must succeed (including retry)", map1.values.all { it.cachedFile != null })
            assertTrue("Peak concurrency must never exceed 5, was ${peakInFlight.get()}", peakInFlight.get() <= 5)
            assertTrue("Downloader must run concurrently (peak=${peakInFlight.get()})", peakInFlight.get() >= 2)

            val requestsAfterRun1 = requestCount.get()
            assertEquals(13, requestsAfterRun1) // 12 pages + 1 transient retry

            // Second run with refreshed CDN tokens -> 100% cache hit, 0 network requests!
            val itemsRun2 = (1..12).map { p ->
                SlideDownloadItem(
                    pageIndex = p,
                    imageUrl = server.url("/slides/$p.png?token=run2_refreshed_$p").toString(),
                )
            }
            val map2 = downloader.downloadAll(itemsRun2)
            assertEquals(12, map2.values.count { it.fromCache && it.cachedFile != null })
            assertEquals(
                "Resumed export must hit disk cache with ZERO network calls",
                requestsAfterRun1,
                requestCount.get(),
            )
        } finally {
            server.shutdown()
        }
    }

    private fun renderSyntheticPixels(w: Int, h: Int, colorAt: (x: Int, y: Int) -> Int): IntArray {
        val arr = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                arr[y * w + x] = colorAt(x, y)
            }
        }
        return arr
    }

    private fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun buildMinimalPngBytes(payloadSize: Int): ByteArray {
        val header = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D)
        return header + ByteArray(payloadSize.coerceAtLeast(32)) { (it % 251).toByte() }
    }
}
