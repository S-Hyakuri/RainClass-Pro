package com.rainclass.pro.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rainclass.pro.core.model.AppVisualStyle
import com.rainclass.pro.core.model.ThemeDescriptor

/**
 * Self-contained visual theme contract.
 *
 * Adding a new future theme requires only implementing [RainThemeDefinition] and registering it
 * via [RainThemeRegistry.register] — no modifications to business screens or Settings are needed.
 */
interface RainThemeDefinition {
    val descriptor: ThemeDescriptor
    val builtInStyleFallback: AppVisualStyle
        get() = AppVisualStyle.fromIdOrDefault(descriptor.id)

    fun colorScheme(isDark: Boolean): ColorScheme
    fun typography(): Typography
    fun tokens(colorScheme: ColorScheme, isDark: Boolean, lowPowerMode: Boolean = false): RainClassTokens
    fun previewSwatches(isDark: Boolean): List<Color>
}

val LocalRainThemeDefinition = staticCompositionLocalOf<RainThemeDefinition> {
    Material3ExpressiveThemeDefinition
}

/**
 * Central extensible registry for RainClass Pro visual themes.
 *
 * Themes are keyed by stable string [ThemeDescriptor.id]. Removing, adding, or reordering themes
 * never breaks persisted user preferences: unknown IDs safely fall back to [defaultTheme].
 */
object RainThemeRegistry {

    private val lock = Any()
    private val definitions = LinkedHashMap<String, RainThemeDefinition>()

    val defaultTheme: RainThemeDefinition = Material3ExpressiveThemeDefinition

    init {
        registerBuiltIns()
    }

    private fun registerBuiltIns() {
        listOf(
            Material3ExpressiveThemeDefinition,
            HyperMinimalLinearThemeDefinition,
            FrostedGlassAuraThemeDefinition,
            PaperAcademicThemeDefinition,
            NeoTactileBentoThemeDefinition,
        ).forEach { def ->
            definitions[def.descriptor.id] = def
        }
    }

    fun register(definition: RainThemeDefinition) {
        synchronized(lock) {
            definitions[definition.descriptor.id] = definition
        }
    }

    fun unregister(themeId: String): Boolean = synchronized(lock) {
        if (themeId == defaultTheme.descriptor.id) return false
        definitions.remove(themeId) != null
    }

    fun allThemes(): List<RainThemeDefinition> = synchronized(lock) {
        definitions.values.filter { it.descriptor.isAvailableNow }.toList()
    }

    fun findOrNull(themeId: String?): RainThemeDefinition? {
        val clean = themeId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return synchronized(lock) {
            definitions[clean]
                ?: definitions.values.firstOrNull { it.descriptor.id.equals(clean, ignoreCase = true) }
        }
    }

    fun resolve(themeId: String?): RainThemeDefinition {
        val candidate = findOrNull(themeId)
        return if (candidate != null && candidate.descriptor.isAvailableNow) candidate else defaultTheme
    }
}

// =========================================================================
// A. Material 3 Expressive — Tonal Hierarchy, Dynamic Color & Organic Spring
// =========================================================================
object Material3ExpressiveThemeDefinition : RainThemeDefinition {
    override val descriptor: ThemeDescriptor = AppVisualStyle.MATERIAL_3_EXPRESSIVE.toDescriptor()

    override fun colorScheme(isDark: Boolean): ColorScheme =
        if (isDark) RainDarkColorScheme else RainLightColorScheme

    override fun typography(): Typography = RainTypography

    override fun previewSwatches(isDark: Boolean): List<Color> = if (isDark) {
        listOf(Color(0xFF10131C), Color(0xFF1A202E), Color(0xFF1E3775), Color(0xFFA8C2FF), Color(0xFF5EEAD4))
    } else {
        listOf(Color(0xFFF4F6FD), Color(0xFFFFFFFF), Color(0xFFDCE6FF), Color(0xFF2555D4), Color(0xFF0D9488))
    }

    override fun tokens(
        colorScheme: ColorScheme,
        isDark: Boolean,
        lowPowerMode: Boolean,
    ): RainClassTokens {
        val cardSurface = if (isDark) colorScheme.surfaceContainer else colorScheme.surfaceContainerLowest
        val subtleBorder = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.42f)
        return RainClassTokens(
            style = AppVisualStyle.MATERIAL_3_EXPRESSIVE,
            isDark = isDark,
            themeId = descriptor.id,
            heroCardRadius = 26.dp,
            cardRadius = 20.dp,
            controlRadius = 14.dp,
            pillRadius = 999.dp,
            borderWidth = 0.dp,
            usesHairlineBorder = false,
            usesGlassSurface = false,
            usesTactileShadow = false,
            floatingNavBar = true,
            cardSurface = cardSurface,
            subtleSurface = colorScheme.surfaceContainerHigh,
            cardBorder = Color.Transparent,
            navContainer = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLowest,
            liveContainer = colorScheme.primaryContainer,
            liveContent = colorScheme.onPrimaryContainer,
            warningContainer = if (isDark) Color(0xFF3E2D0F) else Color(0xFFFEF3C7),
            warningContent = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
            successContainer = if (isDark) Color(0xFF10382B) else Color(0xFFDCFCE7),
            successContent = if (isDark) Color(0xFF6EE7B7) else Color(0xFF15803D),
            aiContainer = colorScheme.tertiaryContainer,
            aiContent = colorScheme.onTertiaryContainer,
            warningSolid = if (isDark) Color(0xFFF59E0B) else Color(0xFFB45309),
            onWarningSolid = if (isDark) Color(0xFF1C1304) else Color(0xFFFFFFFF),
            successSolid = if (isDark) Color(0xFF34D399) else Color(0xFF15803D),
            onSuccessSolid = if (isDark) Color(0xFF042619) else Color(0xFFFFFFFF),
            codeSurface = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surfaceContainerLow,
            codeHeaderSurface = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainer,
            codeBorder = subtleBorder,
            diagramCanvas = if (isDark) colorScheme.surfaceContainerLowest else colorScheme.surfaceContainerLowest,
            diagramDotColor = colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.12f else 0.11f),
            navIndicatorRadius = 24.dp,
            spacing = RainSpacingTokens(
                screenHorizontal = 16.dp,
                sectionGap = 16.dp,
                itemGap = 10.dp,
                cardPadding = 16.dp,
                compactCardPadding = 14.dp,
                listRowHorizontal = 14.dp,
                listRowVertical = 12.dp,
            ),
            density = RainDensityTokens(
                tier = RainDensityTier.STANDARD,
                courseAvatarSize = 42.dp,
                feedAvatarSize = 32.dp,
                navBarHeight = 64.dp,
                segmentedHeight = 38.dp,
                actionIconVisualSize = 40.dp,
                bottomDockClearance = 112.dp,
            ),
            // Lighter shadows than legacy 10dp/14dp; rely on Material 3 tonal surface steps
            elevation = RainElevationTokens(
                card = 0.dp,
                cardElevated = if (isDark) 2.dp else 3.dp,
                floatingBar = if (isDark) 4.dp else 6.dp,
                sheet = 6.dp,
                segmentedThumb = 1.5.dp,
            ),
            border = RainBorderTokens(
                cardWidth = 0.dp,
                subtleWidth = 0.75.dp,
                dividerThickness = 0.75.dp,
                cardColor = Color.Transparent,
                subtleColor = subtleBorder,
                dividerColor = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.34f else 0.48f),
                pillWidth = 0.dp,
                pillColor = Color.Transparent,
            ),
            material = RainMaterialTokens(
                backdropStyle = RainBackdropStyle.SOLID,
                surfaceTreatment = RainSurfaceTreatment.TONAL,
            ),
            motion = RainMotionTokens(
                springDamping = 0.84f,
                springStiffness = 350f,
                pressDamping = 0.72f,
                pressStiffness = 680f,
                pressedScale = 0.968f,
                navStretchAmplitude = 0.13f,
                tabTransitionMs = 250,
                useBouncySprings = true,
            ),
            icon = RainIconTokens(
                navIconSize = 22.dp,
                actionIconSize = 19.dp,
                inlineIconSize = 15.dp,
                badgeContainerRadius = 14.dp,
                iconContainerAlpha = 0.72f,
            ),
            components = RainComponentStyleTokens(
                listPresentation = RainListPresentation.TONAL_GROUPED,
                navChrome = RainNavChromeStyle.FLOATING_CAPSULE,
                sectionHeaderStyle = RainSectionHeaderStyle.CLEAN_BOLD,
                maxCardRadiusCap = 28.dp,
                buttonRadius = 999.dp,
                chipRadius = 999.dp,
                inputRadius = 20.dp,
                sheetRadius = 28.dp,
                dialogRadius = 24.dp,
                optionBadgeRadius = 999.dp,
                segmentedIndicatorRadius = 999.dp,
            ),
            haptics = RainHapticTokens(enabled = true, tactileConfirm = false),
        )
    }
}

// =========================================================================
// B. HyperMinimal Linear — High-Density Precision, 1px Hairline & Zero Bounce
// =========================================================================
object HyperMinimalLinearThemeDefinition : RainThemeDefinition {
    override val descriptor: ThemeDescriptor = AppVisualStyle.HYPER_MINIMAL_LINEAR.toDescriptor()

    override fun colorScheme(isDark: Boolean): ColorScheme =
        if (isDark) LinearDarkColorScheme else LinearLightColorScheme

    override fun typography(): Typography = LinearTypography

    override fun previewSwatches(isDark: Boolean): List<Color> = if (isDark) {
        listOf(Color(0xFF09090B), Color(0xFF111115), Color(0xFF1C1C23), Color(0xFFFAFAFA), Color(0xFF818CF8))
    } else {
        listOf(Color(0xFFFAFAFA), Color(0xFFFFFFFF), Color(0xFFF4F4F6), Color(0xFF111114), Color(0xFF4F46E5))
    }

    override fun tokens(
        colorScheme: ColorScheme,
        isDark: Boolean,
        lowPowerMode: Boolean,
    ): RainClassTokens {
        val cardBorder = if (isDark) Color(0xFF272733) else Color(0xFFE2E2E7)
        val divider = if (isDark) Color(0xFF1F1F29) else Color(0xFFECECF0)
        return RainClassTokens(
            style = AppVisualStyle.HYPER_MINIMAL_LINEAR,
            isDark = isDark,
            themeId = descriptor.id,
            heroCardRadius = 10.dp,
            cardRadius = 8.dp,
            controlRadius = 6.dp,
            pillRadius = 6.dp,
            borderWidth = 1.dp,
            usesHairlineBorder = true,
            usesGlassSurface = false,
            usesTactileShadow = false,
            floatingNavBar = false,
            cardSurface = if (isDark) Color(0xFF111115) else Color(0xFFFFFFFF),
            subtleSurface = if (isDark) Color(0xFF191920) else Color(0xFFF3F3F6),
            cardBorder = cardBorder,
            navContainer = if (isDark) Color(0xFF0C0C10) else Color(0xFFFFFFFF),
            liveContainer = if (isDark) Color(0xFF1E1B4B) else Color(0xFFEEF2FF),
            liveContent = if (isDark) Color(0xFFC7D2FE) else Color(0xFF3730A3),
            warningContainer = if (isDark) Color(0xFF271E0B) else Color(0xFFFFFBEB),
            warningContent = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
            successContainer = if (isDark) Color(0xFF09241B) else Color(0xFFECFDF5),
            successContent = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
            aiContainer = if (isDark) Color(0xFF1D1B38) else Color(0xFFEEF2FF),
            aiContent = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA),
            warningSolid = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
            onWarningSolid = if (isDark) Color(0xFF1A1203) else Color(0xFFFFFFFF),
            successSolid = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
            onSuccessSolid = if (isDark) Color(0xFF042218) else Color(0xFFFFFFFF),
            codeSurface = if (isDark) Color(0xFF111115) else Color(0xFFF4F4F6),
            codeHeaderSurface = if (isDark) Color(0xFF191920) else Color(0xFFECECEF),
            codeBorder = cardBorder,
            diagramCanvas = if (isDark) Color(0xFF0D0D11) else Color(0xFFF8F8FA),
            diagramDotColor = if (isDark) Color(0x1EE4E4E7) else Color(0x1C18181B),
            navIndicatorRadius = 7.dp,
            spacing = RainSpacingTokens(
                screenHorizontal = 14.dp,
                sectionGap = 12.dp,
                itemGap = 8.dp,
                cardPadding = 12.dp,
                compactCardPadding = 10.dp,
                listRowHorizontal = 12.dp,
                listRowVertical = 9.dp,
            ),
            density = RainDensityTokens(
                tier = RainDensityTier.COMPACT,
                courseAvatarSize = 36.dp,
                feedAvatarSize = 28.dp,
                navBarHeight = 56.dp,
                segmentedHeight = 34.dp,
                actionIconVisualSize = 36.dp,
                bottomDockClearance = 82.dp,
            ),
            elevation = RainElevationTokens(
                card = 0.dp,
                cardElevated = 0.dp,
                floatingBar = 0.dp,
                sheet = 2.dp,
                segmentedThumb = 0.dp,
            ),
            border = RainBorderTokens(
                cardWidth = 1.dp,
                subtleWidth = 1.dp,
                dividerThickness = 0.75.dp,
                cardColor = cardBorder,
                subtleColor = cardBorder,
                dividerColor = divider,
                pillWidth = 0.75.dp,
                pillColor = cardBorder,
            ),
            material = RainMaterialTokens(
                backdropStyle = if (isDark && !lowPowerMode) RainBackdropStyle.OBSIDIAN_TOP_GLOW else RainBackdropStyle.SOLID,
                surfaceTreatment = RainSurfaceTreatment.FLAT_HAIRLINE,
                auraGlowPrimary = if (isDark) Color(0x16818CF8) else Color.Transparent,
                isLowPowerFallback = lowPowerMode,
            ),
            // Crisp, zero-bounce productivity motion
            motion = RainMotionTokens(
                springDamping = 0.98f,
                springStiffness = 620f,
                pressDamping = 0.96f,
                pressStiffness = 920f,
                pressedScale = 0.985f,
                navStretchAmplitude = 0.02f,
                tabTransitionMs = 180,
                useBouncySprings = false,
            ),
            icon = RainIconTokens(
                navIconSize = 20.dp,
                actionIconSize = 18.dp,
                inlineIconSize = 14.dp,
                badgeContainerRadius = 7.dp,
                iconContainerAlpha = 0.45f,
            ),
            components = RainComponentStyleTokens(
                listPresentation = RainListPresentation.HAIRLINE_GROUPED,
                navChrome = RainNavChromeStyle.FLUSH_HAIRLINE,
                sectionHeaderStyle = RainSectionHeaderStyle.PRECISION_TRACKED,
                maxCardRadiusCap = 12.dp,
                buttonRadius = 7.dp,
                buttonUseBorder = true,
                chipRadius = 6.dp,
                chipShowBorder = true,
                inputRadius = 8.dp,
                sheetRadius = 14.dp,
                dialogRadius = 12.dp,
                optionBadgeRadius = 5.dp,
                segmentedIndicatorRadius = 5.dp,
            ),
            haptics = RainHapticTokens(enabled = true, tactileConfirm = false),
        )
    }
}

// =========================================================================
// C. Frosted Glass Aura — Luminous Translucent Layers & Low-Power Fallback
// =========================================================================
object FrostedGlassAuraThemeDefinition : RainThemeDefinition {
    override val descriptor: ThemeDescriptor = AppVisualStyle.FROSTED_GLASS_AURA.toDescriptor()

    override fun colorScheme(isDark: Boolean): ColorScheme =
        if (isDark) AuraDarkColorScheme else AuraLightColorScheme

    override fun typography(): Typography = AuraTypography

    override fun previewSwatches(isDark: Boolean): List<Color> = if (isDark) {
        listOf(Color(0xFF070B18), Color(0xFF141E36), Color(0xFF1A3568), Color(0xFF60A5FA), Color(0xFFC084FC))
    } else {
        listOf(Color(0xFFEAF3FF), Color(0xFFFFFFFF), Color(0xFFD8E8FF), Color(0xFF2563EB), Color(0xFF7C3AED))
    }

    override fun tokens(
        colorScheme: ColorScheme,
        isDark: Boolean,
        lowPowerMode: Boolean,
    ): RainClassTokens {
        // Low-power / low-RAM graceful degradation: opaque frosted-tint surfaces + zero aurora mesh overdraw
        val useGlass = !lowPowerMode
        val cardSurface = when {
            lowPowerMode && isDark -> Color(0xFF121C33)
            lowPowerMode && !isDark -> Color(0xFFF6FAFF)
            isDark -> Color(0xC2131E38)
            else -> Color(0xD9FFFFFF)
        }
        val navSurface = when {
            lowPowerMode && isDark -> Color(0xFF0F182D)
            lowPowerMode && !isDark -> Color(0xFFF4F8FF)
            isDark -> Color(0xE0101A30)
            else -> Color(0xEBFFFFFF)
        }
        val rimBorder = if (isDark) Color(0x479CC8FF) else Color(0xF0FFFFFF)
        val sheenTop = if (!useGlass) Color.Transparent else if (isDark) Color(0x26FFFFFF) else Color(0x7AFFFFFF)
        val sheenBottom = if (!useGlass) Color.Transparent else if (isDark) Color(0x06FFFFFF) else Color(0x12FFFFFF)
        val glowPrimary = if (isDark) Color(0x473B82F6) else Color(0x4560A5FA)
        val glowSecondary = if (isDark) Color(0x3DA855F7) else Color(0x38A78BFA)
        val glowTertiary = if (isDark) Color(0x3306B6D4) else Color(0x3038BDF8)

        return RainClassTokens(
            style = AppVisualStyle.FROSTED_GLASS_AURA,
            isDark = isDark,
            themeId = descriptor.id,
            heroCardRadius = 24.dp,
            cardRadius = 20.dp,
            controlRadius = 14.dp,
            pillRadius = 999.dp,
            borderWidth = 1.dp,
            usesHairlineBorder = true,
            usesGlassSurface = useGlass,
            usesTactileShadow = false,
            floatingNavBar = true,
            cardSurface = cardSurface,
            subtleSurface = if (lowPowerMode) {
                if (isDark) Color(0xFF1A2745) else Color(0xFFE7F0FF)
            } else {
                if (isDark) Color(0xCC192746) else Color(0xD6EFF6FF)
            },
            cardBorder = rimBorder,
            navContainer = navSurface,
            liveContainer = colorScheme.primaryContainer,
            liveContent = colorScheme.onPrimaryContainer,
            warningContainer = if (isDark) Color(0x47F59E0B) else Color(0xE8FEF3C7),
            warningContent = if (isDark) Color(0xFFFDE68A) else Color(0xFF9A3412),
            successContainer = if (isDark) Color(0x4234D399) else Color(0xE8DCFCE7),
            successContent = if (isDark) Color(0xFF6EE7B7) else Color(0xFF166534),
            aiContainer = colorScheme.tertiaryContainer,
            aiContent = colorScheme.onTertiaryContainer,
            warningSolid = if (isDark) Color(0xFFFBBF24) else Color(0xFFC2410C),
            onWarningSolid = if (isDark) Color(0xFF181103) else Color(0xFFFFFFFF),
            successSolid = if (isDark) Color(0xFF34D399) else Color(0xFF15803D),
            onSuccessSolid = if (isDark) Color(0xFF032318) else Color(0xFFFFFFFF),
            codeSurface = if (isDark) Color(0xFF0F182D) else Color(0xFFF3F8FF),
            codeHeaderSurface = if (isDark) Color(0xFF162442) else Color(0xFFE4EFFD),
            codeBorder = if (isDark) Color(0x409CC8FF) else Color(0xFFCBDDF7),
            diagramCanvas = if (isDark) Color(0xFF0B1224) else Color(0xFFF7FAFF),
            diagramDotColor = if (isDark) Color(0x1E9CC8FF) else Color(0x1C2563EB),
            glassSheenTop = sheenTop,
            glassSheenBottom = sheenBottom,
            auraGlowPrimary = glowPrimary,
            auraGlowSecondary = glowSecondary,
            auraGlowTertiary = glowTertiary,
            navIndicatorRadius = 24.dp,
            spacing = RainSpacingTokens(
                screenHorizontal = 16.dp,
                sectionGap = 16.dp,
                itemGap = 11.dp,
                cardPadding = 16.dp,
                compactCardPadding = 14.dp,
                listRowHorizontal = 14.dp,
                listRowVertical = 12.dp,
            ),
            density = RainDensityTokens(
                tier = RainDensityTier.STANDARD,
                courseAvatarSize = 42.dp,
                feedAvatarSize = 32.dp,
                navBarHeight = 64.dp,
                segmentedHeight = 38.dp,
                actionIconVisualSize = 40.dp,
                bottomDockClearance = 112.dp,
            ),
            elevation = RainElevationTokens(
                card = 0.dp,
                cardElevated = 0.dp,
                floatingBar = 0.dp,
                sheet = 0.dp,
                segmentedThumb = 0.dp,
            ),
            border = RainBorderTokens(
                cardWidth = 1.dp,
                subtleWidth = 0.85.dp,
                dividerThickness = 0.75.dp,
                cardColor = rimBorder,
                subtleColor = if (isDark) Color(0x2E9CC8FF) else Color(0xB5FFFFFF),
                dividerColor = if (isDark) Color(0x269CC8FF) else Color(0x88BFD8FF),
                pillWidth = 0.85.dp,
                pillColor = if (isDark) Color(0x339CC8FF) else Color(0xCCFFFFFF),
                useTopRimHighlight = useGlass,
            ),
            material = RainMaterialTokens(
                backdropStyle = if (useGlass) RainBackdropStyle.AURORA_MESH else RainBackdropStyle.SOLID,
                surfaceTreatment = if (useGlass) RainSurfaceTreatment.FROSTED_GLASS else RainSurfaceTreatment.TONAL,
                glassSheenTop = sheenTop,
                glassSheenBottom = sheenBottom,
                glassRimHighlight = if (isDark) Color(0x40FFFFFF) else Color(0xE0FFFFFF),
                auraGlowPrimary = glowPrimary,
                auraGlowSecondary = glowSecondary,
                auraGlowTertiary = glowTertiary,
                isLowPowerFallback = lowPowerMode,
            ),
            motion = RainMotionTokens(
                springDamping = 0.90f,
                springStiffness = 320f,
                pressDamping = 0.80f,
                pressStiffness = 580f,
                pressedScale = 0.972f,
                navStretchAmplitude = 0.10f,
                tabTransitionMs = 260,
                useBouncySprings = true,
            ),
            icon = RainIconTokens(
                navIconSize = 22.dp,
                actionIconSize = 19.dp,
                inlineIconSize = 15.dp,
                badgeContainerRadius = 14.dp,
                iconContainerAlpha = 0.62f,
            ),
            components = RainComponentStyleTokens(
                listPresentation = RainListPresentation.GLASS_PANELS,
                navChrome = RainNavChromeStyle.FLOATING_GLASS_DOCK,
                sectionHeaderStyle = RainSectionHeaderStyle.LUMINOUS_CLEAN,
                maxCardRadiusCap = 26.dp,
                buttonRadius = 999.dp,
                chipRadius = 999.dp,
                chipShowBorder = true,
                inputRadius = 20.dp,
                sheetRadius = 26.dp,
                dialogRadius = 22.dp,
                optionBadgeRadius = 999.dp,
                segmentedIndicatorRadius = 999.dp,
            ),
            haptics = RainHapticTokens(enabled = true, tactileConfirm = false),
        )
    }
}

// =========================================================================
// D. Paper Academic — Warm Archival Paper, Editorial Rules & CJK Legibility
// =========================================================================
object PaperAcademicThemeDefinition : RainThemeDefinition {
    override val descriptor: ThemeDescriptor = AppVisualStyle.PAPER_ACADEMIC.toDescriptor()

    override fun colorScheme(isDark: Boolean): ColorScheme =
        if (isDark) PaperDarkColorScheme else PaperLightColorScheme

    override fun typography(): Typography = PaperAcademicTypography

    override fun previewSwatches(isDark: Boolean): List<Color> = if (isDark) {
        listOf(Color(0xFF161411), Color(0xFF211E19), Color(0xFF183A30), Color(0xFF62C3A5), Color(0xFFEC936B))
    } else {
        listOf(Color(0xFFF7F3EA), Color(0xFFFFFDF8), Color(0xFFDCEEE7), Color(0xFF1E5B4C), Color(0xFFB54B24))
    }

    override fun tokens(
        colorScheme: ColorScheme,
        isDark: Boolean,
        lowPowerMode: Boolean,
    ): RainClassTokens {
        val cardBorder = if (isDark) Color(0xFF38312A) else Color(0xFFE2D8C6)
        val divider = if (isDark) Color(0xFF2F2923) else Color(0xFFE8DFCE)
        val warmWash = if (isDark) Color(0x14C89B6C) else Color(0x1AE3CFAF)
        return RainClassTokens(
            style = AppVisualStyle.PAPER_ACADEMIC,
            isDark = isDark,
            themeId = descriptor.id,
            heroCardRadius = 14.dp,
            cardRadius = 12.dp,
            controlRadius = 9.dp,
            pillRadius = 8.dp,
            borderWidth = 1.dp,
            usesHairlineBorder = true,
            usesGlassSurface = false,
            usesTactileShadow = false,
            floatingNavBar = false,
            cardSurface = if (isDark) Color(0xFF211E19) else Color(0xFFFFFDF8),
            subtleSurface = if (isDark) Color(0xFF2A2520) else Color(0xFFF1EADE),
            cardBorder = cardBorder,
            navContainer = if (isDark) Color(0xFF1B1814) else Color(0xFFFFFDF8),
            liveContainer = if (isDark) Color(0xFF183A30) else Color(0xFFDCEEE7),
            liveContent = if (isDark) Color(0xFF62C3A5) else Color(0xFF1E5B4C),
            warningContainer = if (isDark) Color(0xFF3D2317) else Color(0xFFFCE8DE),
            warningContent = if (isDark) Color(0xFFEC936B) else Color(0xFF9E3D19),
            successContainer = if (isDark) Color(0xFF18342B) else Color(0xFFE1F1EA),
            successContent = if (isDark) Color(0xFF62C3A5) else Color(0xFF1A5D48),
            aiContainer = if (isDark) Color(0xFF2E241E) else Color(0xFFF5ECE0),
            aiContent = if (isDark) Color(0xFFEC936B) else Color(0xFF9B3B18),
            warningSolid = if (isDark) Color(0xFFEC936B) else Color(0xFFB54B24),
            onWarningSolid = if (isDark) Color(0xFF281006) else Color(0xFFFFFDF8),
            successSolid = if (isDark) Color(0xFF62C3A5) else Color(0xFF1A5D48),
            onSuccessSolid = if (isDark) Color(0xFF08221A) else Color(0xFFFFFDF8),
            codeSurface = if (isDark) Color(0xFF1D1915) else Color(0xFFEFE8DA),
            codeHeaderSurface = if (isDark) Color(0xFF27221C) else Color(0xFFE5DCC9),
            codeBorder = cardBorder,
            diagramCanvas = if (isDark) Color(0xFF191612) else Color(0xFFF5EFE3),
            diagramDotColor = if (isDark) Color(0x1FD2B894) else Color(0x1E7B6244),
            auraGlowPrimary = warmWash,
            navIndicatorRadius = 8.dp,
            spacing = RainSpacingTokens(
                screenHorizontal = 18.dp,
                sectionGap = 18.dp,
                itemGap = 11.dp,
                cardPadding = 16.dp,
                compactCardPadding = 14.dp,
                listRowHorizontal = 14.dp,
                listRowVertical = 13.dp,
            ),
            density = RainDensityTokens(
                tier = RainDensityTier.COMFORTABLE,
                courseAvatarSize = 40.dp,
                feedAvatarSize = 32.dp,
                navBarHeight = 60.dp,
                segmentedHeight = 38.dp,
                actionIconVisualSize = 40.dp,
                bottomDockClearance = 88.dp,
            ),
            elevation = RainElevationTokens(
                card = 0.dp,
                cardElevated = 1.dp,
                floatingBar = 0.dp,
                sheet = 3.dp,
                segmentedThumb = 0.5.dp,
            ),
            border = RainBorderTokens(
                cardWidth = 1.dp,
                subtleWidth = 0.85.dp,
                dividerThickness = 0.75.dp,
                cardColor = cardBorder,
                subtleColor = cardBorder,
                dividerColor = divider,
                pillWidth = 0.75.dp,
                pillColor = cardBorder,
            ),
            material = RainMaterialTokens(
                backdropStyle = if (!lowPowerMode) RainBackdropStyle.WARM_PAPER_WASH else RainBackdropStyle.SOLID,
                surfaceTreatment = RainSurfaceTreatment.PAPER_SHEET,
                auraGlowPrimary = warmWash,
                isLowPowerFallback = lowPowerMode,
            ),
            // Calm, unhurried reading motion
            motion = RainMotionTokens(
                springDamping = 0.94f,
                springStiffness = 380f,
                pressDamping = 0.90f,
                pressStiffness = 620f,
                pressedScale = 0.982f,
                navStretchAmplitude = 0.04f,
                tabTransitionMs = 240,
                useBouncySprings = false,
            ),
            icon = RainIconTokens(
                navIconSize = 21.dp,
                actionIconSize = 19.dp,
                inlineIconSize = 15.dp,
                badgeContainerRadius = 10.dp,
                iconContainerAlpha = 0.55f,
            ),
            components = RainComponentStyleTokens(
                listPresentation = RainListPresentation.EDITORIAL_RULES,
                navChrome = RainNavChromeStyle.ARCHIVAL_BOOKMARK,
                sectionHeaderStyle = RainSectionHeaderStyle.EDITORIAL_RULED,
                maxCardRadiusCap = 16.dp,
                buttonRadius = 10.dp,
                chipRadius = 8.dp,
                chipShowBorder = true,
                inputRadius = 10.dp,
                sheetRadius = 18.dp,
                dialogRadius = 16.dp,
                optionBadgeRadius = 8.dp,
                segmentedIndicatorRadius = 7.dp,
            ),
            haptics = RainHapticTokens(enabled = true, tactileConfirm = false),
        )
    }
}

// =========================================================================
// E. Neo-Tactile Bento — Modular Tactile Blocks, Status Accents & Physical Press
// =========================================================================
object NeoTactileBentoThemeDefinition : RainThemeDefinition {
    override val descriptor: ThemeDescriptor = AppVisualStyle.NEO_TACTILE_BENTO.toDescriptor()

    override fun colorScheme(isDark: Boolean): ColorScheme =
        if (isDark) BentoDarkColorScheme else BentoLightColorScheme

    override fun typography(): Typography = BentoTypography

    override fun previewSwatches(isDark: Boolean): List<Color> = if (isDark) {
        listOf(Color(0xFF0E1117), Color(0xFF1B212D), Color(0xFF193264), Color(0xFF4F8BFF), Color(0xFFFBBF24))
    } else {
        listOf(Color(0xFFEBF0F7), Color(0xFFFFFFFF), Color(0xFFDBEAFE), Color(0xFF2563EB), Color(0xFFB45309))
    }

    override fun tokens(
        colorScheme: ColorScheme,
        isDark: Boolean,
        lowPowerMode: Boolean,
    ): RainClassTokens {
        val cardBorder = if (isDark) Color(0xFF333F56) else Color(0xFFC7D3E4)
        val lipColor = if (isDark) Color(0xFF06080C) else Color(0xFFB4C4DA)
        val divider = if (isDark) Color(0xFF2A3447) else Color(0xFFD5DFEE)
        return RainClassTokens(
            style = AppVisualStyle.NEO_TACTILE_BENTO,
            isDark = isDark,
            themeId = descriptor.id,
            heroCardRadius = 22.dp,
            cardRadius = 18.dp,
            controlRadius = 13.dp,
            pillRadius = 12.dp,
            borderWidth = 1.4.dp,
            usesHairlineBorder = true,
            usesGlassSurface = false,
            usesTactileShadow = true,
            floatingNavBar = false,
            cardSurface = if (isDark) Color(0xFF1B212D) else Color(0xFFFFFFFF),
            subtleSurface = if (isDark) Color(0xFF242C3C) else Color(0xFFE3EBF6),
            cardBorder = cardBorder,
            navContainer = if (isDark) Color(0xFF161B25) else Color(0xFFFFFFFF),
            liveContainer = colorScheme.primary,
            liveContent = colorScheme.onPrimary,
            warningContainer = if (isDark) Color(0xFF3E2D09) else Color(0xFFFEF3C7),
            warningContent = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
            successContainer = if (isDark) Color(0xFF0E3522) else Color(0xFFDCFCE7),
            successContent = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
            aiContainer = colorScheme.tertiaryContainer,
            aiContent = colorScheme.onTertiaryContainer,
            warningSolid = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
            onWarningSolid = if (isDark) Color(0xFF1A1203) else Color(0xFFFFFFFF),
            successSolid = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
            onSuccessSolid = if (isDark) Color(0xFF052411) else Color(0xFFFFFFFF),
            codeSurface = if (isDark) Color(0xFF141923) else Color(0xFFF1F5FB),
            codeHeaderSurface = if (isDark) Color(0xFF1E2534) else Color(0xFFE3EBF6),
            codeBorder = cardBorder,
            diagramCanvas = if (isDark) Color(0xFF12161E) else Color(0xFFF8FAFE),
            diagramDotColor = if (isDark) Color(0x1E94A3B8) else Color(0x1C475569),
            tactileLipColor = lipColor,
            tactileLipDepth = 3.dp,
            navIndicatorRadius = 13.dp,
            spacing = RainSpacingTokens(
                screenHorizontal = 15.dp,
                sectionGap = 15.dp,
                itemGap = 10.dp,
                cardPadding = 15.dp,
                compactCardPadding = 13.dp,
                listRowHorizontal = 14.dp,
                listRowVertical = 12.dp,
            ),
            density = RainDensityTokens(
                tier = RainDensityTier.STANDARD,
                courseAvatarSize = 44.dp,
                feedAvatarSize = 34.dp,
                navBarHeight = 64.dp,
                segmentedHeight = 40.dp,
                actionIconVisualSize = 40.dp,
                bottomDockClearance = 92.dp,
            ),
            elevation = RainElevationTokens(
                card = 2.dp,
                cardElevated = 4.dp,
                floatingBar = 0.dp,
                sheet = 6.dp,
                segmentedThumb = 2.dp,
            ),
            border = RainBorderTokens(
                cardWidth = 1.4.dp,
                subtleWidth = 1.2.dp,
                dividerThickness = 1.dp,
                cardColor = cardBorder,
                subtleColor = cardBorder,
                dividerColor = divider,
                pillWidth = 1.dp,
                pillColor = cardBorder,
            ),
            material = RainMaterialTokens(
                backdropStyle = RainBackdropStyle.SOLID,
                surfaceTreatment = RainSurfaceTreatment.TACTILE_BENTO,
                tactileLipColor = lipColor,
                tactileLipDepth = 3.dp,
            ),
            motion = RainMotionTokens(
                springDamping = 0.72f,
                springStiffness = 680f,
                pressDamping = 0.68f,
                pressStiffness = 780f,
                pressedScale = 0.975f,
                navStretchAmplitude = 0.07f,
                tabTransitionMs = 220,
                useBouncySprings = true,
            ),
            icon = RainIconTokens(
                navIconSize = 22.dp,
                actionIconSize = 19.dp,
                inlineIconSize = 15.dp,
                badgeContainerRadius = 12.dp,
                iconContainerAlpha = 0.85f,
            ),
            components = RainComponentStyleTokens(
                listPresentation = RainListPresentation.TACTILE_CARDS,
                navChrome = RainNavChromeStyle.TACTILE_KEYCAP_BAR,
                sectionHeaderStyle = RainSectionHeaderStyle.BENTO_ACCENT,
                maxCardRadiusCap = 24.dp,
                buttonRadius = 13.dp,
                buttonUseTactileLip = true,
                buttonUseBorder = true,
                chipRadius = 11.dp,
                chipShowBorder = true,
                inputRadius = 14.dp,
                sheetRadius = 22.dp,
                dialogRadius = 20.dp,
                optionBadgeRadius = 10.dp,
                segmentedIndicatorRadius = 11.dp,
            ),
            haptics = RainHapticTokens(enabled = true, tactileConfirm = true),
        )
    }
}
