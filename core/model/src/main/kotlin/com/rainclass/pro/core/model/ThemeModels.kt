package com.rainclass.pro.core.model

/**
 * Capability flags declared by each registered visual theme so Settings and Theme Engine
 * adapt automatically without hardcoding theme-specific branches in feature screens.
 */
data class ThemeCapabilities(
    val supportsDynamicColor: Boolean = false,
    val supportsTranslucentMaterial: Boolean = false,
    val supportsTactileDepth: Boolean = false,
)

/**
 * Self-contained metadata descriptor for any registered visual theme (built-in or future extension).
 */
data class ThemeDescriptor(
    val id: String,
    val displayName: String,
    val tagline: String,
    val description: String,
    val capabilities: ThemeCapabilities = ThemeCapabilities(),
    val isAvailableNow: Boolean = true,
)

/**
 * Built-in visual styles for RainClass Pro.
 *
 * Each entry owns a stable string [id] persisted across app upgrades so adding, removing,
 * or reordering themes in the theme registry never invalidates existing user selections.
 */
enum class AppVisualStyle(
    val id: String,
    val code: String,
    val displayName: String,
    val tag: String,
    val description: String,
    val isAvailableNow: Boolean,
    val supportsDynamicColor: Boolean = false,
) {
    MATERIAL_3_EXPRESSIVE(
        id = "m3_expressive",
        code = "A",
        displayName = "Material 3 Expressive",
        tag = "原生灵动 · 动态取色",
        description = "Google 原生表现力风格，支持动态取色、柔和色调层级与自然物理弹簧动效。",
        isAvailableNow = true,
        supportsDynamicColor = true,
    ),
    HYPER_MINIMAL_LINEAR(
        id = "hyper_minimal_linear",
        code = "B",
        displayName = "HyperMinimal Linear",
        tag = "极简高密 · 发丝描边",
        description = "极简高密度生产力风格，强调精确排版、细线描边、小圆角与高效信息浏览。",
        isAvailableNow = true,
    ),
    FROSTED_GLASS_AURA(
        id = "frosted_glass_aura",
        code = "C",
        displayName = "Frosted Glass Aura",
        tag = "液态玻璃 · 极光氛围",
        description = "液态玻璃与极光氛围风格，强调透明材质层次、高光描边与低负载自动降级保护。",
        isAvailableNow = true,
    ),
    PAPER_ACADEMIC(
        id = "paper_academic",
        code = "D",
        displayName = "Paper Academic",
        tag = "温润纸感 · 学术阅读",
        description = "温润护眼学术纸感风格，暖色纸底与舒适行距排版，兼顾衬线气质与中文正文可读性。",
        isAvailableNow = true,
    ),
    NEO_TACTILE_BENTO(
        id = "neo_tactile_bento",
        code = "E",
        displayName = "Neo-Tactile Bento",
        tag = "立体积木 · 实体触感",
        description = "模块化积木与实体触感风格，突出清晰卡片组织、立体边缘与自然按压下沉反馈。",
        isAvailableNow = true,
    );

    fun toDescriptor(): ThemeDescriptor = ThemeDescriptor(
        id = id,
        displayName = displayName,
        tagline = tag,
        description = description,
        capabilities = ThemeCapabilities(
            supportsDynamicColor = supportsDynamicColor,
            supportsTranslucentMaterial = this == FROSTED_GLASS_AURA,
            supportsTactileDepth = this == NEO_TACTILE_BENTO,
        ),
        isAvailableNow = isAvailableNow,
    )

    companion object {
        val DEFAULT: AppVisualStyle = MATERIAL_3_EXPRESSIVE

        fun fromIdOrNull(rawId: String?): AppVisualStyle? {
            val clean = rawId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return entries.firstOrNull { it.id.equals(clean, ignoreCase = true) }
        }

        fun fromIdOrDefault(rawId: String?): AppVisualStyle = fromIdOrNull(rawId) ?: DEFAULT
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

data class ThemePreferences(
    val style: AppVisualStyle = AppVisualStyle.DEFAULT,
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val customThemeId: String? = null,
) {
    /**
     * Stable string theme identifier resolved by the design system registry.
     * Supports both built-in [AppVisualStyle] entries and future externally registered themes.
     */
    val effectiveThemeId: String
        get() = customThemeId?.trim()?.takeIf { it.isNotEmpty() } ?: style.id

    fun selectTheme(themeId: String): ThemePreferences {
        val clean = themeId.trim()
        val builtIn = AppVisualStyle.fromIdOrNull(clean)
        return when {
            builtIn != null -> copy(style = builtIn, customThemeId = null)
            clean.isNotEmpty() -> copy(style = AppVisualStyle.DEFAULT, customThemeId = clean)
            else -> copy(style = AppVisualStyle.DEFAULT, customThemeId = null)
        }
    }
}
