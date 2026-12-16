package com.rainclass.pro.core.model

/**
 * Configurable reasoning / thinking depth for OpenAI-compatible reasoning models
 * (OpenAI GPT-5/o3/o4, Claude 4/4.6, Gemini 2.5/3, DeepSeek, Kimi, Volcengine Ark, relays).
 */
enum class AiReasoningEffort(
    val id: String,
    val label: String,
    val description: String,
) {
    AUTO("auto", "Auto", "由模型服务端默认决定"),
    OFF("off", "Off", "关闭深度思考，响应最快"),
    LOW("low", "Low", "轻量思考，响应更快"),
    MEDIUM("medium", "Medium", "均衡深度，日常课堂推荐"),
    HIGH("high", "High", "深度推导，适合复杂题目"),
    XHIGH("xhigh", "xHigh", "超深度思考（GPT-5+/Codex/高阶推理）"),
    MAX("max", "Max", "极限思考预算（Claude/Gemini/旗舰推理）");

    companion object {
        fun fromId(raw: String?): AiReasoningEffort =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

/**
 * Explicit model capability resolution state so UI and API payload builders distinguish
 * unsupported models, unverified/not-yet-fetched custom models, and fetch failures
 * without ever fabricating unsupported thinking levels.
 */
enum class AiReasoningSupportStatus {
    SUPPORTED,
    UNSUPPORTED,
    NOT_FETCHED,
    FETCH_FAILED,
}

/**
 * Optional model capability metadata parsed directly from `GET /models` responses
 * (e.g. OpenRouter `supported_parameters`, gateway `capabilities`, `reasoning_efforts`).
 */
data class AiModelCapabilityMeta(
    val reasoningSupported: Boolean? = null,
    val supportedReasoningLevels: List<AiReasoningEffort> = emptyList(),
    val supportsVision: Boolean? = null,
    val fetchFailed: Boolean = false,
)

/**
 * Resolved reasoning-effort capability profile inferred from API capability metadata (preferred)
 * or verified model-family capabilities. Shared as the single source of truth across collapsed
 * capsules, expanded slider stops, and actual LLM request payloads.
 */
data class AiReasoningSpec(
    val availableLevels: List<AiReasoningEffort>,
    val familyLabel: String,
    val hint: String,
    val status: AiReasoningSupportStatus = if (availableLevels.isEmpty()) {
        AiReasoningSupportStatus.UNSUPPORTED
    } else {
        AiReasoningSupportStatus.SUPPORTED
    },
    val defaultLevel: AiReasoningEffort = defaultEffortForLevels(availableLevels),
) {
    val isSupported: Boolean
        get() = status == AiReasoningSupportStatus.SUPPORTED && availableLevels.isNotEmpty()

    val isAdjustable: Boolean
        get() = isSupported && availableLevels.size > 1

    val capsuleCount: Int
        get() = if (isSupported) availableLevels.count { it != AiReasoningEffort.OFF && it != AiReasoningEffort.AUTO } else 0

    fun resolveEffort(preferred: AiReasoningEffort): AiReasoningEffort =
        if (preferred in availableLevels) preferred else defaultLevel
}

private fun defaultEffortForLevels(levels: List<AiReasoningEffort>): AiReasoningEffort =
    when {
        levels.isEmpty() -> AiReasoningEffort.AUTO
        AiReasoningEffort.MEDIUM in levels -> AiReasoningEffort.MEDIUM
        AiReasoningEffort.AUTO in levels -> AiReasoningEffort.AUTO
        AiReasoningEffort.HIGH in levels && levels.size == 1 -> AiReasoningEffort.HIGH
        else -> levels[levels.size / 2]
    }

/**
 * Resolves real supported thinking depth levels according to:
 * 1. Explicit capability metadata returned by the provider's `/models` API (highest priority).
 * 2. Verified model-family capability specifications (never fabricates levels for non-reasoning models).
 */
object AiReasoningCapabilities {

    private val CANONICAL_LEVEL_ORDER = listOf(
        AiReasoningEffort.OFF,
        AiReasoningEffort.AUTO,
        AiReasoningEffort.LOW,
        AiReasoningEffort.MEDIUM,
        AiReasoningEffort.HIGH,
        AiReasoningEffort.XHIGH,
        AiReasoningEffort.MAX,
    )

    private fun orderLevels(raw: List<AiReasoningEffort>): List<AiReasoningEffort> {
        val set = raw.toSet()
        return CANONICAL_LEVEL_ORDER.filter { it in set }
    }

    // Keep discovery separate from a user-selected OpenAI-compatible override.
    fun forChat(
        baseUrl: String,
        model: String,
        providerId: String = "",
        capabilityMeta: AiModelCapabilityMeta? = null,
    ): AiReasoningSpec {
        val spec = resolve(baseUrl, model, providerId, capabilityMeta)
        if (model.isBlank() || spec.isSupported || spec.status == AiReasoningSupportStatus.UNSUPPORTED) return spec
        return AiReasoningSpec(
            availableLevels = listOf(AiReasoningEffort.AUTO, AiReasoningEffort.LOW,
                AiReasoningEffort.MEDIUM, AiReasoningEffort.HIGH),
            familyLabel = "兼容模式 · 档位未确认",
            hint = "Auto 跟随服务商，手动选择后尝试发送思考参数",
            defaultLevel = AiReasoningEffort.AUTO,
        )
    }

    fun resolve(
        baseUrl: String,
        model: String,
        providerId: String = "",
        capabilityMeta: AiModelCapabilityMeta? = null,
    ): AiReasoningSpec {
        val url = baseUrl.trim().lowercase()
        val m = model.trim().lowercase()
        val p = providerId.trim().lowercase()

        // 1. Prefer verified capability metadata returned by the upstream `/models` API
        if (capabilityMeta != null) {
            if (capabilityMeta.reasoningSupported == false) {
                return AiReasoningSpec(
                    availableLevels = emptyList(),
                    familyLabel = "标准对话模型",
                    hint = "接口返回该模型不支持调节思考深度",
                    status = AiReasoningSupportStatus.UNSUPPORTED,
                )
            }
            if (capabilityMeta.supportedReasoningLevels.isNotEmpty()) {
                val ordered = orderLevels(capabilityMeta.supportedReasoningLevels)
                return AiReasoningSpec(
                    availableLevels = ordered,
                    familyLabel = "接口能力配置",
                    hint = "已按接口返回能力启用 ${ordered.size} 档思考深度",
                    status = AiReasoningSupportStatus.SUPPORTED,
                )
            }
        }

        if (m.isEmpty()) {
            return AiReasoningSpec(
                availableLevels = emptyList(),
                familyLabel = "未选择模型",
                hint = "尚未获取模型信息",
                status = if (capabilityMeta?.fetchFailed == true) {
                    AiReasoningSupportStatus.FETCH_FAILED
                } else {
                    AiReasoningSupportStatus.NOT_FETCHED
                },
            )
        }

        val hasExplicitThinkingMarker = m.contains("thinking") ||
            m.contains("reasoner") || m.contains("reasoning") ||
            Regex("""(?:^|[-_/])r1(?:$|[-_/])""").containsMatchIn(m)

        // 2. Explicitly known non-reasoning chat models (never fabricate thinking levels, even on relays)
        val isKnownNonReasoning = capabilityMeta?.reasoningSupported != true && !hasExplicitThinkingMarker && (
            m.contains("gpt-4o") ||
                m.contains("gpt-4.1") ||
                m.contains("gpt-4-turbo") ||
                m.contains("gpt-4-0") ||
                m.contains("gpt-3.5") ||
                m.contains("chatgpt-4o") ||
                m.contains("deepseek-chat") ||
                m.contains("deepseek-coder") ||
                m.contains("claude-3-haiku") ||
                m.contains("claude-3-sonnet") ||
                m.contains("claude-3-opus") ||
                m.contains("claude-3-5-") ||
                m.contains("claude-3.5-") ||
                m.contains("gemini-1.5") ||
                m.contains("gemini-1.0") ||
                m.contains("gemini-2.0-flash") ||
                m.contains("qwen-turbo") ||
                m.contains("qwen-plus") ||
                m.contains("qwen-max") ||
                m.contains("qwen2.5") ||
                m.contains("qwen2-") ||
                m.contains("moonshot-v1") ||
                m.contains("glm-4-flash") ||
                m.contains("glm-4-air") ||
                m.contains("glm-4-plus") ||
                m.contains("llama-3") ||
                m.contains("mistral") ||
                m.contains("gemma")
            )
        if (isKnownNonReasoning) {
            return AiReasoningSpec(
                availableLevels = emptyList(),
                familyLabel = "对话模型",
                hint = "当前模型不支持调节思考深度",
                status = AiReasoningSupportStatus.UNSUPPORTED,
            )
        }

        if (m.substringAfterLast('/').let { id ->
                id.startsWith("deepseek-v4") || id == "deepseek-flash" || id == "deepseek-pro"
            }
        ) {
            return AiReasoningSpec(
                availableLevels = listOf(AiReasoningEffort.OFF, AiReasoningEffort.LOW, AiReasoningEffort.HIGH, AiReasoningEffort.MAX),
                familyLabel = "DeepSeek V4",
                hint = "可关闭思考，或选择低、高、最高",
                defaultLevel = AiReasoningEffort.HIGH,
            )
        }

        // 3. Fixed 1-level reasoning models (always think at one native depth; no draggable slider)
        val isSingleTierReasoner = m.contains("deepseek-reasoner") ||
            Regex("""deepseek[-_/]r1""").containsMatchIn(m) ||
            m.contains("qwq") ||
            m.contains("kimi-k1.5") ||
            m.contains("glm-z1")
        if (isSingleTierReasoner) {
            return AiReasoningSpec(
                availableLevels = listOf(AiReasoningEffort.HIGH),
                familyLabel = when {
                    m.contains("deepseek") -> "DeepSeek 推理模型"
                    m.contains("qwq") -> "QwQ 推理模型"
                    m.contains("kimi") -> "Kimi 推理模型"
                    else -> "GLM 推理模型"
                },
                hint = "该模型固定启用深度思考（1 个档位）",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.HIGH,
            )
        }

        // 4. 2-level reasoning models (xAI Grok-3-mini: Low/High; hybrid toggle models: Off/High)
        if (m.contains("grok-3-mini") || m.contains("grok-mini")) {
            return AiReasoningSpec(
                availableLevels = listOf(AiReasoningEffort.LOW, AiReasoningEffort.HIGH),
                familyLabel = "Grok 推理系列",
                hint = "支持 Low / High 两档思考深度",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.HIGH,
            )
        }
        if (m.contains("deepseek-v3.1") || m.contains("deepseek-v3.2") || m.contains("kimi-k2-thinking")) {
            return AiReasoningSpec(
                availableLevels = listOf(AiReasoningEffort.OFF, AiReasoningEffort.HIGH),
                familyLabel = if (m.contains("kimi")) "Kimi 思考模式" else "DeepSeek 混合思考",
                hint = "支持关闭或开启深度思考",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.HIGH,
            )
        }

        // 5. OpenAI o-series (3 levels: Low / Medium / High) & GPT-5 / Codex (4 levels: Low / Medium / High / xHigh)
        if (m.contains("gpt-5") || m.contains("codex")) {
            return AiReasoningSpec(
                availableLevels = listOf(
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                    AiReasoningEffort.XHIGH,
                ),
                familyLabel = "OpenAI GPT-5 / Codex",
                hint = "支持 Low / Medium / High / xHigh 四档思考深度",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }
        if (m.startsWith("o1") || m.startsWith("o3") || m.startsWith("o4") ||
            m.contains("/o1") || m.contains("/o3") || m.contains("/o4")
        ) {
            return AiReasoningSpec(
                availableLevels = listOf(
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                ),
                familyLabel = "OpenAI o-series",
                hint = "支持 Low / Medium / High 三档思考深度",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }

        // 6. Anthropic Claude 3.7 / 4 / 4.5 / 4.6 Adaptive Thinking (5 levels: Off / Low / Medium / High / Max)
        if (m.contains("claude") || url.contains("anthropic")) {
            return AiReasoningSpec(
                availableLevels = listOf(
                    AiReasoningEffort.OFF,
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                    AiReasoningEffort.MAX,
                ),
                familyLabel = "Claude Thinking",
                hint = "支持 Off / Low / Medium / High / Max 五档自适应思考",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }

        // 7. Google Gemini 2.5 / 3 Thinking family
        if (m.contains("gemini") || url.contains("generativelanguage.googleapis.com") || p == AiProviderPreset.GOOGLE.id) {
            val isProTier = m.contains("pro") || m.contains("ultra")
            val levels = if (isProTier) {
                listOf(
                    AiReasoningEffort.AUTO,
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                    AiReasoningEffort.MAX,
                )
            } else {
                listOf(
                    AiReasoningEffort.OFF,
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                )
            }
            return AiReasoningSpec(
                availableLevels = levels,
                familyLabel = "Google Gemini",
                hint = if (isProTier) {
                    "支持 Auto / Low / Medium / High / Max 思考预算"
                } else {
                    "支持 Off / Low / Medium / High 思考预算"
                },
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }

        // 8. Alibaba Qwen3 / DashScope thinking models (4 levels: Off / Low / Medium / High)
        if (m.contains("qwen3") || (hasExplicitThinkingMarker && (m.contains("qwen") || url.contains("dashscope")))) {
            return AiReasoningSpec(
                availableLevels = listOf(
                    AiReasoningEffort.OFF,
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                ),
                familyLabel = "阿里云百炼 / Qwen",
                hint = "支持 Off / Low / Medium / High 四档思考深度",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }

        // 9. Volcengine Ark / Doubao Seed Thinking (4 levels: Off / Low / Medium / High)
        if (m.contains("doubao") && (m.contains("seed") || m.contains("thinking") || m.contains("1.6") || m.contains("1-6") || m.contains("pro"))) {
            return AiReasoningSpec(
                availableLevels = listOf(
                    AiReasoningEffort.OFF,
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                ),
                familyLabel = "火山方舟 / Doubao",
                hint = "支持 Off / Low / Medium / High 四档思考深度",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }

        // 10. Moonshot Kimi K2.5 / GLM-4.5+ / Grok 4 reasoning families
        if (m.contains("kimi-k2.5") || m.contains("glm-4.5") || m.contains("glm-4.6") || m.contains("grok-4") || m.contains("grok-3")) {
            return AiReasoningSpec(
                availableLevels = listOf(
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                ),
                familyLabel = when {
                    m.contains("kimi") -> "月之暗面 / Kimi"
                    m.contains("glm") -> "智谱 GLM"
                    else -> "Grok 推理系列"
                },
                hint = "支持 Low / Medium / High 三档思考深度",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }

        // 11. API explicitly advertised reasoning support without discrete levels, or custom thinking model ID
        if (capabilityMeta?.reasoningSupported == true || hasExplicitThinkingMarker) {
            return AiReasoningSpec(
                availableLevels = listOf(
                    AiReasoningEffort.LOW,
                    AiReasoningEffort.MEDIUM,
                    AiReasoningEffort.HIGH,
                ),
                familyLabel = "推理模型",
                hint = "支持 Low / Medium / High 三档思考深度",
                status = AiReasoningSupportStatus.SUPPORTED,
                defaultLevel = AiReasoningEffort.MEDIUM,
            )
        }

        // 12. Unverified custom / unknown model: do NOT fabricate thinking levels
        return AiReasoningSpec(
            availableLevels = emptyList(),
            familyLabel = "未声明思考能力",
            hint = if (capabilityMeta?.fetchFailed == true) {
                "获取模型能力信息失败，暂不显示思考深度控件"
            } else {
                "当前模型未声明支持思考深度调节"
            },
            status = if (capabilityMeta?.fetchFailed == true) {
                AiReasoningSupportStatus.FETCH_FAILED
            } else {
                AiReasoningSupportStatus.NOT_FETCHED
            },
        )
    }
}

const val DEFAULT_AI_SESSION_ID = "sess_default"

/**
 * Persisted AI conversation thread shown in the AI Companion history drawer/sheet.
 */
data class AiChatSession(
    val id: String,
    val title: String,
    val preview: String = "",
    val messageCount: Int = 0,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val modelDisplayName: String = "",
    val modelId: String = "",
    val providerId: String = "",
    val providerBaseUrl: String = "",
)

/**
 * Built-in provider presets ordered by student adoption:
 * DeepSeek（推荐） -> 阿里云百炼 -> 火山方舟 -> 月之暗面 -> OpenAI -> Google -> 自定义.
 * Model ID intentionally defaults to blank so users can auto-fetch available models or enter manually.
 */
enum class AiProviderPreset(
    val id: String,
    val displayName: String,
    val chipLabel: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val defaultSupportsVision: Boolean,
    val defaultThinkingEnabled: Boolean,
    val defaultUseTools: Boolean,
) {
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        chipLabel = "DeepSeek（推荐）",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "",
        defaultSupportsVision = false,
        defaultThinkingEnabled = true,
        defaultUseTools = true,
    ),
    DASHSCOPE(
        id = "dashscope",
        displayName = "阿里云百炼",
        chipLabel = "阿里云百炼",
        defaultBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
        defaultModel = "",
        defaultSupportsVision = true,
        defaultThinkingEnabled = true,
        defaultUseTools = true,
    ),
    VOLCENGINE(
        id = "volcengine",
        displayName = "火山方舟",
        chipLabel = "火山方舟",
        defaultBaseUrl = "https://ark.cn-beijing.volces.com/api/v3",
        defaultModel = "",
        defaultSupportsVision = true,
        defaultThinkingEnabled = true,
        defaultUseTools = true,
    ),
    MOONSHOT(
        id = "kimi",
        displayName = "月之暗面",
        chipLabel = "月之暗面",
        defaultBaseUrl = "https://api.moonshot.cn/v1",
        defaultModel = "",
        defaultSupportsVision = true,
        defaultThinkingEnabled = true,
        defaultUseTools = true,
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        chipLabel = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "",
        defaultSupportsVision = true,
        defaultThinkingEnabled = true,
        defaultUseTools = true,
    ),
    GOOGLE(
        id = "gemini",
        displayName = "Google",
        chipLabel = "Google",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        defaultModel = "",
        defaultSupportsVision = true,
        defaultThinkingEnabled = true,
        defaultUseTools = true,
    ),
    CUSTOM(
        id = "custom",
        displayName = "自定义",
        chipLabel = "自定义",
        defaultBaseUrl = "",
        defaultModel = "",
        defaultSupportsVision = true,
        defaultThinkingEnabled = true,
        defaultUseTools = true,
    );

    companion object {
        fun fromId(raw: String?): AiProviderPreset {
            val clean = raw?.trim().orEmpty()
            return when {
                clean.equals("moonshot", ignoreCase = true) -> MOONSHOT
                clean.equals("google", ignoreCase = true) -> GOOGLE
                clean.equals("alibaba", ignoreCase = true) || clean.equals("bailian", ignoreCase = true) -> DASHSCOPE
                else -> entries.firstOrNull { it.id.equals(clean, ignoreCase = true) } ?: CUSTOM
            }
        }
    }
}

/**
 * Represents a slide page or user-picked local image attached to an AI prompt.
 */
data class AiAttachment(
    val id: String,
    val label: String,
    val slidePageIndex: Int? = null,
    val sourceUrl: String? = null,
    val localUri: String? = null,
    val deckTitle: String? = null,
    val slideTextContext: String = "",
)

/**
 * Answer Engine V2 three-stage extraction cascade.
 */
enum class AnswerParseStage(val label: String) {
    TOOLS("Tools 函数调用"),
    REGEX_TAG("标签提取 (<answer>)"),
    LEGACY_TEXT("正文结论回退"),
    FAILED("未解析出结构化答案"),
}

/**
 * Validated structured output produced by Answer Engine V2.
 */
data class AnswerEngineResult(
    val problemId: String,
    val questionType: QuestionType,
    val answers: List<String>,
    val confidence: Float,
    val reasoningSummary: String,
    val parseStage: AnswerParseStage,
    val warnings: List<String> = emptyList(),
) {
    val isValid: Boolean
        get() = answers.isNotEmpty() && parseStage != AnswerParseStage.FAILED

    val confidencePercent: Int
        get() = (confidence.coerceIn(0f, 1f) * 100f).toInt()

    val formattedAnswerSummary: String
        get() = when (questionType) {
            QuestionType.FILL -> answers.mapIndexed { idx, v -> "${idx + 1}:$v" }.joinToString(" / ")
            QuestionType.SUBJECTIVE -> answers.firstOrNull().orEmpty().take(36)
            else -> answers.joinToString("、")
        }
}

/**
 * Pure-Kotlin encrypted storage contract for multi-AI Profiles and per-profile API keys.
 */
interface AiProfileStore {
    fun loadProfiles(): List<AiProfile>
    fun saveProfiles(profiles: List<AiProfile>)
    fun getActiveProfileId(): String?
    fun setActiveProfileId(profileId: String?)
    fun loadApiKey(profileId: String): String?
    fun saveApiKey(profileId: String, apiKey: String)
    fun deleteApiKey(profileId: String)
}
