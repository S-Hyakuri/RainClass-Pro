package com.rainclass.pro.core.pdf

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.MessageDigest

/**
 * Strips ephemeral CDN authentication / signature query parameters from Rain Classroom
 * slide image URLs (Aliyun OSS, Tencent COS, Qiniu, AWS S3, Yuketang signed gateways)
 * so interrupted or repeated PDF exports hit the local disk cache reliably even after
 * signed URLs expire and are re-issued.
 */
object SlideCacheKeyNormalizer {

    private val volatileParamNames = setOf(
        "token",
        "sign",
        "signature",
        "sig",
        "e",
        "exp",
        "expires",
        "expire",
        "t",
        "ts",
        "timestamp",
        "v",
        "_",
        "nonce",
        "auth_key",
        "ossaccesskeyid",
        "security-token",
        "x-oss-expires",
        "x-oss-signature",
        "x-oss-access-key-id",
        "x-oss-security-token",
        "x-oss-credential",
        "x-oss-date",
        "x-cos-security-token",
        "q-sign-algorithm",
        "q-ak",
        "q-sign-time",
        "q-key-time",
        "q-header-list",
        "q-url-param-list",
        "q-signature",
        "x-amz-algorithm",
        "x-amz-credential",
        "x-amz-date",
        "x-amz-expires",
        "x-amz-signedheaders",
        "x-amz-signature",
        "x-amz-security-token",
    )

    fun canonicalKey(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
        val keptParams = mutableListOf<Pair<String, String>>()
        for (i in 0 until parsed.querySize) {
            val name = parsed.queryParameterName(i)
            val lower = name.lowercase()
            if (lower in volatileParamNames ||
                lower.startsWith("x-oss-") ||
                lower.startsWith("x-amz-") ||
                lower.startsWith("q-sign")
            ) {
                continue
            }
            keptParams += name to parsed.queryParameterValue(i).orEmpty()
        }
        val builder = parsed.newBuilder().query(null).fragment(null)
        keptParams
            .sortedWith(compareBy<Pair<String, String>> { it.first }.thenBy { it.second })
            .forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    fun cacheFileId(rawUrl: String): String = sha256Hex(canonicalKey(rawUrl).toByteArray(Charsets.UTF_8))

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val out = CharArray(digest.size * 2)
        val hex = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            out[i * 2] = hex[v ushr 4]
            out[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(out)
    }
}
