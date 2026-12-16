package com.rainclass.pro.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CastForEducation
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainCountdownBadge
import com.rainclass.pro.core.designsystem.components.RainFilterChip
import com.rainclass.pro.core.designsystem.components.RainIconTile
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.rainGroup
import com.rainclass.pro.core.designsystem.components.RainOutlinedButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSlidingSegmentedControl
import com.rainclass.pro.core.designsystem.components.RainStateBanner
import com.rainclass.pro.core.designsystem.components.RainStatusPill
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTextActionButton
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayFormatter
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayInfo
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.rainHeading
import com.rainclass.pro.core.designsystem.foundation.rememberBottomNavContentPadding
import com.rainclass.pro.core.designsystem.foundation.rememberIsLargeFontScale
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.motion.rainSharedElement
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainClassTheme
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.model.ConnectionState
import com.rainclass.pro.core.model.Course
import com.rainclass.pro.core.model.FeedItem
import com.rainclass.pro.core.model.FeedKind
import com.rainclass.pro.core.model.LiveClassSession
import com.rainclass.pro.core.model.ProblemTiming
import com.rainclass.pro.feature.auth.AccountAvatar
import com.rainclass.pro.feature.auth.HomeSignInBannerCard
import com.rainclass.pro.ui.RainClassUiState
import com.rainclass.pro.ui.components.CourseTeacherAvatar
import com.rainclass.pro.ui.components.SlideThumbnailContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private enum class HomeContentTab(val label: String) {
    COURSES("课程"),
    FEED("动态"),
}

internal fun resolveFeedFilterKinds(feedItems: List<FeedItem>): List<FeedKind> {
    val coreKinds = listOf(
        FeedKind.LIVE_START,
        FeedKind.COURSEWARE,
        FeedKind.PAPER,
        FeedKind.EXAM,
        FeedKind.ANNOUNCEMENT,
    )
    val optionalPresentKinds = listOf(
        FeedKind.ASSIGNMENT,
        FeedKind.LIVE_QUIZ,
        FeedKind.CHECKIN,
    ).filter { kind -> feedItems.any { it.kind == kind } }
    return coreKinds + optionalPresentKinds
}

@Composable
fun HomeScreen(
    state: RainClassUiState,
    onCycleDemoScenario: () -> Unit,
    onOpenLogin: () -> Unit,
    onSwitchToLiveAccount: () -> Unit,
    onRefreshDashboard: () -> Unit,
    onLoadMoreFeed: () -> Unit = {},
    onSelectLiveSession: (String) -> Unit,
    onEnterLiveSession: (String) -> Unit,
    onOpenCourse: (Course) -> Unit,
    onOpenFeedItem: (FeedItem) -> Unit,
    onOpenCourseware: () -> Unit,
    onOpenSettings: () -> Unit,
    countdownSecondsFlow: StateFlow<Map<String, Int>> = MutableStateFlow(emptyMap()),
    activeSharedCourseId: String? = null,
    isTabActive: Boolean = true,
    useSideNavRail: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val activeSession = state.activeSession
    var selectedTab by rememberSaveable { mutableStateOf(HomeContentTab.COURSES) }
    var selectedFeedKind by rememberSaveable { mutableStateOf<FeedKind?>(null) }
    var inspectingCourse by remember { mutableStateOf<Pair<Course, CourseDisplayInfo>?>(null) }

    // Two independent LazyListState instances so Courses and Feed preserve exact scroll offsets
    val coursesListState = rememberLazyListState()
    val feedListState = rememberLazyListState()
    val bottomPadding = rememberBottomNavContentPadding(useSideNavRail = useSideNavRail)
    val appIconBitmap = rememberAppLauncherIconBitmap(sizeDp = 28)

    inspectingCourse?.let { (course, info) ->
        CourseFullInfoDialog(
            course = course,
            info = info,
            onOpenCourse = {
                inspectingCourse = null
                onOpenCourse(course)
            },
            onDismiss = { inspectingCourse = null },
        )
    }

    val feed = state.feedItems
    val visibleFeedFilterKinds = remember(feed) { resolveFeedFilterKinds(feed) }
    val effectiveFeedKind = selectedFeedKind?.takeIf { it in visibleFeedFilterKinds }
    val filteredFeedItems = remember(feed, effectiveFeedKind) {
        if (effectiveFeedKind == null) feed else feed.filter { it.kind == effectiveFeedKind }
    }

    // Prioritize unanswered-quiz sessions in multi-course switcher without mutating active selection
    val orderedLiveSessions = remember(state.liveSessions) {
        state.liveSessions.sortedWith(
            compareByDescending<LiveClassSession> { it.hasUnansweredActiveProblem }
                .thenByDescending { it.startTimeMs },
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val availableWidthDp = maxWidth
        val useTwoCourseColumns = availableWidthDp >= 720.dp
        val outerMaxWidth = 1080.dp
        val feedMaxWidth = 820.dp

        Column(
            modifier = Modifier
                .widthIn(max = outerMaxWidth)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. Fixed Brand Header Row (App Icon + RainClass Pro + Right Actions + ONLY manual refresh button)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = tokens.spacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (appIconBitmap != null) {
                            Image(
                                bitmap = appIconBitmap,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(27.dp)
                                    .clip(ContinuousRoundedCornerShape(7.dp)),
                            )
                        }
                        Text(
                            text = "RainClass Pro",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.rainHeading(),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (state.isLiveAccountMode) {
                            RainActionIconButton(
                                onClick = onRefreshDashboard,
                                enabled = !state.isSyncingDashboard,
                                contentDescription = "刷新课程与动态",
                            ) {
                                if (state.isSyncingDashboard) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        } else {
                            val demoShortLabel = when (state.demoLiveScenario) {
                                com.rainclass.pro.ui.DemoLiveScenario.SINGLE -> "演示 ▾"
                                com.rainclass.pro.ui.DemoLiveScenario.MULTI -> "2门课 ▾"
                                com.rainclass.pro.ui.DemoLiveScenario.EMPTY -> "无课 ▾"
                            }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                    .clip(ContinuousRoundedCornerShape(8.dp))
                                    .elasticClickable(
                                        pressStyle = RainPressStyle.SCALE_ALPHA,
                                        role = Role.Button,
                                        onClick = onCycleDemoScenario,
                                    )
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = demoShortLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (activeSession != null) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                        .clip(ContinuousRoundedCornerShape(8.dp))
                                        .elasticClickable(
                                            pressStyle = RainPressStyle.SCALE_ALPHA,
                                            role = Role.Button,
                                            onClick = if (state.accounts.isNotEmpty()) onSwitchToLiveAccount else onOpenLogin,
                                        )
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (state.accounts.isNotEmpty()) "切账号" else "登录",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        RainActionIconButton(
                            onClick = onOpenSettings,
                            contentDescription = "设置与账号",
                        ) {
                            Icon(
                                imageVector = RainIcons.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }

                val activeAcc = state.activeAccount
                if (state.isLiveAccountMode && activeAcc != null) {
                    val isExpired = state.connectionState == ConnectionState.SESSION_EXPIRED
                    val dotColor = when {
                        isExpired -> MaterialTheme.colorScheme.error
                        state.isSyncingDashboard -> MaterialTheme.colorScheme.primary
                        else -> tokens.successContent
                    }
                    Row(
                        modifier = Modifier
                            .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                            .elasticClickable(
                                pressStyle = RainPressStyle.SCALE_ALPHA,
                                onClick = onOpenSettings,
                            )
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                    shape = CircleShape,
                                ),
                        ) {
                            AccountAvatar(profile = activeAcc, sizeDp = 24)
                        }
                        Text(
                            text = activeAcc.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                        Text(
                            text = state.host.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = friendlyConnectionLabel(state.connectionState),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 2. Fixed Segmented Control ("课程 / 动态") ABOVE ALL variable live-class content (screen Y invariant!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = tokens.spacing.screenHorizontal,
                        end = tokens.spacing.screenHorizontal,
                        top = 10.dp,
                        bottom = 12.dp,
                    ),
            ) {
                RainSlidingSegmentedControl(
                    items = HomeContentTab.entries,
                    selectedItem = selectedTab,
                    labelOf = { if (it == HomeContentTab.COURSES) "课程　${state.courses.size}" else "动态　${filteredFeedItems.size}" },
                    onSelect = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
            }

            // 3. Independent Scroll Area per Tab (ZERO PullToRefreshBox; ZERO empty IdleNoLiveClassStrip)
            when (selectedTab) {
                HomeContentTab.COURSES -> {
                    LazyColumn(
                        state = coursesListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = tokens.spacing.screenHorizontal,
                            end = tokens.spacing.screenHorizontal,
                            top = 0.dp,
                            bottom = bottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!state.isLiveAccountMode && activeSession == null) {
                            item(key = "home_signin_banner") {
                                HomeSignInBannerCard(
                                    host = state.host,
                                    hasSavedAccounts = state.accounts.isNotEmpty(),
                                    onLoginClick = onOpenLogin,
                                    onSwitchToLiveAccount = if (state.accounts.isNotEmpty()) onSwitchToLiveAccount else null,
                                )
                            }
                        } else if (state.isLiveAccountMode && state.connectionState == ConnectionState.SESSION_EXPIRED) {
                            item(key = "home_session_expired") {
                                RainStateBanner(
                                    title = "登录会话已过期",
                                    subtitle = "已保留本地缓存课程，重新登录后自动恢复实时同步",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    leadingIcon = Icons.Rounded.ErrorOutline,
                                    trailingActionLabel = "重新登录",
                                    onTrailingAction = onOpenLogin,
                                )
                            }
                        }

                        // Variable live class card(s) live strictly BELOW the fixed segmented control; nothing rendered when idle
                        if (activeSession != null) {
                            item(key = "home_live_area") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (orderedLiveSessions.size > 1) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "正在授课 · ${orderedLiveSessions.size} 门进行中",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = "其余 ${orderedLiveSessions.size - 1} 门可切换",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            items(orderedLiveSessions, key = { it.sessionId }) { session ->
                                                MultiLiveSessionChip(
                                                    session = session,
                                                    selected = session.sessionId == activeSession.sessionId,
                                                    countdownSecondsFlow = countdownSecondsFlow,
                                                    onClick = { onSelectLiveSession(session.sessionId) },
                                                )
                                            }
                                        }
                                    }

                                    CompactLiveSessionTaskCard(
                                        session = activeSession,
                                        countdownSecondsFlow = countdownSecondsFlow,
                                        onEnter = { onEnterLiveSession(activeSession.sessionId) },
                                        onOpenCourseware = onOpenCourseware,
                                    )
                                }
                            }
                        }

                        if (state.courses.isEmpty()) {
                            item(key = "empty_courses") {
                                RainSurfaceCard(
                                    contentPadding = 18.dp,
                                    tactileExtrusion = false,
                                ) {
                                    Text(
                                        text = if (state.isSyncingDashboard) {
                                            "正在从长江雨课堂同步你的课程列表…"
                                        } else {
                                            "暂未同步到课程，可点击右上角刷新按钮同步或确认账号已加入班级"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else if (useTwoCourseColumns) {
                            val pairs = state.courses.chunked(2)
                            items(pairs, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    pair.forEach { course ->
                                        RainSurfaceCard(
                                            onClick = { onOpenCourse(course) },
                                            contentPadding = 14.dp,
                                            tactileExtrusion = false,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            CourseListRowContent(
                                                course = course,
                                                sharedTransitionEnabled = isTabActive,
                                                isSharedHidden = activeSharedCourseId == course.id,
                                                onInspectInfo = { info -> inspectingCourse = course to info },
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            item(key = "courses_single_col_group") {
                                com.rainclass.pro.core.designsystem.components.RainGroupedListContainer(
                                    items = state.courses,
                                    onItemClick = onOpenCourse,
                                ) { course ->
                                    CourseListRowContent(
                                        course = course,
                                        sharedTransitionEnabled = isTabActive,
                                        isSharedHidden = activeSharedCourseId == course.id,
                                        onInspectInfo = { info -> inspectingCourse = course to info },
                                    )
                                }
                            }
                        }
                    }
                }

                HomeContentTab.FEED -> {
                    LazyColumn(
                        state = feedListState,
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = feedMaxWidth)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = tokens.spacing.screenHorizontal,
                            end = tokens.spacing.screenHorizontal,
                            top = 0.dp,
                            bottom = bottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Compact live class shortcut inside Feed scroll area (never pushes fixed segmented control!)
                        if (activeSession != null) {
                            item(key = "feed_compact_live_entry") {
                                StickyCompactLiveBar(
                                    session = activeSession,
                                    extraLiveCount = (state.liveSessions.size - 1).coerceAtLeast(0),
                                    countdownSecondsFlow = countdownSecondsFlow,
                                    onEnter = { onEnterLiveSession(activeSession.sessionId) },
                                )
                            }
                        }

                        item(key = "feed_category_filter") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RainFilterChip(
                                    selected = effectiveFeedKind == null,
                                    onClick = { selectedFeedKind = null },
                                    label = "全部 (${state.feedItems.size})",
                                )
                                visibleFeedFilterKinds.forEach { kind ->
                                    val count = state.feedItems.count { it.kind == kind }
                                    RainFilterChip(
                                        selected = effectiveFeedKind == kind,
                                        onClick = {
                                            selectedFeedKind = if (effectiveFeedKind == kind) null else kind
                                        },
                                        label = if (count > 0) "${kind.label} ($count)" else kind.label,
                                    )
                                }
                            }
                        }

                        if (filteredFeedItems.isEmpty()) {
                            item(key = "empty_feed") {
                                RainSurfaceCard(
                                    contentPadding = 18.dp,
                                    tactileExtrusion = false,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = when {
                                                state.isSyncingDashboard -> "正在拉取最新课程动态…"
                                                effectiveFeedKind != null -> "当前近期动态中暂无「${effectiveFeedKind.label}」记录"
                                                else -> "暂无最新雨课堂动态，可点击右上角刷新按钮获取"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (effectiveFeedKind != null) {
                                            RainTonalButton(
                                                text = "清除筛选",
                                                onClick = { selectedFeedKind = null },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "feed_grouped_list") {
                                com.rainclass.pro.core.designsystem.components.RainGroupedListContainer(
                                    items = filteredFeedItems,
                                    onItemClick = onOpenFeedItem,
                                ) { item ->
                                    val matchedCourse = state.courses.firstOrNull { c ->
                                        (item.courseId.isNotBlank() && (c.id == item.courseId || c.classroomId == item.courseId)) ||
                                            c.name == item.courseName
                                    }
                                    FeedListRowContent(
                                        item = item,
                                        matchedCourse = matchedCourse,
                                        sharedTransitionEnabled = isTabActive,
                                        isSharedHidden = matchedCourse != null && activeSharedCourseId == matchedCourse.id,
                                    )
                                }
                            }
                        }

                        if (state.isLiveAccountMode && state.courses.isNotEmpty()) {
                            item(key = "feed_load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.canLoadMoreFeed) {
                                        RainOutlinedButton(
                                            text = if (state.isLoadingMoreFeed) "正在加载更多历史动态…" else "加载更多历史动态",
                                            enabled = !state.isLoadingMoreFeed,
                                            onClick = onLoadMoreFeed,
                                        )
                                    } else {
                                        Text(
                                            text = "已加载全部近期动态（共 ${state.feedItems.size} 条）",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularMonoTextStyle),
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

@Composable
private fun rememberAppLauncherIconBitmap(sizeDp: Int): ImageBitmap? {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { sizeDp.dp.roundToPx().coerceAtLeast(32) }
    return remember(context.packageName, sizePx) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(context.applicationInfo)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }
}

/**
 * WCAG-safe multi-live-course switcher chip (eliminates `#FFE082` on light-primary Dark Mode contrast bug).
 */
@Composable
private fun MultiLiveSessionChip(
    session: LiveClassSession,
    selected: Boolean,
    countdownSecondsFlow: StateFlow<Map<String, Int>>,
    onClick: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val perf = LocalRainPerformanceProfile.current
    val hasPending = session.hasUnansweredActiveProblem
    val chipShape = ContinuousRoundedCornerShape(tokens.components.chipRadius)

    val pillBg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            tokens.subtleSurface
        },
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "homeLivePillBg",
    )
    val pillFg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = RainMotion.tokenSpring(tokens.motion, perf.isReducedMotion),
        label = "homeLivePillFg",
    )

    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
            .clip(chipShape)
            .elasticClickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = chipShape,
            color = pillBg,
            border = BorderStroke(
                width = if (selected) 1.5.dp else 0.85.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    tokens.border.cardColor.takeIf { it != Color.Transparent }
                        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                },
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (hasPending) tokens.warningSolid else tokens.successSolid),
                )
                Text(
                    text = CourseDisplayFormatter.format(rawName = session.courseName).displayTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = pillFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasPending) {
                    val cdMap by countdownSecondsFlow.collectAsStateWithLifecycle()
                    val secs = cdMap[session.sessionId] ?: session.remainingSeconds
                    Surface(
                        shape = RoundedCornerShape(tokens.pillRadius),
                        color = tokens.warningContainer,
                    ) {
                        Text(
                            text = ProblemTiming.formatCountdown(secs),
                            style = TabularMonoTextStyle.copy(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = tokens.warningContent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact 48dp sticky live bar shown when scrolling Courses or viewing the Feed tab.
 */
@Composable
private fun StickyCompactLiveBar(
    session: LiveClassSession,
    extraLiveCount: Int,
    countdownSecondsFlow: StateFlow<Map<String, Int>>,
    onEnter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val hasPending = session.hasUnansweredActiveProblem
    val cdMap by countdownSecondsFlow.collectAsStateWithLifecycle()
    val liveRemain = cdMap[session.sessionId] ?: session.remainingSeconds
    val barBg = if (hasPending) tokens.warningContainer else tokens.liveContainer
    val barFg = if (hasPending) tokens.warningContent else tokens.liveContent

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
            .clip(ContinuousRoundedCornerShape(tokens.cardRadius))
            .elasticClickable(role = Role.Button, onClick = onEnter),
        shape = ContinuousRoundedCornerShape(tokens.cardRadius),
        color = barBg,
        shadowElevation = safeSurfaceShadowElevation(tokens.elevation.cardElevated, barBg),
        border = BorderStroke(1.dp, barFg.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(barFg),
            )
            Text(
                text = buildString {
                    append(CourseDisplayFormatter.format(rawName = session.courseName).displayTitle)
                    if (extraLiveCount > 0) append(" (+$extraLiveCount)")
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = barFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (hasPending && (session.activeProblem?.limitSeconds ?: 0) > 0) {
                Text(
                    text = ProblemTiming.formatCountdown(liveRemain),
                    style = MaterialTheme.typography.labelMedium.merge(TabularMonoTextStyle),
                    fontWeight = FontWeight.Bold,
                    color = barFg,
                )
            }
            RainStatusPill(
                text = if (hasPending) "去作答" else "进课堂",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

// IdleNoLiveClassStrip removed per #2 so courses lead immediately when no live class is running.

/**
 * Compact Task-Oriented Live Session Card (Todoist single-primary-CTA rule):
 * - Replaces the tall 16:9 full-width billboard so courses stay immediately visible above the fold.
 * - Eliminates nested dual TalkBack focus by keeping a single explicit CTA action hierarchy.
 * - Hides decorative right-side slide thumbnail on narrow (<360dp) screens or large font scales.
 */
@Composable
private fun CompactLiveSessionTaskCard(
    session: LiveClassSession,
    countdownSecondsFlow: StateFlow<Map<String, Int>>,
    onEnter: () -> Unit,
    onOpenCourseware: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val isLargeFont = rememberIsLargeFontScale()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val showThumb = !isLargeFont && screenWidthDp >= 350
    val hasPendingQuiz = session.hasUnansweredActiveProblem
    val formattedTitle = remember(session.courseName) {
        CourseDisplayFormatter.format(rawName = session.courseName).displayTitle
    }
    val summaryText = remember(hasPendingQuiz, session.activeProblem?.body, session.teacherSlide.title) {
        if (hasPendingQuiz) {
            val slideTopic = session.teacherSlide.title
                .removePrefix("随堂测验 · ")
                .removePrefix("随堂测验·")
                .trim()
            if (slideTopic.isNotBlank()) "随堂测验　·　$slideTopic"
            else "随堂测验　·　${session.activeProblem?.body.orEmpty()}"
        } else {
            session.teacherSlide.title
        }
    }

    RainSurfaceCard(
        contentPadding = tokens.spacing.cardPadding,
        cornerRadius = tokens.heroCardRadius,
        elevated = false,
        tactileExtrusion = false,
    ) {
        // 1. Status Header Row (green dot + "正在上课" left; warm tabular "待答 01:03" right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tokens.successContent),
                )
                Text(
                    text = "正在上课",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight(650),
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (session.hasActiveProblem) {
                val cdMap by countdownSecondsFlow.collectAsStateWithLifecycle()
                val liveRemain = cdMap[session.sessionId] ?: session.remainingSeconds
                if (hasPendingQuiz) {
                    val isUnlimited = (session.activeProblem?.limitSeconds ?: 0) <= 0 || liveRemain == Int.MAX_VALUE
                    Text(
                        text = if (isUnlimited) "待答" else "待答　${ProblemTiming.formatCountdown(liveRemain)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight(650),
                            fontFeatureSettings = "tnum",
                        ),
                        color = tokens.warningContent,
                    )
                } else {
                    Text(
                        text = "已提交",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight(650),
                        ),
                        color = tokens.successContent,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Course Title + Teacher/Page Meta left, 116dp 16:9 Slide preview right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formattedTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${session.teacher}　·　第 ${session.teacherSlidePage} / ${session.totalSlideCount} 页",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (showThumb) {
                val thumbShape = ContinuousRoundedCornerShape(10.dp)
                val thumbBorder = if (tokens.isDark) {
                    MaterialTheme.colorScheme.outlineVariant
                } else {
                    Color(0x55899BB9)
                }
                Box(
                    modifier = Modifier
                        .width(116.dp)
                        .aspectRatio(16f / 9f)
                        .clip(thumbShape)
                        .border(1.dp, thumbBorder, thumbShape),
                ) {
                    SlideThumbnailContent(
                        slide = session.teacherSlide,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = summaryText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // 3. Primary CTA ("去作答 >") + Inline Blue Text Secondary ("看课件")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RainPrimaryButton(
                text = if (hasPendingQuiz) "去作答" else "进入课堂",
                trailingIcon = RainIcons.Right,
                onClick = onEnter,
                modifier = Modifier.weight(1f),
            )
            RainTextActionButton(
                text = "看课件",
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                onClick = onOpenCourseware,
            )
        }
    }
}

private fun friendlyConnectionLabel(state: ConnectionState): String = when (state) {
    ConnectionState.CONNECTED -> "实时在线"
    ConnectionState.AUTHENTICATED -> "已连接"
    ConnectionState.SYNCING -> "同步中"
    ConnectionState.RECONNECTING -> "重连中"
    ConnectionState.SESSION_EXPIRED -> "登录已过期"
    ConnectionState.OFFLINE -> "离线演示"
}

@Composable
private fun CourseListRowContent(
    course: Course,
    sharedTransitionEnabled: Boolean = true,
    isSharedHidden: Boolean = false,
    onInspectInfo: (CourseDisplayInfo) -> Unit,
) {
    val tokens = LocalRainTokens.current
    val displayInfo = remember(course.name, course.className, course.termName, course.skuId, course.classroomId, course.latestNote) {
        CourseDisplayFormatter.format(
            rawName = course.name,
            rawClassName = course.className,
            rawTermName = course.termName,
            skuId = course.skuId,
            classroomId = course.classroomId,
            latestNote = course.latestNote,
        )
    }
    val statusText = remember(course.isLiveNow, course.statusBadge) {
        when {
            course.isLiveNow -> "上课中"
            course.statusBadge.isNotBlank() && course.statusBadge != "已同步" -> course.statusBadge
            else -> ""
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CourseTeacherAvatar(
            course = course,
            sizeDp = 42,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = displayInfo.displayTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight(650)),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(course.teacher)
                    if (course.deckCount > 0) {
                        append("　·　${course.deckCount} 份课件")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (displayInfo.hasHiddenDetails) {
            IconButton(
                onClick = { onInspectInfo(displayInfo) },
                modifier = Modifier.defaultMinSize(
                    minWidth = RainAccessibility.MinTouchTarget,
                    minHeight = RainAccessibility.MinTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "查看完整课程名称与编号",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Right side: status text OR chevron (never stacking duplicate arrow next to status label)
        if (statusText.isNotEmpty()) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (course.isLiveNow) tokens.successContent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        } else {
            Icon(
                imageVector = RainIcons.Right,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun CourseFullInfoDialog(
    course: Course,
    info: CourseDisplayInfo,
    onOpenCourse: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ContinuousRoundedCornerShape(tokens.components.dialogRadius),
        title = {
            Text(
                text = info.displayTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "完整名称：${info.originalTitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (info.originalClassName.isNotBlank()) {
                    Text(
                        text = "教学班级：${info.originalClassName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (info.termLabel.isNotBlank()) {
                    Text(
                        text = "开设学期：${info.termLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "授课教师：${course.teacher}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (info.courseCode.isNotBlank()) {
                    Text(
                        text = "课程编号：${info.courseCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenCourse) {
                Text("查看课件", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        },
    )
}

/**
 * Clean multi-theme feed row:
 * Event title -> Course & tabular timestamp -> Necessary 1-line summary, with shared element keys.
 */
@Composable
private fun FeedListRowContent(
    item: FeedItem,
    matchedCourse: Course?,
    sharedTransitionEnabled: Boolean = true,
    isSharedHidden: Boolean = false,
) {
    val cleanCourseName = remember(item.courseName) {
        CourseDisplayFormatter.format(item.courseName).displayTitle
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (matchedCourse != null) {
            CourseTeacherAvatar(
                course = matchedCourse,
                sizeDp = 42,
            )
        } else {
            RainIconTile(icon = RainIcons.Bell)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight(650)),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(cleanCourseName)
                    if (item.timeAgo.isNotBlank()) append(" · ${item.timeAgo}")
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = RainIcons.Right,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    RainClassTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeScreen(
                state = RainClassUiState(),
                onCycleDemoScenario = {},
                onOpenLogin = {},
                onSwitchToLiveAccount = {},
                onRefreshDashboard = {},
                onSelectLiveSession = {},
                onEnterLiveSession = {},
                onOpenCourse = {},
                onOpenFeedItem = {},
                onOpenCourseware = {},
                onOpenSettings = {},
            )
        }
    }
}
