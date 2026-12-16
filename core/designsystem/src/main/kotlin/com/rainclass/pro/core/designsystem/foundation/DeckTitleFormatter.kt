package com.rainclass.pro.core.designsystem.foundation

/**
 * Formats verbose university/Rain Classroom slide deck filenames into clean chapter headings
 * while retaining the full original title for detail sheets, sharing, and PDF filenames.
 */
data class DeckDisplayInfo(
    val displayTitle: String,
    val originalTitle: String,
    val hasTrimmedPrefix: Boolean,
)

object DeckTitleFormatter {

    // Strips file extensions (.pptx, .ppt, .pdf)
    private val fileExtensionRegex = Regex("""(?i)\.(?:pptx?|pdf)$""")

    // Strips leading numeric/date/course-code prefixes like "20260312_", "01-", "[2025-2026-2] "
    private val leadingTermOrDateRegex = Regex(
        """^\s*[\[\(【（]?(?:20\d{2}(?:[-—/]\d{2,4})?(?:学年)?(?:第[一二三123]学期|春|秋|夏|冬|[-_][123])|20\d{6})[\]\)】）]?\s*[-_·:：/\s]+""",
    )

    // Strips repeated course-code prefixes like "CS101_01_" or "01020304-"
    private val leadingCodeRegex = Regex("""^\s*(?:[A-Za-z]{1,4}\d{3,8}|\d{6,12})\s*[-_·:：/\s]+""")

    // Collapses redundant whitespace & decorative underscores
    private val multiSpaceRegex = Regex("""\s{2,}""")

    fun format(
        rawTitle: String,
        courseName: String = "",
    ): DeckDisplayInfo {
        val original = rawTitle.trim().ifBlank { "未命名课件" }
        var working = fileExtensionRegex.replace(original, "").trim()

        // 1. Remove leading term or 8-digit date stamps if meaningful title remains
        leadingTermOrDateRegex.find(working)?.let { match ->
            val remainder = working.removeRange(match.range).trim()
            if (remainder.length >= 2) {
                working = remainder
            }
        }

        // 2. Remove leading system course codes
        leadingCodeRegex.find(working)?.let { match ->
            val remainder = working.removeRange(match.range).trim()
            if (remainder.length >= 2) {
                working = remainder
            }
        }

        // 3. Strip redundant course name prefix when inside a course-scoped deck list
        val cleanCourse = if (courseName.isNotBlank()) {
            CourseDisplayFormatter.format(rawName = courseName).displayTitle
        } else {
            ""
        }
        val prefixesToCheck = listOf(courseName.trim(), cleanCourse)
            .filter { it.length >= 2 }
            .distinct()
        for (prefix in prefixesToCheck) {
            if (working.startsWith(prefix, ignoreCase = true) && working.length > prefix.length + 2) {
                val remainder = working.substring(prefix.length)
                    .trimStart('-', '_', '·', '—', ':', '：', '/', ' ', ')', '）', ']', '】')
                    .trim()
                if (remainder.length >= 2) {
                    working = remainder
                    break
                }
            }
        }

        // Replace standalone underscores between CJK characters/words with clean spacing
        if (working.contains('_') && !working.contains(' ')) {
            working = working.replace('_', ' ')
        }
        working = multiSpaceRegex.replace(working, " ").trim()

        val finalTitle = working.ifBlank { original }
        return DeckDisplayInfo(
            displayTitle = finalTitle,
            originalTitle = original,
            hasTrimmedPrefix = finalTitle != original,
        )
    }
}
