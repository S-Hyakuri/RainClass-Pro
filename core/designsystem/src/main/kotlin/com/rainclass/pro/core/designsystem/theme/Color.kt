package com.rainclass.pro.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.rainclass.pro.core.model.AppVisualStyle

// =========================================================================
// A. Curated Material 3 Expressive: Ocean Indigo
// =========================================================================
val OceanPrimaryLight = Color(0xFF2555D4)
val OceanOnPrimaryLight = Color(0xFFFFFFFF)
val OceanPrimaryContainerLight = Color(0xFFDCE6FF)
val OceanOnPrimaryContainerLight = Color(0xFF001849)

val OceanSecondaryLight = Color(0xFF0D9488)
val OceanOnSecondaryLight = Color(0xFFFFFFFF)
val OceanSecondaryContainerLight = Color(0xFFCCFBF1)
val OceanOnSecondaryContainerLight = Color(0xFF042F2E)

val OceanTertiaryLight = Color(0xFF6D4AFF)
val OceanOnTertiaryLight = Color(0xFFFFFFFF)
val OceanTertiaryContainerLight = Color(0xFFECE6FF)
val OceanOnTertiaryContainerLight = Color(0xFF21005D)

val OceanBackgroundLight = Color(0xFFF4F6FD)
val OceanSurfaceLight = Color(0xFFF4F6FD)
val OceanSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val OceanSurfaceContainerLowLight = Color(0xFFF8FAFF)
val OceanSurfaceContainerLight = Color(0xFFEEF2FC)
val OceanSurfaceContainerHighLight = Color(0xFFE5EBFA)
val OceanSurfaceContainerHighestLight = Color(0xFFDCE4F7)
val OceanOnSurfaceLight = Color(0xFF141B2D)
val OceanOnSurfaceVariantLight = Color(0xFF535E78)
val OceanOutlineLight = Color(0xFF7B86A2)
val OceanOutlineVariantLight = Color(0xFFD5DDF0)

val OceanPrimaryDark = Color(0xFFA8C2FF)
val OceanOnPrimaryDark = Color(0xFF062466)
val OceanPrimaryContainerDark = Color(0xFF1E3775)
val OceanOnPrimaryContainerDark = Color(0xFFDCE6FF)

val OceanSecondaryDark = Color(0xFF5EEAD4)
val OceanOnSecondaryDark = Color(0xFF003731)
val OceanSecondaryContainerDark = Color(0xFF104F47)
val OceanOnSecondaryContainerDark = Color(0xFFCCFBF1)

val OceanTertiaryDark = Color(0xFFCBB8FF)
val OceanOnTertiaryDark = Color(0xFF340097)
val OceanTertiaryContainerDark = Color(0xFF4B28B5)
val OceanOnTertiaryContainerDark = Color(0xFFECE6FF)

val OceanBackgroundDark = Color(0xFF10131C)
val OceanSurfaceDark = Color(0xFF10131C)
val OceanSurfaceContainerLowestDark = Color(0xFF0B0E15)
val OceanSurfaceContainerLowDark = Color(0xFF151A26)
val OceanSurfaceContainerDark = Color(0xFF1A202E)
val OceanSurfaceContainerHighDark = Color(0xFF22293B)
val OceanSurfaceContainerHighestDark = Color(0xFF2B344A)
val OceanOnSurfaceDark = Color(0xFFE6EAF5)
val OceanOnSurfaceVariantDark = Color(0xFF9BA6C2)
val OceanOutlineDark = Color(0xFF6B7794)
val OceanOutlineVariantDark = Color(0xFF2F3952)

val RainLightColorScheme = lightColorScheme(
    primary = OceanPrimaryLight,
    onPrimary = OceanOnPrimaryLight,
    primaryContainer = OceanPrimaryContainerLight,
    onPrimaryContainer = OceanOnPrimaryContainerLight,
    secondary = OceanSecondaryLight,
    onSecondary = OceanOnSecondaryLight,
    secondaryContainer = OceanSecondaryContainerLight,
    onSecondaryContainer = OceanOnSecondaryContainerLight,
    tertiary = OceanTertiaryLight,
    onTertiary = OceanOnTertiaryLight,
    tertiaryContainer = OceanTertiaryContainerLight,
    onTertiaryContainer = OceanOnTertiaryContainerLight,
    background = OceanBackgroundLight,
    onBackground = OceanOnSurfaceLight,
    surface = OceanSurfaceLight,
    onSurface = OceanOnSurfaceLight,
    surfaceVariant = OceanSurfaceContainerHighLight,
    onSurfaceVariant = OceanOnSurfaceVariantLight,
    surfaceContainerLowest = OceanSurfaceContainerLowestLight,
    surfaceContainerLow = OceanSurfaceContainerLowLight,
    surfaceContainer = OceanSurfaceContainerLight,
    surfaceContainerHigh = OceanSurfaceContainerHighLight,
    surfaceContainerHighest = OceanSurfaceContainerHighestLight,
    outline = OceanOutlineLight,
    outlineVariant = OceanOutlineVariantLight,
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

val RainDarkColorScheme = darkColorScheme(
    primary = OceanPrimaryDark,
    onPrimary = OceanOnPrimaryDark,
    primaryContainer = OceanPrimaryContainerDark,
    onPrimaryContainer = OceanOnPrimaryContainerDark,
    secondary = OceanSecondaryDark,
    onSecondary = OceanOnSecondaryDark,
    secondaryContainer = OceanSecondaryContainerDark,
    onSecondaryContainer = OceanOnSecondaryContainerDark,
    tertiary = OceanTertiaryDark,
    onTertiary = OceanOnTertiaryDark,
    tertiaryContainer = OceanTertiaryContainerDark,
    onTertiaryContainer = OceanOnTertiaryContainerDark,
    background = OceanBackgroundDark,
    onBackground = OceanOnSurfaceDark,
    surface = OceanSurfaceDark,
    onSurface = OceanOnSurfaceDark,
    surfaceVariant = OceanSurfaceContainerHighDark,
    onSurfaceVariant = OceanOnSurfaceVariantDark,
    surfaceContainerLowest = OceanSurfaceContainerLowestDark,
    surfaceContainerLow = OceanSurfaceContainerLowDark,
    surfaceContainer = OceanSurfaceContainerDark,
    surfaceContainerHigh = OceanSurfaceContainerHighDark,
    surfaceContainerHighest = OceanSurfaceContainerHighestDark,
    outline = OceanOutlineDark,
    outlineVariant = OceanOutlineVariantDark,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

// =========================================================================
// B. HyperMinimal Linear: Obsidian & Pure Graphite Precision
// =========================================================================
val LinearLightColorScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEEF2FF),
    onPrimaryContainer = Color(0xFF28208C),
    secondary = Color(0xFF18181B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECECEF),
    onSecondaryContainer = Color(0xFF18181B),
    tertiary = Color(0xFF0F766E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF134E4A),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF111114),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFF4F4F5),
    onSurfaceVariant = Color(0xFF52525B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCFCFD),
    surfaceContainer = Color(0xFFF4F4F6),
    surfaceContainerHigh = Color(0xFFECECEF),
    surfaceContainerHighest = Color(0xFFE4E4E8),
    outline = Color(0xFFA1A1AA),
    outlineVariant = Color(0xFFE4E4E8),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

val LinearDarkColorScheme = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF111033),
    primaryContainer = Color(0xFF1E1B4B),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFE4E4E7),
    onSecondary = Color(0xFF111115),
    secondaryContainer = Color(0xFF23232B),
    onSecondaryContainer = Color(0xFFF4F4F5),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF042F22),
    tertiaryContainer = Color(0xFF0D2D23),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF09090B),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF18181E),
    onSurfaceVariant = Color(0xFF9E9EA9),
    surfaceContainerLowest = Color(0xFF0D0D10),
    surfaceContainerLow = Color(0xFF111115),
    surfaceContainer = Color(0xFF141419),
    surfaceContainerHigh = Color(0xFF1C1C23),
    surfaceContainerHighest = Color(0xFF25252E),
    outline = Color(0xFF52525B),
    outlineVariant = Color(0xFF262630),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF4C1115),
    onErrorContainer = Color(0xFFFECACA),
)

// =========================================================================
// C. Frosted Glass Aura: Arctic Mist & Deep Space Aurora
// =========================================================================
val AuraLightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E8FF),
    onPrimaryContainer = Color(0xFF0B2B72),
    secondary = Color(0xFF0891B2),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF083344),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF3B0764),
    background = Color(0xFFEAF3FF),
    onBackground = Color(0xFF0E172A),
    surface = Color(0xFFEAF3FF),
    onSurface = Color(0xFF0E172A),
    surfaceVariant = Color(0xFFDCE9FE),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F9FF),
    surfaceContainer = Color(0xFFE7F0FF),
    surfaceContainerHigh = Color(0xFFDCE8FE),
    surfaceContainerHighest = Color(0xFFD0DFFA),
    outline = Color(0xFF7C92B8),
    outlineVariant = Color(0xFFCBDDF7),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

val AuraDarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF061E46),
    primaryContainer = Color(0xFF1A3568),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF052E38),
    secondaryContainer = Color(0xFF0F3B4A),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = Color(0xFFC084FC),
    onTertiary = Color(0xFF2E0B57),
    tertiaryContainer = Color(0xFF3B1E66),
    onTertiaryContainer = Color(0xFFF3E8FF),
    background = Color(0xFF070B18),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF070B18),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF18233C),
    onSurfaceVariant = Color(0xFF9DB0CE),
    surfaceContainerLowest = Color(0xFF0A1021),
    surfaceContainerLow = Color(0xFF0F172B),
    surfaceContainer = Color(0xFF141E36),
    surfaceContainerHigh = Color(0xFF1C2947),
    surfaceContainerHighest = Color(0xFF26365A),
    outline = Color(0xFF64789C),
    outlineVariant = Color(0xFF283758),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5B1620),
    onErrorContainer = Color(0xFFFEE2E2),
)

// =========================================================================
// D. Paper Academic: Warm Archival Ivory & Candlelight Folio
// =========================================================================
val PaperLightColorScheme = lightColorScheme(
    primary = Color(0xFF1E5B4C),
    onPrimary = Color(0xFFFFFDF8),
    primaryContainer = Color(0xFFDCEEE7),
    onPrimaryContainer = Color(0xFF0D3329),
    secondary = Color(0xFF7B6244),
    onSecondary = Color(0xFFFFFDF8),
    secondaryContainer = Color(0xFFEFE6D8),
    onSecondaryContainer = Color(0xFF382A19),
    tertiary = Color(0xFFB54B24),
    onTertiary = Color(0xFFFFFDF8),
    tertiaryContainer = Color(0xFFFCE8DE),
    onTertiaryContainer = Color(0xFF5A1F0A),
    background = Color(0xFFF7F3EA),
    onBackground = Color(0xFF1F1D19),
    surface = Color(0xFFF7F3EA),
    onSurface = Color(0xFF1F1D19),
    surfaceVariant = Color(0xFFEAE2D4),
    onSurfaceVariant = Color(0xFF5E574B),
    surfaceContainerLowest = Color(0xFFFFFDF8),
    surfaceContainerLow = Color(0xFFFAF6EE),
    surfaceContainer = Color(0xFFF2ECE0),
    surfaceContainerHigh = Color(0xFFE9E1D2),
    surfaceContainerHighest = Color(0xFFDFD5C3),
    outline = Color(0xFF8C8272),
    outlineVariant = Color(0xFFDFD5C5),
    error = Color(0xFFB42318),
    onError = Color(0xFFFFFDF8),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF55160C),
)

val PaperDarkColorScheme = darkColorScheme(
    primary = Color(0xFF62C3A5),
    onPrimary = Color(0xFF092A20),
    primaryContainer = Color(0xFF183A30),
    onPrimaryContainer = Color(0xFFD1F4E8),
    secondary = Color(0xFFD2B894),
    onSecondary = Color(0xFF332615),
    secondaryContainer = Color(0xFF362D23),
    onSecondaryContainer = Color(0xFFF1E5D4),
    tertiary = Color(0xFFEC936B),
    onTertiary = Color(0xFF471B09),
    tertiaryContainer = Color(0xFF442417),
    onTertiaryContainer = Color(0xFFFDE4D8),
    background = Color(0xFF161411),
    onBackground = Color(0xFFEDE6DA),
    surface = Color(0xFF161411),
    onSurface = Color(0xFFEDE6DA),
    surfaceVariant = Color(0xFF2B2620),
    onSurfaceVariant = Color(0xFFA99F90),
    surfaceContainerLowest = Color(0xFF110F0D),
    surfaceContainerLow = Color(0xFF1B1815),
    surfaceContainer = Color(0xFF211E19),
    surfaceContainerHigh = Color(0xFF2A2520),
    surfaceContainerHighest = Color(0xFF342E28),
    outline = Color(0xFF756C60),
    outlineVariant = Color(0xFF38312A),
    error = Color(0xFFF99086),
    onError = Color(0xFF4E110B),
    errorContainer = Color(0xFF5B1B15),
    onErrorContainer = Color(0xFFFEE4E2),
)

// =========================================================================
// E. Neo-Tactile Bento: Crisp Pebble Blocks & Vibrant Status Accents
// =========================================================================
val BentoLightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF102A6B),
    secondary = Color(0xFFB45309),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF5C2F03),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF351378),
    background = Color(0xFFEBF0F7),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFEBF0F7),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE0E7F2),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FD),
    surfaceContainer = Color(0xFFE5ECF6),
    surfaceContainerHigh = Color(0xFFDCE5F2),
    surfaceContainerHighest = Color(0xFFD0DCEC),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFCAD5E4),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

val BentoDarkColorScheme = darkColorScheme(
    primary = Color(0xFF4F8BFF),
    onPrimary = Color(0xFF041A46),
    primaryContainer = Color(0xFF193264),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF3A2500),
    secondaryContainer = Color(0xFF3E2D09),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFFA78BFA),
    onTertiary = Color(0xFF260F61),
    tertiaryContainer = Color(0xFF352072),
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = Color(0xFF0E1117),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0E1117),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF222937),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF12161E),
    surfaceContainerLow = Color(0xFF161B25),
    surfaceContainer = Color(0xFF1B212D),
    surfaceContainerHigh = Color(0xFF232B3A),
    surfaceContainerHighest = Color(0xFF2D3648),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF2E384B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5A161D),
    onErrorContainer = Color(0xFFFEE2E2),
)

/**
 * Resolves the curated static [ColorScheme] for any of the 5 visual styles in Light or Dark mode.
 * Dynamic wallpaper theming is layered on top for [AppVisualStyle.MATERIAL_3_EXPRESSIVE] inside
 * [RainClassTheme] on Android 12+.
 */
fun resolveStaticColorScheme(style: AppVisualStyle, isDark: Boolean): ColorScheme =
    RainThemeRegistry.resolve(style.id).colorScheme(isDark)

/**
 * Preview swatches for the Settings Theme Gallery delegated to each theme's own definition.
 */
fun previewSwatchesFor(style: AppVisualStyle, isDark: Boolean): List<Color> =
    RainThemeRegistry.resolve(style.id).previewSwatches(isDark)
