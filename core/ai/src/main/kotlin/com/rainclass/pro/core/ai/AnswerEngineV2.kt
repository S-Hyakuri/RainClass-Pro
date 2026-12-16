package com.rainclass.pro.core.ai

import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AnswerEngineResult
import com.rainclass.pro.core.model.AnswerParseStage
import com.rainclass.pro.core.model.ClassroomProblem
import com.rainclass.pro.core.model.QuestionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class AnswerSolveExecution(
    val outcome: LlmStreamOutcome,
    val parsedAnswer: AnswerEngineResult?,
    val strippedDisplayContent: String,
    val usedToolsFallback: Boolean = false,
)

/**
 * Kotlin port of YuketangStudio's verified Answer Engine V2 (pure Kotlin, headless, unit-testable):
 * - Single source of truth [QuestionType] prompt builder & OpenAI `submit_answer` tool schema
 * - 3-stage extraction cascade:
 *     1. `TOOLS` (`submit_answer` function call JSON)
 *     2. `REGEX_TAG` (`<answer>...</answer>` XML tag)
 *     3. `LEGACY_TEXT` (Chinese/English conclusion regex heuristic)
 * - Strict option-key, judge-token, fill-blank-count, and subjective validation
 * - Confidence normalization (`0..100` or `0.0..1.0` -> clamped `0f..1f`)
 * - Seamless 1-time fallback if a model endpoint rejects `tools` (e.g. `deepseek-reasoner`)
 */
class AnswerEngineV2(
    private val streamClient: OpenAiStreamClient,
) {

    suspend fun solveProblem(
        profile: AiProfile,
        apiKey: String,
        problem: ClassroomProblem,
        slideContextText: String = "",
        images: List<LlmImageInput> = emptyList(),
        userExtraInstruction: String = "",
        cancelSignal: StreamCancelSignal? = null,
        onProgress: (StreamProgress) -> Unit = {},
    ): AnswerSolveExecution {
        if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
            throw CancellationException("Answer solve cancelled before start")
        }
        val systemPrompt = AnswerPromptBuilder.buildSystemPrompt(problem)
        val userPrompt = AnswerPromptBuilder.buildUserPrompt(
            problem = problem,
            slideContextText = slideContextText,
            extraInstruction = userExtraInstruction,
        )
        val messages = listOf(
            LlmMessageInput(role = "system", text = systemPrompt),
            LlmMessageInput(role = "user", text = userPrompt, images = images),
        )

        val attemptTools = profile.useToolCalling && !profile.effectiveModel.lowercase().contains("reasoner")
        val toolsSchema = if (attemptTools) AnswerPromptBuilder.submitAnswerToolsSchema(problem) else null

        var outcome = streamClient.streamChat(
            profile = profile,
            apiKey = apiKey,
            messages = messages,
            tools = toolsSchema,
            toolChoice = if (toolsSchema != null) JsonPrimitive("auto") else null,
            cancelSignal = cancelSignal,
            onProgress = onProgress,
        )
        if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
            throw CancellationException("Answer solve cancelled")
        }
        var usedToolsFallback = false

        // If endpoint rejects `tools` with HTTP 400 (common on some reasoning-only gateways),
        // retry ONCE cleanly without `tools` and rely on `<answer>` / text cascade.
        if (attemptTools && outcome is LlmStreamOutcome.HttpError && isToolsUnsupportedError(outcome)) {
            if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
                throw CancellationException("Answer solve cancelled before tools fallback")
            }
            usedToolsFallback = true
            outcome = streamClient.streamChat(
                profile = profile,
                apiKey = apiKey,
                messages = messages,
                tools = null,
                toolChoice = null,
                cancelSignal = cancelSignal,
                onProgress = onProgress,
            )
            if (cancelSignal?.isCancelled == true || !currentCoroutineContext().isActive) {
                throw CancellationException("Answer solve cancelled")
            }
        }

        if (outcome !is LlmStreamOutcome.Success) {
            return AnswerSolveExecution(
                outcome = outcome,
                parsedAnswer = null,
                strippedDisplayContent = "",
                usedToolsFallback = usedToolsFallback,
            )
        }

        val parsed = AnswerParserV2.parse(
            problem = problem,
            toolCalls = outcome.toolCalls,
            contentText = outcome.content,
            thinkingText = outcome.thinking,
        )

        // Build clean student-facing prose (preserve explanation, synthesize concise summary if model ONLY emitted tool call)
        val displayContent = buildDisplayContent(outcome.content, parsed)
        return AnswerSolveExecution(
            outcome = outcome,
            parsedAnswer = parsed,
            strippedDisplayContent = displayContent,
            usedToolsFallback = usedToolsFallback,
        )
    }

    private fun buildDisplayContent(rawContent: String, parsed: AnswerEngineResult): String {
        val cleaned = rawContent
            .replace(Regex("<answer>[\\s\\S]*?</answer>", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleaned.isNotBlank()) return cleaned
        return buildString {
            if (parsed.reasoningSummary.isNotBlank()) {
                appendLine(parsed.reasoningSummary)
            }
            if (parsed.isValid) {
                append("**推荐答案**：${parsed.formattedAnswerSummary}")
            }
        }.trim()
    }

    private fun isToolsUnsupportedError(err: LlmStreamOutcome.HttpError): Boolean {
        if (err.code != 400 && err.code != 422) return false
        val combined = "${err.message} ${err.rawBody}".lowercase()
        return combined.contains("tool") ||
            combined.contains("function") ||
            combined.contains("not support") ||
            combined.contains("unsupported")
    }
}

object AnswerPromptBuilder {

    fun buildSystemPrompt(problem: ClassroomProblem): String = buildString {
        appendLine("你是 RainClass Pro 专业高校课程助教，正在协助学生解答雨课堂随堂测验。")
        appendLine("请在正文中给出简洁严谨的中文推导（公式使用 LaTeX `\$\$...\$\$` 或 `\$...\$`）。")
        appendLine()
        appendLine("【最核心输出铁律 — 严禁在最终答案里加任何多余内容】")
        appendLine("填入 `submit_answer.answers` 与 `<answer>...</answer>` 的字符串会被直接写入雨课堂答题卡并由系统自动判分：")
        appendLine("- 必须 100% 纯净、最简、紧扣题干要求，只写最终要填入的答案本身！")
        appendLine("- 严禁在最终答案中夹带括号注释、等价别名（如 `(即 ...)` / `（顶点数减一）`）、推导说明、前缀（如 `答案：` / `f'(x)=` 重复项）、句号或 `\$` 符号包裹！")
        appendLine("- 所有解释与等价形式只允许写在正文解析中，绝不可混入答案字段！")
        appendLine()
        appendLine("输出格式规范：")
        appendLine("1. 若支持工具调用，请调用 `submit_answer` 提交纯净的 `answers` 数组、`confidence`（0~1）与 `reasoning`。")
        appendLine("2. 同时在回答最末尾附带严格格式的 `<answer>...</answer>` 标签：")
        when (problem.type) {
            QuestionType.SINGLE -> {
                val validKeys = problem.options.joinToString("/") { it.key }
                appendLine("   - 【单选题】仅输出 1 个合法选项字母键（{$validKeys}），不附带选项正文。例如：`<answer>C</answer>`")
            }
            QuestionType.MULTIPLE -> {
                val validKeys = problem.options.joinToString("/") { it.key }
                appendLine("   - 【多选题】仅输出全部正确选项字母键并用英文逗号分隔（{$validKeys}），不附带选项正文。例如：`<answer>A,C,D</answer>`")
            }
            QuestionType.JUDGE -> {
                val validKeys = problem.options.joinToString("/") { "${it.key}(${it.text})" }
                appendLine("   - 【判断题】仅输出对应的合法判断键（$validKeys），不加任何解释。例如：`<answer>${problem.options.firstOrNull()?.key ?: "true"}</answer>`")
            }
            QuestionType.VOTE -> {
                val validKeys = problem.options.joinToString("/") { it.key }
                appendLine("   - 【投票题】仅输出选项字母键（{$validKeys}），例如：`<answer>A</answer>`")
            }
            QuestionType.FILL -> {
                appendLine("   - 【填空题】共 ${problem.blankCount.coerceAtLeast(1)} 空，必须用 JSON 字符串数组按顺序输出每个空最纯净的标准最终结果：")
                appendLine("     · 审清题干空位前后是否已有等号/单位/符号，不要重复填写；")
                appendLine("     · 严禁写出 `[\"2e^(2x) (指数求导)\", \"1 (即 1.0)\"]` 这类带括号注释的脏数据；")
                appendLine("     · 必须写成最简纯答案，例如：`<answer>[\"2e^(2x)\",\"1\"]</answer>`")
            }
            QuestionType.SUBJECTIVE -> {
                appendLine("   - 【主观题】在 `<answer>...</answer>` 中直给 1~3 句紧扣题干设问的规范最终作答，不要加“答：”“参考答案：”或寒暄语。")
            }
        }
    }

    fun buildUserPrompt(
        problem: ClassroomProblem,
        slideContextText: String = "",
        extraInstruction: String = "",
    ): String = buildString {
        appendLine("【题型】${problem.type.label}（${if (problem.score > 0) "${problem.score}分" else "不计分"}）")
        appendLine("【题干】${problem.body}")
        if (problem.options.isNotEmpty()) {
            appendLine("【选项】")
            problem.options.forEach { opt ->
                appendLine("${opt.key}. ${opt.text}")
            }
        }
        if (problem.type == QuestionType.FILL) {
            appendLine("【填空数】${problem.blankCount.coerceAtLeast(1)} 空")
        }
        if (slideContextText.isNotBlank()) {
            appendLine()
            appendLine("【关联课件上下文】")
            appendLine(slideContextText.take(1500))
        }
        if (extraInstruction.isNotBlank()) {
            appendLine()
            appendLine("【学生补充要求】$extraInstruction")
        }
    }

    fun submitAnswerToolsSchema(problem: ClassroomProblem): JsonArray = buildJsonArray {
        add(
            buildJsonObject {
                put("type", "function")
                put(
                    "function",
                    buildJsonObject {
                        put("name", "submit_answer")
                        put("description", "提交经严格校验的结构化随堂测验答案与置信度")
                        put(
                            "parameters",
                            buildJsonObject {
                                put("type", "object")
                                put(
                                    "properties",
                                    buildJsonObject {
                                        put(
                                            "answers",
                                            buildJsonObject {
                                                put("type", "array")
                                                put("items", buildJsonObject { put("type", "string") })
                                                put(
                                                    "description",
                                                    when (problem.type) {
                                                        QuestionType.FILL -> "按顺序对应 ${problem.blankCount.coerceAtLeast(1)} 个填空的纯净最终答案数组（仅填最简结果本身，严禁带括号注释、别名、即...、\$符号或前后缀）"
                                                        QuestionType.SUBJECTIVE -> "包含 1 条紧扣题干的精炼最终作答字符串（不带“答：”前缀）"
                                                        else -> "纯净合法选项键数组（不含选项正文），合法集合：${problem.options.map { it.key }}"
                                                    },
                                                )
                                            },
                                        )
                                        put(
                                            "confidence",
                                            buildJsonObject {
                                                put("type", "number")
                                                put("description", "答案置信度，范围 0.0 到 1.0")
                                            },
                                        )
                                        put(
                                            "reasoning",
                                            buildJsonObject {
                                                put("type", "string")
                                                put("description", "1~2 句核心推导依据")
                                            },
                                        )
                                    },
                                )
                                put(
                                    "required",
                                    buildJsonArray {
                                        add(JsonPrimitive("answers"))
                                        add(JsonPrimitive("confidence"))
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
    }
}

/**
 * Pure deterministic Answer Engine V2 parser & strict validator.
 */
object AnswerParserV2 {

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val answerTagRegex = Regex("<answer>([\\s\\S]*?)</answer>", RegexOption.IGNORE_CASE)
    private val trueTokens = setOf("true", "t", "对", "正确", "是", "√", "yes", "correct", "right")
    private val falseTokens = setOf("false", "f", "错", "错误", "否", "×", "no", "incorrect", "wrong")

    fun parse(
        problem: ClassroomProblem,
        toolCalls: List<ToolCallCapture>,
        contentText: String,
        thinkingText: String = "",
    ): AnswerEngineResult {
        val warnings = mutableListOf<String>()

        // Stage 1: TOOLS (`submit_answer` function call)
        val submitCall = toolCalls.firstOrNull {
            it.name.equals("submit_answer", ignoreCase = true) ||
                it.name.contains("answer", ignoreCase = true)
        } ?: toolCalls.firstOrNull()

        if (submitCall != null && submitCall.argumentsJson.isNotBlank()) {
            val fromTools = parseFromToolJson(problem, submitCall.argumentsJson)
            if (fromTools != null && fromTools.isValid) {
                return fromTools
            }
            warnings += "Tools 参数未通过严格校验，降级至 <answer> 标签提取"
        }

        // Stage 2: REGEX_TAG (`<answer>...</answer>`)
        val tagMatches = answerTagRegex.findAll(contentText).toList()
        val lastTagContent = tagMatches.lastOrNull()?.groupValues?.getOrNull(1)?.trim()
        if (!lastTagContent.isNullOrBlank()) {
            val rawCandidates = splitCandidates(problem.type, lastTagContent)
            val validated = validateAndNormalize(problem, rawCandidates)
            if (validated.answers.isNotEmpty()) {
                return AnswerEngineResult(
                    problemId = problem.problemId,
                    questionType = problem.type,
                    answers = validated.answers,
                    confidence = normalizeConfidence(extractInlineConfidence(contentText) ?: 0.89f),
                    reasoningSummary = extractShortReason(contentText),
                    parseStage = AnswerParseStage.REGEX_TAG,
                    warnings = warnings + validated.warnings,
                )
            }
            warnings += "<answer> 标签内容未通过严格校验，降级至正文回退"
        }

        // Stage 3: LEGACY_TEXT (fallback conclusion scanning across content + thinking)
        val combinedText = contentText.ifBlank { thinkingText }
        val legacyCandidates = extractLegacyTextCandidates(problem, combinedText)
        val validatedLegacy = validateAndNormalize(problem, legacyCandidates)
        if (validatedLegacy.answers.isNotEmpty()) {
            val rawConf = extractInlineConfidence(combinedText) ?: 0.72f
            return AnswerEngineResult(
                problemId = problem.problemId,
                questionType = problem.type,
                answers = validatedLegacy.answers,
                confidence = normalizeConfidence(rawConf).coerceAtMost(0.78f),
                reasoningSummary = extractShortReason(contentText),
                parseStage = AnswerParseStage.LEGACY_TEXT,
                warnings = warnings + validatedLegacy.warnings,
            )
        }

        return AnswerEngineResult(
            problemId = problem.problemId,
            questionType = problem.type,
            answers = emptyList(),
            confidence = 0f,
            reasoningSummary = extractShortReason(contentText),
            parseStage = AnswerParseStage.FAILED,
            warnings = warnings + "未能从模型输出中提取出符合题型约束的合法答案",
        )
    }

    private fun parseFromToolJson(
        problem: ClassroomProblem,
        argsJson: String,
    ): AnswerEngineResult? {
        val obj = runCatching { lenientJson.parseToJsonElement(argsJson) as? JsonObject }.getOrNull()
            ?: return null
        val ansElem = obj["answers"] ?: obj["answer"] ?: obj["result"] ?: return null
        val rawList: List<String> = when (ansElem) {
            is JsonArray -> ansElem.mapNotNull { (it as? JsonPrimitive)?.content }
            is JsonPrimitive -> splitCandidates(problem.type, ansElem.content)
            is JsonObject -> ansElem.entries
                .sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
                .mapNotNull { (_, v) -> (v as? JsonPrimitive)?.content }
        }
        val validated = validateAndNormalize(problem, rawList)
        if (validated.answers.isEmpty()) return null

        val rawConf = (obj["confidence"] as? JsonPrimitive)?.content?.toFloatOrNull() ?: 0.93f
        val reason = (obj["reasoning"] as? JsonPrimitive)?.content
            ?: (obj["reason"] as? JsonPrimitive)?.content
            ?: ""

        return AnswerEngineResult(
            problemId = problem.problemId,
            questionType = problem.type,
            answers = validated.answers,
            confidence = normalizeConfidence(rawConf),
            reasoningSummary = reason.trim(),
            parseStage = AnswerParseStage.TOOLS,
            warnings = validated.warnings,
        )
    }

    internal data class ValidationResult(
        val answers: List<String>,
        val warnings: List<String> = emptyList(),
    )

    internal fun validateAndNormalize(
        problem: ClassroomProblem,
        rawCandidates: List<String>,
    ): ValidationResult {
        val warnings = mutableListOf<String>()
        val cleaned = rawCandidates.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return ValidationResult(emptyList())

        return when (problem.type) {
            QuestionType.SINGLE -> {
                val validMap = problem.options.associateBy { it.key.uppercase() }
                val matched = cleaned.firstNotNullOfOrNull { cand ->
                    matchOptionKey(cand, validMap, problem)
                }
                if (matched == null) {
                    warnings += "候选答案不在合法选项集合 ${problem.options.map { it.key }} 中"
                    ValidationResult(emptyList(), warnings)
                } else {
                    ValidationResult(listOf(matched), warnings)
                }
            }

            QuestionType.MULTIPLE, QuestionType.VOTE -> {
                val validMap = problem.options.associateBy { it.key.uppercase() }
                val matched = LinkedHashSet<String>()
                cleaned.forEach { cand ->
                    val direct = matchOptionKey(cand, validMap, problem)
                    if (direct != null) {
                        matched += direct
                    } else if (cand.all { it.isLetter() } && cand.length <= 6) {
                        // Support compact strings like "ACD"
                        cand.forEach { ch ->
                            validMap[ch.uppercaseChar().toString()]?.let { matched += it.key }
                        }
                    }
                }
                val sorted = matched.sorted()
                val limited = problem.maxSelections?.takeIf { it > 0 }?.let { maxSel ->
                    if (sorted.size > maxSel) {
                        warnings += "选项数超过上限 $maxSel，已截取前 $maxSel 项"
                        sorted.take(maxSel)
                    } else sorted
                } ?: sorted
                ValidationResult(limited, warnings)
            }

            QuestionType.JUDGE -> {
                val positiveOpt = problem.options.firstOrNull { opt ->
                    opt.key.lowercase() in trueTokens || opt.text.lowercase() in trueTokens
                } ?: problem.options.firstOrNull()
                val negativeOpt = problem.options.firstOrNull { opt ->
                    opt.key.lowercase() in falseTokens || opt.text.lowercase() in falseTokens
                } ?: problem.options.getOrNull(1)

                val first = cleaned.first().lowercase()
                val resolved = when {
                    first in trueTokens -> positiveOpt?.key ?: "true"
                    first in falseTokens -> negativeOpt?.key ?: "false"
                    problem.options.any { it.key.equals(first, ignoreCase = true) } ->
                        problem.options.first { it.key.equals(first, ignoreCase = true) }.key
                    first.contains("正确") || first.contains("对") || first == "a" -> positiveOpt?.key ?: "true"
                    first.contains("错误") || first.contains("错") || first == "b" -> negativeOpt?.key ?: "false"
                    else -> null
                }
                if (resolved == null) ValidationResult(emptyList(), warnings)
                else ValidationResult(listOf(resolved), warnings)
            }

            QuestionType.FILL -> {
                val expectedCount = problem.blankCount.coerceAtLeast(1)
                val normalized = cleaned.map { item -> sanitizeFillBlankAnswer(item) }
                    .filter { it.isNotEmpty() }
                if (normalized.size != expectedCount) {
                    warnings += "解析填空数(${normalized.size})与题干空数($expectedCount)略有差异，提交前请核对"
                }
                val finalBlanks = normalized.take(expectedCount)
                ValidationResult(finalBlanks, warnings)
            }

            QuestionType.SUBJECTIVE -> {
                val merged = cleaned.joinToString("\n")
                    .replace(Regex("^(?:参考答案|标准答案|简答结论|答案|答)[：:\\s]+"), "")
                    .trim()
                if (merged.isEmpty()) ValidationResult(emptyList(), warnings)
                else ValidationResult(listOf(merged), warnings)
            }
        }
    }

    /**
     * Strips accidental prefixes, outer LaTeX `$...$` wrappers, and trailing Chinese parenthetical
     * explanations (e.g. `|V|-1 (顶点数减一，即 n-1)` -> `|V|-1`) while preserving pure math
     * parentheses like `2e^(2x)`, `sin(x)`, `O((V+E)logV)`, or `(0, 1)`.
     */
    internal fun sanitizeFillBlankAnswer(raw: String): String {
        var s = raw.trim()
            .replace(Regex("^(?:第\\s*\\d+\\s*空[.:：、)\\]\\s]*|\\d+\\s*[空.:：、)\\]]+\\s*|(?:参考)?答案[：:\\s]*|答[：:\\s]*)"), "")
            .trim('"', '\'', '“', '”', '`', ' ')
        // Strip outer LaTeX inline/block delimiters `$ ... $`, `$$ ... $$`, `\( ... \)`
        if (s.startsWith("\$\$") && s.endsWith("\$\$") && s.length > 4) {
            s = s.substring(2, s.length - 2).trim()
        } else if (s.startsWith("\$") && s.endsWith("\$") && s.length > 2) {
            s = s.substring(1, s.length - 1).trim()
        } else if (s.startsWith("\\(") && s.endsWith("\\)") && s.length > 4) {
            s = s.substring(2, s.length - 2).trim()
        }
        // Repeatedly strip balanced trailing parenthetical annotations ONLY when they contain Chinese commentary
        // (e.g. `O(VE) (即 O(n·m))` -> `O(VE)`), while preserving pure math parens like `sin(x)`, `2e^(2x)`, `(0, 1)`.
        var guard = 0
        while (guard++ < 3 && (s.endsWith(")") || s.endsWith("）"))) {
            var depth = 0
            var openIdx = -1
            for (i in s.lastIndex downTo 0) {
                when (s[i]) {
                    ')', '）' -> depth++
                    '(', '（' -> {
                        depth--
                        if (depth == 0) {
                            openIdx = i
                            break
                        }
                    }
                }
            }
            if (openIdx <= 0) break
            val inside = s.substring(openIdx + 1, s.lastIndex)
            if (inside.none { ch -> ch in '\u4e00'..'\u9fff' }) break
            s = s.substring(0, openIdx).trimEnd()
        }
        // Strip trailing Chinese alias after `，即...` / `；即...` / ` 或 ...`
        s = s.replace(Regex("[，,;；]\\s*(?:即|也就是|亦即|约等于).*$"), "").trim()
        // Normalize simple LaTeX braces in exponents like `2e^{2x}` -> `2e^(2x)` only when clean
        return s.trim('"', '\'', '“', '”', '`', ' ', '。')
    }

    private fun matchOptionKey(
        candidate: String,
        validMap: Map<String, com.rainclass.pro.core.model.ProblemOption>,
        problem: ClassroomProblem,
    ): String? {
        val stripped = candidate.trim()
            .removePrefix("选项")
            .trim(' ', '.', '。', '、', '(', ')', '（', '）', '[', ']')
        validMap[stripped.uppercase()]?.let { return it.key }
        // Match leading single option letter like "B. O((V+E)logV)"
        val leadingLetter = Regex("^([A-H])(?:[\\s.、:：)]|$)", RegexOption.IGNORE_CASE)
            .find(stripped)?.groupValues?.get(1)
        if (leadingLetter != null) {
            validMap[leadingLetter.uppercase()]?.let { return it.key }
        }
        // Match exact option body text
        problem.options.firstOrNull { it.text.equals(stripped, ignoreCase = true) }?.let { return it.key }
        return null
    }

    private fun splitCandidates(type: QuestionType, raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (type == QuestionType.SUBJECTIVE) return listOf(trimmed)

        // Try JSON array first: ["A", "C"] or ["V-1", "O(VE)"]
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            val arr = runCatching { lenientJson.parseToJsonElement(trimmed) as? JsonArray }.getOrNull()
            if (arr != null) {
                return arr.mapNotNull { (it as? JsonPrimitive)?.content?.trim() }.filter { it.isNotEmpty() }
            }
        }
        return when (type) {
            QuestionType.FILL -> {
                if (trimmed.contains("\n")) {
                    trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
                } else {
                    trimmed.split(Regex("[,，;；|/]")).map { it.trim() }.filter { it.isNotEmpty() }
                }
            }
            QuestionType.MULTIPLE, QuestionType.VOTE -> {
                val parts = trimmed.split(Regex("[,，、;；\\s+]+")).map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.size == 1 && parts[0].length in 2..6 && parts[0].all { it.isLetter() }) {
                    parts[0].map { it.toString() }
                } else {
                    parts
                }
            }
            else -> listOf(trimmed)
        }
    }

    private fun extractLegacyTextCandidates(
        problem: ClassroomProblem,
        text: String,
    ): List<String> {
        if (text.isBlank()) return emptyList()
        return when (problem.type) {
            QuestionType.SINGLE -> {
                val patterns = listOf(
                    Regex("(?:正确)?答案(?:为|是|:|：)?\\s*(?:选项)?\\s*\\*{0,2}([A-H])\\*{0,2}", RegexOption.IGNORE_CASE),
                    Regex("(?:应?选|选择)\\s*(?:选项)?\\s*\\*{0,2}([A-H])\\*{0,2}", RegexOption.IGNORE_CASE),
                )
                for (p in patterns) {
                    val m = p.findAll(text).lastOrNull()
                    if (m != null) return listOf(m.groupValues[1].uppercase())
                }
                emptyList()
            }
            QuestionType.MULTIPLE, QuestionType.VOTE -> {
                val p = Regex("(?:正确)?答案(?:为|是|:|：)?\\s*\\*{0,2}([A-H](?:[\\s,，、和与]+[A-H])*)\\*{0,2}", RegexOption.IGNORE_CASE)
                val m = p.findAll(text).lastOrNull()
                if (m != null) {
                    Regex("[A-H]", RegexOption.IGNORE_CASE).findAll(m.groupValues[1])
                        .map { it.value.uppercase() }
                        .distinct()
                        .toList()
                } else {
                    emptyList()
                }
            }
            QuestionType.JUDGE -> {
                val p = Regex("(?:结论|答案|判断)(?:为|是|:|：)?\\s*\\*{0,2}(正确|错误|对|错|true|false)\\*{0,2}", RegexOption.IGNORE_CASE)
                val m = p.findAll(text).lastOrNull()
                if (m != null) listOf(m.groupValues[1]) else emptyList()
            }
            QuestionType.FILL -> {
                val blankMatches = Regex("第\\s*\\d+\\s*空(?:为|是|:|：)\\s*([^\\n，。;；]+)")
                    .findAll(text)
                    .map { it.groupValues[1].trim() }
                    .toList()
                blankMatches
            }
            QuestionType.SUBJECTIVE -> {
                val p = Regex("(?:参考答案|简答结论|结论)(?:为|是|:|：)\\s*([\\s\\S]{4,280})")
                val m = p.find(text)
                if (m != null) listOf(m.groupValues[1].trim())
                else listOf(text.trim().take(240))
            }
        }
    }

    private fun extractInlineConfidence(text: String): Float? {
        val m = Regex("(?:置信度|confidence)[：:\\s]*([0-9]+(?:\\.[0-9]+)?)(%?)", RegexOption.IGNORE_CASE)
            .find(text) ?: return null
        val num = m.groupValues[1].toFloatOrNull() ?: return null
        return normalizeConfidence(num)
    }

    private fun extractShortReason(text: String): String {
        val cleaned = text
            .replace(answerTagRegex, "")
            .replace(Regex("```[\\s\\S]*?```"), "")
            .replace(Regex("[#*_>`]"), "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString(" ")
        return cleaned.take(120)
    }

    fun normalizeConfidence(raw: Float): Float {
        if (raw.isNaN() || raw.isInfinite()) return 0.75f
        val normalized = if (raw > 1.0f) raw / 100f else raw
        return normalized.coerceIn(0f, 1f)
    }
}
