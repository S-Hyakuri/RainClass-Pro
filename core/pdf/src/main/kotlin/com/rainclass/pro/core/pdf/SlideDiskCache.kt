package com.rainclass.pro.core.pdf

import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicLong

data class SlideCacheStats(
    val fileCount: Int,
    val totalBytes: Long,
)

/**
 * Resumable, crash-safe local disk cache for slide images:
 * - Keys are token-stripped canonical URL SHA-256 digests so interrupted exports resume at 0ms
 * - Atomic `.tmp` -> final file moves ensure cancellation never leaves truncated/corrupt files
 * - Image magic-byte checks reject HTML login/403 error payloads before they ever enter the cache
 * - Bounded LRU pruning (default 512 MB) prevents unbounded storage growth across semesters
 */
class SlideDiskCache(
    private val cacheDir: File,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
) {
    private val ioLock = Any()

    init {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
    }

    fun get(url: String): File? {
        val id = SlideCacheKeyNormalizer.cacheFileId(url)
        if (id.isBlank()) return null
        val target = File(cacheDir, "$id.img")
        if (!target.exists() || !target.isFile || target.length() < MIN_IMAGE_BYTES) {
            return null
        }
        if (!hasValidImageHeader(target)) {
            runCatching { target.delete() }
            return null
        }
        runCatching { target.setLastModified(System.currentTimeMillis()) }
        return target
    }

    fun contains(url: String): Boolean = get(url) != null

    fun put(url: String, bytes: ByteArray): File? {
        if (bytes.size < MIN_IMAGE_BYTES || !isValidImageBytes(bytes)) {
            return null
        }
        val id = SlideCacheKeyNormalizer.cacheFileId(url)
        if (id.isBlank()) return null
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val target = File(cacheDir, "$id.img")
        val tmp = File(cacheDir, "$id.${tempSeq.incrementAndGet()}.${System.nanoTime()}.tmp")
        return try {
            tmp.writeBytes(bytes)
            synchronized(ioLock) {
                runCatching {
                    Files.move(
                        tmp.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                }.recoverCatching {
                    Files.move(
                        tmp.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                }.getOrThrow()
            }
            pruneIfNeeded()
            target
        } catch (_: Throwable) {
            runCatching { tmp.delete() }
            null
        }
    }

    fun stats(): SlideCacheStats {
        val files = cacheDir.listFiles { f -> f.isFile && f.name.endsWith(".img") }.orEmpty()
        return SlideCacheStats(
            fileCount = files.size,
            totalBytes = files.sumOf { it.length() },
        )
    }

    fun clearAll() {
        synchronized(ioLock) {
            cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    fun pruneIfNeeded() {
        synchronized(ioLock) {
            // Remove orphan temp files older than 5 minutes
            val staleCutoff = System.currentTimeMillis() - 5 * 60_000L
            cacheDir.listFiles { f -> f.isFile && f.name.endsWith(".tmp") && f.lastModified() < staleCutoff }
                ?.forEach { runCatching { it.delete() } }

            val files = cacheDir.listFiles { f -> f.isFile && f.name.endsWith(".img") }.orEmpty()
            var total = files.sumOf { it.length() }
            if (total <= maxBytes) return

            val targetLimit = (maxBytes * 0.85).toLong()
            val sorted = files.sortedBy { it.lastModified() }
            for (f in sorted) {
                if (total <= targetLimit) break
                val len = f.length()
                if (runCatching { f.delete() }.getOrDefault(false)) {
                    total -= len
                }
            }
        }
    }

    companion object {
        const val DEFAULT_MAX_BYTES = 512L * 1024L * 1024L // 512 MB
        private const val MIN_IMAGE_BYTES = 32
        private val tempSeq = AtomicLong(0L)

        fun isValidImageBytes(bytes: ByteArray): Boolean {
            if (bytes.size < 12) return false
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF

            // JPEG: FF D8 FF
            if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return true
            // PNG: 89 50 4E 47
            if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return true
            // GIF: 47 49 46 38
            if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38) return true
            // BMP: 42 4D
            if (b0 == 0x42 && b1 == 0x4D) return true
            // WebP: RIFF....WEBP
            if (b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
                bytes[8].toInt() == 0x57 && bytes[9].toInt() == 0x45 &&
                bytes[10].toInt() == 0x42 && bytes[11].toInt() == 0x50
            ) {
                return true
            }
            return false
        }

        private fun hasValidImageHeader(file: File): Boolean = runCatching {
            val header = ByteArray(12)
            FileInputStream(file).use { input ->
                val n = input.read(header)
                n >= 12 && isValidImageBytes(header)
            }
        }.getOrDefault(false)
    }
}
