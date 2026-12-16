package com.rainclass.pro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =========================================================================
// Pure-Kotlin Recursive-Descent LaTeX AST (Depth-Bounded & Loop-Proof)
// =========================================================================

internal enum class MathAccentKind { BAR, HAT, VEC, TILDE, DOT, DDOT, UNDERLINE }

internal enum class MathMatrixKind { PLAIN, PAREN, BRACKET, VBAR, BRACE, CASES, ALIGNED }

internal sealed interface MathNode {
    data class Row(val items: List<MathNode>) : MathNode
    data class Text(
        val value: String,
        val italic: Boolean = false,
        val bold: Boolean = false,
        val isBigOp: Boolean = false,
    ) : MathNode
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode
    data class Sqrt(val index: MathNode?, val body: MathNode) : MathNode
    data class Script(val base: MathNode, val sub: MathNode?, val sup: MathNode?) : MathNode
    data class UnderOver(val base: MathNode, val under: MathNode?, val over: MathNode?) : MathNode
    data class Accent(val kind: MathAccentKind, val body: MathNode) : MathNode
    data class Delimited(val left: String, val right: String, val body: MathNode) : MathNode
    data class Matrix(val kind: MathMatrixKind, val rows: List<List<MathNode>>) : MathNode
    data class Boxed(val body: MathNode) : MathNode
    data class Space(val widthDp: Float) : MathNode
}

internal fun parseLatexAst(raw: String): MathNode {
    val cleaned = raw
        .replace("\r\n", "\n")
        .trim()
        .removePrefix("$$").removeSuffix("$$")
        .removePrefix("\\[").removeSuffix("\\]")
        .trim()
    if (cleaned.isEmpty()) return MathNode.Text("")
    return runCatching { LatexAstParser(cleaned, depth = 0).parseDocument() }
        .getOrElse { MathNode.Text(prettifyInlineMath(cleaned)) }
}

private class LatexAstParser(
    private val src: String,
    private val depth: Int = 0,
) {
    private var pos = 0

    fun parseDocument(): MathNode {
        if (depth >= MAX_RECURSION_DEPTH) {
            return MathNode.Text(prettifyInlineMath(src))
        }
        val lines = mutableListOf<MathNode>()
        var current = mutableListOf<MathNode>()
        while (pos < src.length) {
            skipWhitespace()
            if (pos >= src.length) break
            val startPos = pos
            if (peekTwo() == "\\\\") {
                pos += 2
                skipOptionalBracketArg()
                if (current.isNotEmpty()) {
                    lines += compactRow(current)
                    current = mutableListOf()
                }
                continue
            }
            val node = parseAtomWithScripts()
            if (node != null) {
                current += node
            } else if (pos == startPos) {
                pos++
            }
        }
        if (current.isNotEmpty()) {
            lines += compactRow(current)
        }
        return when (lines.size) {
            0 -> MathNode.Text("")
            1 -> lines.first()
            else -> MathNode.Matrix(MathMatrixKind.ALIGNED, lines.map { listOf(it) })
        }
    }

    private fun parseSequenceUntil(
        stopChars: Set<Char> = emptySet(),
        stopCommands: Set<String> = emptySet(),
    ): MathNode {
        val items = mutableListOf<MathNode>()
        while (pos < src.length) {
            skipWhitespace()
            if (pos >= src.length) break
            val ch = src[pos]
            if (ch in stopChars) break
            if (ch == '\\') {
                val cmd = peekCommandName()
                if (cmd != null && cmd in stopCommands) break
                if (cmd == "\\" && "\\\\" in stopCommands) break
            }
            val startPos = pos
            val node = parseAtomWithScripts()
            if (node != null) {
                items += node
            } else if (pos == startPos) {
                break
            }
        }
        return compactRow(items)
    }

    private fun parseAtomWithScripts(): MathNode? {
        val base = parsePrimaryAtom() ?: return null
        var sub: MathNode? = null
        var sup: MathNode? = null
        var forceLimits = isDisplayLimitOperator(base)

        while (pos < src.length) {
            skipWhitespace()
            if (pos >= src.length) break
            if (src.startsWith("\\limits", pos) && !isLetterAt(pos + 7)) {
                pos += 7
                forceLimits = true
                continue
            }
            if (src.startsWith("\\nolimits", pos) && !isLetterAt(pos + 9)) {
                pos += 9
                forceLimits = false
                continue
            }
            when (src[pos]) {
                '_' -> {
                    pos++
                    sub = parseScriptArg()
                }
                '^' -> {
                    pos++
                    sup = parseScriptArg()
                }
                '\'' -> {
                    pos++
                    var count = 1
                    while (pos < src.length && src[pos] == '\'') {
                        pos++
                        count++
                    }
                    val primes = "′".repeat(count)
                    sup = if (sup == null) MathNode.Text(primes) else MathNode.Row(listOf(sup, MathNode.Text(primes)))
                }
                else -> break
            }
        }

        if (sub == null && sup == null) return base
        return if (forceLimits) {
            MathNode.UnderOver(base = base, under = sub, over = sup)
        } else {
            MathNode.Script(base = base, sub = sub, sup = sup)
        }
    }

    private fun parseScriptArg(): MathNode {
        skipWhitespace()
        if (pos >= src.length) return MathNode.Text("")
        return if (src[pos] == '{') {
            parseBraceGroup()
        } else {
            parsePrimaryAtom() ?: MathNode.Text("")
        }
    }

    private fun parseBraceGroup(): MathNode {
        skipWhitespace()
        if (pos >= src.length) return MathNode.Text("")
        if (src[pos] != '{') return parsePrimaryAtom() ?: MathNode.Text("")
        pos++ // consume '{'
        val content = parseSequenceUntil(stopChars = setOf('}'))
        if (pos < src.length && src[pos] == '}') pos++
        return content
    }

    private fun parseRawBraceText(): String {
        skipWhitespace()
        if (pos >= src.length) return ""
        if (src[pos] != '{') {
            val ch = src[pos++]
            return ch.toString()
        }
        pos++
        val start = pos
        var braceDepth = 1
        while (pos < src.length && braceDepth > 0) {
            when (src[pos]) {
                '{' -> braceDepth++
                '}' -> braceDepth--
            }
            pos++
        }
        val end = if (braceDepth == 0) (pos - 1).coerceAtLeast(start) else pos
        return src.substring(start, end)
    }

    private fun skipOptionalBracketArg(): String? {
        skipWhitespace()
        if (pos >= src.length || src[pos] != '[') return null
        pos++
        val start = pos
        while (pos < src.length && src[pos] != ']') pos++
        val content = src.substring(start, pos)
        if (pos < src.length && src[pos] == ']') pos++
        return content
    }

    private fun parsePrimaryAtom(): MathNode? {
        skipWhitespace()
        if (pos >= src.length) return null
        val ch = src[pos]
        return when {
            ch == '{' -> parseBraceGroup()
            ch == '}' -> {
                pos++
                null
            }
            ch == '\\' -> parseCommand()
            ch == '&' -> {
                pos++
                MathNode.Space(8f)
            }
            ch == '~' -> {
                pos++
                MathNode.Space(6f)
            }
            ch.isDigit() -> {
                val start = pos
                while (pos < src.length && (src[pos].isDigit() || (src[pos] == '.' && pos + 1 < src.length && src[pos + 1].isDigit()))) {
                    pos++
                }
                MathNode.Text(src.substring(start, pos), italic = false)
            }
            ch in 'a'..'z' || ch in 'A'..'Z' -> {
                pos++
                MathNode.Text(ch.toString(), italic = true)
            }
            ch in setOf('+', '-', '=', '<', '>') -> {
                pos++
                val sym = if (ch == '-') "−" else ch.toString()
                MathNode.Text(" $sym ", italic = false)
            }
            ch == ',' || ch == ';' || ch == ':' -> {
                pos++
                MathNode.Text("$ch ", italic = false)
            }
            else -> {
                pos++
                MathNode.Text(ch.toString(), italic = false)
            }
        }
    }

    private fun parseCommand(): MathNode? {
        pos++ // consume '\'
        if (pos >= src.length) return null
        val first = src[pos]
        if (!first.isLetter()) {
            pos++
            return when (first) {
                ',' -> MathNode.Space(3f)
                ';', ':' -> MathNode.Space(5f)
                ' ' -> MathNode.Space(5f)
                '!' -> MathNode.Space(0f)
                '|' -> MathNode.Text("‖")
                '{', '}', '%', '$', '_', '#', '&' -> MathNode.Text(first.toString())
                '\\' -> MathNode.Space(6f)
                else -> MathNode.Text(first.toString())
            }
        }
        val start = pos
        while (pos < src.length && src[pos].isLetter()) pos++
        val cmd = src.substring(start, pos)

        return when (cmd) {
            "frac", "dfrac", "tfrac", "cfrac" -> {
                val num = parseBraceGroup()
                val den = parseBraceGroup()
                MathNode.Fraction(num, den)
            }
            "binom", "dbinom", "tbinom" -> {
                val top = parseBraceGroup()
                val bot = parseBraceGroup()
                MathNode.Delimited("(", ")", MathNode.Matrix(MathMatrixKind.PLAIN, listOf(listOf(top), listOf(bot))))
            }
            "sqrt" -> {
                val idxStr = skipOptionalBracketArg()
                val idxNode = idxStr?.takeIf { it.isNotBlank() }?.let {
                    LatexAstParser(it, depth = depth + 1).parseDocument()
                }
                val body = parseBraceGroup()
                MathNode.Sqrt(idxNode, body)
            }
            "overset", "stackrel" -> {
                val top = parseBraceGroup()
                val base = parseBraceGroup()
                MathNode.UnderOver(base = base, under = null, over = top)
            }
            "underset" -> {
                val bot = parseBraceGroup()
                val base = parseBraceGroup()
                MathNode.UnderOver(base = base, under = bot, over = null)
            }
            "xrightarrow", "xleftarrow" -> {
                val belowStr = skipOptionalBracketArg()
                val belowNode = belowStr?.takeIf { it.isNotBlank() }?.let {
                    LatexAstParser(it, depth = depth + 1).parseDocument()
                }
                val aboveNode = parseBraceGroup().takeUnless { it is MathNode.Text && it.value.isEmpty() }
                val arrow = MathNode.Text(if (cmd == "xrightarrow") " ⟶ " else " ⟵ ", italic = false)
                MathNode.UnderOver(base = arrow, under = belowNode, over = aboveNode)
            }
            "underbrace" -> {
                val body = parseBraceGroup()
                MathNode.Accent(MathAccentKind.UNDERLINE, body)
            }
            "overbrace" -> {
                val body = parseBraceGroup()
                MathNode.Accent(MathAccentKind.BAR, body)
            }
            "boxed" -> MathNode.Boxed(parseBraceGroup())
            "left" -> {
                val leftDelim = parseDelimiterToken()
                val inner = parseSequenceUntil(stopCommands = setOf("right"))
                if (src.startsWith("\\right", pos) && !isLetterAt(pos + 6)) {
                    pos += 6
                    val rightDelim = parseDelimiterToken()
                    MathNode.Delimited(leftDelim, rightDelim, inner)
                } else {
                    MathNode.Delimited(leftDelim, "", inner)
                }
            }
            "right" -> {
                parseDelimiterToken()
                null
            }
            "middle" -> {
                val d = parseDelimiterToken()
                if (d.isNotEmpty()) MathNode.Text(" $d ") else null
            }
            "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr",
            "displaystyle", "textstyle", "scriptstyle", "scriptscriptstyle",
            "limits", "nolimits", "nonumber", "notag", "allowbreak", "strut",
            -> null
            "operatorname" -> {
                val opText = parseRawBraceText()
                MathNode.Text(opText, italic = false)
            }
            "color" -> {
                parseRawBraceText()
                null
            }
            "textcolor", "colorbox" -> {
                parseRawBraceText()
                parseBraceGroup()
            }
            "hspace", "vspace", "phantom", "hphantom", "vphantom", "label" -> {
                parseRawBraceText()
                if (cmd == "hspace") MathNode.Space(8f) else null
            }
            "tag" -> {
                val tagText = parseRawBraceText().trim()
                if (tagText.isNotEmpty()) MathNode.Text("  ($tagText)", italic = false) else null
            }
            "pmod" -> {
                val modArg = parseBraceGroup()
                MathNode.Row(listOf(MathNode.Text(" (mod ", italic = false), modArg, MathNode.Text(")", italic = false)))
            }
            "cancel", "bcancel", "xcancel" -> parseBraceGroup()
            "begin" -> parseEnvironment()
            "text", "textrm", "mathsf", "texttt" -> {
                val rawText = parseRawBraceText()
                val cleanedText = if (rawText.contains('$') || rawText.contains('\\')) {
                    prettifyInlineMath(rawText.replace("$", ""))
                } else {
                    rawText
                }
                MathNode.Text(cleanedText, italic = false)
            }
            "mathrm" -> applyStyle(parseBraceGroup(), italic = false, bold = null)
            "textbf", "mathbf", "boldsymbol", "bm" -> applyStyle(parseBraceGroup(), italic = false, bold = true)
            "mathbb" -> {
                val rawLetter = parseRawBraceText().trim()
                val bb = BLACKBOARD_MAP[rawLetter] ?: rawLetter
                MathNode.Text(bb, italic = false, bold = true)
            }
            "mathcal", "mathscr", "mathfrak", "mathit" -> applyStyle(parseBraceGroup(), italic = true, bold = null)
            "bar", "overline" -> MathNode.Accent(MathAccentKind.BAR, parseBraceGroup())
            "underline" -> MathNode.Accent(MathAccentKind.UNDERLINE, parseBraceGroup())
            "hat", "widehat" -> MathNode.Accent(MathAccentKind.HAT, parseBraceGroup())
            "vec", "overrightarrow" -> MathNode.Accent(MathAccentKind.VEC, parseBraceGroup())
            "tilde", "widetilde" -> MathNode.Accent(MathAccentKind.TILDE, parseBraceGroup())
            "dot" -> MathNode.Accent(MathAccentKind.DOT, parseBraceGroup())
            "ddot" -> MathNode.Accent(MathAccentKind.DDOT, parseBraceGroup())
            "quad" -> MathNode.Space(12f)
            "qquad" -> MathNode.Space(22f)
            "enspace" -> MathNode.Space(8f)
            "thinspace" -> MathNode.Space(3f)
            "sum" -> MathNode.Text("∑", isBigOp = true)
            "prod" -> MathNode.Text("∏", isBigOp = true)
            "coprod" -> MathNode.Text("∐", isBigOp = true)
            "int" -> MathNode.Text("∫", isBigOp = true)
            "iint" -> MathNode.Text("∬", isBigOp = true)
            "iiint" -> MathNode.Text("∭", isBigOp = true)
            "oint" -> MathNode.Text("∮", isBigOp = true)
            "bigcup" -> MathNode.Text("⋃", isBigOp = true)
            "bigcap" -> MathNode.Text("⋂", isBigOp = true)
            in NAMED_OPERATORS -> MathNode.Text(cmd, italic = false)
            in SYMBOL_MAP -> MathNode.Text(SYMBOL_MAP.getValue(cmd), italic = false)
            else -> MathNode.Text(cmd, italic = false)
        }
    }

    private fun applyStyle(node: MathNode, italic: Boolean?, bold: Boolean?): MathNode = when (node) {
        is MathNode.Text -> node.copy(
            italic = italic ?: node.italic,
            bold = bold ?: node.bold,
        )
        is MathNode.Row -> MathNode.Row(node.items.map { applyStyle(it, italic, bold) })
        else -> node
    }

    private fun parseDelimiterToken(): String {
        skipWhitespace()
        if (pos >= src.length) return ""
        val ch = src[pos]
        if (ch == '.') {
            pos++
            return ""
        }
        if (ch == '\\') {
            pos++
            if (pos >= src.length) return ""
            val next = src[pos]
            if (!next.isLetter()) {
                pos++
                return if (next == '|') "‖" else next.toString()
            }
            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            return when (val name = src.substring(start, pos)) {
                "lbrace", "{" -> "{"
                "rbrace", "}" -> "}"
                "langle" -> "⟨"
                "rangle" -> "⟩"
                "lfloor" -> "⌊"
                "rfloor" -> "⌋"
                "lceil" -> "⌈"
                "rceil" -> "⌉"
                "lvert", "rvert", "vert", "mid" -> "|"
                "lVert", "rVert", "Vert" -> "‖"
                else -> name
            }
        }
        pos++
        return ch.toString()
    }

    private fun parseEnvironment(): MathNode {
        val envName = parseRawBraceText().trim()
        val endToken = "\\end{$envName}"
        val endIdx = src.indexOf(endToken, pos)
        val bodyStr = if (endIdx >= 0) {
            val sub = src.substring(pos, endIdx)
            pos = endIdx + endToken.length
            sub
        } else {
            val sub = src.substring(pos)
            pos = src.length
            sub
        }

        val cleanBody = if (envName == "array" && bodyStr.trimStart().startsWith("{")) {
            val trimmed = bodyStr.trimStart()
            val close = trimmed.indexOf('}')
            if (close >= 0) trimmed.substring(close + 1) else bodyStr
        } else {
            bodyStr
        }

        val kind = when (envName.removeSuffix("*")) {
            "pmatrix" -> MathMatrixKind.PAREN
            "bmatrix" -> MathMatrixKind.BRACKET
            "vmatrix", "Vmatrix" -> MathMatrixKind.VBAR
            "Bmatrix" -> MathMatrixKind.BRACE
            "cases", "dcases" -> MathMatrixKind.CASES
            "aligned", "align", "gather", "gathered", "split", "eqnarray", "multline" -> MathMatrixKind.ALIGNED
            else -> MathMatrixKind.PLAIN
        }

        val rawRows = splitTopLevel(cleanBody, "\\\\")
            .map { LEADING_ROW_SPACING_REGEX.replaceFirst(it, "").trim() }
            .filter { it.isNotEmpty() }

        val nextDepth = depth + 1
        val parsedRows = rawRows.map { rowStr ->
            if (kind == MathMatrixKind.ALIGNED) {
                listOf(LatexAstParser(rowStr.replace("&", " "), depth = nextDepth).parseDocument())
            } else {
                splitTopLevel(rowStr, "&").map { cell ->
                    LatexAstParser(cell.trim(), depth = nextDepth).parseDocument()
                }
            }
        }
        return MathNode.Matrix(kind, parsedRows)
    }

    private fun splitTopLevel(text: String, delimiter: String): List<String> {
        val result = mutableListOf<String>()
        var braceDepth = 0
        var start = 0
        var idx = 0
        while (idx < text.length) {
            when (text[idx]) {
                '{' -> braceDepth++
                '}' -> braceDepth = (braceDepth - 1).coerceAtLeast(0)
            }
            if (braceDepth == 0 && text.startsWith(delimiter, idx)) {
                result += text.substring(start, idx)
                idx += delimiter.length
                start = idx
                continue
            }
            idx++
        }
        result += text.substring(start)
        return result
    }

    private fun isDisplayLimitOperator(node: MathNode): Boolean {
        if (node !is MathNode.Text) return false
        return node.value in LIMIT_STACK_OPS
    }

    private fun isLetterAt(index: Int): Boolean =
        index < src.length && src[index].isLetter()

    private fun compactRow(items: List<MathNode>): MathNode = when (items.size) {
        0 -> MathNode.Text("")
        1 -> items.first()
        else -> MathNode.Row(items)
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun peekTwo(): String =
        if (pos + 1 < src.length) src.substring(pos, pos + 2) else ""

    private fun peekCommandName(): String? {
        if (pos >= src.length || src[pos] != '\\') return null
        if (pos + 1 >= src.length) return null
        val next = src[pos + 1]
        if (!next.isLetter()) return next.toString()
        var end = pos + 1
        while (end < src.length && src[end].isLetter()) end++
        return src.substring(pos + 1, end)
    }

    companion object {
        private const val MAX_RECURSION_DEPTH = 18
        private val LEADING_ROW_SPACING_REGEX = Regex("^\\s*\\[\\s*[0-9.+\\-]+(?:pt|em|ex|mm|cm|px)\\s*]\\s*")

        private val LIMIT_STACK_OPS = setOf("lim", "limsup", "liminf", "sup", "inf", "max", "min", "arg", "∑", "∏", "∐", "⋃", "⋂")

        private val NAMED_OPERATORS = setOf(
            "lim", "limsup", "liminf", "sin", "cos", "tan", "cot", "sec", "csc",
            "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
            "ln", "log", "lg", "exp", "det", "dim", "ker", "deg", "gcd", "lcm",
            "min", "max", "sup", "inf", "arg", "Pr", "mod", "bmod",
        )
        private val BLACKBOARD_MAP = mapOf(
            "R" to "ℝ", "N" to "ℕ", "Z" to "ℤ", "Q" to "ℚ", "C" to "ℂ", "E" to "𝔼", "P" to "ℙ",
        )
        internal val SYMBOL_MAP = mapOf(
            "leq" to " ≤ ", "le" to " ≤ ", "leqslant" to " ≤ ", "nleq" to " ≰ ",
            "geq" to " ≥ ", "ge" to " ≥ ", "geqslant" to " ≥ ", "ngeq" to " ≱ ",
            "neq" to " ≠ ", "ne" to " ≠ ", "approx" to " ≈ ", "equiv" to " ≡ ",
            "sim" to " ∼ ", "simeq" to " ≃ ", "cong" to " ≅ ", "propto" to " ∝ ",
            "asymp" to " ≍ ", "doteq" to " ≐ ", "triangleq" to " ≜ ",
            "ll" to " ≪ ", "gg" to " ≫ ", "coloneqq" to " ≔ ", "colon" to ":",
            "times" to " × ", "div" to " ÷ ", "cdot" to " · ", "ast" to " ∗ ", "star" to " ⋆ ",
            "pm" to " ± ", "mp" to " ∓ ", "circ" to " ∘ ", "oplus" to " ⊕ ", "otimes" to " ⊗ ",
            "bullet" to " • ", "diamond" to " ◇ ", "dagger" to "†", "ddagger" to "‡",
            "infty" to "∞", "partial" to "∂", "nabla" to "∇", "hbar" to "ℏ", "ell" to "ℓ",
            "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ", "wp" to "℘", "checkmark" to "✓",
            // Arrows
            "rightarrow" to " → ", "to" to " → ", "leftarrow" to " ← ", "gets" to " ← ",
            "leftrightarrow" to " ↔ ", "mapsto" to " ↦ ",
            "longrightarrow" to " ⟶ ", "longleftarrow" to " ⟵ ", "longleftrightarrow" to " ⟷ ",
            "Rightarrow" to " ⇒ ", "Leftarrow" to " ⇐ ", "Leftrightarrow" to " ⇔ ",
            "Longrightarrow" to " ⟹ ", "Longleftarrow" to " ⟸ ", "Longleftrightarrow" to " ⟺ ",
            "implies" to " ⇒ ", "impliedby" to " ⇐ ", "iff" to " ⇔ ",
            "uparrow" to "↑", "downarrow" to "↓", "Uparrow" to "⇑", "Downarrow" to "⇓",
            "nearrow" to "↗", "searrow" to "↘", "hookrightarrow" to "↪", "hookleftarrow" to "↩",
            // Sets & logic
            "in" to " ∈ ", "notin" to " ∉ ", "ni" to " ∋ ",
            "subset" to " ⊂ ", "subseteq" to " ⊆ ", "subsetneq" to " ⊊ ",
            "supset" to " ⊃ ", "supseteq" to " ⊇ ", "supsetneq" to " ⊋ ",
            "cup" to " ∪ ", "cap" to " ∩ ", "setminus" to " ∖ ",
            "emptyset" to "∅", "varnothing" to "∅",
            "forall" to "∀", "exists" to "∃", "nexists" to "∄", "neg" to "¬", "lnot" to "¬",
            "land" to " ∧ ", "wedge" to " ∧ ", "lor" to " ∨ ", "vee" to " ∨ ",
            "models" to " ⊨ ", "vdash" to " ⊢ ",
            "perp" to " ⊥ ", "parallel" to " ∥ ", "mid" to " ∣ ", "nmid" to " ∤ ",
            "angle" to "∠", "triangle" to "△", "square" to "□",
            "therefore" to "∴ ", "because" to "∵ ",
            "cdots" to "⋯", "dotsb" to "⋯", "dotsm" to "⋯", "dotsc" to "…",
            "ldots" to "…", "dots" to "…", "vdots" to "⋮", "ddots" to "⋱",
            "prime" to "′", "degree" to "°",
            // Standalone delimiter commands
            "lvert" to "|", "rvert" to "|", "vert" to "|",
            "lVert" to "‖", "rVert" to "‖", "Vert" to "‖",
            "langle" to "⟨", "rangle" to "⟩",
            "lfloor" to "⌊", "rfloor" to "⌋", "lceil" to "⌈", "rceil" to "⌉",
            "lbrace" to "{", "rbrace" to "}",
            // Greek lowercase
            "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
            "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
            "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
            "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
            "pi" to "π", "varpi" to "ϖ", "rho" to "ρ", "varrho" to "ϱ",
            "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ",
            "phi" to "φ", "varphi" to "φ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
            // Greek uppercase
            "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
            "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
            "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        )
    }
}

// =========================================================================
// Seamless, Borderless, O(N) Custom-Layout Native Compose Math Renderer
// =========================================================================

@OptIn(ExperimentalFoundationApi::class)
@Suppress("DEPRECATION")
@Composable
fun SeamlessNativeMathBlock(
    latex: String,
    onCopiedNotice: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ast = remember(latex) { parseLatexAst(latex) }
    val tokens = LocalRainTokens.current
    val fgColor = MaterialTheme.colorScheme.onSurface
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    val showLeftFade by remember { derivedStateOf { scrollState.value > 4 } }
    val showRightFade by remember {
        derivedStateOf { scrollState.maxValue > 4 && scrollState.value < scrollState.maxValue - 4 }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .then(
                if (showLeftFade || showRightFade) {
                    Modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val fadeWidth = 22.dp.toPx().coerceAtMost(size.width * 0.18f)
                            if (showLeftFade && fadeWidth > 0f) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Black),
                                        startX = 0f,
                                        endX = fadeWidth,
                                    ),
                                    topLeft = Offset.Zero,
                                    size = Size(fadeWidth, size.height),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            if (showRightFade && fadeWidth > 0f) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Black, Color.Transparent),
                                        startX = size.width - fadeWidth,
                                        endX = size.width,
                                    ),
                                    topLeft = Offset(size.width - fadeWidth, 0f),
                                    size = Size(fadeWidth, size.height),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onLongClick = {
                        performRainHaptic(haptic, tokens, RainHapticLevel.CONFIRM)
                        clipboard.setText(AnnotatedString(latex))
                        onCopiedNotice?.invoke("已复制 LaTeX 公式")
                    },
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            RenderMathNode(
                node = ast,
                fontSizeSp = 20.5f,
                color = fgColor,
            )
        }
    }
}

data class SplitStemFormula(
    val stem: String,
    val latex: String?,
)

private val EXPLICIT_BLOCK_LATEX = Regex("""\$\$(.+?)\$\$|\\\[(.+?)\\\]""", setOf(RegexOption.DOT_MATCHES_ALL))
private val EXPLICIT_INLINE_LATEX = Regex("""\$([^$\n]+?)\$|\\\((.+?)\\\)""")
private val PLAIN_LIMIT_FRAC = Regex(
    """lim\s*\(\s*([a-zA-Z])\s*(?:→|->)\s*([^)]+?)\s*\)\s*\(?([^/()]+?)\)?\s*/\s*\(?([^\s，。？?,()]+?)\)""",
)
private val PLAIN_LIMIT_FRAC_BARE = Regex(
    """lim\s*\(\s*([a-zA-Z])\s*(?:→|->)\s*([^)]+?)\s*\)\s*\(([^/()]+?)\)\s*/\s*([^\s，。？?,()]+)""",
)

/**
 * Conservatively separates a question stem and a single structured math formula for native LaTeX
 * rendering. Leaves plain text untouched whenever no unambiguous formula structure is present.
 */
internal fun splitStemAndStructuredFormula(rawBody: String): SplitStemFormula {
    val body = rawBody.trim()
    if (body.isEmpty()) return SplitStemFormula("", null)

    EXPLICIT_BLOCK_LATEX.find(body)?.let { m ->
        val formula = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim()
        if (formula.isNotEmpty()) {
            val stem = (body.substring(0, m.range.first) + body.substring(m.range.last + 1))
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
            return SplitStemFormula(stem = stem, latex = formula)
        }
    }

    val inlineMatches = EXPLICIT_INLINE_LATEX.findAll(body).toList()
    if (inlineMatches.size == 1) {
        val m = inlineMatches.first()
        val formula = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim()
        if (formula.contains("\\") || formula.contains("/") || formula.contains("^") || formula.contains("_")) {
            val stem = (body.substring(0, m.range.first) + body.substring(m.range.last + 1))
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
            return SplitStemFormula(stem = stem, latex = formula)
        }
    }

    val limitMatch = PLAIN_LIMIT_FRAC_BARE.find(body) ?: PLAIN_LIMIT_FRAC.find(body)
    if (limitMatch != null) {
        val variable = limitMatch.groupValues[1].trim()
        val target = limitMatch.groupValues[2].trim()
        val rawNum = limitMatch.groupValues[3].trim()
        val rawDen = limitMatch.groupValues[4].trim()
        val latexNum = rawNum
            .replace(Regex("""(?<!\\)\b(sin|cos|tan|ln)\s+([0-9a-zA-Z]+)""")) { m ->
                "\\${m.groupValues[1]}(${m.groupValues[2]})"
            }
            .replace(Regex("""(?<!\\)\b(sin|cos|tan|ln)\(""")) { m ->
                "\\${m.groupValues[1]}("
            }
        val latex = """\lim_{$variable \to $target} \frac{$latexNum}{$rawDen}"""
        val before = body.substring(0, limitMatch.range.first).trim()
        val after = body.substring(limitMatch.range.last + 1).trim()
        val stem = when {
            before.isNotEmpty() && after.isNotEmpty() -> "$before$after"
            before.isNotEmpty() -> before
            else -> after
        }
        return SplitStemFormula(stem = stem, latex = latex)
    }

    return SplitStemFormula(stem = body, latex = null)
}

@Composable
fun InlineNativeMathExpression(
    latex: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 21.5f,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    val ast = remember(latex) { parseLatexAst(latex) }
    val scrollState = rememberScrollState()
    Box(
        modifier = modifier.horizontalScroll(scrollState),
        contentAlignment = Alignment.CenterStart,
    ) {
        RenderMathNode(
            node = ast,
            fontSizeSp = fontSizeSp,
            color = color,
        )
    }
}

@Composable
private fun RenderMathNode(
    node: MathNode,
    fontSizeSp: Float,
    color: Color,
) {
    when (node) {
        is MathNode.Row -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                node.items.forEachIndexed { idx, child ->
                    RenderMathNode(child, fontSizeSp, color)
                    if (child is MathNode.Text && !child.italic && !child.isBigOp &&
                        child.value.length >= 2 && child.value.all { it.isLetter() } &&
                        idx < node.items.lastIndex
                    ) {
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                }
            }
        }

        is MathNode.Text -> {
            val scaledSize = if (node.isBigOp) fontSizeSp * 1.48f else fontSizeSp
            Text(
                text = node.value,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Normal,
                    fontSize = scaledSize.sp,
                    lineHeight = (scaledSize * 1.18f).sp,
                ),
                color = color,
                softWrap = false,
                maxLines = 1,
            )
        }

        is MathNode.Space -> {
            if (node.widthDp > 0f) {
                Spacer(modifier = Modifier.width(node.widthDp.dp))
            }
        }

        is MathNode.Fraction -> {
            val childSize = (fontSizeSp * 0.84f).coerceAtLeast(11.5f)
            MathFractionLayout(
                numerator = { RenderMathNode(node.numerator, childSize, color) },
                denominator = { RenderMathNode(node.denominator, childSize, color) },
                barColor = color.copy(alpha = 0.88f),
            )
        }

        is MathNode.Sqrt -> {
            val idxSize = (fontSizeSp * 0.56f).coerceAtLeast(9.5f)
            MathSqrtLayout(
                index = node.index?.let { idx -> { RenderMathNode(idx, idxSize, color) } },
                body = { RenderMathNode(node.body, fontSizeSp * 0.94f, color) },
                color = color,
            )
        }

        is MathNode.Script -> {
            val scriptSize = (fontSizeSp * 0.66f).coerceAtLeast(10f)
            MathScriptLayout(
                base = { RenderMathNode(node.base, fontSizeSp, color) },
                sup = node.sup?.let { s -> { RenderMathNode(s, scriptSize, color) } },
                sub = node.sub?.let { s -> { RenderMathNode(s, scriptSize, color) } },
            )
        }

        is MathNode.UnderOver -> {
            val limitSize = (fontSizeSp * 0.64f).coerceAtLeast(10f)
            Column(
                modifier = Modifier.padding(horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (node.over != null) {
                    RenderMathNode(node.over, limitSize, color)
                }
                RenderMathNode(node.base, fontSizeSp, color)
                if (node.under != null) {
                    RenderMathNode(node.under, limitSize, color)
                }
            }
        }

        is MathNode.Accent -> {
            MathAccentLayout(
                kind = node.kind,
                fontSizeSp = fontSizeSp,
                color = color,
                body = { RenderMathNode(node.body, fontSizeSp, color) },
            )
        }

        is MathNode.Delimited -> {
            MathDelimitedLayout(
                left = node.left,
                right = node.right,
                color = color,
                body = { RenderMathNode(node.body, fontSizeSp, color) },
            )
        }

        is MathNode.Boxed -> {
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .border(BorderStroke(1.2.dp, color.copy(alpha = 0.72f)), ContinuousRoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                RenderMathNode(node.body, fontSizeSp, color)
            }
        }

        is MathNode.Matrix -> {
            val cellSize = if (node.kind == MathMatrixKind.ALIGNED) fontSizeSp else (fontSizeSp * 0.88f).coerceAtLeast(12f)
            val leftDelim = when (node.kind) {
                MathMatrixKind.PAREN -> "("
                MathMatrixKind.BRACKET -> "["
                MathMatrixKind.VBAR -> "|"
                MathMatrixKind.BRACE, MathMatrixKind.CASES -> "{"
                else -> ""
            }
            val rightDelim = when (node.kind) {
                MathMatrixKind.PAREN -> ")"
                MathMatrixKind.BRACKET -> "]"
                MathMatrixKind.VBAR -> "|"
                MathMatrixKind.BRACE -> "}"
                else -> ""
            }
            MathDelimitedLayout(
                left = leftDelim,
                right = rightDelim,
                color = color,
                body = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(if (node.kind == MathMatrixKind.ALIGNED) 7.dp else 4.dp),
                        horizontalAlignment = if (node.kind == MathMatrixKind.CASES || node.kind == MathMatrixKind.ALIGNED) {
                            Alignment.Start
                        } else {
                            Alignment.CenterHorizontally
                        },
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        node.rows.forEach { rowCells ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                rowCells.forEach { cell ->
                                    RenderMathNode(cell, cellSize, color)
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}

/** O(N) custom fraction layout: measures numerator & denominator once, draws exact-width rule. */
@Composable
private fun MathFractionLayout(
    numerator: @Composable () -> Unit,
    denominator: @Composable () -> Unit,
    barColor: Color,
) {
    Layout(
        content = {
            Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)) { numerator() }
            Box(modifier = Modifier.background(barColor))
            Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)) { denominator() }
        },
        modifier = Modifier.padding(horizontal = 3.dp),
    ) { measurables, _ ->
        val loose = Constraints()
        val numP = measurables[0].measure(loose)
        val denP = measurables[2].measure(loose)
        val width = maxOf(numP.width, denP.width).coerceAtLeast(10.dp.roundToPx())
        val barH = 1.15.dp.roundToPx().coerceAtLeast(1)
        val gap = 2.dp.roundToPx()
        val barP = measurables[1].measure(Constraints.fixed(width, barH))
        val totalH = numP.height + gap + barH + gap + denP.height
        layout(width, totalH) {
            numP.placeRelative((width - numP.width) / 2, 0)
            barP.placeRelative(0, numP.height + gap)
            denP.placeRelative((width - denP.width) / 2, numP.height + gap + barH + gap)
        }
    }
}

/**
 * O(N) custom superscript/subscript layout with symmetric vertical axis centering:
 * keeps `base` vertically centered in parent `Row(Alignment.CenterVertically)` so `x² + x + 1`
 * and `a₁ + a₂` align on a true horizontal mathematical axis!
 */
@Composable
private fun MathScriptLayout(
    base: @Composable () -> Unit,
    sup: (@Composable () -> Unit)?,
    sub: (@Composable () -> Unit)?,
) {
    Layout(
        content = {
            base()
            if (sup != null) sup()
            if (sub != null) sub()
        },
    ) { measurables, _ ->
        val loose = Constraints()
        val baseP = measurables[0].measure(loose)
        var idx = 1
        val supP = if (sup != null) measurables[idx++].measure(loose) else null
        val subP = if (sub != null) measurables[idx].measure(loose) else null

        val gapX = 1.5.dp.roundToPx()
        val scriptW = maxOf(supP?.width ?: 0, subP?.width ?: 0)
        val totalW = baseP.width + if (scriptW > 0) gapX + scriptW else 0

        val supRaise = if (supP != null) (supP.height * 0.28f).toInt() else 0
        val subDrop = if (subP != null) (subP.height * 0.26f).toInt() else 0

        // Symmetric padding around base keeps `base`'s vertical center at `totalH / 2`!
        val pad = maxOf(supRaise, subDrop)
        val baseY = pad
        val supY = (baseY - supRaise).coerceAtLeast(0)
        val rawSubY = baseY + baseP.height - (subP?.height ?: 0) + subDrop
        val minSubY = if (supP != null) supY + supP.height + 1.dp.roundToPx() else rawSubY
        val subY = maxOf(rawSubY, minSubY)

        val bottomExtent = maxOf(
            baseY + baseP.height + pad,
            if (subP != null) subY + subP.height else 0,
            if (supP != null) supY + supP.height else 0,
        )

        layout(totalW, bottomExtent) {
            baseP.placeRelative(0, baseY)
            supP?.placeRelative(baseP.width + gapX, supY)
            subP?.placeRelative(baseP.width + gapX, subY)
        }
    }
}

/** O(N) custom delimiter layout: measures body once, sizes delimiter Canvas to exact body height. */
@Composable
private fun MathDelimitedLayout(
    left: String,
    right: String,
    color: Color,
    body: @Composable () -> Unit,
) {
    if (left.isEmpty() && right.isEmpty()) {
        body()
        return
    }
    Layout(
        content = {
            Box(modifier = Modifier.padding(horizontal = 2.dp)) { body() }
            if (left.isNotEmpty()) MathDelimiterGlyph(symbol = left, isLeft = true, color = color)
            if (right.isNotEmpty()) MathDelimiterGlyph(symbol = right, isLeft = false, color = color)
        },
    ) { measurables, _ ->
        val loose = Constraints()
        val bodyP = measurables[0].measure(loose)
        val targetH = bodyP.height.coerceAtLeast(18.dp.roundToPx())
        var idx = 1
        val leftP = if (left.isNotEmpty()) {
            val lw = delimiterWidthDp(left).roundToPx()
            measurables[idx++].measure(Constraints.fixed(lw, targetH))
        } else {
            null
        }
        val rightP = if (right.isNotEmpty()) {
            val rw = delimiterWidthDp(right).roundToPx()
            measurables[idx].measure(Constraints.fixed(rw, targetH))
        } else {
            null
        }
        val totalW = (leftP?.width ?: 0) + bodyP.width + (rightP?.width ?: 0)
        layout(totalW, targetH) {
            var x = 0
            leftP?.let {
                it.placeRelative(x, 0)
                x += it.width
            }
            bodyP.placeRelative(x, (targetH - bodyP.height) / 2)
            x += bodyP.width
            rightP?.placeRelative(x, 0)
        }
    }
}

/** O(N) custom square-root layout: zero IntrinsicSize, exact radical height & overbar width. */
@Composable
private fun MathSqrtLayout(
    index: (@Composable () -> Unit)?,
    body: @Composable () -> Unit,
    color: Color,
) {
    Layout(
        content = {
            Box(modifier = Modifier.padding(start = 3.dp, end = 3.dp, top = 3.dp)) { body() }
            Canvas(modifier = Modifier) {
                val w = size.width
                val h = size.height
                val stroke = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val p = Path().apply {
                    moveTo(w * 0.08f, h * 0.56f)
                    lineTo(w * 0.34f, h * 0.50f)
                    lineTo(w * 0.62f, h * 0.90f)
                    lineTo(w, 1.dp.toPx())
                }
                drawPath(p, color = color, style = stroke)
            }
            Box(modifier = Modifier.background(color))
            if (index != null) index()
        },
        modifier = Modifier.padding(horizontal = 2.dp),
    ) { measurables, _ ->
        val loose = Constraints()
        val bodyP = measurables[0].measure(loose)
        val idxP = if (index != null) measurables[3].measure(loose) else null
        val barH = 1.2.dp.roundToPx().coerceAtLeast(1)
        val radW = if (idxP != null) maxOf(16.dp.roundToPx(), idxP.width + 6.dp.roundToPx()) else 11.dp.roundToPx()
        val totalH = (bodyP.height + barH).coerceAtLeast(18.dp.roundToPx())
        val radP = measurables[1].measure(Constraints.fixed(radW, totalH))
        val barP = measurables[2].measure(Constraints.fixed(bodyP.width, barH))

        layout(radW + bodyP.width, totalH) {
            radP.placeRelative(0, 0)
            idxP?.placeRelative(0, 0)
            barP.placeRelative(radW, 0)
            bodyP.placeRelative(radW, barH)
        }
    }
}

/** O(N) custom accent layout (\bar, \hat, \vec, \underline) without IntrinsicSize.Max. */
@Composable
private fun MathAccentLayout(
    kind: MathAccentKind,
    fontSizeSp: Float,
    color: Color,
    body: @Composable () -> Unit,
) {
    Layout(
        content = {
            body()
            when (kind) {
                MathAccentKind.BAR, MathAccentKind.UNDERLINE -> Box(modifier = Modifier.background(color))
                MathAccentKind.HAT -> Text("^", fontSize = (fontSizeSp * 0.7f).sp, lineHeight = (fontSizeSp * 0.55f).sp, color = color)
                MathAccentKind.VEC -> Text("→", fontSize = (fontSizeSp * 0.62f).sp, lineHeight = (fontSizeSp * 0.52f).sp, color = color)
                MathAccentKind.TILDE -> Text("~", fontSize = (fontSizeSp * 0.7f).sp, lineHeight = (fontSizeSp * 0.55f).sp, color = color)
                MathAccentKind.DOT -> Text("·", fontSize = (fontSizeSp * 0.85f).sp, lineHeight = (fontSizeSp * 0.5f).sp, color = color)
                MathAccentKind.DDOT -> Text("··", fontSize = (fontSizeSp * 0.72f).sp, lineHeight = (fontSizeSp * 0.5f).sp, color = color)
            }
        },
    ) { measurables, _ ->
        val loose = Constraints()
        val bodyP = measurables[0].measure(loose)
        val isLine = kind == MathAccentKind.BAR || kind == MathAccentKind.UNDERLINE
        val accentP = if (isLine) {
            val lineW = (bodyP.width - 2.dp.roundToPx()).coerceAtLeast(6.dp.roundToPx())
            val lineH = 1.15.dp.roundToPx().coerceAtLeast(1)
            measurables[1].measure(Constraints.fixed(lineW, lineH))
        } else {
            measurables[1].measure(loose)
        }
        val gap = if (isLine) 2.dp.roundToPx() else 0
        val width = maxOf(bodyP.width, accentP.width)
        val height = bodyP.height + accentP.height + gap
        layout(width, height) {
            if (kind == MathAccentKind.UNDERLINE) {
                bodyP.placeRelative((width - bodyP.width) / 2, 0)
                accentP.placeRelative((width - accentP.width) / 2, bodyP.height + gap)
            } else {
                accentP.placeRelative((width - accentP.width) / 2, 0)
                bodyP.placeRelative((width - bodyP.width) / 2, accentP.height + gap)
            }
        }
    }
}

private fun delimiterWidthDp(symbol: String) = when (symbol) {
    "|", "‖" -> 6.dp
    "(", ")", "[", "]" -> 8.dp
    "{", "}" -> 10.dp
    else -> 10.dp
}

@Composable
private fun MathDelimiterGlyph(
    symbol: String,
    isLeft: Boolean,
    color: Color,
) {
    Canvas(modifier = Modifier.padding(vertical = 1.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (symbol) {
            "(" -> {
                val p = Path().apply {
                    moveTo(w * 0.82f, 0f)
                    quadraticTo(w * 0.05f, h * 0.5f, w * 0.82f, h)
                }
                drawPath(p, color = color, style = stroke)
            }
            ")" -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, 0f)
                    quadraticTo(w * 0.95f, h * 0.5f, w * 0.18f, h)
                }
                drawPath(p, color = color, style = stroke)
            }
            "[" -> {
                val p = Path().apply {
                    moveTo(w * 0.85f, 0f)
                    lineTo(w * 0.25f, 0f)
                    lineTo(w * 0.25f, h)
                    lineTo(w * 0.85f, h)
                }
                drawPath(p, color = color, style = stroke)
            }
            "]" -> {
                val p = Path().apply {
                    moveTo(w * 0.15f, 0f)
                    lineTo(w * 0.75f, 0f)
                    lineTo(w * 0.75f, h)
                    lineTo(w * 0.15f, h)
                }
                drawPath(p, color = color, style = stroke)
            }
            "|" -> {
                drawLine(color, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), strokeWidth = 1.35.dp.toPx())
            }
            "‖" -> {
                drawLine(color, Offset(w * 0.30f, 0f), Offset(w * 0.30f, h), strokeWidth = 1.2.dp.toPx())
                drawLine(color, Offset(w * 0.70f, 0f), Offset(w * 0.70f, h), strokeWidth = 1.2.dp.toPx())
            }
            "{" -> {
                val p = Path().apply {
                    moveTo(w * 0.85f, 0f)
                    cubicTo(w * 0.32f, 0f, w * 0.45f, h * 0.44f, w * 0.12f, h * 0.5f)
                    cubicTo(w * 0.45f, h * 0.56f, w * 0.32f, h, w * 0.85f, h)
                }
                drawPath(p, color = color, style = stroke)
            }
            "}" -> {
                val p = Path().apply {
                    moveTo(w * 0.15f, 0f)
                    cubicTo(w * 0.68f, 0f, w * 0.55f, h * 0.44f, w * 0.88f, h * 0.5f)
                    cubicTo(w * 0.55f, h * 0.56f, w * 0.68f, h, w * 0.15f, h)
                }
                drawPath(p, color = color, style = stroke)
            }
            else -> {
                val x = if (isLeft) w * 0.6f else w * 0.4f
                drawLine(color, Offset(x, 0f), Offset(x, h), strokeWidth = 1.35.dp.toPx())
            }
        }
    }
}
