package com.rainclass.pro.core.network.ws

import com.rainclass.pro.core.model.ProblemTiming
import com.rainclass.pro.core.network.debug.ProtocolLogStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

enum class WsConnectionState(val label: String) {
    DISCONNECTED("未连接"),
    CONNECTING("连接中"),
    CONNECTED("WS 在线"),
    RECONNECTING("重连中"),
    CLOSED_BY_LESSON_END("已下课"),
}

data class WsTimelineUnlock(
    val problemId: String,
    val presentationId: String = "",
    val slideIndex: Int? = null,
    val limitSeconds: Int = 60,
    val unlockedAtMs: Long? = null,
)

sealed interface RainWsMessage {
    data class HelloAck(
        val presentationId: String?,
        val slideIndex: Int?,
        val unlockedProblems: List<WsTimelineUnlock>,
        val unlockedProblemIds: Set<String>,
    ) : RainWsMessage

    data class FetchTimeline(
        val presentationId: String?,
        val slideIndex: Int?,
        val unlockedProblems: List<WsTimelineUnlock>,
        val unlockedProblemIds: Set<String>,
    ) : RainWsMessage

    data class ShowPresentation(
        val presentationId: String?,
        val slideIndex: Int?,
        val forceRefreshPresentation: Boolean = false,
    ) : RainWsMessage

    data class UnlockProblem(
        val problemId: String,
        val presentationId: String?,
        val slideIndex: Int?,
        val limitSeconds: Int,
        val unlockedAtMs: Long?,
        val inlineProblemObj: JsonObject? = null,
    ) : RainWsMessage

    data class ExtendTime(
        val problemId: String,
        val extraSeconds: Int,
        val newLimitSeconds: Int?,
    ) : RainWsMessage

    data class ProblemFinished(
        val problemId: String,
    ) : RainWsMessage

    data class LessonFinished(
        val lessonId: String?,
    ) : RainWsMessage

    data object Ping : RainWsMessage

    data class Unknown(
        val op: String,
    ) : RainWsMessage
}

object RainWsParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseFrame(rawText: String): RainWsMessage {
        val root = runCatching { json.parseToJsonElement(rawText) as? JsonObject }.getOrNull()
            ?: return RainWsMessage.Unknown("malformed")
        val op = root.wsStr("op")?.lowercase().orEmpty()
        return when (op) {
            "hello" -> parseTimelineLike(root, isHello = true)
            "fetchtimeline", "timeline" -> parseTimelineLike(root, isHello = false)
            "showpresentation", "slidenav", "showslide", "presentationupdated", "showfinished" -> {
                val slideObj = root.wsObj("slide")
                val pid = root.wsStr("presentation", "presentation_id", "presentationId", "pres")
                    ?: slideObj?.wsStr("pres", "presentation", "presentation_id")
                val slideIndex = root.wsInt("si", "sid", "slideIndex", "slide_index", "index")
                    ?: slideObj?.wsInt("si", "sid", "index", "slideIndex")
                RainWsMessage.ShowPresentation(
                    presentationId = pid,
                    slideIndex = slideIndex,
                    forceRefreshPresentation = op == "presentationupdated",
                )
            }
            "unlockproblem" -> {
                val probObj = root.wsObj("problem")
                val problemId = probObj?.wsStr("prob", "problemId", "problem_id", "id")
                    ?: root.wsStr("prob", "problemId", "problem_id", "id")
                    ?: ""
                val pid = probObj?.wsStr("pres", "presentation", "presentation_id", "presentationId")
                    ?: root.wsStr("pres", "presentation", "presentation_id", "presentationId")
                val slideIndex = probObj?.wsInt("sid", "si", "slideIndex", "slide_index", "index")
                    ?: root.wsInt("sid", "si", "slideIndex", "slide_index", "index")
                val limit = probObj?.wsInt("limit", "limitSeconds", "limit_seconds")
                    ?: root.wsInt("limit", "limitSeconds", "limit_seconds")
                    ?: 60
                val dt = ProblemTiming.normalizeTimestampMs(
                    probObj?.wsLong("dt", "unlockedAt", "create_time")
                        ?: root.wsLong("dt", "unlockedAt", "create_time"),
                )
                RainWsMessage.UnlockProblem(
                    problemId = problemId,
                    presentationId = pid,
                    slideIndex = slideIndex,
                    limitSeconds = limit,
                    unlockedAtMs = dt,
                    inlineProblemObj = probObj?.takeIf {
                        it.containsKey("body") || it.containsKey("Body") || it.containsKey("options") || it.containsKey("Options")
                    },
                )
            }
            "extendtime" -> {
                val probObj = root.wsObj("problem")
                val problemId = probObj?.wsStr("prob", "problemId", "problem_id", "id")
                    ?: root.wsStr("prob", "problemId", "problem_id", "id")
                    ?: ""
                val extra = probObj?.wsInt("extend", "extra", "extendSeconds", "limit")
                    ?: root.wsInt("extend", "extra", "extendSeconds", "delta")
                    ?: 0
                val newLimit = probObj?.wsInt("newLimit", "totalLimit", "limit")
                    ?: root.wsInt("newLimit", "totalLimit")
                RainWsMessage.ExtendTime(
                    problemId = problemId,
                    extraSeconds = extra,
                    newLimitSeconds = newLimit,
                )
            }
            "problemfinished", "finishproblem", "closeproblem" -> {
                val probObj = root.wsObj("problem")
                val problemId = probObj?.wsStr("prob", "problemId", "problem_id", "id")
                    ?: root.wsStr("prob", "problemId", "problem_id", "id")
                    ?: ""
                RainWsMessage.ProblemFinished(problemId = problemId)
            }
            "lessonfinished" -> {
                RainWsMessage.LessonFinished(
                    lessonId = root.wsStr("lessonid", "lessonId", "lesson_id"),
                )
            }
            "ping" -> RainWsMessage.Ping
            else -> RainWsMessage.Unknown(op.ifBlank { "unknown" })
        }
    }

    private fun parseTimelineLike(root: JsonObject, isHello: Boolean): RainWsMessage {
        var latestPid = root.wsStr("presentation", "presentation_id", "presentationId", "pres")
        var latestSlideIndex = root.wsInt("si", "sid", "slideIndex", "slide_index", "index")

        val unlockedIds = LinkedHashSet<String>()
        root.wsArr("unlockedproblem", "unlockedProblems", "unlocked_problems")?.forEach { elem ->
            when (elem) {
                is JsonPrimitive -> elem.content.takeIf { it.isNotBlank() }?.let { unlockedIds += it }
                is JsonObject -> elem.wsStr("prob", "problemId", "problem_id", "id")?.let { unlockedIds += it }
                else -> {}
            }
        }

        val timelineUnlocks = mutableListOf<WsTimelineUnlock>()
        root.wsArr("timeline")?.forEach { elem ->
            val item = elem as? JsonObject ?: return@forEach
            val itemType = item.wsStr("type")?.lowercase().orEmpty()
            val itemPid = item.wsStr("pres", "presentation", "presentation_id")
            if (!itemPid.isNullOrBlank()) latestPid = itemPid
            val itemSi = item.wsInt("si", "sid", "index", "slideIndex")
            if (itemType == "slide" || itemType == "presentation") {
                if (itemSi != null) latestSlideIndex = itemSi
            } else if (itemType == "problem") {
                val probId = item.wsStr("prob", "problemId", "problem_id", "id")
                if (!probId.isNullOrBlank()) {
                    unlockedIds += probId
                    timelineUnlocks += WsTimelineUnlock(
                        problemId = probId,
                        presentationId = itemPid ?: latestPid.orEmpty(),
                        slideIndex = itemSi,
                        limitSeconds = item.wsInt("limit", "limitSeconds") ?: 60,
                        unlockedAtMs = ProblemTiming.normalizeTimestampMs(item.wsLong("dt", "create_time")),
                    )
                }
            }
        }

        // Also inspect top-level `slide` object if present in `hello`
        root.wsObj("slide")?.let { s ->
            s.wsStr("pres", "presentation")?.let { latestPid = it }
            s.wsInt("si", "sid", "index")?.let { latestSlideIndex = it }
        }

        return if (isHello) {
            RainWsMessage.HelloAck(
                presentationId = latestPid,
                slideIndex = latestSlideIndex,
                unlockedProblems = timelineUnlocks,
                unlockedProblemIds = unlockedIds,
            )
        } else {
            RainWsMessage.FetchTimeline(
                presentationId = latestPid,
                slideIndex = latestSlideIndex,
                unlockedProblems = timelineUnlocks,
                unlockedProblemIds = unlockedIds,
            )
        }
    }
}

/**
 * Native OkHttp WebSocket client for Rain Classroom (`/wsapp/`) with:
 * - Automatic `op: hello` student handshake on open
 * - Exponential backoff auto-reconnect on weak-network / server drops
 * - Clean termination on `lessonfinished` or manual `disconnect()`
 * - Optional sanitized local protocol logging
 */
class RainWebSocketClient(
    private val okHttpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val urlProvider: () -> String,
    private val lessonId: String,
    private val userId: String,
    private val lessonToken: String,
    private val protocolLogStore: ProtocolLogStore? = null,
    private val reconnectDelaysMs: List<Long> = DEFAULT_RECONNECT_DELAYS_MS,
) {
    private val _state = MutableStateFlow(WsConnectionState.DISCONNECTED)
    val state: StateFlow<WsConnectionState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<RainWsMessage>(extraBufferCapacity = 64)
    val messages: SharedFlow<RainWsMessage> = _messages.asSharedFlow()

    private val _reconnectAttempt = MutableStateFlow(0)
    val reconnectAttempt: StateFlow<Int> = _reconnectAttempt.asStateFlow()

    private val closedManually = AtomicBoolean(false)
    private val msgIdCounter = AtomicInteger(1)
    private var activeSocket: WebSocket? = null
    private var reconnectJob: Job? = null

    fun connect() {
        closedManually.set(false)
        reconnectJob?.cancel()
        openSocket(isReconnect = false)
    }

    fun requestTimeline() {
        val payload = JsonObject(
            mapOf(
                "op" to JsonPrimitive("fetchtimeline"),
                "lessonid" to JsonPrimitive(lessonId),
                "msgid" to JsonPrimitive(msgIdCounter.getAndIncrement()),
            ),
        ).toString()
        sendRaw("fetchtimeline", payload)
    }

    fun disconnect(byLessonEnd: Boolean = false) {
        closedManually.set(true)
        reconnectJob?.cancel()
        reconnectJob = null
        val sock = activeSocket
        activeSocket = null
        sock?.close(1000, if (byLessonEnd) "lesson_finished" else "client_disconnect")
        _state.value = if (byLessonEnd) {
            WsConnectionState.CLOSED_BY_LESSON_END
        } else {
            WsConnectionState.DISCONNECTED
        }
    }

    private fun openSocket(isReconnect: Boolean) {
        if (closedManually.get()) return
        activeSocket?.cancel()
        _state.value = if (isReconnect) WsConnectionState.RECONNECTING else WsConnectionState.CONNECTING

        val url = urlProvider()
        val request = Request.Builder()
            .url(url)
            .header("xtbz", "ykt")
            .build()

        protocolLogStore?.record(
            direction = "STATE",
            tag = "ws_connect",
            summary = "Opening WS lessonId=$lessonId reconnect=$isReconnect attempt=${_reconnectAttempt.value}",
        )

        activeSocket = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (closedManually.get()) {
                        webSocket.close(1000, "closed_before_open")
                        return
                    }
                    _reconnectAttempt.value = 0
                    _state.value = WsConnectionState.CONNECTED
                    sendHelloHandshake(webSocket)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val parsed = RainWsParser.parseFrame(text)
                    protocolLogStore?.record(
                        direction = "WS_IN",
                        tag = parsed.tagName(),
                        summary = "lessonId=$lessonId frame=${parsed.tagName()}",
                        rawPayload = text,
                    )
                    if (parsed is RainWsMessage.Ping) {
                        sendRaw("pong", """{"op":"pong"}""")
                        return
                    }
                    if (parsed is RainWsMessage.LessonFinished) {
                        _messages.tryEmit(parsed)
                        disconnect(byLessonEnd = true)
                        return
                    }
                    _messages.tryEmit(parsed)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (activeSocket === webSocket) activeSocket = null
                    protocolLogStore?.record(
                        direction = "STATE",
                        tag = "ws_closed",
                        summary = "lessonId=$lessonId code=$code manual=${closedManually.get()}",
                    )
                    if (!closedManually.get()) {
                        scheduleReconnect()
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (activeSocket === webSocket) activeSocket = null
                    protocolLogStore?.record(
                        direction = "STATE",
                        tag = "ws_failure",
                        summary = "lessonId=$lessonId err=${t.javaClass.simpleName}:${t.message.orEmpty().take(80)}",
                    )
                    if (!closedManually.get()) {
                        scheduleReconnect()
                    }
                }
            },
        )
    }

    private fun sendHelloHandshake(webSocket: WebSocket) {
        val uidElem = userId.toLongOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(userId)
        val hello = JsonObject(
            mapOf(
                "op" to JsonPrimitive("hello"),
                "userid" to uidElem,
                "role" to JsonPrimitive("student"),
                "auth" to JsonPrimitive(lessonToken),
                "lessonid" to JsonPrimitive(lessonId),
            ),
        ).toString()
        protocolLogStore?.record(
            direction = "WS_OUT",
            tag = "hello",
            summary = "Sent student hello handshake lessonId=$lessonId",
            rawPayload = hello,
        )
        webSocket.send(hello)
    }

    private fun sendRaw(tag: String, payload: String) {
        val sock = activeSocket ?: return
        protocolLogStore?.record(
            direction = "WS_OUT",
            tag = tag,
            summary = "Sent $tag lessonId=$lessonId",
            rawPayload = payload,
        )
        sock.send(payload)
    }

    private fun scheduleReconnect() {
        if (closedManually.get()) return
        val attemptIdx = _reconnectAttempt.value
        val delayMs = reconnectDelaysMs.getOrElse(attemptIdx) { reconnectDelaysMs.lastOrNull() ?: 30_000L }
        _reconnectAttempt.value = attemptIdx + 1
        _state.value = WsConnectionState.RECONNECTING

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!closedManually.get()) {
                openSocket(isReconnect = true)
            }
        }
    }

    private fun RainWsMessage.tagName(): String = when (this) {
        is RainWsMessage.HelloAck -> "hello"
        is RainWsMessage.FetchTimeline -> "fetchtimeline"
        is RainWsMessage.ShowPresentation -> "showpresentation"
        is RainWsMessage.UnlockProblem -> "unlockproblem"
        is RainWsMessage.ExtendTime -> "extendtime"
        is RainWsMessage.ProblemFinished -> "problemfinished"
        is RainWsMessage.LessonFinished -> "lessonfinished"
        RainWsMessage.Ping -> "ping"
        is RainWsMessage.Unknown -> op
    }

    companion object {
        val DEFAULT_RECONNECT_DELAYS_MS = listOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L, 30_000L)
    }
}

private fun JsonObject.wsStr(vararg keys: String): String? {
    for (k in keys) {
        val elem = this[k] ?: continue
        if (elem is JsonNull) continue
        val prim = elem as? JsonPrimitive ?: continue
        val s = prim.content
        if (s.isNotBlank() && !s.equals("null", ignoreCase = true)) return s
    }
    return null
}

private fun JsonObject.wsInt(vararg keys: String): Int? =
    wsStr(*keys)?.toDoubleOrNull()?.toInt()

private fun JsonObject.wsLong(vararg keys: String): Long? =
    wsStr(*keys)?.toDoubleOrNull()?.toLong()

private fun JsonObject.wsObj(vararg keys: String): JsonObject? {
    for (k in keys) {
        val o = this[k] as? JsonObject
        if (o != null) return o
    }
    return null
}

private fun JsonObject.wsArr(vararg keys: String): JsonArray? {
    for (k in keys) {
        val a = this[k] as? JsonArray
        if (a != null) return a
    }
    return null
}
