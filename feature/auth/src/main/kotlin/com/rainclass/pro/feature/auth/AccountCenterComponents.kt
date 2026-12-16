package com.rainclass.pro.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.rainclass.pro.core.designsystem.components.RainGroupedListContainer
import com.rainclass.pro.core.designsystem.components.RainOutlinedButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSectionHeader
import com.rainclass.pro.core.designsystem.components.RainStatusPill
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.model.AccountProfile
import com.rainclass.pro.core.model.ConnectionState
import com.rainclass.pro.core.model.DataSourceMode
import com.rainclass.pro.core.model.RainHost

/**
 * Compact sign-in invitation card shown on Home when no Changjiang account is active and
 * no demo live card is competing for the primary CTA slot.
 */
@Composable
fun HomeSignInBannerCard(
    host: RainHost,
    hasSavedAccounts: Boolean,
    onLoginClick: () -> Unit,
    onSwitchToLiveAccount: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    RainSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = tokens.spacing.compactCardPadding,
        cornerRadius = tokens.cardRadius,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(ContinuousRoundedCornerShape(minOf(tokens.controlRadius, 14.dp)))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Login,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (hasSavedAccounts) "当前处于离线演示模式" else "登录${host.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (hasSavedAccounts) {
                        "已保存真实账号，可一键切回实时课程与课件"
                    } else {
                        "支持微信扫码、手机号与高校统一身份认证"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (hasSavedAccounts && onSwitchToLiveAccount != null) {
                RainTonalButton(
                    text = "切回真实",
                    onClick = onSwitchToLiveAccount,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                )
            } else {
                RainPrimaryButton(
                    text = "立即登录",
                    onClick = onLoginClick,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/**
 * Multi-account Rain Classroom authentication center embedded in SettingsScreen:
 * - Zero Card-in-Card nesting: active session overview sits in a clean top [RainSurfaceCard],
 *   while saved accounts render directly on canvas inside [RainGroupedListContainer].
 * - Single clear status pill per state ("在线 / 离线演示 / 会话过期 / 同步中").
 * - 48dp safe Remove Account button separated by 12dp gap, with explicit scope confirmation dialog.
 */
@Composable
fun AccountCenterCard(
    accounts: List<AccountProfile>,
    activeAccount: AccountProfile?,
    dataSourceMode: DataSourceMode,
    connectionState: ConnectionState,
    isSyncing: Boolean,
    serverClockOffsetMs: Long,
    onAddAccount: (RainHost) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onRefreshNow: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    var pendingDelete by remember { mutableStateOf<AccountProfile?>(null) }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = ContinuousRoundedCornerShape(tokens.components.dialogRadius),
            title = {
                Text(
                    text = "确认移除账号「${target.displayName}」？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "将彻底清除「${target.displayName}」（${target.host.displayName}）保存在本机的加密 Cookie 凭据与本地缓存课程列表；不会删除雨课堂云端数据或已导出的 PDF 文件。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveAccount(target.accountId)
                        pendingDelete = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                ) {
                    Text("确认移除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDelete = null },
                    modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                ) {
                    Text("取消")
                }
            },
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
    ) {
        // 1. Primary Active Account Card (edge-to-edge divider separating account header from offline demo toggle)
        val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
            ?: MaterialTheme.colorScheme.outlineVariant
        RainSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp,
            cornerRadius = tokens.cardRadius,
        ) {
            if (activeAccount == null) {
                Column(modifier = Modifier.padding(tokens.spacing.cardPadding)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(tokens.subtleSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "未登录长江雨课堂",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "支持多账号独立 AES-256 加密保存",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                RainPrimaryButton(
                    text = "登录长江雨课堂",
                    onClick = { onAddAccount(RainHost.CHANGJIANG) },
                    leadingIcon = Icons.AutoMirrored.Rounded.Login,
                    modifier = Modifier.fillMaxWidth(),
                )
                }
            } else {
                Column(modifier = Modifier.padding(tokens.spacing.cardPadding)) {
                val isExpired = !activeAccount.sessionValid || connectionState == ConnectionState.SESSION_EXPIRED
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AccountAvatar(profile = activeAccount, sizeDp = 48)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = activeAccount.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            RainStatusPill(
                                text = when {
                                    dataSourceMode == DataSourceMode.OFFLINE_DEMO -> "离线演示"
                                    isExpired -> "会话过期"
                                    isSyncing -> "同步中"
                                    else -> "在线"
                                },
                                containerColor = when {
                                    isExpired -> MaterialTheme.colorScheme.errorContainer
                                    dataSourceMode == DataSourceMode.OFFLINE_DEMO -> tokens.warningContainer
                                    else -> tokens.successContainer
                                },
                                contentColor = when {
                                    isExpired -> MaterialTheme.colorScheme.onErrorContainer
                                    dataSourceMode == DataSourceMode.OFFLINE_DEMO -> tokens.warningContent
                                    else -> tokens.successContent
                                },
                                leadingIcon = if (isExpired) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            )
                        }
                        Text(
                            text = activeAccount.secondaryLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "${activeAccount.host.displayName} · 服务端时钟偏差 ${formatClockOffset(serverClockOffsetMs)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularMonoTextStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isExpired) {
                        RainPrimaryButton(
                            text = "重新登录",
                            onClick = { onAddAccount(activeAccount.host) },
                            leadingIcon = Icons.AutoMirrored.Rounded.Login,
                            modifier = Modifier.weight(1f),
                        )
                        RainOutlinedButton(
                            text = "同步数据",
                            onClick = onRefreshNow,
                            enabled = !isSyncing && dataSourceMode == DataSourceMode.LIVE_ACCOUNT,
                            leadingIcon = Icons.Rounded.Refresh,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        RainTonalButton(
                            text = if (isSyncing) "同步中…" else "同步数据",
                            onClick = onRefreshNow,
                            enabled = !isSyncing && dataSourceMode == DataSourceMode.LIVE_ACCOUNT,
                            loading = isSyncing,
                            leadingIcon = Icons.Rounded.Refresh,
                            modifier = Modifier.weight(1f),
                        )
                        RainOutlinedButton(
                            text = "添加账号",
                            onClick = { onAddAccount(activeAccount.host) },
                            leadingIcon = Icons.Rounded.Add,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                }

                HorizontalDivider(
                    thickness = tokens.border.dividerThickness,
                    color = dividerColor,
                )

                // Offline Demo Mode Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = tokens.spacing.cardPadding, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = "离线演示模式",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "开启后使用本地模拟课堂预览 UI，关闭后展示真实雨课堂数据",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = dataSourceMode == DataSourceMode.OFFLINE_DEMO,
                        onCheckedChange = onToggleDemoMode,
                    )
                }
            }
        }

        // 2. Saved Accounts Section (Flat Grouped List directly on canvas — ZERO Card-in-Card!)
        if (accounts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainSectionHeader(title = "已保存账号（${accounts.size}）")
                RainGroupedListContainer(
                    items = accounts,
                    onItemClick = { account ->
                        if (account.accountId != activeAccount?.accountId) {
                            onSwitchAccount(account.accountId)
                        }
                    },
                ) { account ->
                    val isCurrent = account.accountId == activeAccount?.accountId
                    val isExpired = !account.sessionValid ||
                        (isCurrent && connectionState == ConnectionState.SESSION_EXPIRED)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AccountAvatar(profile = account, sizeDp = 38)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = account.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                RainStatusPill(
                                    text = when {
                                        isCurrent && dataSourceMode == DataSourceMode.OFFLINE_DEMO -> "离线演示"
                                        isExpired -> "会话过期"
                                        isCurrent -> "当前使用"
                                        else -> "可切换"
                                    },
                                    containerColor = when {
                                        isExpired -> MaterialTheme.colorScheme.errorContainer
                                        isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                        else -> tokens.subtleSurface
                                    },
                                    contentColor = when {
                                        isExpired -> MaterialTheme.colorScheme.onErrorContainer
                                        isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            Text(
                                text = "${account.host.displayName} · ${account.secondaryLine}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (!isCurrent) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // Explicit 12dp safety gap before destructive 48dp Remove Account button
                        Spacer(modifier = Modifier.width(12.dp))
                        IconButton(
                            onClick = { pendingDelete = account },
                            modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "移除账号 ${account.displayName}",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountAvatar(
    profile: AccountProfile,
    sizeDp: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = profile.displayName.firstOrNull()?.toString() ?: "雨",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (profile.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = profile.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(CircleShape),
            )
        }
    }
}

private fun formatClockOffset(offsetMs: Long): String = when {
    offsetMs == 0L -> "未同步"
    offsetMs > 0L -> "+${offsetMs}ms"
    else -> "${offsetMs}ms"
}
