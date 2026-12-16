package com.rainclass.pro.core.pdf

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

data class SlideDownloadItem(
    val pageIndex: Int,
    val imageUrl: String,
)

data class SlideDownloadResult(
    val pageIndex: Int,
    val imageUrl: String,
    val cachedFile: File?,
    val fromCache: Boolean,
    val errorMessage: String? = null,
)

data class SlideDownloadProgress(
    val completed: Int,
    val total: Int,
    val cacheHits: Int,
    val failed: Int,
)

/**
 * Bounded 5-way concurrent slide image downloader backed by [SlideDiskCache]:
 * - Cache hits bypass the network semaphore for instant resumability after cancellation
 * - Transient network / 5xx glitches get 1 short retry; cancellation aborts cleanly while
 *   keeping every completed page safely persisted on disk
 */
class ConcurrentSlideDownloader(
    private val okHttpClient: OkHttpClient,
    private val diskCache: SlideDiskCache,
    private val maxConcurrency: Int = DEFAULT_CONCURRENCY,
) {
    suspend fun downloadAll(
        items: List<SlideDownloadItem>,
        onProgress: (SlideDownloadProgress) -> Unit = {},
    ): Map<Int, SlideDownloadResult> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext emptyMap()

        val semaphore = Semaphore(maxConcurrency.coerceIn(1, 8))
        val completedCount = AtomicInteger(0)
        val cacheHitCount = AtomicInteger(0)
        val failedCount = AtomicInteger(0)
        val total = items.size

        val results = coroutineScope {
            items.map { item ->
                async {
                    ensureActive()
                    val cached = diskCache.get(item.imageUrl)
                    val res = if (cached != null) {
                        cacheHitCount.incrementAndGet()
                        SlideDownloadResult(
                            pageIndex = item.pageIndex,
                            imageUrl = item.imageUrl,
                            cachedFile = cached,
                            fromCache = true,
                        )
                    } else {
                        semaphore.withPermit {
                            ensureActive()
                            // Double-check cache in case another slide in this deck shares the exact URL
                            val rechecked = diskCache.get(item.imageUrl)
                            if (rechecked != null) {
                                cacheHitCount.incrementAndGet()
                                SlideDownloadResult(
                                    pageIndex = item.pageIndex,
                                    imageUrl = item.imageUrl,
                                    cachedFile = rechecked,
                                    fromCache = true,
                                )
                            } else {
                                fetchAndCache(item)
                            }
                        }
                    }

                    if (res.cachedFile == null) {
                        failedCount.incrementAndGet()
                    }
                    val done = completedCount.incrementAndGet()
                    onProgress(
                        SlideDownloadProgress(
                            completed = done,
                            total = total,
                            cacheHits = cacheHitCount.get(),
                            failed = failedCount.get(),
                        ),
                    )
                    res
                }
            }.awaitAll()
        }

        results.associateBy { it.pageIndex }
    }

    private suspend fun fetchAndCache(item: SlideDownloadItem): SlideDownloadResult {
        var lastError: String? = null
        for (attempt in 0..1) {
            if (attempt > 0) delay(350L)
            try {
                val request = Request.Builder()
                    .url(item.imageUrl)
                    .get()
                    .build()
                val bytes = okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "HTTP ${resp.code}"
                        null
                    } else {
                        resp.body?.bytes()
                    }
                }
                if (bytes != null) {
                    val saved = diskCache.put(item.imageUrl, bytes)
                    if (saved != null) {
                        return SlideDownloadResult(
                            pageIndex = item.pageIndex,
                            imageUrl = item.imageUrl,
                            cachedFile = saved,
                            fromCache = false,
                        )
                    } else {
                        lastError = "非有效图片内容"
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
            }
        }
        return SlideDownloadResult(
            pageIndex = item.pageIndex,
            imageUrl = item.imageUrl,
            cachedFile = null,
            fromCache = false,
            errorMessage = lastError ?: "下载失败",
        )
    }

    companion object {
        const val DEFAULT_CONCURRENCY = 5
    }
}
