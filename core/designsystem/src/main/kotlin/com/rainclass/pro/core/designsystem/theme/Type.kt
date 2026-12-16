package com.rainclass.pro.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rainclass.pro.core.model.AppVisualStyle

/**
 * Curated CJK-friendly baseline typography (Material 3 Expressive):
 * - Balanced weights (SemiBold/Bold titles rather than heavy ExtraBold everywhere)
 * - Comfortable 1.45x–1.55x line-height for Chinese prose readability
 * - Neutral tracking on CJK body/labels so ideographs never crowd
 */
val RainTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.5.sp,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.05.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.15.sp,
    ),
)

/**
 * Compact precision typography for HyperMinimal Linear:
 * tighter hierarchy, tabular numerals (`tnum`), crisp micro-labels, zero wasted vertical space.
 */
val LinearTypography = RainTypography.copy(
    headlineMedium = RainTypography.headlineMedium.copy(
        fontSize = 22.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.35).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = RainTypography.headlineSmall.copy(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = RainTypography.titleLarge.copy(
        fontSize = 16.5.sp,
        lineHeight = 22.5.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = RainTypography.titleMedium.copy(
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.05).sp,
        fontFeatureSettings = "tnum",
    ),
    titleSmall = RainTypography.titleSmall.copy(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyLarge = RainTypography.bodyLarge.copy(
        fontSize = 14.5.sp,
        lineHeight = 21.5.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyMedium = RainTypography.bodyMedium.copy(
        fontSize = 13.5.sp,
        lineHeight = 19.5.sp,
        fontFeatureSettings = "tnum",
    ),
    bodySmall = RainTypography.bodySmall.copy(
        fontSize = 12.sp,
        lineHeight = 17.5.sp,
        fontFeatureSettings = "tnum",
    ),
    labelLarge = RainTypography.labelLarge.copy(
        fontSize = 13.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = RainTypography.labelMedium.copy(
        fontSize = 11.5.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = RainTypography.labelSmall.copy(
        fontSize = 10.5.sp,
        letterSpacing = 0.25.sp,
        fontFeatureSettings = "tnum",
    ),
)

/**
 * Airy, luminous typography for Frosted Glass Aura:
 * clean geometric sans-serif with slightly elevated legibility over translucent surfaces.
 */
val AuraTypography = RainTypography.copy(
    headlineMedium = RainTypography.headlineMedium.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 25.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.15).sp,
    ),
    headlineSmall = RainTypography.headlineSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 29.sp,
    ),
    bodyLarge = RainTypography.bodyLarge.copy(
        lineHeight = 24.sp,
    ),
    bodyMedium = RainTypography.bodyMedium.copy(
        lineHeight = 21.5.sp,
    ),
)

/**
 * Editorial academic typography for Paper Academic:
 * - Refined Serif reserved strictly for display & major section headlines (`headlineMedium`, `headlineSmall`, `titleLarge`)
 * - Crisp Sans-Serif with generous 1.55x line height for Chinese body prose, card items, and metadata
 *   so long-form Chinese reading and math/code notes remain effortless and fatigue-free.
 */
val PaperAcademicTypography = RainTypography.copy(
    headlineMedium = RainTypography.headlineMedium.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.1).sp,
    ),
    headlineSmall = RainTypography.headlineSmall.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.5.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.sp,
    ),
    titleLarge = RainTypography.titleLarge.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.5.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = RainTypography.titleMedium.copy(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = RainTypography.titleSmall.copy(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = RainTypography.bodyLarge.copy(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.5.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = RainTypography.bodyMedium.copy(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.5.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = RainTypography.bodySmall.copy(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 19.5.sp,
        letterSpacing = 0.15.sp,
    ),
)

/**
 * Confident tactile typography for Neo-Tactile Bento:
 * punchy geometric headings and clear action labels paired with clean CJK body legibility.
 */
val BentoTypography = RainTypography.copy(
    headlineMedium = RainTypography.headlineMedium.copy(
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.35).sp,
    ),
    headlineSmall = RainTypography.headlineSmall.copy(
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = RainTypography.titleLarge.copy(
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = RainTypography.titleMedium.copy(
        fontWeight = FontWeight.Bold,
    ),
    titleSmall = RainTypography.titleSmall.copy(
        fontWeight = FontWeight.Bold,
    ),
    labelLarge = RainTypography.labelLarge.copy(
        fontWeight = FontWeight.Bold,
    ),
)

fun resolveRainTypography(style: AppVisualStyle): Typography =
    RainThemeRegistry.resolve(style.id).typography()

val TabularMonoTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
)

/**
 * Proportional sans-serif tabular numerals (`font-variant-numeric: tabular-nums`) without
 * forcing Monospace spacing onto CJK punctuation or overriding label font weights.
 */
val TabularNumericTextStyle = TextStyle(
    fontFeatureSettings = "tnum",
)
