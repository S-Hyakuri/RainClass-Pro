package com.rainclass.pro.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rainclass.pro.R
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens

/**
 * Recognized AI model & provider brands for automatic authentic logo display across
 * chat input bar, model switcher, profile editor, and API settings.
 */
enum class AiVendorBrand(
    val displayName: String,
    val accentHex: Long,
) {
    DEEPSEEK("DeepSeek", 0xFF4D6BFE),
    GEMINI("Google Gemini", 0xFF4285F4),
    OPENAI("OpenAI", 0xFF10A37F),
    CLAUDE("Claude", 0xFFD97757),
    QWEN("阿里云百炼 / Qwen", 0xFF615CED),
    VOLCENGINE("火山方舟 / 豆包", 0xFF3370FF),
    MOONSHOT("月之暗面 / Kimi", 0xFF1A1D24),
    ZHIPU("智谱 GLM", 0xFF3859FF),
    GROK("xAI Grok", 0xFF1F2329),
    META("Meta Llama", 0xFF0668E1),
    MISTRAL("Mistral AI", 0xFFF97316),
    MINIMAX("MiniMax", 0xFFE11D48),
    HUNYUAN("腾讯混元", 0xFF0052D9),
    SPARK("讯飞星火", 0xFF0077FF),
    SILICONFLOW("硅基流动", 0xFF6D28D9),
    OPENROUTER("OpenRouter", 0xFF6366F1),
    GENERIC("AI 模型", 0xFF5C6BC0);
}

/**
 * Automatically identifies the AI vendor brand from Model ID (highest priority so multi-model
 * relays/aggregators show the actual model's icon), then API Base URL, then Provider preset ID.
 */
fun detectAiVendorBrand(
    model: String,
    baseUrl: String,
    providerId: String = "",
): AiVendorBrand {
    val m = model.trim().lowercase()
    val u = baseUrl.trim().lowercase()
    val p = providerId.trim().lowercase()

    // 1. Model-ID first detection (accurate even behind OpenRouter / OneAPI / Volcengine / DashScope)
    when {
        m.contains("deepseek") -> return AiVendorBrand.DEEPSEEK
        m.contains("gemini") || m.contains("gemma") -> return AiVendorBrand.GEMINI
        m.contains("claude") -> return AiVendorBrand.CLAUDE
        m.contains("gpt") || m.contains("codex") || m.contains("chatgpt") ||
            Regex("(^|/)o[134](-|\\b)").containsMatchIn(m) -> return AiVendorBrand.OPENAI
        m.contains("qwen") || m.contains("qwq") || m.contains("qvq") -> return AiVendorBrand.QWEN
        m.contains("doubao") || m.contains("skylark") || m.contains("seed-thinking") -> return AiVendorBrand.VOLCENGINE
        m.contains("kimi") || m.contains("moonshot") -> return AiVendorBrand.MOONSHOT
        m.contains("glm") || m.contains("chatglm") -> return AiVendorBrand.ZHIPU
        m.contains("grok") -> return AiVendorBrand.GROK
        m.contains("llama") -> return AiVendorBrand.META
        m.contains("mistral") || m.contains("mixtral") || m.contains("codestral") || m.contains("pixtral") -> return AiVendorBrand.MISTRAL
        m.contains("minimax") || m.contains("abab") -> return AiVendorBrand.MINIMAX
        m.contains("hunyuan") -> return AiVendorBrand.HUNYUAN
        m.contains("spark") -> return AiVendorBrand.SPARK
    }

    // 2. Endpoint Base URL domain detection
    when {
        u.contains("deepseek.com") -> return AiVendorBrand.DEEPSEEK
        u.contains("generativelanguage.googleapis.com") || u.contains("aiplatform.googleapis.com") -> return AiVendorBrand.GEMINI
        u.contains("openai.com") || u.contains("openai.azure.com") -> return AiVendorBrand.OPENAI
        u.contains("anthropic.com") -> return AiVendorBrand.CLAUDE
        u.contains("dashscope") || u.contains("aliyuncs.com") -> return AiVendorBrand.QWEN
        u.contains("volces.com") || u.contains("volcengine") -> return AiVendorBrand.VOLCENGINE
        u.contains("moonshot.cn") || u.contains("kimi.com") -> return AiVendorBrand.MOONSHOT
        u.contains("bigmodel.cn") || u.contains("zhipuai") -> return AiVendorBrand.ZHIPU
        u.contains("x.ai") -> return AiVendorBrand.GROK
        u.contains("mistral.ai") -> return AiVendorBrand.MISTRAL
        u.contains("minimax") || u.contains("minimaxi") -> return AiVendorBrand.MINIMAX
        u.contains("hunyuan") -> return AiVendorBrand.HUNYUAN
        u.contains("xf-yun.com") || u.contains("spark-api") -> return AiVendorBrand.SPARK
        u.contains("siliconflow") -> return AiVendorBrand.SILICONFLOW
        u.contains("openrouter.ai") -> return AiVendorBrand.OPENROUTER
    }

    // 3. Preset provider ID fallback
    return when (p) {
        "deepseek" -> AiVendorBrand.DEEPSEEK
        "gemini", "google" -> AiVendorBrand.GEMINI
        "openai" -> AiVendorBrand.OPENAI
        "claude", "anthropic" -> AiVendorBrand.CLAUDE
        "dashscope", "qwen", "alibaba" -> AiVendorBrand.QWEN
        "volcengine", "doubao" -> AiVendorBrand.VOLCENGINE
        "kimi", "moonshot" -> AiVendorBrand.MOONSHOT
        "zhipu", "glm" -> AiVendorBrand.ZHIPU
        "grok", "xai" -> AiVendorBrand.GROK
        "meta", "llama" -> AiVendorBrand.META
        "mistral" -> AiVendorBrand.MISTRAL
        "minimax" -> AiVendorBrand.MINIMAX
        "hunyuan" -> AiVendorBrand.HUNYUAN
        "spark" -> AiVendorBrand.SPARK
        "siliconflow" -> AiVendorBrand.SILICONFLOW
        "openrouter" -> AiVendorBrand.OPENROUTER
        else -> AiVendorBrand.GENERIC
    }
}

@DrawableRes
private fun vendorDrawableRes(brand: AiVendorBrand, isDark: Boolean): Int? = when (brand) {
    AiVendorBrand.DEEPSEEK -> R.drawable.ic_vendor_deepseek
    AiVendorBrand.GEMINI -> R.drawable.ic_vendor_gemini
    AiVendorBrand.OPENAI -> R.drawable.ic_vendor_openai
    AiVendorBrand.CLAUDE -> R.drawable.ic_vendor_claude
    AiVendorBrand.QWEN -> R.drawable.ic_vendor_qwen
    AiVendorBrand.VOLCENGINE -> R.drawable.ic_vendor_volcengine
    AiVendorBrand.MOONSHOT -> if (isDark) R.drawable.ic_vendor_moonshot_dark else R.drawable.ic_vendor_moonshot
    AiVendorBrand.ZHIPU -> R.drawable.ic_vendor_zhipu
    AiVendorBrand.GROK -> R.drawable.ic_vendor_grok
    AiVendorBrand.META -> R.drawable.ic_vendor_meta
    AiVendorBrand.MISTRAL -> R.drawable.ic_vendor_mistral
    AiVendorBrand.MINIMAX -> R.drawable.ic_vendor_minimax
    AiVendorBrand.HUNYUAN -> R.drawable.ic_vendor_hunyuan
    AiVendorBrand.SPARK -> R.drawable.ic_vendor_spark
    AiVendorBrand.SILICONFLOW -> R.drawable.ic_vendor_siliconflow
    AiVendorBrand.OPENROUTER -> R.drawable.ic_vendor_openrouter
    AiVendorBrand.GENERIC -> null
}

private fun isMonochromeBrand(brand: AiVendorBrand): Boolean =
    brand == AiVendorBrand.OPENAI || brand == AiVendorBrand.GROK || brand == AiVendorBrand.OPENROUTER

@Composable
fun AiVendorIcon(
    model: String,
    baseUrl: String,
    providerId: String = "",
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    showSoftContainer: Boolean = false,
) {
    val brand = detectAiVendorBrand(model = model, baseUrl = baseUrl, providerId = providerId)
    AiVendorBrandIcon(
        brand = brand,
        modifier = modifier,
        size = size,
        showSoftContainer = showSoftContainer,
    )
}

@Composable
fun AiVendorBrandIcon(
    brand: AiVendorBrand,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    showSoftContainer: Boolean = false,
) {
    val tokens = LocalRainTokens.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val accent = Color(brand.accentHex)
    val drawableRes = vendorDrawableRes(brand = brand, isDark = tokens.isDark)
    val containerBg = if (showSoftContainer) {
        if (isMonochromeBrand(brand) || brand == AiVendorBrand.MOONSHOT) {
            tokens.subtleSurface
        } else {
            accent.copy(alpha = if (tokens.isDark) 0.18f else 0.11f)
        }
    } else {
        Color.Transparent
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showSoftContainer) {
                    Modifier
                        .clip(CircleShape)
                        .background(containerBg)
                        .padding(size * 0.17f)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = brand.displayName,
                contentScale = ContentScale.Fit,
                colorFilter = if (isMonochromeBrand(brand)) ColorFilter.tint(onSurface) else null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = brand.displayName,
                tint = primary,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
