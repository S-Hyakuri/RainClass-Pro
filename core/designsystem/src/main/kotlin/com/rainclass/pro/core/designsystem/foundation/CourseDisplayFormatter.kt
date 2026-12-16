package com.rainclass.pro.core.designsystem.foundation

/**
 * Formatted display representation of a Rain Classroom course that reduces visual noise from
 * university-generated term prefixes, course codes, and redundant classroom identifiers while
 * preserving complete original metadata for on-demand inspection.
 */
data class CourseDisplayInfo(
    val displayTitle: String,
    val secondaryMeta: String,
    val originalTitle: String,
    val originalClassName: String,
    val termLabel: String,
    val courseCode: String,
    val hasHiddenDetails: Boolean,
)

object CourseDisplayFormatter {

    // Matches leading academic term prefixes like "[2025-2026-2] ", "2026春-", "2025-2026学年第二学期_"
    private val leadingTermRegex = Regex(
        """^\s*[\[\(【（]?(?:20\d{2}(?:[-—/]\d{2,4})?(?:学年)?(?:第[一二三123]学期|春|秋|夏|冬|春季学期|秋季学期|[-_][123]))[\]\)】）]?\s*[-_·:：/]*\s*""",
    )

    // Matches trailing bracketed system codes like "(202520262-CS101-01)", "[01020304]", "（2026012345）"
    private val trailingBracketCodeRegex = Regex(
        """\s*[\[\(【（]\s*(?:20\d{2}[-_A-Za-z0-9]{4,}|[A-Za-z]{0,4}\d{5,}[-_A-Za-z0-9]*)\s*[\]\)】）]\s*$""",
    )

    // Matches trailing dash/underscore separated numeric/alphanumeric course codes like "-01020304" or "_CS1001_02"
    private val trailingDelimitedCodeRegex = Regex(
        """\s*[-_]\s*([A-Za-z]{0,4}\d{5,}[-_A-Za-z0-9]*)\s*$""",
    )

    // Matches standalone inline numeric course codes inside className
    private val codeTokenRegex = Regex("""\b(?:20\d{2}[-_]\d{4}[-_]\d+|[A-Za-z]{0,4}\d{6,}[-_A-Za-z0-9]*)\b""")

    // Matches teaching class suffixes like "-教学班01", "[02班]", "_班1"
    private val trailingClassTagRegex = Regex(
        """\s*(?:[-_]\s*|[\[\(【（]\s*)((?:教学)?\d{0,3}班\d{0,3}|教学班\s*\d+|合班\s*\d+)\s*[\]\)】）]?\s*$""",
    )

    private val pureCodeOrNoiseRegex = Regex("""^[A-Za-z0-9\-_./\s]+$""")

    fun format(
        rawName: String,
        rawClassName: String = "",
        rawTermName: String = "",
        skuId: String = "",
        classroomId: String = "",
        latestNote: String = "",
    ): CourseDisplayInfo {
        val originalName = rawName.trim().ifBlank { "未命名课程" }
        val originalClass = rawClassName.trim()
        val originalTerm = rawTermName.trim()

        var working = originalName
        var extractedTerm = originalTerm
        var extractedCode = ""
        var extractedClassTag = ""

        // 1. Strip leading term prefix if present
        leadingTermRegex.find(working)?.let { match ->
            val remainder = working.removeRange(match.range).trim()
            if (remainder.length >= 2) {
                if (extractedTerm.isBlank()) {
                    extractedTerm = match.value
                        .trim()
                        .trim('[', ']', '(', ')', '【', '】', '（', '）', '-', '_', '·', ':', '：', '/')
                }
                working = remainder
            }
        }

        // 2. Iteratively strip trailing system codes & class tags while preserving core course title
        repeat(3) {
            var changed = false

            trailingClassTagRegex.find(working)?.let { match ->
                val remainder = working.removeRange(match.range).trim()
                if (remainder.length >= 2) {
                    if (extractedClassTag.isBlank()) {
                        extractedClassTag = match.groupValues[1].trim()
                    }
                    working = remainder
                    changed = true
                }
            }

            trailingBracketCodeRegex.find(working)?.let { match ->
                val remainder = working.removeRange(match.range).trim()
                if (remainder.length >= 2) {
                    if (extractedCode.isBlank()) {
                        extractedCode = match.value.trim().trim('[', ']', '(', ')', '【', '】', '（', '）').trim()
                    }
                    working = remainder
                    changed = true
                }
            }

            trailingDelimitedCodeRegex.find(working)?.let { match ->
                val remainder = working.removeRange(match.range).trim()
                if (remainder.length >= 2) {
                    if (extractedCode.isBlank()) {
                        extractedCode = match.groupValues[1].trim()
                    }
                    working = remainder
                    changed = true
                }
            }

            if (!changed) return@repeat
        }

        val cleanedTitle = working.ifBlank { originalName }

        // 3. Clean className: drop duplicates of course name or raw long system IDs
        val cleanClassLabel = cleanClassName(
            rawClass = originalClass,
            displayTitle = cleanedTitle,
            originalName = originalName,
            onCodeExtracted = { if (extractedCode.isBlank()) extractedCode = it },
        ).ifBlank { extractedClassTag }

        // 4. Build calm secondary line (class / term, or meaningful live note)
        val secondaryParts = buildList {
            if (cleanClassLabel.isNotBlank()) add(cleanClassLabel)
            if (extractedTerm.isNotBlank() && !cleanClassLabel.contains(extractedTerm)) add(extractedTerm)
        }
        val secondaryMeta = secondaryParts.joinToString(" · ").ifBlank {
            latestNote.trim().takeIf {
                it.isNotBlank() &&
                    it != "0" &&
                    !it.startsWith("点击查看") &&
                    !it.equals(originalName, ignoreCase = true) &&
                    !it.equals(cleanedTitle, ignoreCase = true) &&
                    !pureCodeOrNoiseRegex.matches(it)
            }.orEmpty()
        }

        val finalCode = extractedCode.ifBlank {
            skuId.trim().takeIf { it.isNotBlank() } ?: classroomId.trim()
        }

        val hasHiddenDetails = cleanedTitle != originalName ||
            (originalClass.isNotBlank() && originalClass != cleanClassLabel) ||
            extractedCode.isNotBlank()

        return CourseDisplayInfo(
            displayTitle = cleanedTitle,
            secondaryMeta = secondaryMeta,
            originalTitle = originalName,
            originalClassName = originalClass,
            termLabel = extractedTerm,
            courseCode = finalCode,
            hasHiddenDetails = hasHiddenDetails,
        )
    }

    private fun cleanClassName(
        rawClass: String,
        displayTitle: String,
        originalName: String,
        onCodeExtracted: (String) -> Unit,
    ): String {
        if (rawClass.isBlank()) return ""
        if (rawClass.equals(displayTitle, ignoreCase = true) || rawClass.equals(originalName, ignoreCase = true)) {
            return ""
        }
        codeTokenRegex.find(rawClass)?.let { onCodeExtracted(it.value) }
        // Hide purely numeric/alphanumeric system class IDs like "202520262-01234567"
        if (pureCodeOrNoiseRegex.matches(rawClass) && rawClass.count { it.isDigit() } >= 5) {
            return ""
        }
        var cleaned = rawClass
        cleaned = leadingTermRegex.replace(cleaned, "").trim()
        cleaned = trailingBracketCodeRegex.replace(cleaned, "").trim()
        cleaned = trailingDelimitedCodeRegex.replace(cleaned, "").trim()
        if (cleaned.startsWith(displayTitle)) {
            cleaned = cleaned.removePrefix(displayTitle).trim('-', '_', '·', ' ', '(', ')', '（', '）')
        }
        if (cleaned.isBlank() || cleaned.equals(displayTitle, ignoreCase = true)) return ""
        if (pureCodeOrNoiseRegex.matches(cleaned) && cleaned.count { it.isDigit() } >= 5) return ""
        return cleaned
    }
}
