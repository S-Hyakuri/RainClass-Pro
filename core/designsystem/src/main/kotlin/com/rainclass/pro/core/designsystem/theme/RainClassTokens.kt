package com.rainclass.pro.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rainclass.pro.core.model.AppVisualStyle

enum class RainDensityTier {
    COMPACT,
    STANDARD,
    COMFORTABLE,
}

enum class RainBackdropStyle {
    SOLID,
    AURORA_MESH,
    WARM_PAPER_WASH,
    OBSIDIAN_TOP_GLOW,
}

enum class RainSurfaceTreatment {
    TONAL,
    FLAT_HAIRLINE,
    FROSTED_GLASS,
    PAPER_SHEET,
    TACTILE_BENTO,
}

enum class RainListPresentation {
    TONAL_GROUPED,
    HAIRLINE_GROUPED,
    GLASS_PANELS,
    EDITORIAL_RULES,
    TACTILE_CARDS,
}

enum class RainNavChromeStyle {
    FLOATING_CAPSULE,
    FLUSH_HAIRLINE,
    FLOATING_GLASS_DOCK,
    ARCHIVAL_BOOKMARK,
    TACTILE_KEYCAP_BAR,
}

enum class RainSectionHeaderStyle {
    CLEAN_BOLD,
    PRECISION_TRACKED,
    LUMINOUS_CLEAN,
    EDITORIAL_RULED,
    BENTO_ACCENT,
}

@Immutable
data class RainSpacingTokens(
    val screenHorizontal: Dp = 16.dp,
    val sectionGap: Dp = 16.dp,
    val itemGap: Dp = 10.dp,
    val cardPadding: Dp = 16.dp,
    val compactCardPadding: Dp = 13.dp,
    val listRowHorizontal: Dp = 14.dp,
    val listRowVertical: Dp = 12.dp,
)

@Immutable
data class RainDensityTokens(
    val tier: RainDensityTier = RainDensityTier.STANDARD,
    val courseAvatarSize: Dp = 42.dp,
    val feedAvatarSize: Dp = 32.dp,
    val navBarHeight: Dp = 64.dp,
    val segmentedHeight: Dp = 38.dp,
    val actionIconVisualSize: Dp = 38.dp,
    val bottomDockClearance: Dp = 112.dp,
)

@Immutable
data class RainElevationTokens(
    val card: Dp = 0.dp,
    val cardElevated: Dp = 2.dp,
    val floatingBar: Dp = 5.dp,
    val sheet: Dp = 6.dp,
    val segmentedThumb: Dp = 1.dp,
)

@Immutable
data class RainBorderTokens(
    val cardWidth: Dp = 0.dp,
    val subtleWidth: Dp = 0.75.dp,
    val dividerThickness: Dp = 0.75.dp,
    val cardColor: Color = Color.Transparent,
    val subtleColor: Color = Color.Transparent,
    val dividerColor: Color = Color.Transparent,
    val pillWidth: Dp = 0.dp,
    val pillColor: Color = Color.Transparent,
    val useTopRimHighlight: Boolean = false,
)

@Immutable
data class RainMaterialTokens(
    val backdropStyle: RainBackdropStyle = RainBackdropStyle.SOLID,
    val surfaceTreatment: RainSurfaceTreatment = RainSurfaceTreatment.TONAL,
    val glassSheenTop: Color = Color.Transparent,
    val glassSheenBottom: Color = Color.Transparent,
    val glassRimHighlight: Color = Color.Transparent,
    val auraGlowPrimary: Color = Color.Transparent,
    val auraGlowSecondary: Color = Color.Transparent,
    val auraGlowTertiary: Color = Color.Transparent,
    val tactileLipColor: Color = Color.Transparent,
    val tactileLipDepth: Dp = 0.dp,
    val isLowPowerFallback: Boolean = false,
)

@Immutable
data class RainMotionTokens(
    val springDamping: Float = 0.86f,
    val springStiffness: Float = 360f,
    val pressDamping: Float = 0.76f,
    val pressStiffness: Float = 680f,
    val pressedScale: Float = 0.97f,
    val navStretchAmplitude: Float = 0.12f,
    val tabTransitionMs: Int = 240,
    val useBouncySprings: Boolean = true,
)

@Immutable
data class RainIconTokens(
    val navIconSize: Dp = 22.dp,
    val actionIconSize: Dp = 19.dp,
    val inlineIconSize: Dp = 15.dp,
    val badgeContainerRadius: Dp = 12.dp,
    val iconContainerAlpha: Float = 0.65f,
)

@Immutable
data class RainComponentStyleTokens(
    val listPresentation: RainListPresentation = RainListPresentation.TONAL_GROUPED,
    val navChrome: RainNavChromeStyle = RainNavChromeStyle.FLOATING_CAPSULE,
    val sectionHeaderStyle: RainSectionHeaderStyle = RainSectionHeaderStyle.CLEAN_BOLD,
    val maxCardRadiusCap: Dp = 28.dp,
    val buttonRadius: Dp = 999.dp,
    val buttonUseTactileLip: Boolean = false,
    val buttonUseBorder: Boolean = false,
    val chipRadius: Dp = 999.dp,
    val chipShowBorder: Boolean = false,
    val inputRadius: Dp = 16.dp,
    val sheetRadius: Dp = 24.dp,
    val dialogRadius: Dp = 22.dp,
    val optionBadgeRadius: Dp = 999.dp,
    val segmentedIndicatorRadius: Dp = 999.dp,
)

@Immutable
data class RainHapticTokens(
    val enabled: Boolean = true,
    val tactileConfirm: Boolean = false,
)

/**
 * Unified 12-dimension semantic visual design token contract shared by all screens and components.
 *
 * Existing properties are preserved for full backward compatibility while structured token groups
 * (`spacing`, `density`, `elevation`, `border`, `material`, `motion`, `icon`, `components`, `haptics`)
 * empower each registered theme to express a distinct visual architecture without `when (style)`
 * branching inside feature screens.
 */
@Immutable
data class RainClassTokens(
    val style: AppVisualStyle,
    val isDark: Boolean,
    val themeId: String = style.id,
    // Geometry (Shape)
    val heroCardRadius: Dp,
    val cardRadius: Dp,
    val controlRadius: Dp,
    val pillRadius: Dp,
    val borderWidth: Dp,
    // Legacy convenience traits (aligned with structured tokens below)
    val usesHairlineBorder: Boolean,
    val usesGlassSurface: Boolean,
    val usesTactileShadow: Boolean,
    val floatingNavBar: Boolean,
    // Surfaces & semantic colors
    val cardSurface: Color,
    val subtleSurface: Color,
    val cardBorder: Color,
    val navContainer: Color,
    val liveContainer: Color,
    val liveContent: Color,
    val warningContainer: Color,
    val warningContent: Color,
    val successContainer: Color,
    val successContent: Color,
    val aiContainer: Color,
    val aiContent: Color,
    // High-contrast solid status fills (guaranteed >= 4.5:1 in both Light & Dark)
    val warningSolid: Color = warningContent,
    val onWarningSolid: Color = Color.White,
    val successSolid: Color = successContent,
    val onSuccessSolid: Color = Color.White,
    // Theme-native code block & diagram canvas palette (eliminates blue-grey leakage on Paper/Linear)
    val codeSurface: Color = subtleSurface,
    val codeHeaderSurface: Color = cardSurface,
    val codeBorder: Color = cardBorder,
    val diagramCanvas: Color = subtleSurface,
    val diagramDotColor: Color = cardBorder,
    // Material accents (preserved for compatibility)
    val glassSheenTop: Color = Color.Transparent,
    val glassSheenBottom: Color = Color.Transparent,
    val auraGlowPrimary: Color = Color.Transparent,
    val auraGlowSecondary: Color = Color.Transparent,
    val auraGlowTertiary: Color = Color.Transparent,
    val tactileLipColor: Color = Color.Transparent,
    val tactileLipDepth: Dp = 0.dp,
    val navIndicatorRadius: Dp = 26.dp,
    // Full 12-dimension semantic groups
    val spacing: RainSpacingTokens = RainSpacingTokens(),
    val density: RainDensityTokens = RainDensityTokens(),
    val elevation: RainElevationTokens = RainElevationTokens(),
    val border: RainBorderTokens = RainBorderTokens(),
    val material: RainMaterialTokens = RainMaterialTokens(),
    val motion: RainMotionTokens = RainMotionTokens(),
    val icon: RainIconTokens = RainIconTokens(),
    val components: RainComponentStyleTokens = RainComponentStyleTokens(),
    val haptics: RainHapticTokens = RainHapticTokens(),
)

fun resolveRainClassTokens(
    style: AppVisualStyle,
    colorScheme: ColorScheme,
    isDark: Boolean,
    lowPowerMode: Boolean = false,
): RainClassTokens = RainThemeRegistry.resolve(style.id).tokens(
    colorScheme = colorScheme,
    isDark = isDark,
    lowPowerMode = lowPowerMode,
)

val LocalRainTokens = staticCompositionLocalOf<RainClassTokens> {
    error("RainClassTokens not provided. Wrap your UI in RainClassTheme.")
}
