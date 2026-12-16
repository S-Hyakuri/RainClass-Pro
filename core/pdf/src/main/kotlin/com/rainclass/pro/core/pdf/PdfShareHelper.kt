package com.rainclass.pro.core.pdf

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.util.Locale

/**
 * Clean Android system integration for exported PDFs (system Share Sheet + PDF Viewer + URI check).
 */
object PdfShareHelper {

    fun sharePdf(
        context: Context,
        uriString: String,
        fileName: String,
    ): Result<Unit> = runCatching {
        val uri = parseAndVerify(context, uriString)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName.ifBlank { "RainClass Pro 课件 PDF" })
            clipData = ClipData.newRawUri(fileName.ifBlank { "courseware.pdf" }, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "分享课件 PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun openPdf(
        context: Context,
        uriString: String,
    ): Result<Unit> = runCatching {
        val uri = parseAndVerify(context, uriString)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(viewIntent, "打开课件 PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun isUriReadable(context: Context, uriString: String): Boolean {
        if (uriString.isBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path ?: return false
                val file = File(path)
                return file.exists() && file.isFile && file.length() > 0L
            }

            // On Android 10+ MediaStore content URIs, files deleted via system Files app may either
            // disappear from the MediaStore row or be soft-deleted into Trash (`IS_TRASHED = 1`).
            if (uri.scheme.equals("content", ignoreCase = true) && uri.authority == MediaStore.AUTHORITY) {
                val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    arrayOf(
                        MediaStore.MediaColumns.SIZE,
                        MediaStore.MediaColumns.IS_TRASHED,
                        MediaStore.MediaColumns.IS_PENDING,
                    )
                } else {
                    arrayOf(MediaStore.MediaColumns.SIZE)
                }
                val metaValid = context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use false
                    val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 1L
                    if (size <= 0L) return@use false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val trashedIdx = cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                        if (trashedIdx >= 0 && cursor.getInt(trashedIdx) != 0) return@use false
                        val pendingIdx = cursor.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)
                        if (pendingIdx >= 0 && cursor.getInt(pendingIdx) != 0) return@use false
                    }
                    true
                } ?: false
                if (!metaValid) return false
            }

            // Verify the underlying backing file descriptor actually opens and has readable bytes
            val fdValid = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                val len = afd.length
                val statLen = afd.parcelFileDescriptor?.statSize ?: -1L
                when {
                    len > 0L -> true
                    statLen > 0L -> true
                    len == 0L || statLen == 0L -> false
                    else -> {
                        // Unknown length stream: try reading 1 byte
                        afd.createInputStream().use { ins -> ins.read() >= 0 }
                    }
                }
            } ?: false
            fdValid
        }.getOrDefault(false)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun parseAndVerify(context: Context, uriString: String): Uri {
        require(uriString.isNotBlank()) { "尚未找到已导出的 PDF 文件，请重新导出" }
        val uri = Uri.parse(uriString)
        if (!isUriReadable(context, uriString)) {
            throw IllegalStateException("本地 PDF 文件已被移除或不可访问，请重新导出")
        }
        return uri
    }
}
