package com.rainclass.pro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainSystemBarsSync
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

sealed interface RichBlock {
    data class Heading(val level: Int, val text: String) : RichBlock
    data class Paragraph(val text: String) : RichBlock
    data class Quote(val blocks: List<RichBlock>) : RichBlock
    data object Divider : RichBlock
    data class BulletList(val items: List<String>) : RichBlock
    data class NumberedList(val items: List<Pair<String, String>>) : RichBlock
    data class Code(val language: String, val content: String) : RichBlock
    data class Math(val latex: String) : RichBlock
    data class Mermaid(val source: String, val isClosed: Boolean = true) : RichBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : RichBlock
}

/**
 * Editorial rich-content renderer for the AI Companion Workbench:
 * - 100% Native Jetpack Compose (ZERO WebViews!) for Markdown prose, headings, recursive callout
 *   quote cards (supporting inner lists/math/tables), lists with embedded display math, tables,
 *   code, borderless LaTeX math ([SeamlessNativeMathBlock]), and redesigned Mermaid flowcharts.
 * - Balanced-brace inline LaTeX engine with native Compose BaselineShift superscripts/subscripts
 *   and recursive inline Markdown tokenizer (`**bold with $math$**`, `` `code` ``, `~~strike~~`).
 */
@Composable
fun RichAiContentView(
    markdown: String,
    isStreaming: Boolean = false,
    onCopiedNotice: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(markdown) { parseRichMarkdownBlocks(markdown) }
    RenderRichBlocks(
        blocks = blocks,
        isStreaming = isStreaming,
        onCopiedNotice = onCopiedNotice,
        inQuote = false,
        modifier = modifier,
    )
}

@Composable
private fun RenderRichBlocks(
    blocks: List<RichBlock>,
    isStreaming: Boolean,
    onCopiedNotice: ((String) -> Unit)?,
    inQuote: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val inkColor = if (inQuote) onSurface.copy(alpha = 0.90f) else onSurface
    val successColor = tokens.successContent
    val errorColor = MaterialTheme.colorScheme.error

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (inQuote) 7.dp else 10.dp),
    ) {
        val streamCursorInlineContent = remember(primaryColor) {
            mapOf(
                "stream_cursor" to InlineTextContent(
                    placeholder = Placeholder(
                        width = 6.sp,
                        height = 17.sp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                    ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(primaryColor, RoundedCornerShape(1.5.dp)),
                        )
                    }
                },
            )
        }
        blocks.forEachIndexed { idx, block ->
            val showCursorHere = isStreaming && !inQuote && idx == blocks.lastIndex
            when (block) {
                is RichBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = buildInlineRichString(
                            text = block.text,
                            inkColor = inkColor,
                            accentColor = primaryColor,
                            successColor = successColor,
                            errorColor = errorColor,
                        ),
                        style = style,
                        fontWeight = FontWeight.Bold,
                        color = inkColor,
                        modifier = Modifier.padding(top = if (inQuote) 2.dp else 6.dp),
                    )
                }

                is RichBlock.Paragraph -> {
                    val baseAnnotated = buildInlineRichString(
                        text = block.text,
                        inkColor = inkColor,
                        accentColor = primaryColor,
                        successColor = successColor,
                        errorColor = errorColor,
                    )
                    val rendered = if (showCursorHere) {
                        buildAnnotatedString {
                            append(baseAnnotated)
                            appendInlineContent("stream_cursor", "▌")
                        }
                    } else {
                        baseAnnotated
                    }
                    Text(
                        text = rendered,
                        inlineContent = if (showCursorHere) streamCursorInlineContent else emptyMap(),
                        style = if (inQuote) {
                            MaterialTheme.typography.bodyMedium
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        color = inkColor,
                    )
                }

                is RichBlock.Quote -> {
                    val barColor = primaryColor.copy(alpha = 0.78f)
                    val quoteBg = lerp(
                        start = tokens.subtleSurface,
                        stop = MaterialTheme.colorScheme.primaryContainer.copy(alpha = tokens.subtleSurface.alpha),
                        fraction = if (tokens.isDark) 0.16f else 0.18f,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 4.dp))
                            .background(quoteBg)
                            .drawBehind {
                                drawRect(
                                    color = barColor,
                                    topLeft = Offset.Zero,
                                    size = Size(3.5.dp.toPx(), size.height),
                                )
                            }
                            .padding(start = 15.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    ) {
                        RenderRichBlocks(
                            blocks = block.blocks,
                            isStreaming = isStreaming,
                            onCopiedNotice = onCopiedNotice,
                            inQuote = true,
                        )
                    }
                }

                RichBlock.Divider -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                }

                is RichBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(if (inQuote) 6.dp else 8.dp)) {
                        block.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = if (inQuote) 8.dp else 9.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(primaryColor.copy(alpha = 0.72f)),
                                )
                                ListItemRichContent(
                                    text = item,
                                    inkColor = inkColor,
                                    accentColor = primaryColor,
                                    successColor = successColor,
                                    errorColor = errorColor,
                                    inQuote = inQuote,
                                    onCopiedNotice = onCopiedNotice,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                is RichBlock.NumberedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(if (inQuote) 6.dp else 8.dp)) {
                        block.items.forEach { (num, item) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "$num.",
                                    style = TabularMonoTextStyle.copy(
                                        fontSize = if (inQuote) 13.5.sp else 14.sp,
                                        lineHeight = if (inQuote) 22.sp else 24.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = primaryColor.copy(alpha = 0.88f),
                                )
                                ListItemRichContent(
                                    text = item,
                                    inkColor = inkColor,
                                    accentColor = primaryColor,
                                    successColor = successColor,
                                    errorColor = errorColor,
                                    inQuote = inQuote,
                                    onCopiedNotice = onCopiedNotice,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                is RichBlock.Table -> {
                    MarkdownTableCard(
                        headers = block.headers,
                        rows = block.rows,
                        inkColor = onSurface,
                        accentColor = primaryColor,
                        successColor = successColor,
                        errorColor = errorColor,
                    )
                }

                is RichBlock.Code -> {
                    CodeSnippetCard(
                        language = block.language,
                        code = block.content,
                        onCopiedNotice = onCopiedNotice,
                    )
                }

                is RichBlock.Math -> {
                    SeamlessNativeMathBlock(
                        latex = block.latex,
                        onCopiedNotice = onCopiedNotice,
                    )
                }

                is RichBlock.Mermaid -> {
                    NativeMermaidDiagramCard(
                        source = block.source,
                        isClosed = block.isClosed,
                        isStreaming = isStreaming,
                        onCopiedNotice = onCopiedNotice,
                    )
                }
            }
        }
    }
}

@Composable
private fun ListItemRichContent(
    text: String,
    inkColor: Color,
    accentColor: Color,
    successColor: Color,
    errorColor: Color,
    inQuote: Boolean,
    onCopiedNotice: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val segments = remember(text) {
        val out = mutableListOf<RichBlock>()
        appendParagraphWithEmbeddedDisplayMath(text, out)
        out
    }
    val textStyle = if (inQuote) {
        MaterialTheme.typography.bodyMedium
    } else {
        MaterialTheme.typography.bodyLarge
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        segments.forEach { seg ->
            when (seg) {
                is RichBlock.Math -> SeamlessNativeMathBlock(
                    latex = seg.latex,
                    onCopiedNotice = onCopiedNotice,
                )
                is RichBlock.Paragraph -> Text(
                    text = buildInlineRichString(
                        text = seg.text,
                        inkColor = inkColor,
                        accentColor = accentColor,
                        successColor = successColor,
                        errorColor = errorColor,
                    ),
                    style = textStyle,
                    color = inkColor,
                )
                else -> Unit
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun CodeSnippetCard(
    language: String,
    code: String,
    onCopiedNotice: ((String) -> Unit)?,
) {
    val tokens = LocalRainTokens.current
    val clipboard = LocalClipboardManager.current
    val codeBorderColor = tokens.codeBorder.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Surface(
        shape = ContinuousRoundedCornerShape(tokens.controlRadius),
        color = tokens.codeSurface,
        border = BorderStroke(if (tokens.border.cardWidth > 0.dp) tokens.border.cardWidth else 0.75.dp, codeBorderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.codeHeaderSurface)
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = language.ifBlank { "code" },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        onCopiedNotice?.invoke("代码已复制")
                    },
                    modifier = Modifier.defaultMinSize(
                        minWidth = RainAccessibility.MinTouchTarget,
                        minHeight = RainAccessibility.MinTouchTarget,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "复制代码",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = code,
                style = TabularMonoTextStyle.copy(fontSize = 12.5.sp, lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
            )
        }
    }
}

@Composable
private fun MarkdownTableCard(
    headers: List<String>,
    rows: List<List<String>>,
    inkColor: Color,
    accentColor: Color,
    successColor: Color,
    errorColor: Color,
) {
    val tokens = LocalRainTokens.current
    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
    val colWidths = remember(headers, rows, colCount) {
        List(colCount) { c ->
            val maxChars = maxOf(
                headers.getOrElse(c) { "" }.length,
                rows.maxOfOrNull { it.getOrElse(c) { "" }.length } ?: 0,
            )
            when {
                maxChars <= 6 -> 86.dp
                maxChars <= 14 -> 124.dp
                maxChars <= 26 -> 162.dp
                else -> 196.dp
            }
        }
    }

    Surface(
        shape = ContinuousRoundedCornerShape(tokens.controlRadius),
        color = tokens.subtleSurface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (colIdx in 0 until colCount) {
                    Text(
                        text = buildInlineRichString(
                            text = headers.getOrElse(colIdx) { "" },
                            inkColor = inkColor,
                            accentColor = accentColor,
                            successColor = successColor,
                            errorColor = errorColor,
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(lineHeight = 19.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkColor,
                        modifier = Modifier.width(colWidths[colIdx]),
                    )
                }
            }
            rows.forEachIndexed { idx, row ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (colIdx in 0 until colCount) {
                        Text(
                            text = buildInlineRichString(
                                text = row.getOrElse(colIdx) { "" },
                                inkColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                accentColor = accentColor,
                                successColor = successColor,
                                errorColor = errorColor,
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(colWidths[colIdx]),
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// Flagship Pure-Compose Native Mermaid Flowchart Engine (Zero WebView!)
// - Portrait-first smart orientation + 1-tap Vertical/Horizontal toggle
// - Semantic Start / Step / Decision / Result color-coded cards
// - Multi-line headline + subtitle hierarchy + technical dot-grid backdrop
// - Obstacle-avoiding Bezier connectors + edge label pills + fullscreen zoom
// =========================================================================

internal enum class MermaidNodeRole { START, STEP, DECISION, RESULT }

internal data class MermaidNode(
    val id: String,
    val label: String,
    val isDecision: Boolean = false,
    val isStadium: Boolean = false,
)

internal data class MermaidEdge(
    val from: String,
    val to: String,
    val label: String = "",
    val dashed: Boolean = false,
    val thick: Boolean = false,
)

internal data class MermaidGraph(
    val isHorizontal: Boolean,
    val nodes: List<MermaidNode>,
    val edges: List<MermaidEdge>,
    val layers: List<List<MermaidNode>>,
    val layerOf: Map<String, Int> = emptyMap(),
    val roles: Map<String, MermaidNodeRole> = emptyMap(),
)

internal fun parseMermaidGraph(source: String): MermaidGraph {
    val lines = source
        .replace("\r\n", "\n")
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("%%") }

    val header = lines.firstOrNull()?.lowercase().orEmpty()
    val isHorizontal = header.contains(" lr") || header.contains(" rl")
    val bodyLines = if (header.startsWith("flowchart") || header.startsWith("graph")) {
        lines.drop(1)
    } else {
        lines
    }

    val nodesMap = LinkedHashMap<String, MermaidNode>()
    val edges = mutableListOf<MermaidEdge>()

    fun cleanMermaidLabel(raw: String): String {
        var text = raw.trim().trim('"', '\'')
        text = MERMAID_BR_REGEX.replace(text, "\n")
        text = text.replace("\\n", "\n")
        return text.lines()
            .map { line -> prettifyInlineMath(line.trim().replace("$", "")) }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    fun registerNode(rawToken: String): String? {
        val cleaned = rawToken.trim().trimEnd(';')
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase()
        if (lower.startsWith("style ") || lower.startsWith("classdef ") ||
            lower.startsWith("class ") || lower.startsWith("subgraph") ||
            lower == "end" || lower.startsWith("direction ") || lower.startsWith("linkstyle ")
        ) {
            return null
        }

        val parsedNode = parseMermaidNodeToken(cleaned)
        if (parsedNode != null) {
            val (id, open, labelBody) = parsedNode
            val formattedLabel = cleanMermaidLabel(labelBody).ifBlank { id }
            val existing = nodesMap[id]
            if (existing == null || existing.label == id || formattedLabel.length >= existing.label.length) {
                nodesMap[id] = MermaidNode(
                    id = id,
                    label = formattedLabel,
                    isDecision = open.contains('{'),
                    isStadium = open.startsWith("("),
                )
            }
            return id
        }

        val bareId = cleaned.replace(MERMAID_ID_CLEAN_REGEX, "")
        if (bareId.isEmpty()) return null
        if (bareId !in nodesMap) {
            nodesMap[bareId] = MermaidNode(id = bareId, label = cleanMermaidLabel(cleaned).ifBlank { bareId })
        }
        return bareId
    }

    for (line in bodyLines) {
        val trimmed = line.trim().trimEnd(';')
        val lower = trimmed.lowercase()
        if (lower.startsWith("style ") || lower.startsWith("classdef ") ||
            lower.startsWith("class ") || lower.startsWith("subgraph") ||
            lower == "end" || lower.startsWith("direction ") || lower.startsWith("linkstyle ")
        ) {
            continue
        }

        val quoteRanges = computeQuotedRanges(trimmed)
        val matches = MERMAID_ARROW_REGEX.findAll(trimmed)
            .filter { m -> quoteRanges.none { q -> m.range.first in q } }
            .toList()
        if (matches.isEmpty()) {
            if (parseMermaidNodeToken(trimmed) != null) {
                registerNode(trimmed)
            }
            continue
        }

        var prevEnd = 0
        var prevNodeId: String? = null
        for (idx in matches.indices) {
            val arrow = matches[idx]
            val leftChunk = trimmed.substring(prevEnd, arrow.range.first).trim()
            if (idx == 0) {
                prevNodeId = registerNode(leftChunk)
            }
            val nextStart = arrow.range.last + 1
            val nextEnd = if (idx + 1 < matches.size) matches[idx + 1].range.first else trimmed.length
            val rightChunk = trimmed.substring(nextStart, nextEnd).trim()
            val nextNodeId = registerNode(rightChunk)
            val edgeLabel = arrow.groupValues[2].trim().ifBlank { arrow.groupValues[3].trim() }
            val arrowToken = arrow.groupValues[1]
            if (prevNodeId != null && nextNodeId != null) {
                edges += MermaidEdge(
                    from = prevNodeId,
                    to = nextNodeId,
                    label = cleanMermaidLabel(edgeLabel),
                    dashed = arrowToken.contains('.'),
                    thick = arrowToken.contains('='),
                )
            }
            prevNodeId = nextNodeId
            prevEnd = nextStart
        }
    }

    val nodeList = nodesMap.values.toList()
    if (nodeList.isEmpty()) {
        return MermaidGraph(isHorizontal, emptyList(), emptyList(), emptyList())
    }

    // Topological longest-path layer assignment (cycle-safe)
    val layerOf = LinkedHashMap<String, Int>()
    val inDeg = LinkedHashMap<String, Int>()
    val outDeg = LinkedHashMap<String, Int>()
    nodeList.forEach {
        layerOf[it.id] = 0
        inDeg[it.id] = 0
        outDeg[it.id] = 0
    }
    edges.forEach { e ->
        if (e.from != e.to) {
            outDeg[e.from] = (outDeg[e.from] ?: 0) + 1
            inDeg[e.to] = (inDeg[e.to] ?: 0) + 1
        }
    }
    val maxPasses = (nodeList.size + 1).coerceAtMost(32)
    repeat(maxPasses) {
        var changed = false
        for (e in edges) {
            val fromL = layerOf[e.from] ?: continue
            val toL = layerOf[e.to] ?: continue
            if (e.from != e.to && toL <= fromL && fromL + 1 < nodeList.size) {
                layerOf[e.to] = fromL + 1
                changed = true
            }
        }
        if (!changed) return@repeat
    }

    val maxLayer = layerOf.values.maxOrNull() ?: 0
    val layers = (0..maxLayer).map { l ->
        nodeList.filter { (layerOf[it.id] ?: 0) == l }
    }.filter { it.isNotEmpty() }

    val roles = LinkedHashMap<String, MermaidNodeRole>(nodeList.size)
    nodeList.forEach { node ->
        val incoming = inDeg[node.id] ?: 0
        val outgoing = outDeg[node.id] ?: 0
        roles[node.id] = when {
            node.isDecision -> MermaidNodeRole.DECISION
            incoming == 0 && nodeList.size > 1 -> MermaidNodeRole.START
            outgoing == 0 && incoming > 0 -> MermaidNodeRole.RESULT
            else -> MermaidNodeRole.STEP
        }
    }

    return MermaidGraph(
        isHorizontal = isHorizontal,
        nodes = nodeList,
        edges = edges,
        layers = layers,
        layerOf = layerOf,
        roles = roles,
    )
}

@Suppress("DEPRECATION")
@Composable
private fun NativeMermaidDiagramCard(
    source: String,
    isClosed: Boolean,
    isStreaming: Boolean,
    onCopiedNotice: ((String) -> Unit)?,
) {
    val tokens = LocalRainTokens.current
    val clipboard = LocalClipboardManager.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val graph = remember(source) { parseMermaidGraph(source) }

    // Smart mobile-first default: long flowcharts (>= 4 layers) default to vertical top-to-bottom
    // so the entire reasoning flow is readable in one portrait glance without awkward sideways scrubbing!
    val defaultHorizontal = remember(graph.isHorizontal, graph.layers.size) {
        graph.isHorizontal && graph.layers.size <= 3
    }
    var renderHorizontal by remember(source) { mutableStateOf(defaultHorizontal) }
    var showSource by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }

    val canRenderDiagram = (isClosed || !isStreaming) && graph.nodes.isNotEmpty() && !showSource
    val dotColor = tokens.diagramDotColor
    val canvasTint = tokens.diagramCanvas
    val diagramBorder = tokens.codeBorder.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    if (showFullscreen && graph.nodes.isNotEmpty()) {
        ZoomableMermaidDialog(
            graph = graph,
            initialHorizontal = renderHorizontal,
            onDismiss = { showFullscreen = false },
        )
    }

    Surface(
        shape = ContinuousRoundedCornerShape(tokens.cardRadius),
        color = canvasTint,
        border = BorderStroke(if (tokens.border.cardWidth > 0.dp) tokens.border.cardWidth else 0.8.dp, diagramBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact flagship header bar: title + Vertical/Horizontal toggle + Source toggle + Fullscreen + Copy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.codeHeaderSurface)
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schema,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (!isClosed && isStreaming) "思路流程图（生成中…）" else "思路流程图",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (graph.nodes.isNotEmpty() && (isClosed || !isStreaming)) {
                        if (!showSource) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                    .clip(ContinuousRoundedCornerShape(tokens.components.chipRadius))
                                    .clickable { renderHorizontal = !renderHorizontal },
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = ContinuousRoundedCornerShape(tokens.components.chipRadius),
                                    color = tokens.cardSurface,
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                ) {
                                    Text(
                                        text = if (renderHorizontal) "横排" else "竖排",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                .clip(ContinuousRoundedCornerShape(tokens.components.chipRadius))
                                .clickable { showSource = !showSource },
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = ContinuousRoundedCornerShape(tokens.components.chipRadius),
                                color = tokens.cardSurface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = if (showSource) "图表" else "源码",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primaryColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        if (!showSource) {
                            IconButton(
                                onClick = { showFullscreen = true },
                                modifier = Modifier.defaultMinSize(
                                    minWidth = RainAccessibility.MinTouchTarget,
                                    minHeight = RainAccessibility.MinTouchTarget,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "全屏缩放查看流程图",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(source))
                            onCopiedNotice?.invoke("流程图源码已复制")
                        },
                        modifier = Modifier.defaultMinSize(
                            minWidth = RainAccessibility.MinTouchTarget,
                            minHeight = RainAccessibility.MinTouchTarget,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "复制 Mermaid",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            if (!canRenderDiagram) {
                Text(
                    text = source,
                    style = TabularMonoTextStyle.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            } else {
                // Subtle dot-grid technical diagram backdrop; tap canvas to inspect fullscreen with pinch-zoom
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val step = 14.dp.toPx()
                            val r = 1.dp.toPx()
                            var y = step / 2f
                            while (y < size.height) {
                                var x = step / 2f
                                while (x < size.width) {
                                    drawCircle(color = dotColor, radius = r, center = Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                        }
                        .clickable { showFullscreen = true }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NativeMermaidFlowchartCanvas(
                            graph = graph,
                            isHorizontal = renderHorizontal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableMermaidDialog(
    graph: MermaidGraph,
    initialHorizontal: Boolean,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    var isHorizontal by remember(graph) { mutableStateOf(initialHorizontal) }
    var scale by remember(graph) { mutableFloatStateOf(1f) }
    var offset by remember(graph) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        RainSystemBarsSync(isDark = tokens.isDark)
        val bgColor = tokens.diagramCanvas
        val dotColor = tokens.diagramDotColor
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .drawBehind {
                    val step = 18.dp.toPx()
                    val r = 1.1.dp.toPx()
                    var y = step / 2f
                    while (y < size.height) {
                        var x = step / 2f
                        while (x < size.width) {
                            drawCircle(color = dotColor, radius = r, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
                .onSizeChanged { viewportSize = it }
                .pointerInput(graph) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.0f
                                offset = Offset.Zero
                            }
                        },
                    )
                }
                .pointerInput(graph) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val hasTransform = pressedCount >= 2 ||
                                (panChange.getDistance() > 2f || abs(zoomChange - 1f) > 0.005f)
                            if (hasTransform) {
                                val nextScale = (scale * zoomChange).coerceIn(0.6f, 4f)
                                scale = nextScale
                                val maxX = maxOf(viewportSize.width * nextScale, viewportSize.width.toFloat())
                                val maxY = maxOf(viewportSize.height * nextScale, viewportSize.height.toFloat())
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                )
                                event.changes.forEach { if (it.pressed) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentAlignment = Alignment.Center,
            ) {
                NativeMermaidFlowchartCanvas(
                    graph = graph,
                    isHorizontal = isHorizontal,
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = "思路流程图 · ${"%.1f".format(scale)}x",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = {
                            isHorizontal = !isHorizontal
                            scale = 1f
                            offset = Offset.Zero
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = if (isHorizontal) "切换竖排" else "切换横排",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.defaultMinSize(
                            minWidth = RainAccessibility.MinTouchTarget,
                            minHeight = RainAccessibility.MinTouchTarget,
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭流程图全屏",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
            ) {
                Text(
                    text = "双指拉伸缩放 · 单指拖动平移 · 双击缩放/还原",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun NativeMermaidFlowchartCanvas(
    graph: MermaidGraph,
    isHorizontal: Boolean,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val arrowColor = primaryColor.copy(alpha = 0.78f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    val rectMap = remember(graph, isHorizontal) { HashMap<String, Rect>() }
    val orderedNodes = remember(graph) { graph.layers.flatten() }
    val labeledEdges = remember(graph) {
        graph.edges.mapIndexedNotNull { idx, e -> if (e.label.isNotBlank()) idx to e else null }
    }

    Layout(
        content = {
            orderedNodes.forEach { node ->
                val role = graph.roles[node.id] ?: MermaidNodeRole.STEP
                MermaidStyledNodeCard(
                    node = node,
                    role = role,
                    maxWidthDp = if (isHorizontal) 186 else 156,
                )
            }
            labeledEdges.forEach { (_, edge) ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.7.dp, primaryColor.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = edge.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        color = onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        },
        modifier = Modifier.drawBehind {
            val baseStrokePx = 1.6.dp.toPx()
            val thickStrokePx = 2.4.dp.toPx()
            val arrowLen = 7.dp.toPx()
            val arrowHalfAngle = 0.46

            val graphMidY = if (rectMap.isNotEmpty()) {
                val minT = rectMap.values.minOf { it.top }
                val maxB = rectMap.values.maxOf { it.bottom }
                (minT + maxB) / 2f
            } else {
                0f
            }

            graph.edges.forEach { edge ->
                val fromRect = rectMap[edge.from] ?: return@forEach
                val toRect = rectMap[edge.to] ?: return@forEach
                val fromLayer = graph.layerOf[edge.from] ?: 0
                val toLayer = graph.layerOf[edge.to] ?: 0
                val skipsLayers = abs(toLayer - fromLayer) > 1
                val geom = computeMermaidEdgeGeometry(
                    fromRect = fromRect,
                    toRect = toRect,
                    isHorizontal = isHorizontal,
                    skipsLayers = skipsLayers,
                    graphMidY = graphMidY,
                    padPx = 1.5.dp.toPx(),
                    bowClearancePx = 26.dp.toPx(),
                    skipCtrlPullPx = 20.dp.toPx(),
                )
                val path = Path().apply {
                    moveTo(geom.start.x, geom.start.y)
                    cubicTo(geom.cp1.x, geom.cp1.y, geom.cp2.x, geom.cp2.y, geom.end.x, geom.end.y)
                }
                drawPath(
                    path = path,
                    color = arrowColor,
                    style = Stroke(
                        width = if (edge.thick) thickStrokePx else baseStrokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (edge.dashed) dashEffect else null,
                    ),
                )
                drawArrowHead(geom.end, geom.cp2, arrowLen, arrowHalfAngle, arrowColor)
            }
        },
    ) { measurables, _ ->
        val loose = Constraints(minWidth = 0, maxWidth = Constraints.Infinity, minHeight = 0, maxHeight = Constraints.Infinity)
        val nodeCount = orderedNodes.size
        val nodePlaceables = (0 until nodeCount).map { measurables[it].measure(loose) }
        val labelPlaceables = (nodeCount until measurables.size).map { measurables[it].measure(loose) }

        val nodeToPlaceable = HashMap<String, Placeable>(nodeCount)
        orderedNodes.forEachIndexed { idx, node -> nodeToPlaceable[node.id] = nodePlaceables[idx] }

        // Expand gap dynamically whenever labeled edges exist so pill labels never crowd adjacent layers
        val hasLabeledEdges = labeledEdges.isNotEmpty()
        val layerGapPx = (when {
            isHorizontal && hasLabeledEdges -> 46.dp
            isHorizontal -> 34.dp
            hasLabeledEdges -> 40.dp
            else -> 28.dp
        }).roundToPx()
        val siblingGapPx = 16.dp.roundToPx()
        val padPx = 10.dp.roundToPx()

        rectMap.clear()
        val placements = ArrayList<Triple<Placeable, Int, Int>>(nodeCount)
        val totalW: Int
        val totalH: Int

        if (isHorizontal) {
            val colWidths = graph.layers.map { layer ->
                layer.maxOfOrNull { nodeToPlaceable[it.id]?.width ?: 0 } ?: 0
            }
            val colHeights = graph.layers.map { layer ->
                layer.sumOf { nodeToPlaceable[it.id]?.height ?: 0 } +
                    (layer.size - 1).coerceAtLeast(0) * siblingGapPx
            }
            val maxH = colHeights.maxOrNull() ?: 0
            var x = padPx
            graph.layers.forEachIndexed { lIdx, layer ->
                val colW = colWidths[lIdx]
                val colH = colHeights[lIdx]
                var y = padPx + ((maxH - colH) / 2).coerceAtLeast(0)
                layer.forEach { node ->
                    val p = nodeToPlaceable[node.id] ?: return@forEach
                    val nx = x + ((colW - p.width) / 2).coerceAtLeast(0)
                    placements += Triple(p, nx, y)
                    rectMap[node.id] = Rect(nx.toFloat(), y.toFloat(), (nx + p.width).toFloat(), (y + p.height).toFloat())
                    y += p.height + siblingGapPx
                }
                x += colW + layerGapPx
            }
            totalW = (x - layerGapPx + padPx).coerceAtLeast(padPx * 2)
            totalH = (maxH + padPx * 2).coerceAtLeast(padPx * 2)
        } else {
            // Vertical layout: align single-branch continuations cleanly under their parent's X lane
            // so branching graphs like B -> (C, D -> E -> F) -> G have zero crossing arrows!
            val rowHeights = graph.layers.map { layer ->
                layer.maxOfOrNull { nodeToPlaceable[it.id]?.height ?: 0 } ?: 0
            }
            val rowWidths = graph.layers.map { layer ->
                layer.sumOf { nodeToPlaceable[it.id]?.width ?: 0 } +
                    (layer.size - 1).coerceAtLeast(0) * siblingGapPx
            }
            val maxW = rowWidths.maxOrNull() ?: 0
            var y = padPx
            graph.layers.forEachIndexed { lIdx, layer ->
                val rowH = rowHeights[lIdx]
                val rowW = rowWidths[lIdx]
                if (layer.size == 1) {
                    val node = layer.first()
                    val p = nodeToPlaceable[node.id]
                    if (p != null) {
                        val parentRects = graph.edges
                            .filter { it.to == node.id }
                            .mapNotNull { rectMap[it.from] }
                        val targetCenterX = when {
                            parentRects.size == 1 && lIdx < graph.layers.lastIndex ->
                                parentRects.first().center.x.toInt()
                            else -> padPx + maxW / 2
                        }
                        val nx = (targetCenterX - p.width / 2).coerceIn(padPx, (padPx + maxW - p.width).coerceAtLeast(padPx))
                        val ny = y + ((rowH - p.height) / 2).coerceAtLeast(0)
                        placements += Triple(p, nx, ny)
                        rectMap[node.id] = Rect(nx.toFloat(), ny.toFloat(), (nx + p.width).toFloat(), (ny + p.height).toFloat())
                    }
                } else {
                    var x = padPx + ((maxW - rowW) / 2).coerceAtLeast(0)
                    layer.forEach { node ->
                        val p = nodeToPlaceable[node.id] ?: return@forEach
                        val ny = y + ((rowH - p.height) / 2).coerceAtLeast(0)
                        placements += Triple(p, x, ny)
                        rectMap[node.id] = Rect(x.toFloat(), ny.toFloat(), (x + p.width).toFloat(), (ny + p.height).toFloat())
                        x += p.width + siblingGapPx
                    }
                }
                y += rowH + layerGapPx
            }
            totalW = (maxW + padPx * 2).coerceAtLeast(padPx * 2)
            totalH = (y - layerGapPx + padPx).coerceAtLeast(padPx * 2)
        }

        // Place edge labels along actual cubic Bezier curves with collision avoidance against all node & label rects
        val layoutMidY = if (rectMap.isNotEmpty()) {
            (rectMap.values.minOf { it.top } + rectMap.values.maxOf { it.bottom }) / 2f
        } else {
            0f
        }
        val placedLabelRects = ArrayList<Rect>(labeledEdges.size)
        val edgePadPx = 1.5.dp.toPx()
        val bowClearPx = 26.dp.toPx()
        val skipCtrlPx = 20.dp.toPx()
        val clearancePadPx = 4.dp.toPx()

        layout(totalW, totalH) {
            placements.forEach { (p, x, y) -> p.placeRelative(x, y) }
            labeledEdges.forEachIndexed { labelIdx, (_, edge) ->
                val r1 = rectMap[edge.from] ?: return@forEachIndexed
                val r2 = rectMap[edge.to] ?: return@forEachIndexed
                val lp = labelPlaceables[labelIdx]
                val fromLayer = graph.layerOf[edge.from] ?: 0
                val toLayer = graph.layerOf[edge.to] ?: 0
                val skipsLayers = abs(toLayer - fromLayer) > 1
                val geom = computeMermaidEdgeGeometry(
                    fromRect = r1,
                    toRect = r2,
                    isHorizontal = isHorizontal,
                    skipsLayers = skipsLayers,
                    graphMidY = layoutMidY,
                    padPx = edgePadPx,
                    bowClearancePx = bowClearPx,
                    skipCtrlPullPx = skipCtrlPx,
                )

                val sampleTs = listOf(0.50f, 0.36f, 0.64f, 0.28f, 0.72f)
                val nudgeOffsets = listOf(0f, -14f, 14f)
                var bestX = 0
                var bestY = 0
                var bestOverlap = Float.MAX_VALUE

                outer@ for (t in sampleTs) {
                    val pt = evalCubicBezier(geom.start, geom.cp1, geom.cp2, geom.end, t)
                    for (nudge in nudgeOffsets) {
                        val cx = if (isHorizontal) pt.x else pt.x + nudge
                        val cy = if (isHorizontal) pt.y + nudge else pt.y
                        val lx = (cx - lp.width / 2f).toInt().coerceIn(0, (totalW - lp.width).coerceAtLeast(0))
                        val ly = (cy - lp.height / 2f).toInt().coerceIn(0, (totalH - lp.height).coerceAtLeast(0))
                        val candRect = Rect(
                            lx.toFloat() - clearancePadPx,
                            ly.toFloat() - clearancePadPx,
                            (lx + lp.width).toFloat() + clearancePadPx,
                            (ly + lp.height).toFloat() + clearancePadPx,
                        )
                        var overlapArea = 0f
                        for (nodeRect in rectMap.values) {
                            overlapArea += rectOverlapArea(candRect, nodeRect)
                        }
                        for (prevLabel in placedLabelRects) {
                            overlapArea += rectOverlapArea(candRect, prevLabel) * 1.5f
                        }
                        if (overlapArea < bestOverlap) {
                            bestOverlap = overlapArea
                            bestX = lx
                            bestY = ly
                            if (overlapArea <= 0.01f) break@outer
                        }
                    }
                }
                placedLabelRects += Rect(
                    bestX.toFloat(),
                    bestY.toFloat(),
                    (bestX + lp.width).toFloat(),
                    (bestY + lp.height).toFloat(),
                )
                lp.placeRelative(x = bestX, y = bestY)
            }
        }
    }
}

private data class MermaidEdgeGeometry(
    val start: Offset,
    val cp1: Offset,
    val cp2: Offset,
    val end: Offset,
)

private fun computeMermaidEdgeGeometry(
    fromRect: Rect,
    toRect: Rect,
    isHorizontal: Boolean,
    skipsLayers: Boolean,
    graphMidY: Float,
    padPx: Float,
    bowClearancePx: Float,
    skipCtrlPullPx: Float,
): MermaidEdgeGeometry {
    if (isHorizontal) {
        val forward = toRect.left >= fromRect.left
        val start = if (forward) Offset(fromRect.right, fromRect.center.y) else Offset(fromRect.left, fromRect.center.y)
        val end = if (forward) Offset(toRect.left - padPx, toRect.center.y) else Offset(toRect.right + padPx, toRect.center.y)
        val dx = ((end.x - start.x) * 0.46f).let { if (abs(it) < 18f) if (forward) 18f else -18f else it }
        return if (skipsLayers) {
            // Route long-span horizontal arcs cleanly above or below intermediate nodes
            val upperBias = (fromRect.center.y + toRect.center.y) / 2f <= graphMidY
            val bowY = if (upperBias) {
                minOf(fromRect.top, toRect.top) - bowClearancePx
            } else {
                maxOf(fromRect.bottom, toRect.bottom) + bowClearancePx
            }
            MermaidEdgeGeometry(
                start = start,
                cp1 = Offset(start.x + dx * 0.85f, bowY),
                cp2 = Offset(end.x - dx * 0.85f, bowY),
                end = end,
            )
        } else {
            MermaidEdgeGeometry(
                start = start,
                cp1 = Offset(start.x + dx, start.y),
                cp2 = Offset(end.x - dx, end.y),
                end = end,
            )
        }
    } else {
        val downward = toRect.top >= fromRect.top
        val start = if (downward) Offset(fromRect.center.x, fromRect.bottom) else Offset(fromRect.center.x, fromRect.top)
        val baseEndY = if (downward) toRect.top - padPx else toRect.bottom + padPx
        val dy = ((baseEndY - start.y) * 0.46f).let { if (abs(it) < 16f) if (downward) 16f else -16f else it }
        return if (skipsLayers) {
            val laneX = fromRect.center.x
            val targetEntryX = when {
                laneX < toRect.center.x -> toRect.left + toRect.width * 0.28f
                laneX > toRect.center.x -> toRect.right - toRect.width * 0.28f
                else -> toRect.center.x
            }
            val adjustedEnd = Offset(targetEntryX, baseEndY)
            MermaidEdgeGeometry(
                start = start,
                cp1 = Offset(laneX, start.y + (adjustedEnd.y - start.y) * 0.55f),
                cp2 = Offset(laneX, adjustedEnd.y - skipCtrlPullPx),
                end = adjustedEnd,
            )
        } else {
            val end = Offset(toRect.center.x, baseEndY)
            MermaidEdgeGeometry(
                start = start,
                cp1 = Offset(start.x, start.y + dy),
                cp2 = Offset(end.x, end.y - dy),
                end = end,
            )
        }
    }
}

private fun evalCubicBezier(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val tt = t * t
    val uu = u * u
    val uuu = uu * u
    val ttt = tt * t
    val x = uuu * p0.x + 3f * uu * t * p1.x + 3f * u * tt * p2.x + ttt * p3.x
    val y = uuu * p0.y + 3f * uu * t * p1.y + 3f * u * tt * p2.y + ttt * p3.y
    return Offset(x, y)
}

private fun rectOverlapArea(a: Rect, b: Rect): Float {
    val dx = minOf(a.right, b.right) - maxOf(a.left, b.left)
    val dy = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
    return if (dx > 0f && dy > 0f) dx * dy else 0f
}

@Composable
private fun MermaidStyledNodeCard(
    node: MermaidNode,
    role: MermaidNodeRole,
    maxWidthDp: Int,
) {
    val tokens = LocalRainTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val lines = remember(node.label) { node.label.lines().filter { it.isNotBlank() } }
    val headline = lines.firstOrNull().orEmpty()
    val subtitle = if (lines.size > 1) lines.drop(1).joinToString("\n") else ""

    val bgColor = when (role) {
        MermaidNodeRole.START -> lerp(
            tokens.cardSurface,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = tokens.cardSurface.alpha),
            if (tokens.isDark) 0.55f else 0.72f,
        )
        MermaidNodeRole.RESULT -> lerp(
            tokens.cardSurface,
            tokens.successContainer.copy(alpha = tokens.cardSurface.alpha),
            if (tokens.isDark) 0.55f else 0.75f,
        )
        MermaidNodeRole.DECISION -> lerp(
            tokens.cardSurface,
            tokens.warningContainer.copy(alpha = tokens.cardSurface.alpha),
            if (tokens.isDark) 0.50f else 0.70f,
        )
        MermaidNodeRole.STEP -> tokens.cardSurface
    }
    val borderColor = when (role) {
        MermaidNodeRole.START -> primary.copy(alpha = 0.65f)
        MermaidNodeRole.RESULT -> tokens.successContent.copy(alpha = 0.60f)
        MermaidNodeRole.DECISION -> tokens.warningContent.copy(alpha = 0.60f)
        MermaidNodeRole.STEP -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
    }
    val accentBarColor = when (role) {
        MermaidNodeRole.START -> primary
        MermaidNodeRole.RESULT -> tokens.successContent
        MermaidNodeRole.DECISION -> tokens.warningContent
        MermaidNodeRole.STEP -> primary.copy(alpha = 0.65f)
    }
    val shape = when {
        node.isStadium || role == MermaidNodeRole.START || role == MermaidNodeRole.RESULT -> ContinuousRoundedCornerShape(14.dp)
        role == MermaidNodeRole.DECISION -> ContinuousRoundedCornerShape(18.dp)
        else -> ContinuousRoundedCornerShape(11.dp)
    }

    Box(
        modifier = Modifier
            .widthIn(min = 96.dp, max = maxWidthDp.dp)
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(if (role == MermaidNodeRole.STEP) 1.dp else 1.25.dp, borderColor), shape)
            .then(
                if (role == MermaidNodeRole.STEP) {
                    Modifier.drawBehind {
                        drawRect(
                            color = accentBarColor,
                            topLeft = Offset.Zero,
                            size = Size(3.dp.toPx(), size.height),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .padding(
                start = if (role == MermaidNodeRole.STEP) 13.dp else 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (role) {
                    MermaidNodeRole.START -> Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(13.dp),
                    )
                    MermaidNodeRole.RESULT -> Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = tokens.successContent,
                        modifier = Modifier.size(13.dp),
                    )
                    MermaidNodeRole.DECISION -> Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(tokens.warningContent),
                    )
                    MermaidNodeRole.STEP -> Unit
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = when (role) {
                        MermaidNodeRole.RESULT -> tokens.successContent
                        MermaidNodeRole.DECISION -> tokens.warningContent
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                )
            }
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArrowHead(
    end: Offset,
    controlPoint: Offset,
    arrowLen: Float,
    halfAngle: Double,
    color: Color,
) {
    val angle = atan2((end.y - controlPoint.y).toDouble(), (end.x - controlPoint.x).toDouble())
    val p1 = Offset(
        x = end.x - (arrowLen * cos(angle - halfAngle)).toFloat(),
        y = end.y - (arrowLen * sin(angle - halfAngle)).toFloat(),
    )
    val p2 = Offset(
        x = end.x - (arrowLen * cos(angle + halfAngle)).toFloat(),
        y = end.y - (arrowLen * sin(angle + halfAngle)).toFloat(),
    )
    val headPath = Path().apply {
        moveTo(end.x, end.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        close()
    }
    drawPath(path = headPath, color = color)
}

// =========================================================================
// Pure-Kotlin Markdown Block Parser (O(N) Monotonic, Recursive Quotes)
// =========================================================================

private val DIVIDER_REGEX = Regex("^([-*_])\\1{2,}$")
private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
private val NUMBERED_ITEM_REGEX = Regex("^(\\d+)[.)]\\s+(.+)$")
private val EMBEDDED_DISPLAY_MATH_REGEX = Regex("\\$\\$([\\s\\S]+?)\\$\\$|\\\\\\[([\\s\\S]+?)\\\\\\]")
private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

private val MERMAID_BR_REGEX = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
private val MERMAID_ID_PREFIX_REGEX = Regex("^([A-Za-z0-9_]+)\\s*(.+)$")
private val MERMAID_ARROW_REGEX = Regex("\\s*(-->|==>|-.->|->>|->|---)\\s*(?:\\|([^|]+)\\||\"([^\"]+)\")?\\s*")
private val MERMAID_ID_CLEAN_REGEX = Regex("[^A-Za-z0-9_\\u4e00-\\u9fa5]")

private fun parseMermaidNodeToken(token: String): Triple<String, String, String>? {
    val m = MERMAID_ID_PREFIX_REGEX.matchEntire(token) ?: return null
    val id = m.groupValues[1]
    val rest = m.groupValues[2].trim()
    val pairs = listOf(
        "[(" to ")]",
        "[[" to "]]",
        "([" to "])",
        "((" to "))",
        "{{" to "}}",
        "[" to "]",
        "(" to ")",
        "{" to "}",
    )
    for ((open, close) in pairs) {
        if (rest.startsWith(open) && rest.endsWith(close) && rest.length > open.length + close.length) {
            val body = rest.substring(open.length, rest.length - close.length)
            return Triple(id, open, body)
        }
    }
    return null
}

private fun computeQuotedRanges(line: String): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    var inQuote = false
    var start = -1
    var i = 0
    while (i < line.length) {
        if (line[i] == '"' && (i == 0 || line[i - 1] != '\\')) {
            if (!inQuote) {
                inQuote = true
                start = i
            } else {
                ranges += start..i
                inQuote = false
            }
        }
        i++
    }
    return ranges
}

internal fun parseRichMarkdownBlocks(markdown: String, quoteDepth: Int = 0): List<RichBlock> {
    if (markdown.isBlank()) return emptyList()
    val lines = markdown.replace("\r\n", "\n").lines()
    val blocks = mutableListOf<RichBlock>()
    var i = 0

    while (i < lines.size) {
        val loopStart = i
        val raw = lines[i]
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // 1. Fenced code or Mermaid block ```...```
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim().lowercase()
            val buf = mutableListOf<String>()
            i++
            var closed = false
            while (i < lines.size) {
                if (lines[i].trim().startsWith("```")) {
                    closed = true
                    i++
                    break
                }
                buf += lines[i]
                i++
            }
            val body = buf.joinToString("\n").trim()
            if (lang == "mermaid") {
                blocks += RichBlock.Mermaid(source = body, isClosed = closed)
            } else {
                blocks += RichBlock.Code(lang, body)
            }
            continue
        }

        // 2. Display math block $$...$$ or \[...\] (also handles trailing $$ / \[ opening at end of a prose line)
        val trailingMathOpen = detectTrailingDisplayMathOpen(trimmed)
        if (trimmed.startsWith("$$") || trimmed.startsWith("\\[") || trailingMathOpen != null) {
            val isBracket: Boolean
            val openDelim: String
            val closeDelim: String
            val afterOpen: String
            if (trailingMathOpen != null && !trimmed.startsWith("$$") && !trimmed.startsWith("\\[")) {
                val (prefixText, delim) = trailingMathOpen
                if (prefixText.isNotEmpty()) {
                    appendParagraphWithEmbeddedDisplayMath(prefixText, blocks)
                }
                isBracket = delim == "\\["
                openDelim = delim
                closeDelim = if (isBracket) "\\]" else "$$"
                afterOpen = ""
            } else {
                isBracket = trimmed.startsWith("\\[")
                openDelim = if (isBracket) "\\[" else "$$"
                closeDelim = if (isBracket) "\\]" else "$$"
                afterOpen = trimmed.removePrefix(openDelim).trim()
            }
            if (afterOpen.endsWith(closeDelim) && afterOpen.length > closeDelim.length) {
                blocks += RichBlock.Math(afterOpen.removeSuffix(closeDelim).trim())
                i++
                continue
            }
            val buf = mutableListOf<String>()
            if (afterOpen.isNotEmpty()) buf += afterOpen
            i++
            while (i < lines.size) {
                val cur = lines[i].trim()
                if (cur.endsWith(closeDelim)) {
                    val beforeClose = cur.removeSuffix(closeDelim).trim()
                    if (beforeClose.isNotEmpty()) buf += beforeClose
                    i++
                    break
                }
                buf += lines[i]
                i++
            }
            val mathBody = buf.joinToString("\n").trim()
            if (mathBody.isNotEmpty()) {
                blocks += RichBlock.Math(mathBody)
            }
            continue
        }

        // 3. Horizontal rule (---, ***, ___)
        if (DIVIDER_REGEX.matches(trimmed)) {
            blocks += RichBlock.Divider
            i++
            continue
        }

        // 4. Heading #, ##, ..., ######
        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            blocks += RichBlock.Heading(
                level = headingMatch.groupValues[1].length.coerceIn(1, 4),
                text = headingMatch.groupValues[2].trim(),
            )
            i++
            continue
        }

        // 5. Blockquote (> ...) — recursively parses inner headings, lists, display math & tables!
        if (trimmed.startsWith(">")) {
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines += lines[i].trim().removePrefix(">").removePrefix(" ")
                i++
            }
            val quoteText = quoteLines.joinToString("\n").trim()
            if (quoteText.isNotEmpty()) {
                val innerBlocks = if (quoteDepth < 2) {
                    parseRichMarkdownBlocks(quoteText, quoteDepth = quoteDepth + 1)
                } else {
                    listOf(RichBlock.Paragraph(quoteText))
                }
                if (innerBlocks.isNotEmpty()) {
                    blocks += RichBlock.Quote(innerBlocks)
                }
            }
            continue
        }

        // 6. Markdown Table (header | separator | rows)
        if (trimmed.contains('|') && i + 1 < lines.size && isTableSeparator(lines[i + 1].trim())) {
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().contains('|') && !isTableSeparator(lines[i].trim())) {
                rows += splitTableRow(lines[i].trim())
                i++
            }
            blocks += RichBlock.Table(headers, rows)
            continue
        }

        // 7. Bullet list (-, *, •)
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")) {
            val items = mutableListOf<String>()
            while (i < lines.size) {
                val t = lines[i].trim()
                val stripped = when {
                    t.startsWith("- ") -> t.removePrefix("- ").trim()
                    t.startsWith("* ") -> t.removePrefix("* ").trim()
                    t.startsWith("• ") -> t.removePrefix("• ").trim()
                    else -> null
                } ?: break
                items += stripped
                i++
            }
            blocks += RichBlock.BulletList(items)
            continue
        }

        // 8. Numbered list (1. / 1))
        if (NUMBERED_ITEM_REGEX.matches(trimmed)) {
            val items = mutableListOf<Pair<String, String>>()
            while (i < lines.size) {
                val m = NUMBERED_ITEM_REGEX.matchEntire(lines[i].trim()) ?: break
                items += m.groupValues[1] to m.groupValues[2].trim()
                i++
            }
            blocks += RichBlock.NumberedList(items)
            continue
        }

        // 9. Paragraph (strictly monotonic; breaks ONLY on real block delimiters)
        val para = mutableListOf<String>()
        while (i < lines.size) {
            val cur = lines[i].trim()
            if (para.isNotEmpty() && isParagraphBoundary(lines, i, cur)) {
                break
            }
            para += cur
            i++
        }
        val paraText = para.joinToString("\n")
        appendParagraphWithEmbeddedDisplayMath(paraText, blocks)

        if (i <= loopStart) {
            blocks += RichBlock.Paragraph(trimmed)
            i = loopStart + 1
        }
    }

    return blocks
}

/**
 * Detects a prose line ending with an unclosed multi-line display math opener like `由此可得：$$` or `计算：\[`.
 */
private fun detectTrailingDisplayMathOpen(trimmed: String): Pair<String, String>? {
    if (trimmed.endsWith("$$")) {
        val before = trimmed.removeSuffix("$$").trim()
        // Only treat as opener if there isn't an earlier matching $$ on the same line
        if (before.isNotEmpty() && !before.contains("$$")) {
            return before to "$$"
        }
    }
    if (trimmed.endsWith("\\[")) {
        val before = trimmed.removeSuffix("\\[").trim()
        if (before.isNotEmpty() && !before.contains("\\[")) {
            return before to "\\["
        }
    }
    return null
}

private fun isParagraphBoundary(lines: List<String>, index: Int, trimmed: String): Boolean {
    if (trimmed.isEmpty()) return true
    if (trimmed.startsWith("```") || trimmed.startsWith("$$") || trimmed.startsWith("\\[")) return true
    if (detectTrailingDisplayMathOpen(trimmed) != null) return true
    if (trimmed.startsWith(">") || trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")) return true
    if (HEADING_REGEX.matches(trimmed)) return true
    if (DIVIDER_REGEX.matches(trimmed)) return true
    if (NUMBERED_ITEM_REGEX.matches(trimmed)) return true
    if (trimmed.contains('|') && index + 1 < lines.size && isTableSeparator(lines[index + 1].trim())) return true
    return false
}

private fun appendParagraphWithEmbeddedDisplayMath(
    paraText: String,
    out: MutableList<RichBlock>,
) {
    if (paraText.isBlank()) return
    val matches = EMBEDDED_DISPLAY_MATH_REGEX.findAll(paraText).toList()
    if (matches.isEmpty()) {
        out += RichBlock.Paragraph(paraText)
        return
    }
    var cursor = 0
    for (m in matches) {
        if (m.range.first > cursor) {
            val before = paraText.substring(cursor, m.range.first).trim()
            if (before.isNotEmpty()) out += RichBlock.Paragraph(before)
        }
        val latex = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim()
        if (latex.isNotEmpty()) out += RichBlock.Math(latex)
        cursor = m.range.last + 1
    }
    if (cursor < paraText.length) {
        val tail = paraText.substring(cursor).trim()
        if (tail.isNotEmpty()) out += RichBlock.Paragraph(tail)
    }
}

private fun isTableSeparator(line: String): Boolean =
    line.contains('-') && line.replace("|", "").replace("-", "").replace(":", "").trim().isEmpty()

private fun splitTableRow(line: String): List<String> =
    line.trim().trim('|').split('|').map { it.trim() }

// =========================================================================
// Recursive Inline Markdown + Balanced-Brace Native BaselineShift Math Engine
// =========================================================================

internal fun buildInlineRichString(
    text: String,
    inkColor: Color,
    accentColor: Color,
    successColor: Color,
    errorColor: Color,
): AnnotatedString = buildAnnotatedString {
    appendInlineMarkdown(
        builder = this,
        text = text,
        inkColor = inkColor,
        accentColor = accentColor,
        successColor = successColor,
        errorColor = errorColor,
        isBold = false,
        depth = 0,
    )
}

private fun appendInlineMarkdown(
    builder: AnnotatedString.Builder,
    text: String,
    inkColor: Color,
    accentColor: Color,
    successColor: Color,
    errorColor: Color,
    isBold: Boolean,
    depth: Int,
) {
    if (text.isEmpty()) return
    if (depth >= 4) {
        builder.append(text)
        return
    }
    var i = 0
    val n = text.length
    while (i < n) {
        // 1. Escaped dollar sign \$ -> literal $
        if (text[i] == '\\' && i + 1 < n && text[i + 1] == '$') {
            builder.append('$')
            i += 2
            continue
        }

        // 2. Inline math \( ... \) or fallback \[ ... \]
        if (text[i] == '\\' && i + 1 < n && (text[i + 1] == '(' || text[i + 1] == '[')) {
            val closeDelim = if (text[i + 1] == '(') "\\)" else "\\]"
            val closeIdx = text.indexOf(closeDelim, i + 2)
            if (closeIdx > i + 2) {
                val mathBody = text.substring(i + 2, closeIdx)
                appendStyledInlineMath(builder, mathBody, inkColor, isBold)
                i = closeIdx + 2
                continue
            }
        }

        // 3. Inline math $$ ... $$ (e.g. inside table cells or headings) or $ ... $
        if (text[i] == '$') {
            if (i + 1 < n && text[i + 1] == '$') {
                val closeIdx = text.indexOf("$$", i + 2)
                if (closeIdx > i + 2) {
                    val mathBody = text.substring(i + 2, closeIdx)
                    appendStyledInlineMath(builder, mathBody, inkColor, isBold)
                    i = closeIdx + 2
                    continue
                }
            } else {
                val closeIdx = findClosingSingleDollar(text, i + 1)
                if (closeIdx > i + 1) {
                    val mathBody = text.substring(i + 1, closeIdx)
                    appendStyledInlineMath(builder, mathBody, inkColor, isBold)
                    i = closeIdx + 1
                    continue
                }
            }
        }

        // 4. Inline code `...`
        if (text[i] == '`') {
            val closeIdx = text.indexOf('`', i + 1)
            if (closeIdx > i + 1) {
                val codeText = text.substring(i + 1, closeIdx)
                builder.withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.5.sp,
                        background = accentColor.copy(alpha = 0.11f),
                        color = accentColor,
                    ),
                ) {
                    append(" $codeText ")
                }
                i = closeIdx + 1
                continue
            }
        }

        // 5. Bold **...** (recursively parses inner $math$ and `code` — NEVER leaks raw $ signs!)
        if (i + 1 < n && text[i] == '*' && text[i + 1] == '*') {
            val closeIdx = text.indexOf("**", i + 2)
            if (closeIdx > i + 2) {
                val inner = text.substring(i + 2, closeIdx)
                builder.withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = inkColor)) {
                    appendInlineMarkdown(
                        builder = this,
                        text = inner,
                        inkColor = inkColor,
                        accentColor = accentColor,
                        successColor = successColor,
                        errorColor = errorColor,
                        isBold = true,
                        depth = depth + 1,
                    )
                }
                i = closeIdx + 2
                continue
            }
        }

        // 6. Strikethrough ~~...~~
        if (i + 1 < n && text[i] == '~' && text[i + 1] == '~') {
            val closeIdx = text.indexOf("~~", i + 2)
            if (closeIdx > i + 2) {
                val inner = text.substring(i + 2, closeIdx)
                builder.withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    appendInlineMarkdown(
                        builder = this,
                        text = inner,
                        inkColor = inkColor,
                        accentColor = accentColor,
                        successColor = successColor,
                        errorColor = errorColor,
                        isBold = isBold,
                        depth = depth + 1,
                    )
                }
                i = closeIdx + 2
                continue
            }
        }

        // 7. Italic *...* (only if no newline and not a bare multiplication sign surrounded by spaces)
        if (text[i] == '*' && (i + 1 < n && text[i + 1] != ' ' && text[i + 1] != '*')) {
            val closeIdx = findClosingSingleAsterisk(text, i + 1)
            if (closeIdx > i + 1) {
                val inner = text.substring(i + 1, closeIdx)
                builder.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    appendInlineMarkdown(
                        builder = this,
                        text = inner,
                        inkColor = inkColor,
                        accentColor = accentColor,
                        successColor = successColor,
                        errorColor = errorColor,
                        isBold = isBold,
                        depth = depth + 1,
                    )
                }
                i = closeIdx + 1
                continue
            }
        }

        // 8. Markdown link [label](url) -> crisp styled label
        if (text[i] == '[') {
            val closeBracket = text.indexOf(']', i + 1)
            if (closeBracket > i + 1 && closeBracket + 1 < n && text[closeBracket + 1] == '(') {
                val closeParen = text.indexOf(')', closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    val linkLabel = text.substring(i + 1, closeBracket)
                    builder.withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Medium)) {
                        append(linkLabel)
                    }
                    i = closeParen + 1
                    continue
                }
            }
        }

        // 9. Semantic check / cross markers
        when (text[i]) {
            '✓', '✔', '✅' -> {
                builder.withStyle(SpanStyle(color = successColor, fontWeight = FontWeight.Bold)) {
                    append(" ✓")
                }
                i++
                continue
            }
            '✗', '✘', '❌' -> {
                builder.withStyle(SpanStyle(color = errorColor, fontWeight = FontWeight.Bold)) {
                    append(" ✗")
                }
                i++
                continue
            }
        }

        builder.append(text[i])
        i++
    }
}

private fun findClosingSingleDollar(text: String, start: Int): Int {
    var i = start
    while (i < text.length) {
        val ch = text[i]
        if (ch == '\n') return -1
        if (ch == '\\' && i + 1 < text.length) {
            i += 2
            continue
        }
        if (ch == '$') {
            // Do not match empty $$ as closing single $
            if (i == start) return -1
            return i
        }
        i++
    }
    return -1
}

private fun findClosingSingleAsterisk(text: String, start: Int): Int {
    var i = start
    while (i < text.length) {
        val ch = text[i]
        if (ch == '\n' || ch == '$') return -1
        if (ch == '*' && text[i - 1] != ' ') {
            return i
        }
        i++
    }
    return -1
}

private fun appendStyledInlineMath(
    builder: AnnotatedString.Builder,
    latex: String,
    inkColor: Color,
    isBold: Boolean,
) {
    val baseMathStyle = SpanStyle(
        fontFamily = FontFamily.Serif,
        fontStyle = FontStyle.Italic,
        fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
        color = inkColor,
    )
    builder.withStyle(baseMathStyle) {
        InlineLatexRenderer(latex.trim(), depth = 0).renderInto(this)
    }
}

/**
 * Plain-text inline LaTeX converter powered by the exact same balanced-brace parser
 * (handles arbitrarily nested `\frac{x^{n+1}}{n+1}`, `\sqrt{x^2+1}`, `\int_a^b`, etc.).
 */
internal fun prettifyInlineMath(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return runCatching {
        InlineLatexRenderer(trimmed, depth = 0).renderToPlainText()
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }.getOrElse { trimmed }
}

/**
 * Balanced-brace recursive inline LaTeX parser & renderer:
 * - Zero fragile `[^{}]+` regexes — handles arbitrarily nested braces (`\frac{x^{n+1}}{n+1}`, `\sum_{k=1}^{n}`).
 * - Renders `^{...}` / `_{...}` using native Compose [BaselineShift.Superscript] / [BaselineShift.Subscript]
 *   so EVERY character (a, b, c, ∞, n+1, k-1, Greek) displays as a crisp real subscript/superscript!
 */
private class InlineLatexRenderer(
    private val src: String,
    private val depth: Int = 0,
) {
    private var pos = 0

    fun renderInto(out: AnnotatedString.Builder) {
        if (depth >= 12) {
            out.append(src)
            return
        }
        while (pos < src.length) {
            val startPos = pos
            val ch = src[pos]
            when {
                ch == '\\' -> renderCommand(out)
                ch == '{' -> {
                    val inner = readBraceGroupRaw()
                    InlineLatexRenderer(inner, depth + 1).renderInto(out)
                }
                ch == '}' -> pos++
                ch == '^' -> {
                    pos++
                    val arg = readScriptArgRaw()
                    if (arg.isNotEmpty()) {
                        out.withStyle(
                            SpanStyle(
                                baselineShift = BaselineShift.Superscript,
                                fontSize = 0.72.em,
                                fontStyle = FontStyle.Normal,
                            ),
                        ) {
                            InlineLatexRenderer(arg, depth + 1).renderInto(this)
                        }
                    }
                }
                ch == '_' -> {
                    pos++
                    val arg = readScriptArgRaw()
                    if (arg.isNotEmpty()) {
                        out.withStyle(
                            SpanStyle(
                                baselineShift = BaselineShift.Subscript,
                                fontSize = 0.72.em,
                                fontStyle = FontStyle.Normal,
                            ),
                        ) {
                            InlineLatexRenderer(arg, depth + 1).renderInto(this)
                        }
                    }
                }
                ch == '~' -> {
                    out.append(' ')
                    pos++
                }
                ch == '-' -> {
                    out.append('−')
                    pos++
                }
                else -> {
                    out.append(ch)
                    pos++
                }
            }
            if (pos == startPos) pos++
        }
    }

    fun renderToPlainText(): String {
        val sb = StringBuilder()
        if (depth >= 12) return src
        while (pos < src.length) {
            val startPos = pos
            val ch = src[pos]
            when {
                ch == '\\' -> renderCommandPlain(sb)
                ch == '{' -> {
                    val inner = readBraceGroupRaw()
                    sb.append(InlineLatexRenderer(inner, depth + 1).renderToPlainText())
                }
                ch == '}' -> pos++
                ch == '^' -> {
                    pos++
                    val arg = InlineLatexRenderer(readScriptArgRaw(), depth + 1).renderToPlainText().trim()
                    if (arg.isNotEmpty()) {
                        sb.append(toUnicodeSuperscript(arg) ?: if (arg.length == 1) "^$arg" else "^($arg)")
                    }
                }
                ch == '_' -> {
                    pos++
                    val arg = InlineLatexRenderer(readScriptArgRaw(), depth + 1).renderToPlainText().trim()
                    if (arg.isNotEmpty()) {
                        sb.append(toUnicodeSubscript(arg) ?: if (arg.length == 1) "_$arg" else "_($arg)")
                    }
                }
                ch == '~' -> {
                    sb.append(' ')
                    pos++
                }
                else -> {
                    sb.append(ch)
                    pos++
                }
            }
            if (pos == startPos) pos++
        }
        return sb.toString()
    }

    private fun renderCommand(out: AnnotatedString.Builder) {
        pos++ // consume '\'
        if (pos >= src.length) return
        val first = src[pos]
        if (!first.isLetter()) {
            pos++
            when (first) {
                ',', ';', ':', ' ' -> out.append(' ')
                '!' -> Unit
                '|' -> out.append('‖')
                '\\' -> out.append("; ")
                else -> out.append(first)
            }
            return
        }
        val cmd = readLetters()
        when (cmd) {
            "frac", "dfrac", "tfrac", "cfrac" -> {
                val numRaw = readBraceGroupRaw().trim()
                val denRaw = readBraceGroupRaw().trim()
                val wrapNum = needsFractionParens(numRaw)
                val wrapDen = needsFractionParens(denRaw)
                if (wrapNum) out.append('(')
                InlineLatexRenderer(numRaw, depth + 1).renderInto(out)
                if (wrapNum) out.append(')')
                out.append('/')
                if (wrapDen) out.append('(')
                InlineLatexRenderer(denRaw, depth + 1).renderInto(out)
                if (wrapDen) out.append(')')
            }
            "binom", "dbinom", "tbinom" -> {
                val nRaw = readBraceGroupRaw().trim()
                val kRaw = readBraceGroupRaw().trim()
                out.append("C(")
                InlineLatexRenderer(nRaw, depth + 1).renderInto(out)
                out.append(", ")
                InlineLatexRenderer(kRaw, depth + 1).renderInto(out)
                out.append(")")
            }
            "sqrt" -> {
                val optIdx = readOptionalBracketRaw()
                val body = readBraceGroupRaw().trim()
                if (!optIdx.isNullOrBlank()) {
                    out.withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.68.em)) {
                        InlineLatexRenderer(optIdx.trim(), depth + 1).renderInto(this)
                    }
                }
                out.append('√')
                val simple = body.length <= 2 && !body.contains(' ') && !body.contains('\\')
                if (!simple) out.append('(')
                InlineLatexRenderer(body, depth + 1).renderInto(out)
                if (!simple) out.append(')')
            }
            "lim", "limsup", "liminf" -> {
                out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(cmd) }
                skipSpacesAndLimitsDirective()
                if (pos < src.length && src[pos] == '_') {
                    pos++
                    val subRaw = readScriptArgRaw().trim()
                    if (subRaw.isNotEmpty()) {
                        out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append('(') }
                        InlineLatexRenderer(subRaw, depth + 1).renderInto(out)
                        out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(") ") }
                    }
                }
            }
            "int", "iint", "iiint", "oint", "sum", "prod" -> {
                val sym = when (cmd) {
                    "sum" -> "∑"
                    "prod" -> "∏"
                    "iint" -> "∬"
                    "iiint" -> "∭"
                    "oint" -> "∮"
                    else -> "∫"
                }
                out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(sym) }
                skipSpacesAndLimitsDirective()
            }
            "overset", "stackrel" -> {
                val top = readBraceGroupRaw().trim()
                val base = readBraceGroupRaw().trim()
                InlineLatexRenderer(base, depth + 1).renderInto(out)
                if (top.isNotEmpty()) {
                    out.withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.68.em)) {
                        InlineLatexRenderer(top, depth + 1).renderInto(this)
                    }
                }
            }
            "underset" -> {
                val bot = readBraceGroupRaw().trim()
                val base = readBraceGroupRaw().trim()
                InlineLatexRenderer(base, depth + 1).renderInto(out)
                if (bot.isNotEmpty()) {
                    out.withStyle(SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = 0.68.em)) {
                        InlineLatexRenderer(bot, depth + 1).renderInto(this)
                    }
                }
            }
            "xrightarrow", "xleftarrow" -> {
                readOptionalBracketRaw()
                val label = readBraceGroupRaw().trim()
                val arrow = if (cmd == "xrightarrow") " → " else " ← "
                if (label.isNotEmpty()) {
                    out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(" —(") }
                    InlineLatexRenderer(label, depth + 1).renderInto(out)
                    out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(")$arrow") }
                } else {
                    out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(arrow) }
                }
            }
            "text", "textrm", "mathrm", "mathsf", "texttt", "operatorname" -> {
                val body = readBraceGroupRaw()
                out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) {
                    InlineLatexRenderer(body.replace("$", ""), depth + 1).renderInto(this)
                }
            }
            "textbf", "mathbf", "boldsymbol", "bm" -> {
                val body = readBraceGroupRaw()
                out.withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Normal)) {
                    InlineLatexRenderer(body, depth + 1).renderInto(this)
                }
            }
            "mathcal", "mathscr", "mathfrak", "mathit", "boxed", "underbrace", "overbrace", "cancel" -> {
                val body = readBraceGroupRaw()
                InlineLatexRenderer(body, depth + 1).renderInto(out)
            }
            "mathbb" -> {
                val letter = readBraceGroupRaw().trim()
                out.withStyle(SpanStyle(fontStyle = FontStyle.Normal, fontWeight = FontWeight.Bold)) {
                    append(BLACKBOARD_INLINE_MAP[letter] ?: letter)
                }
            }
            "bar", "overline" -> {
                val body = readBraceGroupRaw()
                InlineLatexRenderer(body, depth + 1).renderInto(out)
                out.append('\u0304')
            }
            "hat", "widehat" -> {
                val body = readBraceGroupRaw()
                InlineLatexRenderer(body, depth + 1).renderInto(out)
                out.append('\u0302')
            }
            "vec", "overrightarrow" -> {
                val body = readBraceGroupRaw()
                InlineLatexRenderer(body, depth + 1).renderInto(out)
                out.append('\u20D7')
            }
            "tilde", "widetilde" -> {
                val body = readBraceGroupRaw()
                InlineLatexRenderer(body, depth + 1).renderInto(out)
                out.append('\u0303')
            }
            "color", "hspace", "vspace", "phantom", "label" -> {
                readBraceGroupRaw()
                if (cmd == "hspace") out.append(' ')
            }
            "textcolor", "colorbox" -> {
                readBraceGroupRaw()
                val body = readBraceGroupRaw()
                InlineLatexRenderer(body, depth + 1).renderInto(out)
            }
            "left", "right", "middle" -> {
                skipSpaces()
                if (pos < src.length && src[pos] == '.') {
                    pos++ // invisible delimiter \left. / \right.
                }
            }
            "displaystyle", "textstyle", "scriptstyle", "scriptscriptstyle",
            "limits", "nolimits", "nonumber", "notag",
            "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr",
            -> Unit
            "quad", "enspace" -> out.append(' ')
            "qquad" -> out.append("  ")
            "thinspace" -> out.append(' ')
            in INLINE_NAMED_OPS -> {
                out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(cmd) }
            }
            in INLINE_SYMBOL_MAP -> {
                out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(INLINE_SYMBOL_MAP.getValue(cmd)) }
            }
            else -> {
                out.withStyle(SpanStyle(fontStyle = FontStyle.Normal)) { append(cmd) }
            }
        }
    }

    private fun renderCommandPlain(sb: StringBuilder) {
        pos++
        if (pos >= src.length) return
        val first = src[pos]
        if (!first.isLetter()) {
            pos++
            when (first) {
                ',', ';', ':', ' ' -> sb.append(' ')
                '!' -> Unit
                '|' -> sb.append('‖')
                '\\' -> sb.append(' ')
                else -> sb.append(first)
            }
            return
        }
        val cmd = readLetters()
        when (cmd) {
            "frac", "dfrac", "tfrac", "cfrac" -> {
                val num = InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText().trim()
                val den = InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText().trim()
                val numW = if (num.any { it == '+' || it == '-' || it == ' ' }) "($num)" else num
                val denW = if (den.any { it == '+' || it == '-' || it == ' ' }) "($den)" else den
                sb.append("$numW/$denW")
            }
            "sqrt" -> {
                val optIdx = readOptionalBracketRaw()
                val body = InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText().trim()
                if (!optIdx.isNullOrBlank()) {
                    val idxTxt = InlineLatexRenderer(optIdx, depth + 1).renderToPlainText().trim()
                    sb.append(toUnicodeSuperscript(idxTxt) ?: idxTxt)
                }
                sb.append(if (body.length <= 2 && !body.contains(' ')) "√$body" else "√($body)")
            }
            "lim", "limsup", "liminf" -> {
                sb.append(cmd)
                skipSpacesAndLimitsDirective()
                if (pos < src.length && src[pos] == '_') {
                    pos++
                    val sub = InlineLatexRenderer(readScriptArgRaw(), depth + 1).renderToPlainText().trim()
                    if (sub.isNotEmpty()) sb.append("($sub) ")
                }
            }
            "int", "iint", "iiint", "oint", "sum", "prod" -> {
                val sym = when (cmd) {
                    "sum" -> "∑"
                    "prod" -> "∏"
                    "iint" -> "∬"
                    "iiint" -> "∭"
                    "oint" -> "∮"
                    else -> "∫"
                }
                sb.append(sym)
                skipSpacesAndLimitsDirective()
                var lower: String? = null
                var upper: String? = null
                repeat(2) {
                    skipSpaces()
                    if (pos < src.length && src[pos] == '_') {
                        pos++
                        lower = InlineLatexRenderer(readScriptArgRaw(), depth + 1).renderToPlainText().trim()
                    } else if (pos < src.length && src[pos] == '^') {
                        pos++
                        upper = InlineLatexRenderer(readScriptArgRaw(), depth + 1).renderToPlainText().trim()
                    }
                }
                if (lower != null || upper != null) {
                    val subUni = lower?.let { toUnicodeSubscript(it) }
                    val supUni = upper?.let { toUnicodeSuperscript(it) }
                    if ((lower == null || subUni != null) && (upper == null || supUni != null)) {
                        if (subUni != null) sb.append(subUni)
                        if (supUni != null) sb.append(supUni)
                        sb.append(' ')
                    } else {
                        sb.append("(${lower.orEmpty()}→${upper.orEmpty()}) ")
                    }
                }
            }
            "text", "textrm", "mathrm", "mathsf", "texttt", "operatorname",
            "textbf", "mathbf", "boldsymbol", "bm", "mathcal", "mathscr", "mathfrak", "mathit",
            "boxed", "underbrace", "overbrace", "cancel",
            -> {
                val body = readBraceGroupRaw().replace("$", "")
                sb.append(InlineLatexRenderer(body, depth + 1).renderToPlainText())
            }
            "mathbb" -> {
                val letter = readBraceGroupRaw().trim()
                sb.append(BLACKBOARD_INLINE_MAP[letter] ?: letter)
            }
            "bar", "overline" -> sb.append(InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText()).append('\u0304')
            "hat", "widehat" -> sb.append(InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText()).append('\u0302')
            "vec", "overrightarrow" -> sb.append(InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText()).append('\u20D7')
            "overset", "stackrel" -> {
                readBraceGroupRaw()
                sb.append(InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText())
            }
            "underset" -> {
                readBraceGroupRaw()
                sb.append(InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText())
            }
            "xrightarrow", "xleftarrow" -> {
                readOptionalBracketRaw()
                val label = InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText().trim()
                val arrow = if (cmd == "xrightarrow") "→" else "←"
                if (label.isNotEmpty()) sb.append(" —($label)$arrow ") else sb.append(" $arrow ")
            }
            "color", "hspace", "vspace", "phantom", "label" -> {
                readBraceGroupRaw()
                if (cmd == "hspace") sb.append(' ')
            }
            "textcolor", "colorbox" -> {
                readBraceGroupRaw()
                sb.append(InlineLatexRenderer(readBraceGroupRaw(), depth + 1).renderToPlainText())
            }
            "left", "right", "middle" -> {
                skipSpaces()
                if (pos < src.length && src[pos] == '.') pos++
            }
            "displaystyle", "textstyle", "scriptstyle", "scriptscriptstyle",
            "limits", "nolimits", "nonumber", "notag",
            "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr",
            -> Unit
            "quad", "enspace", "thinspace" -> sb.append(' ')
            "qquad" -> sb.append("  ")
            in INLINE_NAMED_OPS -> sb.append(cmd)
            in INLINE_SYMBOL_MAP -> sb.append(INLINE_SYMBOL_MAP.getValue(cmd))
            else -> sb.append(cmd)
        }
    }

    private fun needsFractionParens(raw: String): Boolean {
        val t = raw.trim()
        if (t.isEmpty()) return false
        var depth = 0
        for (idx in t.indices) {
            when (t[idx]) {
                '{', '(' -> depth++
                '}', ')' -> depth = (depth - 1).coerceAtLeast(0)
                '+', '-' -> if (depth == 0 && idx > 0) return true
                ' ' -> if (depth == 0 && idx > 0 && idx < t.lastIndex) return true
            }
        }
        return false
    }

    private fun skipSpaces() {
        while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun skipSpacesAndLimitsDirective() {
        skipSpaces()
        if (src.startsWith("\\limits", pos) && (pos + 7 >= src.length || !src[pos + 7].isLetter())) {
            pos += 7
            skipSpaces()
        } else if (src.startsWith("\\nolimits", pos) && (pos + 9 >= src.length || !src[pos + 9].isLetter())) {
            pos += 9
            skipSpaces()
        }
    }

    private fun readLetters(): String {
        val start = pos
        while (pos < src.length && src[pos].isLetter()) pos++
        return src.substring(start, pos)
    }

    private fun readOptionalBracketRaw(): String? {
        skipSpaces()
        if (pos >= src.length || src[pos] != '[') return null
        pos++
        val start = pos
        while (pos < src.length && src[pos] != ']') pos++
        val res = src.substring(start, pos)
        if (pos < src.length && src[pos] == ']') pos++
        return res
    }

    private fun readBraceGroupRaw(): String {
        skipSpaces()
        if (pos >= src.length) return ""
        if (src[pos] != '{') {
            return readSingleAtomRaw()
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

    private fun readScriptArgRaw(): String {
        skipSpaces()
        if (pos >= src.length) return ""
        return if (src[pos] == '{') readBraceGroupRaw() else readSingleAtomRaw()
    }

    private fun readSingleAtomRaw(): String {
        if (pos >= src.length) return ""
        if (src[pos] == '\\') {
            val start = pos
            pos++
            if (pos < src.length && src[pos].isLetter()) {
                while (pos < src.length && src[pos].isLetter()) pos++
            } else if (pos < src.length) {
                pos++
            }
            return src.substring(start, pos)
        }
        return src[pos++].toString()
    }
}

private val BLACKBOARD_INLINE_MAP = mapOf(
    "R" to "ℝ", "N" to "ℕ", "Z" to "ℤ", "Q" to "ℚ", "C" to "ℂ", "E" to "𝔼", "P" to "ℙ",
)

private val INLINE_NAMED_OPS = setOf(
    "lim", "limsup", "liminf", "sin", "cos", "tan", "cot", "sec", "csc",
    "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
    "ln", "log", "lg", "exp", "det", "dim", "ker", "deg", "gcd", "lcm",
    "min", "max", "sup", "inf", "arg", "Pr", "mod", "bmod",
)

private val INLINE_SYMBOL_MAP = mapOf(
    "leq" to "≤", "le" to "≤", "leqslant" to "≤", "nleq" to "≰",
    "geq" to "≥", "ge" to "≥", "geqslant" to "≥", "ngeq" to "≱",
    "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
    "sim" to "∼", "simeq" to "≃", "cong" to "≅", "propto" to "∝",
    "asymp" to "≍", "doteq" to "≐", "triangleq" to "≜",
    "ll" to "≪", "gg" to "≫", "coloneqq" to "≔", "colon" to ":",
    "times" to "×", "div" to "÷", "cdot" to "·", "ast" to "∗", "star" to "⋆",
    "pm" to "±", "mp" to "∓", "circ" to "∘", "oplus" to "⊕", "otimes" to "⊗",
    "bullet" to "•", "diamond" to "◇", "dagger" to "†", "ddagger" to "‡",
    "infty" to "∞", "partial" to "∂", "nabla" to "∇", "hbar" to "ℏ", "ell" to "ℓ",
    "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ", "checkmark" to "✓",
    "rightarrow" to "→", "to" to "→", "leftarrow" to "←", "gets" to "←",
    "leftrightarrow" to "↔", "mapsto" to "↦",
    "longrightarrow" to "⟶", "longleftarrow" to "⟵", "longleftrightarrow" to "⟷",
    "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔",
    "Longrightarrow" to "⟹", "Longleftarrow" to "⟸", "Longleftrightarrow" to "⟺",
    "implies" to "⇒", "impliedby" to "⇐", "iff" to "⇔",
    "uparrow" to "↑", "downarrow" to "↓", "Uparrow" to "⇑", "Downarrow" to "⇓",
    "nearrow" to "↗", "searrow" to "↘",
    "in" to "∈", "notin" to "∉", "ni" to "∋",
    "subset" to "⊂", "subseteq" to "⊆", "subsetneq" to "⊊",
    "supset" to "⊃", "supseteq" to "⊇", "supsetneq" to "⊋",
    "cup" to "∪", "cap" to "∩", "setminus" to "∖",
    "emptyset" to "∅", "varnothing" to "∅",
    "forall" to "∀", "exists" to "∃", "nexists" to "∄", "neg" to "¬", "lnot" to "¬",
    "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨",
    "perp" to "⊥", "parallel" to "∥", "mid" to "∣", "nmid" to "∤",
    "angle" to "∠", "triangle" to "△", "square" to "□",
    "therefore" to "∴ ", "because" to "∵ ",
    "cdots" to "⋯", "dotsb" to "⋯", "dotsm" to "⋯", "dotsc" to "…",
    "ldots" to "…", "dots" to "…", "vdots" to "⋮", "ddots" to "⋱",
    "prime" to "′", "degree" to "°",
    "lvert" to "|", "rvert" to "|", "vert" to "|",
    "lVert" to "‖", "rVert" to "‖", "Vert" to "‖",
    "langle" to "⟨", "rangle" to "⟩",
    "lfloor" to "⌊", "rfloor" to "⌋", "lceil" to "⌈", "rceil" to "⌉",
    "lbrace" to "{", "rbrace" to "}",
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
    "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
    "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
    "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
    "pi" to "π", "varpi" to "ϖ", "rho" to "ρ", "varrho" to "ϱ",
    "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ",
    "phi" to "φ", "varphi" to "φ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
    "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
    "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
    "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
)

private val SUPERSCRIPT_MAP = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
    '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
    'a' to 'ᵃ', 'b' to 'ᵇ', 'c' to 'ᶜ', 'd' to 'ᵈ', 'e' to 'ᵉ',
    'f' to 'ᶠ', 'g' to 'ᵍ', 'h' to 'ʰ', 'i' to 'ⁱ', 'j' to 'ʲ',
    'k' to 'ᵏ', 'l' to 'ˡ', 'm' to 'ᵐ', 'n' to 'ⁿ', 'o' to 'ᵒ',
    'p' to 'ᵖ', 'r' to 'ʳ', 's' to 'ˢ', 't' to 'ᵗ', 'u' to 'ᵘ',
    'v' to 'ᵛ', 'w' to 'ʷ', 'x' to 'ˣ', 'y' to 'ʸ', 'z' to 'ᶻ',
)

private val SUBSCRIPT_MAP = mapOf(
    '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
    '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
    '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
    'a' to 'ₐ', 'e' to 'ₑ', 'h' to 'ₕ', 'i' to 'ᵢ', 'j' to 'ⱼ',
    'k' to 'ₖ', 'l' to 'ₗ', 'm' to 'ₘ', 'n' to 'ₙ', 'o' to 'ₒ',
    'p' to 'ₚ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ', 'u' to 'ᵤ',
    'v' to 'ᵥ', 'x' to 'ₓ',
)

private fun toUnicodeSuperscript(text: String): String? {
    if (text.isEmpty() || text.any { it !in SUPERSCRIPT_MAP }) return null
    return text.map { SUPERSCRIPT_MAP.getValue(it) }.joinToString("")
}

private fun toUnicodeSubscript(text: String): String? {
    if (text.isEmpty() || text.any { it !in SUBSCRIPT_MAP }) return null
    return text.map { SUBSCRIPT_MAP.getValue(it) }.joinToString("")
}
