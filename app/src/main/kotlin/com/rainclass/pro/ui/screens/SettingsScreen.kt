package com.rainclass.pro.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rainclass.pro.BuildConfig
import com.rainclass.pro.core.ai.AvailableModelsResult
import com.rainclass.pro.core.ai.ConnectivityTestResult
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainFilterChip
import com.rainclass.pro.core.designsystem.components.RainGroupedListContainer
import com.rainclass.pro.core.designsystem.components.RainIconTile
import com.rainclass.pro.core.designsystem.components.RainIcons
import com.rainclass.pro.core.designsystem.components.RainOutlinedButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSectionHeader
import com.rainclass.pro.core.designsystem.components.RainSlidingSegmentedControl
import com.rainclass.pro.core.designsystem.components.RainStatusPill
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.rememberNavigationBarBottomPadding
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.motion.rainSharedElementInScope
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainBackdropStyle
import com.rainclass.pro.core.designsystem.theme.RainClassTheme
import com.rainclass.pro.core.designsystem.theme.RainListPresentation
import com.rainclass.pro.core.designsystem.theme.RainNavChromeStyle
import com.rainclass.pro.core.designsystem.theme.RainThemeDefinition
import com.rainclass.pro.core.designsystem.theme.RainThemeRegistry
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.designsystem.theme.TabularNumericTextStyle
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AppVisualStyle
import com.rainclass.pro.core.model.ClassroomAlertTone
import com.rainclass.pro.core.model.DataSourceMode
import com.rainclass.pro.core.model.RainHost
import com.rainclass.pro.core.model.SimulatorConfig
import com.rainclass.pro.core.model.ThemeMode
import com.rainclass.pro.feature.auth.AccountAvatar
import com.rainclass.pro.feature.auth.AccountCenterCard
import com.rainclass.pro.ui.RainClassUiState
import com.rainclass.pro.ui.SettingsSubPage
import com.rainclass.pro.ui.components.AiProfileEditorDialog
import com.rainclass.pro.ui.components.AiVendorIcon
import com.rainclass.pro.ui.components.ReorderableAiProviderModelList

@Suppress("DEPRECATION")
@Composable
fun SettingsScreen(
    state: RainClassUiState,
    onBack: () -> Unit,
    onSelectSubPage: (SettingsSubPage?) -> Unit,
    onAddAccount: (RainHost) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onRefreshDashboard: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onTogglePdfDedup: (Boolean) -> Unit = {},
    onSelectAiProfile: (String) -> Unit,
    onSelectAiModel: (profileId: String, modelId: String) -> Unit = { pid, _ -> onSelectAiProfile(pid) },
    onReorderAiProfiles: (List<String>) -> Unit = {},
    onReorderModelsInProfile: (profileId: String, orderedModels: List<String>) -> Unit = { _, _ -> },
    onLoadAiApiKey: (String) -> String = { "" },
    onSaveAiProfile: (AiProfile, String) -> Unit = { _, _ -> },
    onDeleteAiProfile: (String) -> Unit = {},
    onTestAiConnection: suspend (AiProfile, String) -> ConnectivityTestResult = { _, _ ->
        ConnectivityTestResult(false, 0L, "未配置")
    },
    onFetchAiModels: suspend (String, String) -> AvailableModelsResult = { _, _ ->
        AvailableModelsResult(false, emptyList(), "未配置")
    },
    onToggleCollapseThinking: (Boolean) -> Unit = {},
    onToggleNotify: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSelectAlertTone: (ClassroomAlertTone) -> Unit = {},
    onPreviewAlertTone: (ClassroomAlertTone) -> Unit = {},
    onToggleBackgroundMonitor: (Boolean) -> Unit = {},
    onScheduleDelayedTestAlert: () -> Unit = {},
    onToggleProtocolLog: (Boolean) -> Unit = {},
    onClearProtocolLogs: () -> Unit = {},
    onExportProtocolLogs: () -> String = { "" },
    onCopiedLogsNotice: () -> Unit = {},
    onShowNotice: (String) -> Unit = {},
    onSimulatorUrlChange: (String) -> Unit = {},
    onConnectSimulator: (String) -> Unit = {},
    onDisconnectSimulator: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val perf = LocalRainPerformanceProfile.current
    val tokens = LocalRainTokens.current
    var editingAiProfile by remember { mutableStateOf<AiProfile?>(null) }
    var showCreateAiProfileDialog by remember { mutableStateOf(false) }
    // Hoisted outside AnimatedContent so returning from any sub-page restores exact overview scroll offset
    val overviewListState = rememberLazyListState()

    if (showCreateAiProfileDialog || editingAiProfile != null) {
        val target = editingAiProfile
        AiProfileEditorDialog(
            initialProfile = target,
            initialApiKey = target?.let { onLoadAiApiKey(it.id) }.orEmpty(),
            canDelete = true,
            onTestConnection = onTestAiConnection,
            onFetchModels = onFetchAiModels,
            onSave = onSaveAiProfile,
            onDelete = onDeleteAiProfile,
            onDismiss = {
                editingAiProfile = null
                showCreateAiProfileDialog = false
            },
        )
    }

    AnimatedContent(
        targetState = state.settingsSubPage,
        transitionSpec = {
            if (perf.isReducedMotion) {
                fadeIn(tween(80)) togetherWith fadeOut(tween(60))
            } else {
                val enteringSub = targetState != null && initialState == null
                val dir = if (enteringSub) 1 else -1
                val duration = tokens.motion.tabTransitionMs
                (slideInHorizontally(
                    animationSpec = tween(duration, easing = RainMotion.FlClashEaseOut),
                    initialOffsetX = { w -> (w * 0.24f * dir).toInt() },
                ) + fadeIn(tween((duration * 0.8f).toInt()))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween((duration * 0.72f).toInt(), easing = RainMotion.EmphasizedAccelerate),
                        targetOffsetX = { w -> -(w * 0.14f * dir).toInt() },
                    ) + fadeOut(tween((duration * 0.55f).toInt())))
            }
        },
        label = "settingsSubPageNav",
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) { subPage ->
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Unified Apple-style Settings top bar (centered up to 720dp on wide screens)
            var showHeaderMenu by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RainActionIconButton(
                    onClick = onBack,
                    contentDescription = "返回",
                ) {
                    Icon(
                        imageVector = RainIcons.Back,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Text(
                    text = subPage?.title ?: "设置",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (subPage == null) {
                    Box {
                        RainActionIconButton(
                            onClick = { showHeaderMenu = true },
                            contentDescription = "更多设置选项",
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
                                text = {
                                    Text(
                                        text = "版本 ${BuildConfig.VERSION_NAME} · 本地直连",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                enabled = false,
                                onClick = {},
                            )
                            DropdownMenuItem(
                                text = { Text(if (BuildConfig.DEBUG) "诊断日志与仿真教室" else "存储与诊断日志") },
                                onClick = {
                                    showHeaderMenu = false
                                    onSelectSubPage(SettingsSubPage.DIAGNOSTICS)
                                },
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
            ) {
                when (subPage) {
                    null -> SettingsOverviewMenu(
                        listState = overviewListState,
                        onSelectSubPage = onSelectSubPage,
                        onOpenDownloads = onOpenDownloads,
                    )

                    SettingsSubPage.ACCOUNT -> SettingsAccountSubPage(
                        state = state,
                        onAddAccount = onAddAccount,
                        onSwitchAccount = onSwitchAccount,
                        onRemoveAccount = onRemoveAccount,
                        onRefreshDashboard = onRefreshDashboard,
                        onToggleDemoMode = onToggleDemoMode,
                    )

                    SettingsSubPage.AI_MODELS -> SettingsAiModelsSubPage(
                        state = state,
                        onSelectAiModel = onSelectAiModel,
                        onReorderAiProfiles = onReorderAiProfiles,
                        onReorderModelsInProfile = onReorderModelsInProfile,
                        onEditProfile = { editingAiProfile = it },
                        onCreateProfile = { showCreateAiProfileDialog = true },
                        onToggleCollapseThinking = onToggleCollapseThinking,
                        onShowNotice = onShowNotice,
                    )

                    SettingsSubPage.ALERTS_MONITOR -> SettingsAlertsSubPage(
                        state = state,
                        onToggleBackgroundMonitor = onToggleBackgroundMonitor,
                        onToggleNotify = onToggleNotify,
                        onSelectAlertTone = onSelectAlertTone,
                        onPreviewAlertTone = onPreviewAlertTone,
                        onVolumeChange = onVolumeChange,
                        onScheduleDelayedTestAlert = onScheduleDelayedTestAlert,
                    )

                    SettingsSubPage.APPEARANCE -> SettingsAppearanceSubPage(
                        state = state,
                        onSelectThemeMode = onSelectThemeMode,
                    )

                    SettingsSubPage.DIAGNOSTICS -> SettingsDiagnosticsSubPage(
                        state = state,
                        onTogglePdfDedup = onTogglePdfDedup,
                        onToggleProtocolLog = onToggleProtocolLog,
                        onClearProtocolLogs = onClearProtocolLogs,
                        onExportProtocolLogs = onExportProtocolLogs,
                        onCopiedLogsNotice = onCopiedLogsNotice,
                        onSimulatorUrlChange = onSimulatorUrlChange,
                        onConnectSimulator = onConnectSimulator,
                        onDisconnectSimulator = onDisconnectSimulator,
                    )
                }
            }
        }
    }
}

private data class SettingsAppleRowItem(
    val icon: ImageVector,
    val title: String,
    val onClick: () -> Unit,
)

@Composable
private fun SettingsOverviewMenu(
    listState: LazyListState,
    onSelectSubPage: (SettingsSubPage) -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val bottomPadding = rememberNavigationBarBottomPadding(extraBottomPadding = 24.dp)

    val sections = listOf(
        "账号与课程" to listOf(
            SettingsAppleRowItem(
                icon = RainIcons.Person,
                title = "账号管理",
                onClick = { onSelectSubPage(SettingsSubPage.ACCOUNT) },
            ),
            SettingsAppleRowItem(
                icon = RainIcons.Bell,
                title = "课堂通知",
                onClick = { onSelectSubPage(SettingsSubPage.ALERTS_MONITOR) },
            ),
        ),
        "学习工具" to listOf(
            SettingsAppleRowItem(
                icon = RainIcons.Ai,
                title = "AI 模型",
                onClick = { onSelectSubPage(SettingsSubPage.AI_MODELS) },
            ),
            SettingsAppleRowItem(
                icon = RainIcons.Download,
                title = "下载管理",
                onClick = onOpenDownloads,
            ),
        ),
        "偏好设置" to listOf(
            SettingsAppleRowItem(
                icon = RainIcons.Sun,
                title = "外观",
                onClick = { onSelectSubPage(SettingsSubPage.APPEARANCE) },
            ),
            SettingsAppleRowItem(
                icon = RainIcons.Folder,
                title = "存储管理",
                onClick = { onSelectSubPage(SettingsSubPage.DIAGNOSTICS) },
            ),
        ),
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        sections.forEach { (sectionTitle, rows) ->
            item(key = "settings_sec_$sectionTitle") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RainSectionHeader(title = sectionTitle)
                    RainSurfaceCard(
                        contentPadding = 0.dp,
                        cornerRadius = tokens.cardRadius,
                        tactileExtrusion = false,
                    ) {
                        val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                            ?: MaterialTheme.colorScheme.outlineVariant
                        rows.forEachIndexed { idx, row ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .elasticClickable(
                                        pressStyle = RainPressStyle.SUBTLE_TINT,
                                        onClick = row.onClick,
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                SettingsMenuRowContent(
                                    icon = row.icon,
                                    title = row.title,
                                )
                            }
                            if (idx < rows.lastIndex) {
                                HorizontalDivider(
                                    thickness = tokens.border.dividerThickness,
                                    color = dividerColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsMenuRowContent(
    icon: ImageVector,
    title: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RainIconTile(icon = icon)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight(650),
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = RainIcons.Right,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun SettingsAccountSubPage(
    state: RainClassUiState,
    onAddAccount: (RainHost) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onRefreshDashboard: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
) {
    val tokens = LocalRainTokens.current
    val bottomPadding = rememberNavigationBarBottomPadding(extraBottomPadding = 24.dp)
    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            AccountCenterCard(
                accounts = state.accounts,
                activeAccount = state.activeAccount,
                dataSourceMode = state.dataSourceMode,
                connectionState = state.connectionState,
                isSyncing = state.isSyncingDashboard,
                serverClockOffsetMs = state.serverClockOffsetMs,
                onAddAccount = onAddAccount,
                onSwitchAccount = onSwitchAccount,
                onRemoveAccount = onRemoveAccount,
                onRefreshNow = onRefreshDashboard,
                onToggleDemoMode = onToggleDemoMode,
            )
        }
    }
}

@Composable
private fun SettingsAiModelsSubPage(
    state: RainClassUiState,
    onSelectAiModel: (profileId: String, modelId: String) -> Unit,
    onReorderAiProfiles: (List<String>) -> Unit,
    onReorderModelsInProfile: (profileId: String, orderedModels: List<String>) -> Unit,
    onEditProfile: (AiProfile) -> Unit,
    onCreateProfile: () -> Unit,
    onToggleCollapseThinking: (Boolean) -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val tokens = LocalRainTokens.current
    val bottomPadding = rememberNavigationBarBottomPadding(extraBottomPadding = 24.dp)

    if (state.aiProfiles.isEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = tokens.spacing.screenHorizontal,
                end = tokens.spacing.screenHorizontal,
                top = 8.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                RainSurfaceCard(contentPadding = 22.dp, elevated = true) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(ContinuousRoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = "尚未添加任何 AI 模型配置",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "点击下方按钮添加你的 DeepSeek / Gemini / OpenAI / Kimi / 火山方舟或其他 OpenAI 兼容端点；API Key 仅存于本机 AES-256 加密保险箱。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        RainPrimaryButton(
                            text = "添加 AI 模型与 API Key",
                            onClick = onCreateProfile,
                            leadingIcon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            item {
                CollapseThinkingSettingCard(
                    collapseThinkingEnabled = state.collapseThinkingEnabled,
                    onToggleCollapseThinking = onToggleCollapseThinking,
                )
            }
        }
    } else {
        ReorderableAiProviderModelList(
            profiles = state.aiProfiles,
            activeProfileId = state.activeAiProfileId,
            activeModelId = state.activeAiProfile?.effectiveModel,
            onSelectModel = onSelectAiModel,
            onReorderProfiles = onReorderAiProfiles,
            onReorderModels = onReorderModelsInProfile,
            onEditProfile = onEditProfile,
            onCopiedModelId = onShowNotice,
            showEmptyModelProviders = true,
            contentPadding = PaddingValues(
                start = tokens.spacing.screenHorizontal,
                end = tokens.spacing.screenHorizontal,
                top = 8.dp,
                bottom = bottomPadding,
            ),
            footerContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    RainPrimaryButton(
                        text = "新增 AI 模型配置",
                        onClick = onCreateProfile,
                        leadingIcon = Icons.Rounded.Add,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CollapseThinkingSettingCard(
                        collapseThinkingEnabled = state.collapseThinkingEnabled,
                        onToggleCollapseThinking = onToggleCollapseThinking,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CollapseThinkingSettingCard(
    collapseThinkingEnabled: Boolean,
    onToggleCollapseThinking: (Boolean) -> Unit,
) {
    RainSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "折叠思考链",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "开启后思考过程限高 10 行并随输出平滑滚动，点击可随时展开全文",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = collapseThinkingEnabled,
                onCheckedChange = onToggleCollapseThinking,
            )
        }
    }
}

@Composable
private fun SettingsAlertsSubPage(
    state: RainClassUiState,
    onToggleBackgroundMonitor: (Boolean) -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onSelectAlertTone: (ClassroomAlertTone) -> Unit,
    onPreviewAlertTone: (ClassroomAlertTone) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onScheduleDelayedTestAlert: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val bottomPadding = rememberNavigationBarBottomPadding(extraBottomPadding = 24.dp)
    var osNotificationsEnabled by remember(context) {
        mutableStateOf(runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                osNotificationsEnabled = runCatching {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }.getOrDefault(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Explicit permission degradation guidance when OS notification permission is denied
        if (!osNotificationsEnabled) {
            item {
                RainSurfaceCard(
                    containerColor = tokens.warningContainer,
                    contentPadding = 14.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = tokens.warningContent,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "系统通知权限未开启",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.warningContent,
                            )
                        }
                        Text(
                            text = "应用内顶部实时推题浮条仍正常工作；如需锁屏提醒与后台监听通知，请前往系统设置开启通知权限。",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.warningContent,
                        )
                        RainPrimaryButton(
                            text = "去系统开启通知权限",
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            leadingIcon = Icons.Rounded.NotificationsActive,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainSectionHeader(title = "课堂监听与提醒")
                RainSurfaceCard(
                    contentPadding = 0.dp,
                    cornerRadius = tokens.cardRadius,
                    tactileExtrusion = false,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("后台持续监听课堂", style = MaterialTheme.typography.titleMedium)
                                if (state.isMonitorServiceRunning) {
                                    RainStatusPill(
                                        text = "运行中",
                                        containerColor = tokens.successContainer,
                                        contentColor = tokens.successContent,
                                        leadingDot = true,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "开启后可在切后台或锁屏时保持课堂连接，定时检测开课并及时推送新题提醒",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = state.backgroundMonitorEnabled || state.isMonitorServiceRunning,
                            onCheckedChange = onToggleBackgroundMonitor,
                        )
                    }

                    HorizontalDivider(thickness = dividerThickness, color = dividerColor)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("新题到达声音与锁屏通知", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "老师发布随堂测验时弹出锁屏提醒，并播放自定义提示音与震动",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(checked = state.notifyEnabled, onCheckedChange = onToggleNotify)
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainSectionHeader(title = "提示音（点击即试听）")
                RainSurfaceCard(
                    contentPadding = 0.dp,
                    cornerRadius = tokens.cardRadius,
                    tactileExtrusion = false,
                ) {
                    ClassroomAlertTone.entries.forEachIndexed { idx, tone ->
                        val selected = state.alertTone == tone
                        if (idx > 0) {
                            HorizontalDivider(thickness = dividerThickness, color = dividerColor)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (tokens.isDark) 0.42f else 0.55f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .semantics { this.selected = selected }
                                .elasticClickable(
                                    pressStyle = RainPressStyle.SUBTLE_TINT,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onSelectAlertTone(tone)
                                        onPreviewAlertTone(tone)
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = tone.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = tone.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = RainIcons.Check,
                                    contentDescription = "已选中",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = dividerThickness, color = dividerColor)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "提示音音量：${(state.notifyVolume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.merge(TabularMonoTextStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(value = state.notifyVolume, onValueChange = onVolumeChange)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RainOutlinedButton(
                                text = "试听提示音",
                                onClick = { onPreviewAlertTone(state.alertTone) },
                                leadingIcon = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                            )
                            RainTonalButton(
                                text = "5秒锁屏测试",
                                onClick = onScheduleDelayedTestAlert,
                                leadingIcon = Icons.Rounded.NotificationsActive,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsAppearanceSubPage(
    state: RainClassUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
) {
    val tokens = LocalRainTokens.current
    val prefs = state.themePreferences
    val bottomPadding = rememberNavigationBarBottomPadding(extraBottomPadding = 24.dp)

    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Appearance follows the system, light or dark preference only.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainSectionHeader(title = "色彩模式")
                RainSurfaceCard(contentPadding = 16.dp, cornerRadius = tokens.cardRadius, tactileExtrusion = false) {
                    RainSlidingSegmentedControl(
                        items = ThemeMode.entries,
                        selectedItem = prefs.mode,
                        labelOf = { it.label },
                        onSelect = onSelectThemeMode,
                        modifier = Modifier.fillMaxWidth(),
                        height = 42.dp,
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainSectionHeader(title = "主题方案")
                RainSurfaceCard(contentPadding = 16.dp, cornerRadius = tokens.cardRadius, tactileExtrusion = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("清晰蓝", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "全应用统一配色，课件与图片保留原色",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = RainIcons.Check,
                            contentDescription = "已启用",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun SettingsDiagnosticsSubPage(
    state: RainClassUiState,
    onTogglePdfDedup: (Boolean) -> Unit,
    onToggleProtocolLog: (Boolean) -> Unit,
    onClearProtocolLogs: () -> Unit,
    onExportProtocolLogs: () -> String,
    onCopiedLogsNotice: () -> Unit,
    onSimulatorUrlChange: (String) -> Unit,
    onConnectSimulator: (String) -> Unit,
    onDisconnectSimulator: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val clipboard = LocalClipboardManager.current
    val bottomPadding = rememberNavigationBarBottomPadding(extraBottomPadding = 24.dp)
    var showLogsExpanded by remember { mutableStateOf(false) }
    var showClearLogsConfirm by remember { mutableStateOf(false) }

    if (showClearLogsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearLogsConfirm = false },
            shape = ContinuousRoundedCornerShape(tokens.components.dialogRadius),
            title = { Text("确认清空协议日志？", fontWeight = FontWeight.Bold) },
            text = {
                Text("将清空当前已记录的 ${state.protocolLogs.size} 条本地脱敏协议日志，清空后无法恢复。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearProtocolLogs()
                        showClearLogsConfirm = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                ) {
                    Text("确认清空", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearLogsConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                ) {
                    Text("取消")
                }
            },
        )
    }

    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Migrated Courseware PDF Export Engine Settings & Technical Details
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainSectionHeader(title = "课件导出与去重设置")
                RainSurfaceCard(contentPadding = 0.dp, cornerRadius = tokens.cardRadius, tactileExtrusion = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "自动跳过重复幻灯片（8×8 感知哈希去重）",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "导出 PDF 时自动过滤内容高度相似的连续页面，减小文件体积",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = state.pdfDedupEnabled,
                            onCheckedChange = onTogglePdfDedup,
                        )
                    }
                    HorizontalDivider(thickness = dividerThickness, color = dividerColor)
                    Text(
                        text = "底层参数：Android 原生 PdfDocument 横屏零白边导出 · 5 路并发下载与磁盘断点续传缓存 · 默认写入 Download/RainClassPro/",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
        if (BuildConfig.DEBUG) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RainSectionHeader(title = "本地仿真教室测试台（仅 Debug）")
                    RainSurfaceCard(contentPadding = 16.dp, cornerRadius = tokens.cardRadius, tactileExtrusion = false) {
                        Text(
                            text = "直连 PC 端 tools/mock-classroom-server（使用隔离沙箱账号 simulator:999001，绝不触碰真实雨课堂 Cookie）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.simulatorConfig.baseUrl,
                            onValueChange = onSimulatorUrlChange,
                            label = { Text("仿真服务器地址") },
                            placeholder = { Text(SimulatorConfig.DEFAULT_SIMULATOR_URL) },
                            singleLine = true,
                            enabled = !state.isSimulatorSessionActive && !state.isConnectingSimulator,
                            shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RainFilterChip(
                                selected = state.simulatorConfig.baseUrl.contains("127.0.0.1"),
                                onClick = { onSimulatorUrlChange(SimulatorConfig.DEFAULT_SIMULATOR_URL) },
                                enabled = !state.isSimulatorSessionActive,
                                label = "USB (127.0.0.1)",
                            )
                            RainFilterChip(
                                selected = state.simulatorConfig.baseUrl.contains("10.0.2.2"),
                                onClick = { onSimulatorUrlChange(SimulatorConfig.EMULATOR_SIMULATOR_URL) },
                                enabled = !state.isSimulatorSessionActive,
                                label = "模拟器 (10.0.2.2)",
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (state.isSimulatorSessionActive) {
                            RainOutlinedButton(
                                text = "退出仿真并恢复真实账号",
                                onClick = onDisconnectSimulator,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            RainPrimaryButton(
                                text = if (state.isConnectingSimulator) "正在握手仿真教室…" else "连接本地仿真教室并同步",
                                onClick = { onConnectSimulator(state.simulatorConfig.baseUrl) },
                                enabled = !state.isConnectingSimulator && state.simulatorConfig.baseUrl.isNotBlank(),
                                loading = state.isConnectingSimulator,
                                leadingIcon = Icons.Rounded.PlayArrow,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RainSectionHeader(title = "本地脱敏协议日志")
                RainSurfaceCard(contentPadding = 0.dp, cornerRadius = tokens.cardRadius, tactileExtrusion = false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("记录 WS / 课堂接口结构骨架", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "自动抹除 Cookie/Token/姓名学号，用于首次真实上课排查字段兼容问题",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(checked = state.protocolDebugLogEnabled, onCheckedChange = onToggleProtocolLog)
                    }

                    if (state.protocolDebugLogEnabled || state.protocolLogs.isNotEmpty()) {
                        HorizontalDivider(thickness = dividerThickness, color = dividerColor)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RainTonalButton(
                                text = if (showLogsExpanded) "收起日志" else "查看 (${state.protocolLogs.size})",
                                onClick = { showLogsExpanded = !showLogsExpanded },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            )
                            RainOutlinedButton(
                                text = "复制日志",
                                onClick = {
                                    clipboard.setText(AnnotatedString(onExportProtocolLogs()))
                                    onCopiedLogsNotice()
                                },
                                enabled = state.protocolLogs.isNotEmpty(),
                                leadingIcon = Icons.Rounded.ContentCopy,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { showClearLogsConfirm = true },
                                enabled = state.protocolLogs.isNotEmpty(),
                                modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "清空脱敏协议日志",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = if (state.protocolLogs.isNotEmpty()) 0.85f else 0.35f),
                                )
                            }
                        }

                        AnimatedVisibility(visible = showLogsExpanded) {
                            Surface(
                                shape = ContinuousRoundedCornerShape(tokens.controlRadius),
                                color = tokens.subtleSurface,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (state.protocolLogs.isEmpty()) {
                                        Text("暂无日志。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        state.protocolLogs.take(20).forEach { entry ->
                                            Text(
                                                text = "[${entry.direction}] ${entry.tag}: ${entry.summary}" +
                                                    if (entry.sanitizedSchema.isNotBlank()) "\n  ${entry.sanitizedSchema.take(200)}" else "",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                    lineHeight = 14.sp,
                                                ),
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

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RainSectionHeader(title = "模块化扩展槽")
                RainSurfaceCard(contentPadding = 0.dp, cornerRadius = tokens.cardRadius, tactileExtrusion = false) {
                    state.extensionSlots.forEachIndexed { idx, slot ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = dividerThickness, color = dividerColor)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(slot.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    RainStatusPill(
                                        text = slot.status,
                                        containerColor = tokens.subtleSurface,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = slot.description,
                                    style = MaterialTheme.typography.labelSmall,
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

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    RainClassTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsScreen(
                state = RainClassUiState(),
                onBack = {},
                onSelectSubPage = {},
                onAddAccount = {},
                onSwitchAccount = {},
                onRemoveAccount = {},
                onRefreshDashboard = {},
                onToggleDemoMode = {},
                onSelectThemeMode = {},
                onSelectAiProfile = {},
                onToggleNotify = {},
                onVolumeChange = {},
            )
        }
    }
}
