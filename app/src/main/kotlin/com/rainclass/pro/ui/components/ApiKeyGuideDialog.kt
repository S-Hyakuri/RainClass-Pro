package com.rainclass.pro.ui.components

import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rainclass.pro.R
import com.rainclass.pro.core.designsystem.components.RainOutlinedButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainSystemBarsSync

private data class GuidePreviewTarget(
    @param:DrawableRes val imageRes: Int,
    val title: String,
)

/**
 * Interactive visual step-by-step tutorial showing how to obtain a DeepSeek API Key using
 * privacy-redacted & highlighted real screenshots (with tap-to-zoom fullscreen preview),
 * plus a cross-provider note explaining that other platforms follow fundamentally the same flow.
 */
@Composable
fun ApiKeyGuideDialog(
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val context = LocalContext.current
    var zoomedTarget by remember { mutableStateOf<GuidePreviewTarget?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        RainSystemBarsSync(isDark = tokens.isDark)
        Surface(
            shape = ContinuousRoundedCornerShape(tokens.components.dialogRadius),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 720.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AiVendorBrandIcon(
                        brand = AiVendorBrand.DEEPSEEK,
                        size = 32.dp,
                        showSoftContainer = true,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "如何获取 API Keys？",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "以 DeepSeek 开放平台为例 · 点击图示可放大查看",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭教学",
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // Wide Scrollable Steps Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                // Quick open button to DeepSeek Platform
                RainTonalButton(
                    text = "在浏览器打开 platform.deepseek.com",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.deepseek.com/")),
                            )
                        }
                    },
                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Step 1
                GuideStepCard(
                    stepNumber = 1,
                    title = "登录平台并点击左侧「API keys」",
                    detail = "登录 https://platform.deepseek.com/ 后，在左侧导航栏中点击「API keys」（使用前请确保账户有少量余额）。",
                    imageRes = R.drawable.guide_deepseek_step1,
                    imageDesc = "DeepSeek 开放平台左侧 API keys 位置标注图",
                    onZoom = {
                        zoomedTarget = GuidePreviewTarget(
                            imageRes = R.drawable.guide_deepseek_step1,
                            title = "步骤 1 · 点击左侧「API keys」",
                        )
                    },
                )

                // Step 2
                GuideStepCard(
                    stepNumber = 2,
                    title = "点击「Create new API key」",
                    detail = "进入 API keys 页面后，点击列表右上角的白色按钮「Create new API key」。",
                    imageRes = R.drawable.guide_deepseek_step2,
                    imageDesc = "Create new API key 按钮标注图",
                    onZoom = {
                        zoomedTarget = GuidePreviewTarget(
                            imageRes = R.drawable.guide_deepseek_step2,
                            title = "步骤 2 · 点击「Create new API key」",
                        )
                    },
                )

                // Step 3
                GuideStepCard(
                    stepNumber = 3,
                    title = "填写名称（如 RainClass）并创建",
                    detail = "在弹窗输入框中填写容易辨识的名称（例如 RainClass），再点击右下角「Create API key」。",
                    imageRes = R.drawable.guide_deepseek_step3,
                    imageDesc = "填写密钥名称并点击创建标注图",
                    onZoom = {
                        zoomedTarget = GuidePreviewTarget(
                            imageRes = R.drawable.guide_deepseek_step3,
                            title = "步骤 3 · 填写名称并创建",
                        )
                    },
                )

                // Step 4
                GuideStepCard(
                    stepNumber = 4,
                    title = "点击「Copy」复制并粘贴回来",
                    detail = "生成成功后立即点击「Copy」复制 sk- 开头的完整密钥，回到配置页粘贴到 API Key 输入框即可（出于安全机制，关闭网页弹窗后将无法再次查看）。",
                    imageRes = R.drawable.guide_deepseek_step4,
                    imageDesc = "点击 Copy 复制完整 API Key 标注图",
                    onZoom = {
                        zoomedTarget = GuidePreviewTarget(
                            imageRes = R.drawable.guide_deepseek_step4,
                            title = "步骤 4 · 点击「Copy」复制密钥",
                        )
                    },
                )

                // Cross-provider note + privacy assurance
                Surface(
                    shape = ContinuousRoundedCornerShape(tokens.controlRadius),
                    color = tokens.subtleSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "其他平台获取说明",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "阿里云百炼、火山方舟、月之暗面（Kimi）、OpenAI、Google AI Studio 等其他平台获取 API Keys 的方式根本上相同（登录控制台 → 找到 API Keys / 密钥管理 → 创建并复制），仅页面入口位置与按钮名称存在细微差别。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = tokens.successContent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "密钥仅存于本机 AES-256 加密库，请求直连官方 API。",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.successContent,
                            )
                        }
                    }
                }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // Footer Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RainOutlinedButton(
                        text = "返回配置",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    RainPrimaryButton(
                        text = "我知道了",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1.3f),
                    )
                }
            }
        }
    }

    zoomedTarget?.let { target ->
        GuideImageZoomDialog(
            target = target,
            onDismiss = { zoomedTarget = null },
        )
    }
}

@Composable
private fun GuideStepCard(
    stepNumber: Int,
    title: String,
    detail: String,
    @DrawableRes imageRes: Int,
    imageDesc: String,
    onZoom: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    Surface(
        shape = ContinuousRoundedCornerShape(tokens.controlRadius),
        color = tokens.cardSurface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$stepNumber",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Annotated real screenshot (privacy-redacted) with tap-to-zoom badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedCornerShape(10.dp))
                    .background(Color(0xFF14161B))
                    .elasticClickable(
                        pressStyle = RainPressStyle.SCALE_ALPHA,
                        pressedScale = 0.985f,
                        onClick = onZoom,
                    ),
            ) {
                Image(
                    painter = painterResource(id = imageRes),
                    contentDescription = imageDesc,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "点击查看大图",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "放大",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideImageZoomDialog(
    target: GuidePreviewTarget,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        RainSystemBarsSync(isDark = true)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale <= 1.01f) {
                            Offset.Zero
                        } else {
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-600f, 600f),
                                y = (offset.y + pan.y).coerceIn(-600f, 600f),
                            )
                        }
                    }
                },
        ) {
            Image(
                painter = painterResource(id = target.imageRes),
                contentDescription = target.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭预览",
                        tint = Color.White,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 26.dp),
            ) {
                Text(
                    text = "双指缩放查看细节 · 点击右上角关闭",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}
