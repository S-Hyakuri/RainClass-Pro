package com.rainclass.pro.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainIconTile
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTextActionButton
import com.rainclass.pro.core.designsystem.components.RainThinProgressBar
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayFormatter
import com.rainclass.pro.core.designsystem.foundation.DeckTitleFormatter
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.designsystem.theme.TabularNumericTextStyle
import com.rainclass.pro.core.model.CoursewareDeck
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.ui.components.SlideFullFrame
import com.rainclass.pro.ui.components.SlideThumbnailContent
import kotlinx.coroutines.launch

/**
 * Pure native HD slide viewer (Apple Scheme A):
 * - Clean `subHeader` (`<` + title + `•••` overflow menu for PDF export/share & fullscreen)
 * - Meta strip (`Course / Source` + bold tabular `page / total`)
 * - 16:9 pinch-zoomable HorizontalPager slide stage with bottom-right fullscreen expand button
 * - Inline action strip (`全部页面` grid overview + `追问本页` AI) + 4dp thin progress bar
 * - Grouped `页面目录` with `仅题目页 ○/●` filter and numeric page tiles
 */
@Composable
fun CoursewareReaderScreen(
    deck: CoursewareDeck,
    slides: List<SlideItem>,
    currentPageIndex: Int,
    isLoading: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectSlidePage: (Int) -> Unit,
    onOpenFullscreen: () -> Unit,
    onAskAi: (CoursewareDeck, Int) -> Unit,
    isSessionExpired: Boolean = false,
    onReLogin: () -> Unit = {},
    loadingStatus: String = "",
    isExportingThisDeck: Boolean = false,
    exportProgress: Float = 0f,
    onExportDeckPdf: (CoursewareDeck) -> Unit = {},
    onShareDeckPdf: (uri: String, fileName: String) -> Unit = { _, _ -> },
    sharedOriginTag: String = "course_detail",
    isSharedVisible: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current

    var gridMode by rememberSaveable(deck.id) { mutableStateOf(false) }
    var onlyProblemSlides by rememberSaveable(deck.id) { mutableStateOf(false) }
    var isCurrentZoomed by remember { mutableStateOf(false) }
    var zoomResetToken by remember { mutableIntStateOf(0) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    val uniqueSlides = remember(slides) { slides.distinctBy { it.id } }
    val displayedSlides = remember(uniqueSlides, onlyProblemSlides) {
        if (onlyProblemSlides) uniqueSlides.filter { it.hasProblem } else uniqueSlides
    }
    val problemCount = remember(uniqueSlides) { uniqueSlides.count { it.hasProblem } }
    val deckDisplayTitle = remember(deck.title, deck.courseName) {
        DeckTitleFormatter.format(rawTitle = deck.title, courseName = deck.courseName).displayTitle
            .replace(Regex("""^\s*0?\d+\s+"""), "")
            .replace(Regex("""^\s*第\s*\d+\s*章[\s·:：-]*"""), "")
            .trim()
            .ifBlank { DeckTitleFormatter.format(rawTitle = deck.title, courseName = deck.courseName).displayTitle }
    }
    val cleanCourseName = remember(deck.courseName) {
        CourseDisplayFormatter.format(deck.courseName).displayTitle.ifBlank { deck.courseName }
    }

    LaunchedEffect(gridMode, currentPageIndex, displayedSlides) {
        if (gridMode && displayedSlides.isNotEmpty()) {
            val targetIdx = displayedSlides.indexOfFirst { it.pageIndex == currentPageIndex }.coerceAtLeast(0)
            runCatching { gridState.scrollToItem((targetIdx - 1).coerceAtLeast(0)) }
        }
    }

    BackHandler(enabled = isCurrentZoomed || gridMode) {
        when {
            isCurrentZoomed -> {
                zoomResetToken++
                isCurrentZoomed = false
            }
            gridMode -> gridMode = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxSize(),
        ) {
        // 1. Apple Scheme A subHeader: Back + 20sp h2 title + More menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = tokens.spacing.screenHorizontal - 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RainActionIconButton(
                onClick = {
                    if (gridMode) gridMode = false else onBack()
                },
                contentDescription = if (gridMode) "返回阅读" else "返回课件列表",
            ) {
                Icon(
                    imageVector = RainIcons.Back,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(21.dp),
                )
            }

            Text(
                text = if (gridMode) "全部页面 (${displayedSlides.size})" else deckDisplayTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Box {
                RainActionIconButton(
                    onClick = { showOverflowMenu = true },
                    contentDescription = "更多阅读器操作",
                ) {
                    if (isExportingThisDeck) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = RainIcons.More,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                ) {
                    if (displayedSlides.isNotEmpty()) {
                        if (deck.isExportedPdf && deck.exportedPdfUri.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("分享已导出 PDF") },
                                onClick = {
                                    showOverflowMenu = false
                                    onShareDeckPdf(
                                        deck.exportedPdfUri,
                                        deck.exportedFileName.ifBlank { "${deck.title}.pdf" },
                                    )
                                },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(if (isExportingThisDeck) "正在导出 PDF…" else "导出 PDF") },
                                enabled = !isExportingThisDeck,
                                onClick = {
                                    showOverflowMenu = false
                                    onExportDeckPdf(deck)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("横屏全屏浏览") },
                            onClick = {
                                showOverflowMenu = false
                                onOpenFullscreen()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (gridMode) "返回单页阅读" else "全部页面缩略图") },
                            onClick = {
                                showOverflowMenu = false
                                gridMode = !gridMode
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("重新加载课件") },
                        onClick = {
                            showOverflowMenu = false
                            onRetry()
                        },
                    )
                }
            }
        }

        if (isExportingThisDeck) {
            RainThinProgressBar(
                progress = exportProgress.coerceIn(0f, 1f),
                modifier = Modifier.padding(horizontal = tokens.spacing.screenHorizontal),
            )
        }

        // 2. Main Reader Body
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RainSurfaceCard(contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = loadingStatus.ifBlank { "正在获取原画质课件页面…" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "正在加载高清课件页面，加载完成后支持离线浏览",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            !errorMessage.isNullOrBlank() || displayedSlides.isEmpty() -> {
                val isEmptyByFilter = onlyProblemSlides && uniqueSlides.isNotEmpty() && errorMessage.isNullOrBlank()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RainSurfaceCard(contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = when {
                                    isEmptyByFilter -> "当前课件暂无标记为题目的页面"
                                    isSessionExpired -> "登录状态已失效"
                                    else -> "暂无法加载课件页面"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = if (isEmptyByFilter) {
                                    "已为您保留全部 ${uniqueSlides.size} 页课件内容，点击下方按钮可立即恢复浏览。"
                                } else {
                                    errorMessage ?: "请检查网络连接或确认登录状态后重试"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (isEmptyByFilter) {
                                RainPrimaryButton(
                                    text = "显示全部页面",
                                    onClick = { onlyProblemSlides = false },
                                    leadingIcon = Icons.Rounded.ViewCarousel,
                                )
                            } else if (isSessionExpired) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    RainPrimaryButton(
                                        text = "重新登录",
                                        onClick = onReLogin,
                                        leadingIcon = Icons.AutoMirrored.Rounded.Login,
                                    )
                                    RainTonalButton(
                                        text = "重试",
                                        onClick = onRetry,
                                        leadingIcon = Icons.Rounded.Refresh,
                                    )
                                }
                            } else {
                                RainPrimaryButton(
                                    text = "重新加载",
                                    onClick = onRetry,
                                    leadingIcon = Icons.Rounded.Refresh,
                                )
                            }
                        }
                    }
                }
            }

            gridMode -> {
                val gridCols = if (config.screenWidthDp >= 600) 3 else 2
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(gridCols),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = tokens.spacing.screenHorizontal, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(displayedSlides, key = { idx, slide -> "${slide.id}#$idx" }) { _, slide ->
                        val selected = slide.pageIndex == currentPageIndex
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(ContinuousRoundedCornerShape(12.dp))
                                .border(
                                    BorderStroke(
                                        if (selected) 2.2.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else Color(0x55899BB9),
                                    ),
                                    ContinuousRoundedCornerShape(12.dp),
                                )
                                .elasticClickable(
                                    pressStyle = RainPressStyle.SCALE_ALPHA,
                                    pressedScale = 0.96f,
                                    onClick = {
                                        onSelectSlidePage(slide.pageIndex)
                                        gridMode = false
                                    },
                                ),
                        ) {
                            SlideThumbnailContent(
                                slide = slide,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xCC162B41),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp),
                            ) {
                                Text(
                                    text = "P${slide.pageIndex}",
                                    style = TabularMonoTextStyle.copy(fontSize = 10.sp),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            if (slide.hasProblem) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = tokens.warningSolid,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp),
                                ) {
                                    Text(
                                        text = "题目",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = tokens.onWarningSolid,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val pagerState = key(deck.id, onlyProblemSlides) {
                    val initialIndex = remember(deck.id, onlyProblemSlides, displayedSlides.size) {
                        val found = displayedSlides.indexOfFirst { it.pageIndex == currentPageIndex }
                        if (found in displayedSlides.indices) found else 0
                    }
                    rememberPagerState(
                        initialPage = initialIndex,
                        pageCount = { displayedSlides.size },
                    )
                }

                LaunchedEffect(pagerState.currentPage, displayedSlides) {
                    isCurrentZoomed = false
                    val activeSlide = displayedSlides.getOrNull(pagerState.currentPage)
                    if (activeSlide != null) {
                        onSelectSlidePage(activeSlide.pageIndex)
                    }
                }

                LaunchedEffect(currentPageIndex, displayedSlides) {
                    val targetIdx = displayedSlides.indexOfFirst { it.pageIndex == currentPageIndex }
                    if (targetIdx in displayedSlides.indices && targetIdx != pagerState.currentPage) {
                        runCatching { pagerState.scrollToPage(targetIdx) }
                    }
                }

                val safePageIndex = pagerState.currentPage.coerceIn(0, (displayedSlides.size - 1).coerceAtLeast(0))
                val currentSlide = displayedSlides.getOrNull(safePageIndex) ?: displayedSlides.firstOrNull() ?: return@Column
                val totalDeckPages = deck.pageCount.coerceAtLeast(uniqueSlides.maxOfOrNull { it.pageIndex } ?: uniqueSlides.size).coerceAtLeast(1)
                val progressFraction = if (onlyProblemSlides) {
                    ((safePageIndex + 1).toFloat() / displayedSlides.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                } else {
                    (currentSlide.pageIndex.toFloat() / totalDeckPages.toFloat()).coerceIn(0f, 1f)
                }
                val showDirectory = config.screenHeightDp >= 560 && !isCurrentZoomed

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = tokens.spacing.screenHorizontal),
                ) {
                    // Meta row (.spread.meta, 46dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (cleanCourseName.isNotBlank()) {
                                "$cleanCourseName  /  ${deck.source.label}"
                            } else {
                                deck.source.label
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (onlyProblemSlides) {
                                formatSlideCoordinateLabel(
                                    currentSlide = currentSlide,
                                    displayedSlides = displayedSlides,
                                    allSlides = uniqueSlides,
                                    onlyProblemSlides = true,
                                )
                            } else {
                                "${currentSlide.pageIndex} / $totalDeckPages"
                            },
                            style = MaterialTheme.typography.bodyMedium.merge(TabularNumericTextStyle).copy(
                                fontWeight = FontWeight(650),
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }

                    // 16:9 Zoomable HorizontalPager HD Stage
                    Box(
                        modifier = Modifier
                            .then(
                                if (showDirectory) {
                                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                } else {
                                    Modifier.weight(1f).fillMaxWidth()
                                },
                            )
                            .clip(ContinuousRoundedCornerShape(13.dp))
                            .border(1.dp, Color(0x55899BB9), ContinuousRoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isCurrentZoomed,
                            pageSpacing = 12.dp,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val slide = displayedSlides.getOrNull(page) ?: return@HorizontalPager
                            ZoomablePagerSlideCanvas(
                                slide = slide,
                                resetSignal = zoomResetToken,
                                cornerRadius = 13.dp,
                                onZoomChanged = { zoomed ->
                                    if (page == pagerState.currentPage) {
                                        isCurrentZoomed = zoomed
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Bottom-right Apple expand button (#E6162B41)
                        if (!isCurrentZoomed) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(ContinuousRoundedCornerShape(7.dp))
                                    .background(Color(0xE6162B41))
                                    .elasticClickable(
                                        pressStyle = RainPressStyle.SCALE_ALPHA,
                                        role = Role.Button,
                                        onClick = onOpenFullscreen,
                                    )
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = RainIcons.Full,
                                    contentDescription = "放大课件",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        // Interactive 48dp 1x Reset pill when zoomed
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isCurrentZoomed,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 10.dp),
                        ) {
                            Surface(
                                onClick = {
                                    zoomResetToken++
                                    isCurrentZoomed = false
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.76f),
                                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomOutMap,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "1× 复位",
                                        style = MaterialTheme.typography.labelMedium.merge(TabularNumericTextStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }

                    // Inline action row: All Pages (left) + Ask AI about this page (right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RainTextActionButton(
                            text = "全部页面",
                            leadingIcon = RainIcons.Grid,
                            onClick = { gridMode = true },
                        )
                        RainTextActionButton(
                            text = "追问本页",
                            leadingIcon = RainIcons.Ai,
                            onClick = { onAskAi(deck, currentSlide.pageIndex) },
                        )
                    }

                    // 4dp thin progress bar (no M3 stop dot)
                    RainThinProgressBar(progress = progressFraction)

                    if (showDirectory) {
                        // Directory Header + Only-Problems Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "页面目录",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (problemCount > 0 || onlyProblemSlides) {
                                Row(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .clip(ContinuousRoundedCornerShape(8.dp))
                                        .elasticClickable(
                                            pressStyle = RainPressStyle.SCALE_ALPHA,
                                            role = Role.Switch,
                                            onClick = { onlyProblemSlides = !onlyProblemSlides },
                                        )
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "仅题目页  ${if (onlyProblemSlides) "●" else "○"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (onlyProblemSlides) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }

                        ReaderDirectory(
                            slides = displayedSlides,
                            selectedIndex = safePageIndex,
                            onSelect = { idx ->
                                if (idx in displayedSlides.indices) {
                                    scope.launch { runCatching { pagerState.scrollToPage(idx) } }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                        )
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ReaderDirectory(
    slides: List<SlideItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex, slides) {
        if (selectedIndex in slides.indices && listState.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex }) {
            listState.scrollToItem((selectedIndex - 1).coerceAtLeast(0))
        }
    }
    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    LazyColumn(
        state = listState,
        modifier = modifier
            .clip(ContinuousRoundedCornerShape(tokens.cardRadius))
            .background(tokens.cardSurface),
    ) {
        items(slides.size, key = { idx -> "${slides[idx].id}#$idx" }) { index ->
            val item = slides[index]
            val selected = selectedIndex == index
            Column(modifier = Modifier.fillMaxWidth()) {
                if (index > 0) {
                    HorizontalDivider(
                        thickness = tokens.border.dividerThickness,
                        color = dividerColor,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 68.dp)
                        .elasticClickable(
                            pressStyle = RainPressStyle.SUBTLE_TINT,
                            role = Role.Button,
                            onClick = { onSelect(index) },
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RainIconTile(glyph = "${item.pageIndex}")
                    Text(
                        text = item.title.ifBlank { "第 ${item.pageIndex} 页" },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight(650),
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    when {
                        selected -> {
                            Text(
                                text = "当前页",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight(650),
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        item.hasProblem -> {
                            Text(
                                text = "题目页",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.warningContent,
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = RainIcons.Right,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Formats dual-coordinate slide position so non-continuous preview slices or problem-filtered views
 * never display contradictory fractions like `第 11 / 6 页`.
 */
internal fun formatSlideCoordinateLabel(
    currentSlide: SlideItem,
    displayedSlides: List<SlideItem>,
    allSlides: List<SlideItem>,
    onlyProblemSlides: Boolean,
): String {
    val displayedTotal = displayedSlides.size.coerceAtLeast(1)
    val posInDisplayed = (displayedSlides.indexOfFirst { it.id == currentSlide.id } + 1)
        .coerceIn(1, displayedTotal)
    val isContinuousFullDeck = allSlides.isNotEmpty() &&
        allSlides.first().pageIndex == 1 &&
        allSlides.last().pageIndex == allSlides.size

    return when {
        onlyProblemSlides -> "题目页 $posInDisplayed/$displayedTotal · 原课件 P${currentSlide.pageIndex}"
        isContinuousFullDeck -> "原课件 P${currentSlide.pageIndex} · $posInDisplayed/${allSlides.size}"
        else -> "原课件 P${currentSlide.pageIndex} · 预览 $posInDisplayed/${allSlides.size.coerceAtLeast(1)}"
    }
}

/**
 * Cooperative pinch-to-zoom + double-tap + clamped pan wrapper:
 * - At 1.0x scale with 1 finger: leaves horizontal swipes unconsumed so [HorizontalPager] glides cleanly.
 * - With 2 fingers or when scale > 1.02x: zooms smoothly (1x..4x) and pans within bounds.
 * - Resets cleanly whenever [resetSignal] increments (e.g., tapping `1× 复位` or pressing Back).
 */
@Composable
private fun ZoomablePagerSlideCanvas(
    slide: SlideItem,
    resetSignal: Int,
    cornerRadius: Dp,
    onZoomChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scale by remember(slide.id) { mutableFloatStateOf(1f) }
    var offset by remember(slide.id) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0 && (scale > 1.01f || offset != Offset.Zero)) {
            scale = 1f
            offset = Offset.Zero
            onZoomChanged(false)
        }
    }

    Box(
        modifier = modifier
            .clip(ContinuousRoundedCornerShape(cornerRadius))
            .clipToBounds()
            .background(Color.White)
            .onSizeChanged { boxSize = it }
            .pointerInput(slide.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            scale = 2.2f
                            offset = Offset.Zero
                            onZoomChanged(true)
                        }
                    },
                )
            }
            .pointerInput(slide.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        if (pressedCount >= 2 || scale > 1.02f) {
                            val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                            scale = nextScale
                            if (nextScale > 1.02f) {
                                val maxX = (boxSize.width * (nextScale - 1f)) / 2f
                                val maxY = (boxSize.height * (nextScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                )
                                onZoomChanged(true)
                            } else {
                                scale = 1f
                                offset = Offset.Zero
                                onZoomChanged(false)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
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
            SlideFullFrame(
                slide = slide,
                zoomable = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
