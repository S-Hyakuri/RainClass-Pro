package com.rainclass.pro.core.network.debug

import com.rainclass.pro.core.model.ProtocolLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.concurrent.atomic.AtomicLong

/**
 * Local-only protocol structure sanitizer & ring-buffer log store.
 * Strips cookies, tokens, student/teacher names, and free-text payloads while keeping
 * exact JSON key names, `op` codes, numeric enums, and nesting skeletons for debugging
 * schema differences on real Changjiang Rain Classroom sessions.
 *
 * Strictly in-memory on device; NEVER transmitted over the network.
 */
object ProtocolSanitizer {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val sensitiveKeyFragments = listOf(
        "cookie",
        "session",
        "token",
        "auth",
        "csrf",
        "secret",
        "password",
        "passwd",
        "phone",
        "mobile",
        "email",
        "avatar",
        "headimg",
        "school_number",
        "student_id",
        "stu_no",
        "real_name",
        "nickname",
        "username",
        "user_name",
        "userid",
        "user_id",
        "uid",
        "identityid",
        "identity_id",
        "openid",
        "unionid",
    )

    private val safeEnumKeys = setOf(
        "op",
        "type",
        "problemtype",
        "problem_type",
        "role",
        "code",
        "errcode",
        "status",
        "index",
        "slideindex",
        "slide_index",
        "limit",
        "count",
        "width",
        "height",
        "score",
        "dt",
        "has_more",
        "source",
        "key",
        "success",
        "extend",
        "msgid",
    )

    fun sanitizeRawJson(raw: String, maxDepth: Int = 5): String {
        val parsed = runCatching { lenientJson.parseToJsonElement(raw) }.getOrNull()
            ?: return "<non-json len=${raw.length}>"
        return sanitizeElement(parsed, depth = 0, maxDepth = maxDepth).toString()
    }

    fun sanitizeElement(element: JsonElement, depth: Int = 0, maxDepth: Int = 5): JsonElement {
        if (depth >= maxDepth) return JsonPrimitive("<max-depth>")
        return when (element) {
            is JsonNull -> JsonNull
            is JsonPrimitive -> {
                if (element.isString) {
                    val s = element.content
                    if (s.length <= 24 && !s.contains("http", ignoreCase = true)) {
                        JsonPrimitive(s)
                    } else {
                        JsonPrimitive("<str:${s.length}>")
                    }
                } else {
                    element
                }
            }
            is JsonArray -> {
                val preview = element.take(2).map { sanitizeElement(it, depth + 1, maxDepth) }
                val suffix = if (element.size > 2) {
                    listOf(JsonPrimitive("...(+${element.size - 2} items)"))
                } else {
                    emptyList()
                }
                JsonArray(preview + suffix)
            }
            is JsonObject -> {
                val sanitized = LinkedHashMap<String, JsonElement>(element.size)
                element.forEach { (k, v) ->
                    val kl = k.lowercase()
                    sanitized[k] = when {
                        sensitiveKeyFragments.any { kl.contains(it) } -> JsonPrimitive("<REDACTED>")
                        kl in safeEnumKeys && v is JsonPrimitive -> v
                        v is JsonPrimitive && v.isString -> {
                            val len = v.content.length
                            if (kl.contains("id") && len <= 24) {
                                JsonPrimitive("<id:$len>")
                            } else if (kl.contains("url") || kl.contains("cover") || kl.contains("thumb")) {
                                JsonPrimitive("<url:$len>")
                            } else {
                                JsonPrimitive("<str:$len>")
                            }
                        }
                        else -> sanitizeElement(v, depth + 1, maxDepth)
                    }
                }
                JsonObject(sanitized)
            }
        }
    }
}

class ProtocolLogStore(
    private val maxEntries: Int = 150,
    initialEnabled: Boolean = false,
) {
    private val idGen = AtomicLong(1L)
    private val _enabled = MutableStateFlow(initialEnabled)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _entries = MutableStateFlow<List<ProtocolLogEntry>>(emptyList())
    val entries: StateFlow<List<ProtocolLogEntry>> = _entries.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
    }

    fun record(
        direction: String,
        tag: String,
        summary: String,
        rawPayload: String? = null,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        if (!_enabled.value) return
        val schema = rawPayload?.let { ProtocolSanitizer.sanitizeRawJson(it) } ?: ""
        val entry = ProtocolLogEntry(
            id = idGen.getAndIncrement(),
            timestampMs = timestampMs,
            direction = direction,
            tag = tag,
            summary = summary,
            sanitizedSchema = schema,
        )
        _entries.update { current ->
            (listOf(entry) + current).take(maxEntries)
        }
    }

    fun recordElement(
        direction: String,
        tag: String,
        summary: String,
        element: JsonElement?,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        if (!_enabled.value) return
        val schema = element?.let { ProtocolSanitizer.sanitizeElement(it).toString() } ?: ""
        val entry = ProtocolLogEntry(
            id = idGen.getAndIncrement(),
            timestampMs = timestampMs,
            direction = direction,
            tag = tag,
            summary = summary,
            sanitizedSchema = schema,
        )
        _entries.update { current ->
            (listOf(entry) + current).take(maxEntries)
        }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun exportAsPlainText(): String = buildString {
        appendLine("# RainClass Pro 脱敏协议调试日志（仅本地结构骨架，不含凭据与个人信息）")
        entries.value.reversed().forEach { e ->
            append("[${e.direction}] [${e.tag}] ${e.summary}")
            if (e.sanitizedSchema.isNotBlank()) {
                append(" | schema=${e.sanitizedSchema}")
            }
            appendLine()
        }
    }
}
