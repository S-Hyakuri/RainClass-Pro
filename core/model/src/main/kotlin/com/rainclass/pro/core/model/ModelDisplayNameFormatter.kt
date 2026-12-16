package com.rainclass.pro.core.model

/**
 * Formats a raw model identifier into a readable default display name without mutating the
 * underlying [modelId] used for API requests, endpoints, caching, or capability matching.
 *
 * Rules:
 * - Preserves opaque deployment IDs (e.g., Volcengine Ark `ep-...`) verbatim.
 * - Handles namespaces (`vendor/model-id`) segment-by-segment, preserving distinguishing info.
 * - Merges hyphen-separated decimal versions ONLY for known versioned model families
 *   (e.g., `claude-sonnet-4-5-20250929` -> `Claude Sonnet 4.5 20250929`,
 *   `doubao-seed-1-6-flash` -> `Doubao Seed 1.6 Flash`), never arbitrary adjacent numbers.
 * - Formats known brands and acronyms case-insensitively on word boundaries while keeping
 *   `o1`/`o3`/`o4` and `4o` lowercase (`o3 Mini`, `GPT 4o Mini`), preserving internal casing,
 *   non-ASCII characters, parameter sizes (`32B`, `7B`), and version prefixes (`V2`, `V4`, `K2.5`).
 */
fun formatDefaultModelDisplayName(modelId: String): String {
    val trimmed = modelId.trim()
    if (trimmed.isEmpty()) return ""

    if (trimmed.contains('/')) {
        val segments = trimmed.split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { formatModelSegment(it) }
        return segments.joinToString(" / ")
    }
    return formatModelSegment(trimmed)
}

private val OPAQUE_ENDPOINT_REGEX = Regex("^ep-[a-zA-Z0-9_-]+$", RegexOption.IGNORE_CASE)
private val SPLIT_SEPARATORS_REGEX = Regex("[-_\\s]+")
private val SINGLE_DIGIT_REGEX = Regex("^\\d$")
private val ATTACHED_BRAND_VERSION_REGEX = Regex(
    "^(deepseek|openai|chatgpt|gpt|claude|gemini|qwen|qwq|qvq|kimi|doubao|glm|chatglm|llama|mistral|mixtral|grok|yi|step|hunyuan)(\\d+(?:\\.\\d+)*[a-z]?)$",
    RegexOption.IGNORE_CASE,
)
private val VERSION_V_REGEX = Regex("^v(\\d+(?:\\.\\d+)*)$", RegexOption.IGNORE_CASE)
private val VERSION_K_REGEX = Regex("^k(\\d+(?:\\.\\d+)*)$", RegexOption.IGNORE_CASE)
private val VERSION_R_REGEX = Regex("^r(\\d+(?:\\.\\d+)*)$", RegexOption.IGNORE_CASE)
private val OPENAI_O_SERIES_REGEX = Regex("^o(\\d+(?:\\.\\d+)*)$", RegexOption.IGNORE_CASE)
private val DIGIT_O_REGEX = Regex("^(\\d+)o$", RegexOption.IGNORE_CASE)
private val PARAM_SIZE_REGEX = Regex("^(\\d+(?:\\.\\d+)?)([bkm])$", RegexOption.IGNORE_CASE)
private val MOE_ACTIVE_PARAM_REGEX = Regex("^a(\\d+(?:\\.\\d+)?)b$", RegexOption.IGNORE_CASE)
private val PURE_NUMERIC_REGEX = Regex("^\\d+(?:\\.\\d+)*$")

private val KNOWN_HYPHEN_VERSION_FAMILIES = setOf(
    "claude",
    "doubao",
    "seed",
    "gemini",
    "gpt",
    "qwen",
    "glm",
    "llama",
    "mistral",
    "grok",
)

private val BRAND_AND_ACRONYM_MAP = mapOf(
    "deepseek" to "DeepSeek",
    "openai" to "OpenAI",
    "gpt" to "GPT",
    "chatgpt" to "ChatGPT",
    "claude" to "Claude",
    "anthropic" to "Anthropic",
    "gemini" to "Gemini",
    "google" to "Google",
    "qwen" to "Qwen",
    "qwq" to "QwQ",
    "qvq" to "QvQ",
    "kimi" to "Kimi",
    "moonshot" to "Moonshot",
    "doubao" to "Doubao",
    "seed" to "Seed",
    "glm" to "GLM",
    "chatglm" to "ChatGLM",
    "llama" to "Llama",
    "mistral" to "Mistral",
    "mixtral" to "Mixtral",
    "grok" to "Grok",
    "xai" to "xAI",
    "yi" to "Yi",
    "baichuan" to "Baichuan",
    "minimax" to "MiniMax",
    "step" to "Step",
    "hunyuan" to "Hunyuan",
    "ernie" to "ERNIE",
    "vl" to "VL",
    "vlm" to "VLM",
    "llm" to "LLM",
    "moe" to "MoE",
    "ocr" to "OCR",
    "tts" to "TTS",
    "asr" to "ASR",
    "ai" to "AI",
    "api" to "API",
    "hd" to "HD",
    "xl" to "XL",
    "xs" to "XS",
    "xxl" to "XXL",
    "r1" to "R1",
    "r2" to "R2",
    "k1" to "K1",
    "k2" to "K2",
    "o1" to "o1",
    "o3" to "o3",
    "o4" to "o4",
    "4o" to "4o",
)

private fun formatModelSegment(segment: String): String {
    val clean = segment.trim()
    if (clean.isEmpty()) return ""
    if (OPAQUE_ENDPOINT_REGEX.matches(clean)) return clean

    val rawTokens = clean.split(SPLIT_SEPARATORS_REGEX).filter { it.isNotEmpty() }
    if (rawTokens.isEmpty()) return clean

    val supportsHyphenDecimalVersion = rawTokens.any { token ->
        val lower = token.lowercase()
        lower in KNOWN_HYPHEN_VERSION_FAMILIES ||
            ATTACHED_BRAND_VERSION_REGEX.matchEntire(token)?.groupValues?.getOrNull(1)?.lowercase() in KNOWN_HYPHEN_VERSION_FAMILIES
    }

    val mergedTokens = ArrayList<String>(rawTokens.size)
    var i = 0
    while (i < rawTokens.size) {
        val cur = rawTokens[i]
        val next = rawTokens.getOrNull(i + 1)
        if (supportsHyphenDecimalVersion &&
            next != null &&
            SINGLE_DIGIT_REGEX.matches(cur) &&
            SINGLE_DIGIT_REGEX.matches(next)
        ) {
            mergedTokens += "$cur.$next"
            i += 2
        } else {
            mergedTokens += cur
            i += 1
        }
    }

    return mergedTokens.joinToString(" ") { formatSingleModelToken(it) }
}

private fun formatSingleModelToken(token: String): String {
    if (token.isEmpty()) return token
    if (token.any { it.code > 127 }) return token

    val lower = token.lowercase()
    BRAND_AND_ACRONYM_MAP[lower]?.let { return it }

    ATTACHED_BRAND_VERSION_REGEX.matchEntire(token)?.let { m ->
        val rawBrand = m.groupValues[1]
        val suffix = m.groupValues[2]
        val formattedBrand = BRAND_AND_ACRONYM_MAP[rawBrand.lowercase()]
            ?: rawBrand.replaceFirstChar { it.uppercaseChar() }
        return "$formattedBrand$suffix"
    }

    OPENAI_O_SERIES_REGEX.matchEntire(token)?.let { m ->
        return "o${m.groupValues[1]}"
    }
    DIGIT_O_REGEX.matchEntire(token)?.let { m ->
        return "${m.groupValues[1]}o"
    }
    VERSION_V_REGEX.matchEntire(token)?.let { m ->
        return "V${m.groupValues[1]}"
    }
    VERSION_K_REGEX.matchEntire(token)?.let { m ->
        return "K${m.groupValues[1]}"
    }
    VERSION_R_REGEX.matchEntire(token)?.let { m ->
        return "R${m.groupValues[1]}"
    }
    MOE_ACTIVE_PARAM_REGEX.matchEntire(token)?.let { m ->
        return "A${m.groupValues[1]}B"
    }
    PARAM_SIZE_REGEX.matchEntire(token)?.let { m ->
        return "${m.groupValues[1]}${m.groupValues[2].uppercase()}"
    }
    if (PURE_NUMERIC_REGEX.matches(token)) {
        return token
    }

    val hasInternalMixedCase = token.any { it.isLowerCase() } && token.drop(1).any { it.isUpperCase() }
    if (hasInternalMixedCase) {
        return token
    }

    val isAllUpperAscii = token.any { it.isLetter() } && token.all { !it.isLetter() || it.isUpperCase() }
    if (isAllUpperAscii) {
        return if (token.length <= 2) {
            token
        } else {
            lower.replaceFirstChar { it.uppercaseChar() }
        }
    }

    return token.replaceFirstChar { if (it.isLowerCase()) it.uppercaseChar() else it }
}

/**
 * Pure, deterministic provider reorder preserving all profiles and appending any omitted IDs
 * in their original relative order without mutating any profile's active model, aliases, or effort.
 */
fun reorderAiProfileList(
    profiles: List<AiProfile>,
    orderedProfileIds: List<String>,
): List<AiProfile> {
    if (profiles.size <= 1) return profiles
    val byId = profiles.associateBy { it.id }
    val seen = LinkedHashSet<String>()
    val result = ArrayList<AiProfile>(profiles.size)
    orderedProfileIds.forEach { id ->
        val found = byId[id]
        if (found != null && seen.add(id)) {
            result += found
        }
    }
    profiles.forEach { prof ->
        if (seen.add(prof.id)) {
            result += prof
        }
    }
    return result
}

/**
 * Pure, deterministic in-provider model reorder preserving the profile's active [AiProfile.model],
 * [AiProfile.modelDisplayNames], [AiProfile.reasoningEffort], and all existing model IDs.
 * Never allows foreign model IDs from other providers to be injected.
 */
fun reorderModelsWithinProfile(
    profile: AiProfile,
    orderedModelIds: List<String>,
): AiProfile {
    val current = profile.configuredModels
    if (current.size <= 1) return profile
    val allowed = current.toSet()
    val seen = LinkedHashSet<String>()
    val reordered = ArrayList<String>(current.size)
    orderedModelIds.forEach { raw ->
        val clean = raw.trim()
        if (clean in allowed && seen.add(clean)) {
            reordered += clean
        }
    }
    current.forEach { existing ->
        if (seen.add(existing)) {
            reordered += existing
        }
    }
    return if (reordered == profile.models) profile else profile.copy(models = reordered)
}
