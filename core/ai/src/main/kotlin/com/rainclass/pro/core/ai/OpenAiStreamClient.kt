package com.rainclass.pro.core.ai

import com.rainclass.pro.core.model.AiModelCapabilityMeta
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiProviderPreset
import com.rainclass.pro.core.model.AiReasoningCapabilities
import com.rainclass.pro.core.model.AiReasoningEffort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Cooperative + forceful cancellation token shared across a single AI generation turn.
 * Revokes stream progress immediately and aborts both waiting-for-headers (`call.execute()`)
 * and blocking SSE reads (`source.readUtf8Line()`) without waiting for upstream EOF.
 */
class StreamCancelSignal {
    private val cancelled = AtomicBoolean(false)
    private val activeCall = AtomicReference<Call?>(null)
    private val activeStream = AtomicReference<Closeable?>(null)

    val isCancelled: Boolean
        get() = cancelled.get()

    fun bindCall(call: Call) {
        activeCall.set(call)
        if (cancelled.get()) {
            runCatching { call.cancel() }
        }
    }

    fun bindStream(closeable: Closeable?) {
        activeStream.set(closeable)
        if (cancelled.get() && closeable != null) {
            runCatching { closeable.close() }
        }
    }

    fun cancel() {
        cancelled.set(true)
        runCatching { activeCall.getAndSet(null)?.cancel() }
        runCatching { activeStream.getAndSet(null)?.close() }
    }

    fun clearBindings() {
        activeCall.set(null)
        activeStream.set(null)
    }
}

data class LlmImageInput(
    val dataUrl: String,
    val label: String = "",
    val sizeBytes: Int = 0,
)

data class LlmMessageInput(
    val role: String, // "system", "user", "assistant"
    val text: String,
    val images: List<LlmImageInput> = emptyList(),
)

data class ToolCallCapture(
    val id: String,
    val name: String,
    val argumentsJson: String,
)

data class StreamProgress(
    val content: String,
    val thinking: String,
    val thinkingDurationSec: Float?,
)

sealed interface LlmStreamOutcome {
    data class Success(
        val content: String,
        val thinking: String,
        val thinkingDurationSec: Float?,
        val toolCalls: List<ToolCallCapture>,
        val finishReason: String? = null,
    ) : LlmStreamOutcome

    data class HttpError(
        val code: Int,
        val message: String,
        val rawBody: String = "",
    ) : LlmStreamOutcome

    data class TimeoutError(
        val stage: TimeoutStage,
        val message: String,
    ) : LlmStreamOutcome

    data class NetworkError(
        val message: String,
    ) : LlmStreamOutcome
}

enum class TimeoutStage {
    FIRST_TOKEN,
    IDLE_CHUNK,
}

data class ConnectivityTestResult(
    val ok: Boolean,
    val latencyMs: Long,
    val message: String,
    val replyPreview: String = "",
)

data class AvailableModelsResult(
    val ok: Boolean,
    val models: List<String>,
    val message: String,
    val modelCapabilities: Map<String, AiModelCapabilityMeta> = emptyMap(),
)

/**
 * Pure-Kotlin OpenAI-compatible true SSE streaming client:
 * - Zero third-party proxy, direct device -> user's endpoint
 * - Two-stage streaming timeout: first-token (default 30s) + post-token idle chunk (default 15s)
 * - Native `reasoning_content` / `reasoning` + inline `<think>...</think>` splitting with timing
 * - Indexed `delta.tool_calls` assembly for Answer Engine V2
 * - Strict no-retry on HTTP 4xx/5xx or user cancellation (prevents duplicate billing)
 */
class OpenAiStreamClient(
    private val okHttpClient: OkHttpClient = defaultOkHttpClient(),
    private val firstTokenTimeoutMs: Long = DEFAULT_FIRST_TOKEN_TIMEOUT_MS,
    private val idleChunkTimeoutMs: Long = DEFAULT_IDLE_CHUNK_TIMEOUT_MS,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun streamChat(
        profile: AiProfile,
        apiKey: String,
        messages: List<LlmMessageInput>,
        tools: JsonArray? = null,
        toolChoice: JsonElement? = null,
        includeReasoningEffort: Boolean = true,
        cancelSignal: StreamCancelSignal? = null,
        onProgress: (StreamProgress) -> Unit = {},
    ): LlmStreamOutcome {
        if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
            throw CancellationException("AI stream cancelled before start")
        }
        val primary = executeStreamChatOnce(
            profile = profile,
            apiKey = apiKey,
            messages = messages,
            tools = tools,
            toolChoice = toolChoice,
            includeReasoningEffort = includeReasoningEffort,
            reasoningEffortOverride = null,
            cancelSignal = cancelSignal,
            onProgress = onProgress,
        )
        if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
            throw CancellationException("AI stream cancelled")
        }
        // If an endpoint rejects `xhigh`/`max` value or rejects `reasoning_effort` / `thinking` with 400/422:
        // 1) First downgrade `xhigh` / `max` -> `high` if the error indicates unsupported enum value;
        // 2) Otherwise transparently retry ONCE without the reasoning effort parameter.
        if (includeReasoningEffort &&
            profile.reasoningEffort != AiReasoningEffort.AUTO &&
            primary is LlmStreamOutcome.HttpError &&
            isReasoningParamRejected(primary)
        ) {
            if (profile.reasoningEffort == AiReasoningEffort.XHIGH || profile.reasoningEffort == AiReasoningEffort.MAX) {
                if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
                    throw CancellationException("AI stream cancelled before downgrade retry")
                }
                val downgraded = executeStreamChatOnce(
                    profile = profile,
                    apiKey = apiKey,
                    messages = messages,
                    tools = tools,
                    toolChoice = toolChoice,
                    includeReasoningEffort = true,
                    reasoningEffortOverride = AiReasoningEffort.HIGH,
                    cancelSignal = cancelSignal,
                    onProgress = onProgress,
                )
                if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
                    throw CancellationException("AI stream cancelled")
                }
                if (downgraded !is LlmStreamOutcome.HttpError || !isReasoningParamRejected(downgraded)) {
                    return downgraded
                }
            }
            if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
                throw CancellationException("AI stream cancelled before reasoning-free retry")
            }
            return executeStreamChatOnce(
                profile = profile,
                apiKey = apiKey,
                messages = messages,
                tools = tools,
                toolChoice = toolChoice,
                includeReasoningEffort = false,
                reasoningEffortOverride = null,
                cancelSignal = cancelSignal,
                onProgress = onProgress,
            )
        }
        return primary
    }

    private fun isReasoningParamRejected(err: LlmStreamOutcome.HttpError): Boolean {
        if (err.code != 400 && err.code != 422) return false
        val combined = "${err.message} ${err.rawBody}".lowercase()
        return combined.contains("reasoning") ||
            combined.contains("thinking") ||
            combined.contains("effort") ||
            combined.contains("xhigh") ||
            combined.contains("invalid value") ||
            combined.contains("unrecognized") ||
            combined.contains("unknown parameter")
    }

    private suspend fun executeStreamChatOnce(
        profile: AiProfile,
        apiKey: String,
        messages: List<LlmMessageInput>,
        tools: JsonArray? = null,
        toolChoice: JsonElement? = null,
        includeReasoningEffort: Boolean = true,
        reasoningEffortOverride: AiReasoningEffort? = null,
        cancelSignal: StreamCancelSignal? = null,
        onProgress: (StreamProgress) -> Unit = {},
    ): LlmStreamOutcome = withContext(Dispatchers.IO) {
        if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
            throw CancellationException("AI stream cancelled")
        }
        val endpoint = OpenAiEndpointNormalizer.chatCompletionsUrl(profile.baseUrl)
        if (endpoint.isBlank()) {
            return@withContext LlmStreamOutcome.NetworkError("请先在设置中填写有效的 AI Base URL")
        }
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext LlmStreamOutcome.HttpError(401, "未配置 API Key，请前往设置中录入并加密保存")
        }

        val effectiveModel = profile.effectiveModel
        if (effectiveModel.isBlank()) {
            return@withContext LlmStreamOutcome.HttpError(400, "尚未选择或填写模型 ID，请先在设置中配置模型")
        }

        val payloadMap = LinkedHashMap<String, JsonElement>().apply {
            put("model", JsonPrimitive(effectiveModel))
            put("stream", JsonPrimitive(true))
            put("messages", buildMessagesJson(messages, supportsVision = profile.supportsVision))
            // Omit `max_tokens` when 0 or legacy default 4096 so deep reasoning models
            // (DeepSeek-R1 / Gemini Thinking / GPT-5 / Claude) never run out of budget mid-thinking!
            if (profile.maxTokens > 0 && profile.maxTokens != 4096) {
                put("max_tokens", JsonPrimitive(profile.maxTokens))
            }
            // Reasoning models like deepseek-reasoner / o1 / o3 sometimes reject temperature
            val lowerModel = effectiveModel.lowercase()
            val isReasoningOnlyModel = lowerModel.contains("reasoner") ||
                lowerModel.startsWith("o1") ||
                lowerModel.startsWith("o3") ||
                lowerModel.startsWith("o4")
            if (!isReasoningOnlyModel) {
                put("temperature", JsonPrimitive(profile.temperature.toDouble()))
            }
            val reasoningSpec = AiReasoningCapabilities.forChat(
                baseUrl = profile.baseUrl,
                model = effectiveModel,
                providerId = profile.providerId,
                capabilityMeta = profile.capabilityMetaFor(effectiveModel),
            )
            val requestedEffort = reasoningEffortOverride ?: profile.reasoningEffort
            val effectiveEffort = reasoningSpec.resolveEffort(requestedEffort)
            if (includeReasoningEffort && reasoningSpec.isAdjustable && effectiveEffort != AiReasoningEffort.AUTO) {
                applyReasoningEffortParams(this, profile, effectiveEffort)
            }
            if (tools != null && tools.isNotEmpty()) {
                put("tools", tools)
                if (toolChoice != null) {
                    put("tool_choice", toolChoice)
                }
            }
        }

        val requestBody = JsonObject(payloadMap).toString()
            .toRequestBody("application/json; charset=UTF-8".toMediaType())

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $cleanKey")
            .header("Accept", "text/event-stream, application/json")
            .header("Content-Type", "application/json")
            .post(requestBody)
            .build()

        val call = okHttpClient.newCall(request)
        val startedAtMs = nowProvider()
        val lastActivityMs = AtomicLong(startedAtMs)
        val receivedFirstChunk = AtomicBoolean(false)
        val timedOutStage = AtomicReference<TimeoutStage?>(null)
        val cancelledByCaller = AtomicBoolean(false)
        val activeResponseStream = AtomicReference<Closeable?>(null)

        fun isUserCancelled(): Boolean =
            cancelledByCaller.get() || cancelSignal?.isCancelled == true

        fun abortTransport() {
            runCatching { call.cancel() }
            runCatching { activeResponseStream.getAndSet(null)?.close() }
        }

        cancelSignal?.bindCall(call)

        // Ensure parent coroutine cancellation immediately aborts waiting-for-headers AND blocking reads
        val callerJob = currentCoroutineContext()[Job]
        val cancelHandle = callerJob?.invokeOnCompletion { cause ->
            if (cause != null) {
                cancelledByCaller.set(true)
                abortTransport()
            }
        }
        if (isUserCancelled() || !currentCoroutineContext().isActive) {
            cancelledByCaller.set(true)
            abortTransport()
            cancelHandle?.dispose()
            cancelSignal?.clearBindings()
            throw CancellationException("AI stream cancelled")
        }

        try {
            coroutineScope {
                val watchdogJob = launch {
                    val pollStep = minOf(200L, (minOf(firstTokenTimeoutMs, idleChunkTimeoutMs) / 4L).coerceAtLeast(20L))
                    while (isActive) {
                        delay(pollStep)
                        if (isUserCancelled()) {
                            abortTransport()
                            break
                        }
                        val now = nowProvider()
                        if (!receivedFirstChunk.get()) {
                            if (now - startedAtMs >= firstTokenTimeoutMs) {
                                timedOutStage.compareAndSet(null, TimeoutStage.FIRST_TOKEN)
                                abortTransport()
                                break
                            }
                        } else {
                            if (now - lastActivityMs.get() >= idleChunkTimeoutMs) {
                                timedOutStage.compareAndSet(null, TimeoutStage.IDLE_CHUNK)
                                abortTransport()
                                break
                            }
                        }
                    }
                }

                try {
                    call.execute().use { response ->
                        if (isUserCancelled() || !currentCoroutineContext().isActive) {
                            throw CancellationException("AI stream cancelled")
                        }
                        lastActivityMs.set(nowProvider())
                        val statusCode = response.code
                        val body = response.body
                        if (!response.isSuccessful || body == null) {
                            val errText = runCatching { body?.string().orEmpty() }.getOrDefault("")
                            if (isUserCancelled() || !currentCoroutineContext().isActive) {
                                throw CancellationException("AI stream cancelled")
                            }
                            return@coroutineScope LlmStreamOutcome.HttpError(
                                code = statusCode,
                                message = extractUpstreamErrorMessage(statusCode, errText),
                                rawBody = errText,
                            )
                        }

                        val contentType = response.header("Content-Type").orEmpty().lowercase()
                        if (contentType.contains("application/json") && !contentType.contains("event-stream")) {
                            receivedFirstChunk.set(true)
                            activeResponseStream.set(body)
                            cancelSignal?.bindStream(body)
                            val raw = body.string()
                            if (isUserCancelled() || !currentCoroutineContext().isActive) {
                                throw CancellationException("AI stream cancelled")
                            }
                            return@coroutineScope parseNonStreamingResponse(raw) { progress ->
                                if (!isUserCancelled()) onProgress(progress)
                            }
                        }

                        val contentAcc = StringBuilder()
                        val thinkingAcc = StringBuilder()
                        val thinkSplitter = InlineThinkSplitter()
                        val toolBuffers = LinkedHashMap<Int, MutableToolCallBuffer>()
                        var thinkingStartMs: Long? = null
                        var thinkingDurationSec: Float? = null
                        var finishReason: String? = null
                        var lastEmitMs = 0L

                        fun maybeEmit(force: Boolean = false) {
                            if (isUserCancelled()) return
                            val now = nowProvider()
                            if (force || now - lastEmitMs >= 24L) {
                                lastEmitMs = now
                                onProgress(
                                    StreamProgress(
                                        content = contentAcc.toString(),
                                        thinking = thinkingAcc.toString(),
                                        thinkingDurationSec = thinkingDurationSec,
                                    ),
                                )
                            }
                        }

                        val source = body.source()
                        activeResponseStream.set(source)
                        cancelSignal?.bindStream(source)
                        while (true) {
                            if (isUserCancelled() || !currentCoroutineContext().isActive) {
                                throw CancellationException("AI stream cancelled")
                            }
                            val line = source.readUtf8Line() ?: break
                            if (isUserCancelled() || !currentCoroutineContext().isActive) {
                                throw CancellationException("AI stream cancelled")
                            }
                            val now = nowProvider()
                            lastActivityMs.set(now)

                            val trimmed = line.trim()
                            if (trimmed.isEmpty() || trimmed.startsWith(":")) continue

                            val dataStr = when {
                                trimmed.startsWith("data:", ignoreCase = true) -> trimmed.substring(5).trim()
                                trimmed.startsWith("{") -> trimmed // some gateways omit `data:` prefix
                                else -> continue
                            }
                            if (dataStr == "[DONE]") break

                            val chunkObj = runCatching { json.parseToJsonElement(dataStr) as? JsonObject }.getOrNull()
                                ?: continue
                            receivedFirstChunk.set(true)

                            // Check for inline error JSON inside SSE stream
                            val inlineErr = chunkObj.obj("error")
                            if (inlineErr != null) {
                                val msg = inlineErr.str("message") ?: "上游流式返回错误"
                                return@coroutineScope LlmStreamOutcome.HttpError(
                                    code = inlineErr.intVal("code") ?: 500,
                                    message = msg,
                                    rawBody = dataStr,
                                )
                            }

                            val choice = chunkObj.arr("choices")?.firstOrNull() as? JsonObject ?: continue
                            choice.str("finish_reason")?.let { finishReason = it }
                            val delta = choice.obj("delta") ?: choice.obj("message") ?: continue

                            // 1. Native reasoning_content / reasoning / thought field (DeepSeek-R1, Qwen, Ark, OpenRouter, Gemini relays)
                            val reasoningChunk = delta.str("reasoning_content", "reasoning", "thought")
                            if (!reasoningChunk.isNullOrEmpty()) {
                                if (thinkingStartMs == null) thinkingStartMs = now
                                thinkingAcc.append(reasoningChunk)
                                maybeEmit()
                            }

                            // 2. Content text (supports both string and OpenAI/Anthropic array-of-parts delta; splits inline <think>)
                            val textChunk = delta.extractContentText()
                            if (!textChunk.isNullOrEmpty()) {
                                val split = thinkSplitter.feed(textChunk)
                                if (split.thinkingPart.isNotEmpty()) {
                                    if (thinkingStartMs == null) thinkingStartMs = now
                                    thinkingAcc.append(split.thinkingPart)
                                }
                                if (split.contentPart.isNotEmpty()) {
                                    if (thinkingStartMs != null && thinkingDurationSec == null) {
                                        thinkingDurationSec = ((now - thinkingStartMs) / 1000f).coerceAtLeast(0.1f)
                                    }
                                    contentAcc.append(split.contentPart)
                                }
                                maybeEmit()
                            }

                            // 3. Streamed tool_calls accumulation
                            delta.arr("tool_calls")?.forEachIndexed { fallbackIdx, elem ->
                                val tc = elem as? JsonObject ?: return@forEachIndexed
                                val idx = tc.intVal("index") ?: fallbackIdx
                                val buf = toolBuffers.getOrPut(idx) { MutableToolCallBuffer() }
                                tc.str("id")?.let { if (it.isNotBlank()) buf.id = it }
                                val fn = tc.obj("function")
                                fn?.str("name")?.let { if (it.isNotBlank()) buf.name.append(it) }
                                fn?.str("arguments")?.let { buf.arguments.append(it) }
                            }
                        }

                        if (isUserCancelled() || !currentCoroutineContext().isActive) {
                            throw CancellationException("AI stream cancelled")
                        }

                        // Flush remaining inline think buffer
                        val tail = thinkSplitter.flush()
                        if (tail.thinkingPart.isNotEmpty()) thinkingAcc.append(tail.thinkingPart)
                        if (tail.contentPart.isNotEmpty()) contentAcc.append(tail.contentPart)
                        if (thinkingStartMs != null && thinkingDurationSec == null) {
                            thinkingDurationSec = ((nowProvider() - thinkingStartMs) / 1000f).coerceAtLeast(0.1f)
                        }
                        maybeEmit(force = true)

                        LlmStreamOutcome.Success(
                            content = contentAcc.toString().trim(),
                            thinking = thinkingAcc.toString().trim(),
                            thinkingDurationSec = thinkingDurationSec,
                            toolCalls = toolBuffers.entries
                                .sortedBy { it.key }
                                .map { (_, b) ->
                                    ToolCallCapture(
                                        id = b.id.ifBlank { "call_${toolBuffers.size}" },
                                        name = b.name.toString().trim(),
                                        argumentsJson = b.arguments.toString().trim(),
                                    )
                                }
                                .filter { it.name.isNotBlank() || it.argumentsJson.isNotBlank() },
                            finishReason = finishReason,
                        )
                    }
                } finally {
                    watchdogJob.cancel()
                }
            }
        } catch (ce: CancellationException) {
            abortTransport()
            throw ce
        } catch (ioe: IOException) {
            if (isUserCancelled() || !currentCoroutineContext().isActive) {
                abortTransport()
                throw CancellationException("AI stream cancelled", ioe)
            }
            when (timedOutStage.get()) {
                TimeoutStage.FIRST_TOKEN -> LlmStreamOutcome.TimeoutError(
                    stage = TimeoutStage.FIRST_TOKEN,
                    message = "等待模型首字输出超时（>${firstTokenTimeoutMs / 1000}s），请检查网络或模型负载",
                )
                TimeoutStage.IDLE_CHUNK -> LlmStreamOutcome.TimeoutError(
                    stage = TimeoutStage.IDLE_CHUNK,
                    message = "流式输出中途停滞超时（>${idleChunkTimeoutMs / 1000}s），已安全断开防止卡死",
                )
                null -> LlmStreamOutcome.NetworkError(
                    message = "网络连接失败：${ioe.message ?: "请检查 Base URL 或网络状态"}",
                )
            }
        } catch (e: Exception) {
            if (isUserCancelled() || !currentCoroutineContext().isActive) {
                abortTransport()
                throw CancellationException("AI stream cancelled", e)
            }
            LlmStreamOutcome.NetworkError("请求异常：${e.message ?: e.javaClass.simpleName}")
        } finally {
            activeResponseStream.set(null)
            cancelHandle?.dispose()
            cancelSignal?.clearBindings()
        }
    }

    /**
     * Queries `GET /models` on any OpenAI-compatible endpoint (DeepSeek, DashScope, Volcengine,
     * Moonshot, OpenAI, Google Gemini OpenAI compat, OpenRouter, OneAPI/NewAPI) and returns
     * deduplicated chat/reasoning model IDs for 1-tap multi-model profile setup.
     */
    suspend fun fetchAvailableModels(
        baseUrl: String,
        apiKey: String,
    ): AvailableModelsResult = withContext(Dispatchers.IO) {
        val endpoint = OpenAiEndpointNormalizer.modelsUrl(baseUrl)
        if (endpoint.isBlank()) {
            return@withContext AvailableModelsResult(false, emptyList(), "请先填写有效的 Base URL")
        }
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext AvailableModelsResult(false, emptyList(), "请先填写 API Key 再自动获取模型")
        }
        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $cleanKey")
            .header("Accept", "application/json")
            .get()
            .build()

        try {
            okHttpClient.newCall(req).execute().use { resp ->
                val raw = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                if (!resp.isSuccessful) {
                    return@withContext AvailableModelsResult(
                        ok = false,
                        models = emptyList(),
                        message = extractUpstreamErrorMessage(resp.code, raw),
                    )
                }
                val root = runCatching { json.parseToJsonElement(raw) }.getOrNull()
                    ?: return@withContext AvailableModelsResult(false, emptyList(), "无法解析模型列表 JSON")

                val (ids, capabilities) = extractModelsAndCapabilitiesFromResponse(root)
                if (ids.isEmpty()) {
                    return@withContext AvailableModelsResult(
                        ok = false,
                        models = emptyList(),
                        message = "该接口返回成功但未包含可用模型列表，可手动添加 Model ID",
                    )
                }
                AvailableModelsResult(
                    ok = true,
                    models = ids,
                    message = "已自动获取 ${ids.size} 个可用模型",
                    modelCapabilities = capabilities,
                )
            }
        } catch (e: Exception) {
            AvailableModelsResult(
                ok = false,
                models = emptyList(),
                message = "获取模型列表失败：${e.message ?: "请检查网络或 Base URL"}",
            )
        }
    }

    internal fun extractModelsAndCapabilitiesFromResponse(
        root: JsonElement,
    ): Pair<List<String>, Map<String, AiModelCapabilityMeta>> {
        val rawIds = LinkedHashSet<String>()
        val capabilities = LinkedHashMap<String, AiModelCapabilityMeta>()

        fun parseEffortLevelToken(raw: String): AiReasoningEffort? = when (raw.trim().lowercase()) {
            "none", "off", "disabled", "false", "0" -> AiReasoningEffort.OFF
            "auto", "default" -> AiReasoningEffort.AUTO
            "minimal", "low" -> AiReasoningEffort.LOW
            "medium", "med", "moderate", "normal" -> AiReasoningEffort.MEDIUM
            "high" -> AiReasoningEffort.HIGH
            "xhigh", "extra_high", "very_high" -> AiReasoningEffort.XHIGH
            "max", "maximum", "unlimited" -> AiReasoningEffort.MAX
            else -> null
        }

        fun parseCapabilityMeta(obj: JsonObject): AiModelCapabilityMeta? {
            val sources = listOfNotNull(obj, obj.obj("capabilities"), obj.obj("capability"),
                obj.obj("features"), obj.obj("parameters"), obj.obj("supported_parameters"))
            val capsObj = sources.getOrNull(1)
            val effortKeys = setOf("reasoning", "thinking", "reasoning_effort", "reasoningEffort")
            val details = sources.flatMap { source -> effortKeys.mapNotNull { source.obj(it) } }
            val supportedParams = sources.flatMap { source ->
                source.arr("supported_parameters", "supportedParameters", "capabilities")?.mapNotNull {
                    (it as? JsonPrimitive)?.content?.trim()?.lowercase()
                }.orEmpty()
            }
            val rawLevels = LinkedHashSet<AiReasoningEffort>()
            fun collectLevels(element: JsonElement?) {
                when (element) {
                    is JsonArray -> element.forEach(::collectLevels)
                    is JsonPrimitive -> element.content.split(',', '|').forEach {
                        parseEffortLevelToken(it)?.let(rawLevels::add)
                    }
                    is JsonObject -> {
                        element.str("value", "id", "name", "effort", "level")?.let {
                            parseEffortLevelToken(it)?.let(rawLevels::add)
                        }
                        listOf("enum", "values", "options", "levels", "efforts", "supported_levels",
                            "supported_efforts", "effort", "reasoning_effort").forEach { key ->
                            collectLevels(element[key])
                        }
                    }
                    else -> Unit
                }
            }
            for (source in sources) {
                for (key in listOf("reasoning_efforts", "reasoningEfforts", "reasoning_effort_levels",
                    "reasoningEffortLevels", "supported_reasoning_efforts", "supportedReasoningEfforts",
                    "supported_reasoning_levels", "supported_reasoning_effort", "thinking_levels", "thinkingLevels",
                    "reasoning_levels", "reasoning_effort", "reasoningEffort", "thinking", "reasoning")) {
                    val field = source[key]
                    if (field is JsonArray || field is JsonObject || key.endsWith("s")) collectLevels(field)
                }
            }

            fun JsonObject.boolField(vararg keys: String): Boolean? {
                for (k in keys) {
                    val prim = this[k] as? JsonPrimitive ?: continue
                    val raw = prim.content.trim().lowercase()
                    if (raw == "true" || raw == "1") return true
                    if (raw == "false" || raw == "0") return false
                }
                return null
            }

            // A partial parameter list or a disabled default is not a declaration of non-support.
            val explicitBool = sources.firstNotNullOfOrNull {
                it.boolField("supports_reasoning", "supportsReasoning", "supports_thinking", "supportsThinking",
                    "reasoning", "thinking", "reasoning_effort", "supports_reasoning_effort")
            } ?: details.firstNotNullOfOrNull { it.boolField("supported") }
            val reasoningSupported = when {
                explicitBool == false -> false
                rawLevels.isNotEmpty() || explicitBool == true -> true
                details.any { it.boolField("enabled") == true } -> true
                supportedParams.any { it in setOf("reasoning", "reasoning_effort", "include_reasoning",
                    "thinking", "enable_thinking", "reasoningeffort") } -> true
                else -> null
            }

            val supportsVision = obj.boolField("supports_vision", "vision")
                ?: capsObj?.boolField("vision", "image_input", "supports_vision")

            if (reasoningSupported == null && rawLevels.isEmpty() && supportsVision == null) {
                return null
            }
            return AiModelCapabilityMeta(
                reasoningSupported = reasoningSupported,
                supportedReasoningLevels = rawLevels.toList(),
                supportsVision = supportsVision,
            )
        }

        fun collectFromArray(arr: JsonArray?) {
            arr?.forEach { elem ->
                when (elem) {
                    is JsonPrimitive -> elem.content.trim().takeIf { it.isNotBlank() && it != "null" }?.let { rawIds += it }
                    is JsonObject -> {
                        val id = elem.str("id", "model", "name")?.trim()?.removePrefix("models/").orEmpty()
                        if (id.isNotBlank()) {
                            rawIds += id
                            parseCapabilityMeta(elem)?.let { meta -> capabilities[id] = meta }
                        }
                    }
                    else -> Unit
                }
            }
        }
        when (root) {
            is JsonArray -> collectFromArray(root)
            is JsonObject -> {
                collectFromArray(root.arr("data", "models", "items", "list"))
                collectFromArray(root.obj("data", "result")?.arr("models", "items", "list", "data"))
            }
            else -> Unit
        }

        val nonChatMarkers = listOf(
            "embedding", "embed-", "text-embed", "whisper", "tts-", "dall-e",
            "moderation", "rerank", "babbage", "davinci", "curie", "ada-002",
            "speech", "audio-transcribe", "imagen", "veo-", "lyria", "aqa",
        )
        val filtered = rawIds.filterNot { id ->
            val lower = id.lowercase()
            nonChatMarkers.any { marker -> lower.contains(marker) }
        }
        val finalList = (if (filtered.isNotEmpty()) filtered else rawIds.toList()).sorted()
        val finalCaps = capabilities.filterKeys { it in finalList }
        return finalList to finalCaps
    }

    /**
     * Fast non-streaming connectivity probe measuring latency & verifying API Key + Model.
     */
    suspend fun testConnection(
        profile: AiProfile,
        apiKey: String,
    ): ConnectivityTestResult = withContext(Dispatchers.IO) {
        val endpoint = OpenAiEndpointNormalizer.chatCompletionsUrl(profile.baseUrl)
        if (endpoint.isBlank()) {
            return@withContext ConnectivityTestResult(false, 0L, "Base URL 不能为空")
        }
        if (apiKey.isBlank()) {
            return@withContext ConnectivityTestResult(false, 0L, "请先填写 API Key")
        }
        val targetModel = profile.effectiveModel
        if (targetModel.isBlank()) {
            return@withContext ConnectivityTestResult(false, 0L, "请先点击「自动获取」或添加一个 Model ID")
        }
        val bodyObj = JsonObject(
            mapOf(
                "model" to JsonPrimitive(targetModel),
                "stream" to JsonPrimitive(false),
                "max_tokens" to JsonPrimitive(16),
                "messages" to JsonArray(
                    listOf(
                        JsonObject(
                            mapOf(
                                "role" to JsonPrimitive("user"),
                                "content" to JsonPrimitive("Reply with OK"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(bodyObj.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()

        val t0 = nowProvider()
        try {
            okHttpClient.newCall(req).execute().use { resp ->
                val latency = (nowProvider() - t0).coerceAtLeast(1L)
                val raw = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                if (!resp.isSuccessful) {
                    ConnectivityTestResult(
                        ok = false,
                        latencyMs = latency,
                        message = extractUpstreamErrorMessage(resp.code, raw),
                    )
                } else {
                    val parsed = parseNonStreamingResponse(raw) {}
                    val preview = (parsed as? LlmStreamOutcome.Success)?.content?.take(40).orEmpty()
                    ConnectivityTestResult(
                        ok = true,
                        latencyMs = latency,
                        message = "连通成功 · ${latency}ms",
                        replyPreview = preview,
                    )
                }
            }
        } catch (e: Exception) {
            ConnectivityTestResult(
                ok = false,
                latencyMs = (nowProvider() - t0).coerceAtLeast(0L),
                message = "连接失败：${e.message ?: "请检查网络与端点地址"}",
            )
        }
    }

    /**
     * Generates a concise ChatGPT / Gemini-style conversation title from the first user prompt
     * and the AI's reply. Fails silently (returns null) on any network/API issue so callers keep
     * a safe fallback title without disturbing the user.
     */
    suspend fun generateSessionTitle(
        profile: AiProfile,
        apiKey: String,
        userMessage: String,
        assistantReply: String,
    ): String? = withContext(Dispatchers.IO) {
        val endpoint = OpenAiEndpointNormalizer.chatCompletionsUrl(profile.baseUrl)
        val cleanKey = apiKey.trim()
        val targetModel = profile.effectiveModel
        if (endpoint.isBlank() || cleanKey.isBlank() || targetModel.isBlank()) {
            return@withContext null
        }

        val userSnippet = userMessage.trim().take(500)
        val replySnippet = assistantReply.trim().take(700)
        if (userSnippet.isBlank() && replySnippet.isBlank()) {
            return@withContext null
        }

        val messages = listOf(
            LlmMessageInput(
                role = "system",
                text = "你是对话标题生成助手。请根据用户提问与助手回答，生成一个简短、准确、自然的会话标题（类似 ChatGPT / Gemini 的历史会话标题）。\n" +
                    "规则：\n" +
                    "1. 语言与对话保持一致（中文建议 4~14 个字，英文建议 3~6 个词）；\n" +
                    "2. 直接提炼核心知识点或问题主题，不要带「标题：」「问题：」「关于」等冗余前缀；\n" +
                    "3. 只输出纯标题文本，不要加引号、书名号、Markdown 符号、序号或句末标点。",
            ),
            LlmMessageInput(
                role = "user",
                text = buildString {
                    if (userSnippet.isNotBlank()) {
                        appendLine("用户提问：")
                        appendLine(userSnippet)
                        appendLine()
                    }
                    if (replySnippet.isNotBlank()) {
                        appendLine("助手回答摘要：")
                        appendLine(replySnippet)
                    }
                }.trim(),
            ),
        )

        val firstAttempt = executeTitleRequestOnce(
            endpoint = endpoint,
            profile = profile,
            apiKey = cleanKey,
            targetModel = targetModel,
            messages = messages,
            disableThinking = true,
        )
        val outcome = if (firstAttempt is LlmStreamOutcome.HttpError && isReasoningParamRejected(firstAttempt)) {
            executeTitleRequestOnce(
                endpoint = endpoint,
                profile = profile,
                apiKey = cleanKey,
                targetModel = targetModel,
                messages = messages,
                disableThinking = false,
            )
        } else {
            firstAttempt
        }

        val rawContent = (outcome as? LlmStreamOutcome.Success)?.content.orEmpty()
        sanitizeGeneratedSessionTitle(rawContent)
    }

    private fun executeTitleRequestOnce(
        endpoint: String,
        profile: AiProfile,
        apiKey: String,
        targetModel: String,
        messages: List<LlmMessageInput>,
        disableThinking: Boolean,
    ): LlmStreamOutcome {
        val payloadMap = LinkedHashMap<String, JsonElement>().apply {
            put("model", JsonPrimitive(targetModel))
            put("stream", JsonPrimitive(false))
            put("max_tokens", JsonPrimitive(512))
            put("messages", buildMessagesJson(messages, supportsVision = false))
            if (disableThinking) {
                applyReasoningEffortParams(this, profile, AiReasoningEffort.OFF)
            }
        }
        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(JsonObject(payloadMap).toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()

        val titleClient = okHttpClient.newBuilder()
            .callTimeout(18, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .build()

        return try {
            titleClient.newCall(req).execute().use { resp ->
                val raw = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                if (!resp.isSuccessful) {
                    LlmStreamOutcome.HttpError(
                        code = resp.code,
                        message = extractUpstreamErrorMessage(resp.code, raw),
                        rawBody = raw,
                    )
                } else {
                    parseNonStreamingResponse(raw) {}
                }
            }
        } catch (e: Exception) {
            LlmStreamOutcome.NetworkError(e.message ?: "生成标题失败")
        }
    }

    private fun parseNonStreamingResponse(
        raw: String,
        onProgress: (StreamProgress) -> Unit,
    ): LlmStreamOutcome {
        val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            ?: return LlmStreamOutcome.NetworkError("无法解析模型响应 JSON")
        val err = obj.obj("error")
        if (err != null) {
            return LlmStreamOutcome.HttpError(
                code = err.intVal("code") ?: 500,
                message = err.str("message") ?: "上游接口返回错误",
                rawBody = raw,
            )
        }
        val choice = obj.arr("choices")?.firstOrNull() as? JsonObject
        val msg = choice?.obj("message")
        val rawContent = msg?.str("content").orEmpty()
        val splitter = InlineThinkSplitter()
        val split = splitter.feed(rawContent)
        val tail = splitter.flush()
        val thinking = buildString {
            val r = msg?.str("reasoning_content", "reasoning").orEmpty()
            if (r.isNotBlank()) append(r)
            if (split.thinkingPart.isNotBlank()) append(split.thinkingPart)
            if (tail.thinkingPart.isNotBlank()) append(tail.thinkingPart)
        }.trim()
        val content = (split.contentPart + tail.contentPart).trim()
        val tools = msg?.arr("tool_calls")?.mapIndexedNotNull { idx, elem ->
            val tc = elem as? JsonObject ?: return@mapIndexedNotNull null
            val fn = tc.obj("function") ?: return@mapIndexedNotNull null
            ToolCallCapture(
                id = tc.str("id") ?: "call_$idx",
                name = fn.str("name").orEmpty(),
                argumentsJson = fn.str("arguments").orEmpty(),
            )
        }.orEmpty()
        onProgress(StreamProgress(content = content, thinking = thinking, thinkingDurationSec = null))
        return LlmStreamOutcome.Success(
            content = content,
            thinking = thinking,
            thinkingDurationSec = null,
            toolCalls = tools,
            finishReason = choice?.str("finish_reason"),
        )
    }

    private fun buildMessagesJson(
        messages: List<LlmMessageInput>,
        supportsVision: Boolean,
    ): JsonArray = JsonArray(
        messages.map { m ->
            val contentElem: JsonElement = if (supportsVision && m.images.isNotEmpty() && m.role == "user") {
                val parts = mutableListOf<JsonElement>()
                if (m.text.isNotBlank()) {
                    parts += JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("text"),
                            "text" to JsonPrimitive(m.text),
                        ),
                    )
                }
                m.images.forEach { img ->
                    parts += JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("image_url"),
                            "image_url" to JsonObject(
                                mapOf(
                                    "url" to JsonPrimitive(img.dataUrl),
                                    "detail" to JsonPrimitive("high"),
                                ),
                            ),
                        ),
                    )
                }
                JsonArray(parts)
            } else {
                JsonPrimitive(m.text)
            }
            JsonObject(
                mapOf(
                    "role" to JsonPrimitive(m.role),
                    "content" to contentElem,
                ),
            )
        },
    )

    private fun applyReasoningEffortParams(
        payloadMap: MutableMap<String, JsonElement>,
        profile: AiProfile,
        effort: AiReasoningEffort,
    ) {
        val isVolcengine = profile.providerId.equals(AiProviderPreset.VOLCENGINE.id, ignoreCase = true) ||
            profile.baseUrl.contains("volces.com", ignoreCase = true)
        val isDashScope = profile.providerId.equals(AiProviderPreset.DASHSCOPE.id, ignoreCase = true) ||
            profile.baseUrl.contains("dashscope", ignoreCase = true)
        if (profile.providerId == "deepseek" || profile.baseUrl.contains("api.deepseek.com", ignoreCase = true)) {
            val enabled = effort != AiReasoningEffort.OFF
            payloadMap["thinking"] = JsonObject(mapOf("type" to JsonPrimitive(if (enabled) "enabled" else "disabled")))
            if (enabled) payloadMap["reasoning_effort"] = JsonPrimitive(effort.name.lowercase())
        } else if (isVolcengine) {
            if (effort == AiReasoningEffort.OFF) {
                payloadMap["thinking"] = JsonObject(mapOf("type" to JsonPrimitive("disabled")))
            } else {
                payloadMap["thinking"] = JsonObject(mapOf("type" to JsonPrimitive("enabled")))
                val arkLevel = when (effort) {
                    AiReasoningEffort.LOW -> "low"
                    AiReasoningEffort.MEDIUM -> "medium"
                    AiReasoningEffort.HIGH, AiReasoningEffort.XHIGH, AiReasoningEffort.MAX -> "high"
                    else -> return
                }
                payloadMap["reasoning_effort"] = JsonPrimitive(arkLevel)
            }
        } else if (isDashScope) {
            if (effort == AiReasoningEffort.OFF) {
                payloadMap["enable_thinking"] = JsonPrimitive(false)
            } else {
                payloadMap["enable_thinking"] = JsonPrimitive(true)
                val qwenLevel = when (effort) {
                    AiReasoningEffort.LOW -> "low"
                    AiReasoningEffort.MEDIUM -> "medium"
                    AiReasoningEffort.HIGH, AiReasoningEffort.XHIGH, AiReasoningEffort.MAX -> "high"
                    else -> return
                }
                payloadMap["reasoning_effort"] = JsonPrimitive(qwenLevel)
            }
        } else {
            val apiVal = when (effort) {
                AiReasoningEffort.OFF -> "none"
                AiReasoningEffort.LOW -> "low"
                AiReasoningEffort.MEDIUM -> "medium"
                AiReasoningEffort.HIGH -> "high"
                AiReasoningEffort.XHIGH -> "xhigh"
                AiReasoningEffort.MAX -> "max"
                AiReasoningEffort.AUTO -> return
            }
            payloadMap["reasoning_effort"] = JsonPrimitive(apiVal)
        }
    }

    private fun extractUpstreamErrorMessage(code: Int, rawBody: String): String {
        val parsed = runCatching { json.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
        val upstreamMsg = parsed?.obj("error")?.str("message")
            ?: parsed?.str("message", "msg", "detail")
        return when (code) {
            401 -> "鉴权失败 (401)：${upstreamMsg ?: "请检查 API Key 是否正确"}"
            403 -> "无权访问 (403)：${upstreamMsg ?: "请确认 API Key 权限或账户余额"}"
            404 -> "模型或路径不存在 (404)：${upstreamMsg ?: "请核对 Base URL 与 Model ID"}"
            429 -> "请求过于频繁或额度不足 (429)：${upstreamMsg ?: "请稍后重试"}"
            else -> "模型接口返回 HTTP $code：${upstreamMsg ?: rawBody.take(140)}"
        }
    }

    private class MutableToolCallBuffer {
        var id: String = ""
        val name = StringBuilder()
        val arguments = StringBuilder()
    }

    companion object {
        const val DEFAULT_FIRST_TOKEN_TIMEOUT_MS = 60_000L
        const val DEFAULT_IDLE_CHUNK_TIMEOUT_MS = 30_000L

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS) // Managed precisely by two-stage streaming watchdog
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false) // Never silently double-bill LLM requests
            .build()
    }
}

/**
 * Stateful streaming splitter that extracts `<think>...</think>` blocks emitted inside
 * `delta.content` by reasoning models without leaking partial tags into visible output.
 */
internal class InlineThinkSplitter {
    data class SplitResult(val thinkingPart: String, val contentPart: String)

    private var insideThink = false
    private val pending = StringBuilder()

    fun feed(chunk: String): SplitResult {
        pending.append(chunk)
        val thinkOut = StringBuilder()
        val contentOut = StringBuilder()

        while (pending.isNotEmpty()) {
            if (!insideThink) {
                val openIdx = pending.indexOf(OPEN_TAG)
                if (openIdx >= 0) {
                    if (openIdx > 0) contentOut.append(pending.substring(0, openIdx))
                    pending.delete(0, openIdx + OPEN_TAG.length)
                    insideThink = true
                } else {
                    val safeLen = safeEmitLength(pending, OPEN_TAG)
                    if (safeLen > 0) {
                        contentOut.append(pending.substring(0, safeLen))
                        pending.delete(0, safeLen)
                    }
                    break
                }
            } else {
                val closeIdx = pending.indexOf(CLOSE_TAG)
                if (closeIdx >= 0) {
                    if (closeIdx > 0) thinkOut.append(pending.substring(0, closeIdx))
                    pending.delete(0, closeIdx + CLOSE_TAG.length)
                    insideThink = false
                } else {
                    val safeLen = safeEmitLength(pending, CLOSE_TAG)
                    if (safeLen > 0) {
                        thinkOut.append(pending.substring(0, safeLen))
                        pending.delete(0, safeLen)
                    }
                    break
                }
            }
        }
        return SplitResult(thinkOut.toString(), contentOut.toString())
    }

    fun flush(): SplitResult {
        val rest = pending.toString()
        pending.clear()
        return if (insideThink) SplitResult(rest, "") else SplitResult("", rest)
    }

    private fun safeEmitLength(buf: StringBuilder, tag: String): Int {
        val maxPartial = minOf(buf.length, tag.length - 1)
        for (len in maxPartial downTo 1) {
            if (buf.endsWith(tag.substring(0, len))) {
                return buf.length - len
            }
        }
        return buf.length
    }

    companion object {
        private const val OPEN_TAG = "<think>"
        private const val CLOSE_TAG = "</think>"
    }
}

private fun JsonObject.extractContentText(): String? {
    val elem = this["content"] ?: return null
    if (elem is JsonNull) return null
    if (elem is JsonPrimitive) return elem.content.takeIf { it != "null" }
    if (elem is JsonArray) {
        val joined = buildString {
            elem.forEach { part ->
                val obj = part as? JsonObject ?: return@forEach
                val t = obj.str("text", "content")
                if (!t.isNullOrEmpty()) append(t)
            }
        }
        return joined.takeIf { it.isNotEmpty() }
    }
    return null
}

private fun JsonObject.str(vararg keys: String): String? {
    for (k in keys) {
        val elem = this[k] ?: continue
        if (elem is JsonNull) continue
        val prim = elem as? JsonPrimitive ?: continue
        if (prim.content != "null") return prim.content
    }
    return null
}

private fun JsonObject.intVal(vararg keys: String): Int? =
    str(*keys)?.toDoubleOrNull()?.toInt()

private fun JsonObject.obj(vararg keys: String): JsonObject? {
    for (k in keys) {
        val o = this[k] as? JsonObject
        if (o != null) return o
    }
    return null
}

private fun JsonObject.arr(vararg keys: String): JsonArray? {
    for (k in keys) {
        val a = this[k] as? JsonArray
        if (a != null) return a
    }
    return null
}

/**
 * Sanitizes raw LLM output into a crisp, single-line ChatGPT / Gemini-style session title.
 * Strips `<think>` remnants, markdown markers, quotes, verbose prefixes, and trailing punctuation.
 */
fun sanitizeGeneratedSessionTitle(raw: String): String? {
    if (raw.isBlank()) return null
    val withoutThink = raw.replace(Regex("(?s)<think>.*?</think>"), "").trim()
    val firstLine = withoutThink
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        ?: return null

    var cleaned = firstLine
        .replace(Regex("^[#>*\\-•·\\d.、\\s]+"), "")
        .replace(
            Regex(
                "^(?:会话标题|对话标题|建议标题|参考标题|标题|主题|Title|Topic|Session\\s*Title)\\s*[:：\\-—]\\s*",
                RegexOption.IGNORE_CASE,
            ),
            "",
        )
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .trim()

    val quotePairs = listOf(
        '"' to '"',
        '\'' to '\'',
        '“' to '”',
        '‘' to '’',
        '「' to '」',
        '『' to '』',
        '《' to '》',
        '【' to '】',
        '(' to ')',
        '（' to '）',
    )
    val trailingPunct = charArrayOf('。', '.', '！', '!', '？', '?', '；', ';', '：', ':', '，', ',')
    var changed = true
    while (changed && cleaned.length >= 2) {
        changed = false
        val trimmedPunct = cleaned.trimEnd(*trailingPunct).trim()
        if (trimmedPunct != cleaned) {
            cleaned = trimmedPunct
            changed = true
        }
        if (cleaned.length >= 2) {
            for ((open, close) in quotePairs) {
                if (cleaned.first() == open && cleaned.last() == close) {
                    cleaned = cleaned.substring(1, cleaned.length - 1).trim()
                    changed = true
                }
            }
        }
    }

    cleaned = cleaned
        .replace(Regex("\\s+"), " ")
        .trimEnd(*trailingPunct)
        .trim()

    if (cleaned.length < 2) return null
    return cleaned.take(24).trimEnd()
}
