package com.rainclass.pro.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainIconTile
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainSectionHeader
import com.rainclass.pro.core.designsystem.components.RainSlidingSegmentedControl
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.components.rainGroup
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayFormatter
import com.rainclass.pro.core.designsystem.foundation.DeckTitleFormatter
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.rememberNavigationBarBottomPadding
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.TabularNumericTextStyle
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.pdf.PdfShareHelper
import com.rainclass.pro.ui.DownloadsOrigin
import com.rainclass.pro.ui.RainClassUiState

/**
 * Dedicated Downloads Manager screen (Apple Scheme A):
 * - Clean `subHeader` (`<` + `下载管理` + `•••` menu for local file verification & storage path)
 * - 3-way segmented control: `已完成 N` / `下载中` / `失败`
 * - Grouped white panel with book icon tiles, single-tap open PDF, and `•••` overflow per row
 *   (Open PDF, Share, Open in Slide Reader, Ask AI, Re-export)
 */
@Composable
fun DownloadsManagerScreen(
    state: RainClassUiState,
    onBack: () -> Unit,
    onReconcileLocalFiles: () -> Unit,
    onCancelPdfExport: () -> Unit,
    onOpenDeckReader: (CoursewareDeck) -> Unit,
    onOpenPdf: (uri: String) -> Unit,
    onSharePdf: (uri: String, fileName: String) -> Unit,
    onReExportDeck: (CoursewareDeck) -> Unit,
    onAskAi: (CoursewareDeck) -> Unit,
    activeReaderDeckId: String? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val downloadedDecks = state.downloadedDecks
    val queuedDecks = state.queuedDownloadDecks
    val activeCount = if (state.pdfTask.isRunning) 1 + queuedDecks.size else 0
    val failedCount = state.pdfTask.failedCount

    var selectedTab by rememberSaveable {
        mutableIntStateOf(
            when {
                state.pdfTask.isRunning -> 1
                failedCount > 0 && downloadedDecks.isEmpty() -> 2
                else -> 0
            },
        )
    }
    var showHeaderMenu by remember { mutableStateOf(false) }

    val doneListState = rememberLazyListState()
    val activeListState = rememberLazyListState()
    val failedListState = rememberLazyListState()
    val bottomPadding = rememberNavigationBarBottomPadding(extraBottomPadding = 24.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
        ) {
        // 1. Apple Scheme A subHeader + 3-way Segmented Control
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = tokens.spacing.screenHorizontal,
                    end = tokens.spacing.screenHorizontal,
                    top = 6.dp,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RainActionIconButton(
                    onClick = onBack,
                    contentDescription = when (state.downloadsOrigin) {
                        DownloadsOrigin.SETTINGS -> "返回设置"
                        DownloadsOrigin.COURSEWARE_DETAIL -> "返回课程课件"
                        else -> "返回课件中心"
                    },
                ) {
                    Icon(
                        imageVector = RainIcons.Back,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Text(
                    text = "下载管理",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    RainActionIconButton(
                        onClick = { showHeaderMenu = true },
                        contentDescription = "下载管理更多操作",
                    ) {
                        Icon(
                            imageVector = RainIcons.More,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showHeaderMenu,
                        onDismissRequest = { showHeaderMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("校验本地 PDF 文件") },
                            onClick = {
                                showHeaderMenu = false
                                onReconcileLocalFiles()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "保存目录：下载 / RainClassPro",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            enabled = false,
                            onClick = {},
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val doneLabel = if (downloadedDecks.isNotEmpty()) "已完成  ${downloadedDecks.size}" else "已完成"
            val activeLabel = if (activeCount > 0) "下载中  $activeCount" else "下载中"
            val failedLabel = if (failedCount > 0) "失败  $failedCount" else "失败"

            RainSlidingSegmentedControl(
                items = listOf(0, 1, 2),
                selectedItem = selectedTab,
                labelOf = { idx ->
                    when (idx) {
                        0 -> doneLabel
                        1 -> activeLabel
                        else -> failedLabel
                    }
                },
                onSelect = { selectedTab = it },
                modifier = Modifier.fillMaxWidth(),
                height = 44.dp,
            )

            Spacer(Modifier.height(12.dp))
        }

        // 2. Tab Body
        when (selectedTab) {
            0 -> {
                // TAB 0: COMPLETED PDF LIST
                LazyColumn(
                    state = doneListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = tokens.spacing.screenHorizontal,
                        end = tokens.spacing.screenHorizontal,
                        bottom = bottomPadding,
                    ),
                    verticalArrangement = Arrangement.Top,
                ) {
                    if (downloadedDecks.isEmpty()) {
                        item(key = "downloads_done_empty") {
                            RainSurfaceCard(contentPadding = 22.dp) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RainIconTile(icon = RainIcons.Folder)
                                    Text(
                                        text = "暂无已下载的 PDF",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight(650),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "导出的 PDF 会保存在系统「下载 / RainClassPro」目录；若在系统文件管理中删除了 PDF，可在右上角菜单点击校验同步。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        rainGroup(
                            group = "downloads_done",
                            rows = downloadedDecks,
                            id = { it.id },
                            onItemClick = { deck ->
                                if (deck.exportedPdfUri.isNotBlank()) {
                                    onOpenPdf(deck.exportedPdfUri)
                                } else {
                                    onOpenDeckReader(deck)
                                }
                            },
                        ) { deck ->
                            DownloadedDeckRow(
                                deck = deck,
                                onOpenReader = { onOpenDeckReader(deck) },
                                onOpenPdf = {
                                    if (deck.exportedPdfUri.isNotBlank()) onOpenPdf(deck.exportedPdfUri)
                                    else onReExportDeck(deck)
                                },
                                onSharePdf = {
                                    if (deck.exportedPdfUri.isNotBlank()) {
                                        onSharePdf(
                                            deck.exportedPdfUri,
                                            deck.exportedFileName.ifBlank { "${deck.title}.pdf" },
                                        )
                                    } else {
                                        onReExportDeck(deck)
                                    }
                                },
                                onReExport = { onReExportDeck(deck) },
                                onAskAi = { onAskAi(deck) },
                            )
                        }
                    }
                }
            }

            1 -> {
                // TAB 1: IN-PROGRESS & QUEUED
                LazyColumn(
                    state = activeListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = tokens.spacing.screenHorizontal,
                        end = tokens.spacing.screenHorizontal,
                        bottom = bottomPadding,
                    ),
                    verticalArrangement = Arrangement.Top,
                ) {
                    if (state.pdfTask.isRunning) {
                        item(key = "downloads_active_card") {
                            BatchPdfStatusCard(
                                pdf = state.pdfTask,
                                onCancel = onCancelPdfExport,
                                onOpenPdf = onOpenPdf,
                                onSharePdf = onSharePdf,
                            )
                        }
                        if (queuedDecks.isNotEmpty()) {
                            item(key = "downloads_queue_header") {
                                Spacer(Modifier.height(18.dp))
                                RainSectionHeader(
                                    title = "排队等待中",
                                    trailing = "${queuedDecks.size} 份",
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            rainGroup(
                                group = "downloads_queue",
                                rows = queuedDecks,
                                id = { it.id },
                                onItemClick = { onOpenDeckReader(it) },
                            ) { deck ->
                                val cleanTitle = cleanDownloadTitle(deck)
                                val cleanCourse = CourseDisplayFormatter.format(deck.courseName).displayTitle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    RainIconTile(icon = RainIcons.Download)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = cleanTitle,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight(650),
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$cleanCourse · 等待导出",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "downloads_active_empty") {
                            RainSurfaceCard(contentPadding = 22.dp) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RainIconTile(icon = RainIcons.Download)
                                    Text(
                                        text = "当前没有正在下载的任务",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight(650),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "在任意课程章节页点按下载或进入「批量选择」导出 PDF，这里会实时展示进度。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (downloadedDecks.isNotEmpty()) {
                                        RainTonalButton(
                                            text = "查看已完成的 ${downloadedDecks.size} 份 PDF",
                                            onClick = { selectedTab = 0 },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // TAB 2: FAILED (honest state — never fabricates failed items)
                LazyColumn(
                    state = failedListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = tokens.spacing.screenHorizontal,
                        end = tokens.spacing.screenHorizontal,
                        bottom = bottomPadding,
                    ),
                    verticalArrangement = Arrangement.Top,
                ) {
                    if (failedCount > 0) {
                        item(key = "downloads_failed_card") {
                            BatchPdfStatusCard(
                                pdf = state.pdfTask,
                                onCancel = onCancelPdfExport,
                                onOpenPdf = onOpenPdf,
                                onSharePdf = onSharePdf,
                            )
                        }
                    } else {
                        item(key = "downloads_failed_empty") {
                            RainSurfaceCard(contentPadding = 22.dp) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RainIconTile(icon = RainIcons.Check)
                                    Text(
                                        text = "暂无导出失败的课件",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight(650),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "若网络波动或页面加载异常导致导出失败，失败记录与重试入口会显示在这里。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

private fun cleanDownloadTitle(deck: CoursewareDeck): String {
    val formatted = DeckTitleFormatter.format(rawTitle = deck.title, courseName = deck.courseName).displayTitle
    val stripped = formatted
        .replace(Regex("""^\s*0?\d+\s+"""), "")
        .replace(Regex("""^\s*第\s*\d+\s*章[\s·:：-]*"""), "")
        .trim()
    return stripped.ifBlank { formatted }
}

@Composable
private fun DownloadedDeckRow(
    deck: CoursewareDeck,
    onOpenReader: () -> Unit,
    onOpenPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onReExport: () -> Unit,
    onAskAi: () -> Unit,
) {
    val sizeText = PdfShareHelper.formatFileSize(deck.exportedFileSizeBytes)
    val cleanTitle = remember(deck.title, deck.courseName) { cleanDownloadTitle(deck) }
    val cleanCourse = remember(deck.courseName) {
        CourseDisplayFormatter.format(deck.courseName).displayTitle.ifBlank { deck.courseName }
    }
    var showRowMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RainIconTile(icon = RainIcons.Book)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight(650),
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(cleanCourse)
                    append(" · PDF")
                    if (deck.pageCount > 0) append(" · ${deck.pageCount} 页")
                    if (sizeText.isNotBlank()) append(" · $sizeText")
                },
                style = MaterialTheme.typography.bodySmall.merge(TabularNumericTextStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(
                onClick = { showRowMenu = true },
                modifier = Modifier.size(RainAccessibility.MinTouchTarget),
            ) {
                Icon(
                    imageVector = RainIcons.More,
                    contentDescription = "课件操作菜单",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = showRowMenu,
                onDismissRequest = { showRowMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text("打开 PDF") },
                    onClick = {
                        showRowMenu = false
                        onOpenPdf()
                    },
                )
                DropdownMenuItem(
                    text = { Text("系统分享") },
                    onClick = {
                        showRowMenu = false
                        onSharePdf()
                    },
                )
                DropdownMenuItem(
                    text = { Text("在阅读器查看原页") },
                    onClick = {
                        showRowMenu = false
                        onOpenReader()
                    },
                )
                DropdownMenuItem(
                    text = { Text("AI 提问此课件") },
                    onClick = {
                        showRowMenu = false
                        onAskAi()
                    },
                )
                DropdownMenuItem(
                    text = { Text("重新导出 PDF") },
                    onClick = {
                        showRowMenu = false
                        onReExport()
                    },
                )
            }
        }
    }
}
