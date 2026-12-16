package com.rainclass.pro.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.CourseDisplayFormatter
import com.rainclass.pro.core.designsystem.foundation.DeckTitleFormatter
import com.rainclass.pro.core.designsystem.theme.RainBackdropStyle
import com.rainclass.pro.core.designsystem.theme.RainClassTokens
import com.rainclass.pro.core.designsystem.theme.RainDarkColorScheme
import com.rainclass.pro.core.designsystem.theme.RainDensityTier
import com.rainclass.pro.core.designsystem.theme.RainLightColorScheme
import com.rainclass.pro.core.designsystem.theme.RainListPresentation
import com.rainclass.pro.core.designsystem.theme.RainNavChromeStyle
import com.rainclass.pro.core.designsystem.theme.RainThemeDefinition
import com.rainclass.pro.core.designsystem.theme.RainThemeRegistry
import com.rainclass.pro.core.designsystem.theme.RainTypography
import com.rainclass.pro.core.designsystem.theme.previewSwatchesFor
import com.rainclass.pro.core.designsystem.theme.resolveRainClassTokens
import com.rainclass.pro.core.designsystem.theme.resolveRainTypography
import com.rainclass.pro.core.designsystem.theme.resolveStaticColorScheme
import com.rainclass.pro.core.model.AppVisualStyle
import com.rainclass.pro.core.model.ThemeCapabilities
import com.rainclass.pro.core.model.ThemeDescriptor
import com.rainclass.pro.core.model.ThemePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class RainClassTokensTest {

    @Test
    fun allFiveStylesAreUnlockedAndResolveDistinctPalettesAndTokens() {
        val lightBackgrounds = mutableSetOf<Color>()
        val darkBackgrounds = mutableSetOf<Color>()
        val listPresentations = mutableSetOf<RainListPresentation>()
        val navChromes = mutableSetOf<RainNavChromeStyle>()

        for (style in AppVisualStyle.entries) {
            assertTrue("All built-in visual styles unlocked: ${style.displayName}", style.isAvailableNow)

            val lightScheme = resolveStaticColorScheme(style, isDark = false)
            val darkScheme = resolveStaticColorScheme(style, isDark = true)
            assertNotEquals(lightScheme.background, darkScheme.background)
            lightBackgrounds += lightScheme.background
            darkBackgrounds += darkScheme.background

            val light = resolveRainClassTokens(style, lightScheme, isDark = false)
            val dark = resolveRainClassTokens(style, darkScheme, isDark = true)
            assertEquals(style, light.style)
            assertEquals(style, dark.style)
            assertFalse(light.isDark)
            assertTrue(dark.isDark)
            assertEquals(5, previewSwatchesFor(style, isDark = false).size)
            assertEquals(5, previewSwatchesFor(style, isDark = true).size)

            listPresentations += light.components.listPresentation
            navChromes += light.components.navChrome
        }

        // All 5 visual themes have distinct signature canvases, list architectures, and navigation chromes
        assertEquals(5, lightBackgrounds.size)
        assertEquals(5, darkBackgrounds.size)
        assertEquals(5, listPresentations.size)
        assertEquals(5, navChromes.size)
    }

    @Test
    fun eachVisualStylePreservesItsSignatureTraitsAndTypography() {
        val expressive = resolveRainClassTokens(AppVisualStyle.MATERIAL_3_EXPRESSIVE, RainLightColorScheme, isDark = false)
        assertTrue(expressive.floatingNavBar)
        assertFalse(expressive.usesHairlineBorder)
        assertFalse(expressive.usesGlassSurface)
        assertTrue(expressive.elevation.cardElevated <= 4.dp)

        val linear = resolveRainClassTokens(AppVisualStyle.HYPER_MINIMAL_LINEAR, resolveStaticColorScheme(AppVisualStyle.HYPER_MINIMAL_LINEAR, true), isDark = true)
        assertFalse(linear.floatingNavBar)
        assertTrue(linear.usesHairlineBorder)
        assertEquals(1.dp, linear.borderWidth)
        assertEquals(RainDensityTier.COMPACT, linear.density.tier)
        assertFalse(linear.motion.useBouncySprings)

        val auraScheme = resolveStaticColorScheme(AppVisualStyle.FROSTED_GLASS_AURA, true)
        val aura = resolveRainClassTokens(AppVisualStyle.FROSTED_GLASS_AURA, auraScheme, isDark = true)
        assertTrue(aura.floatingNavBar)
        assertTrue(aura.usesGlassSurface)
        assertNotEquals(Color.Transparent, aura.auraGlowPrimary)
        assertNotEquals(Color.Transparent, aura.glassSheenTop)
        assertEquals(RainBackdropStyle.AURORA_MESH, aura.material.backdropStyle)

        // Low-power fallback degrades glass surface safely to opaque solid with zero mesh overdraw
        val auraLowPower = resolveRainClassTokens(AppVisualStyle.FROSTED_GLASS_AURA, auraScheme, isDark = true, lowPowerMode = true)
        assertFalse(auraLowPower.usesGlassSurface)
        assertTrue(auraLowPower.material.isLowPowerFallback)
        assertEquals(RainBackdropStyle.SOLID, auraLowPower.material.backdropStyle)
        assertEquals(1f, auraLowPower.cardSurface.alpha, 0.001f)

        val paper = resolveRainClassTokens(AppVisualStyle.PAPER_ACADEMIC, resolveStaticColorScheme(AppVisualStyle.PAPER_ACADEMIC, false), isDark = false)
        assertTrue(paper.usesHairlineBorder)
        assertFalse(paper.floatingNavBar)
        val paperType = resolveRainTypography(AppVisualStyle.PAPER_ACADEMIC)
        assertEquals(FontFamily.Serif, paperType.headlineMedium.fontFamily)
        // Chinese body & item titles stay SansSerif for optimal CJK readability
        assertEquals(FontFamily.SansSerif, paperType.titleMedium.fontFamily)
        assertEquals(FontFamily.SansSerif, paperType.bodyLarge.fontFamily)

        val bento = resolveRainClassTokens(AppVisualStyle.NEO_TACTILE_BENTO, resolveStaticColorScheme(AppVisualStyle.NEO_TACTILE_BENTO, false), isDark = false)
        assertTrue(bento.usesTactileShadow)
        assertTrue(bento.tactileLipDepth > 0.dp)
        assertNotEquals(Color.Transparent, bento.tactileLipColor)
        assertTrue(bento.components.buttonUseTactileLip)
    }

    @Test
    fun clearBlueUsesOneActionColorAndFlatSurfacesInBothModes() {
        val theme = com.rainclass.pro.core.designsystem.theme.ClearBlueTheme
        for (dark in listOf(false, true)) {
            val colors = theme.colorScheme(dark)
            val tokens = theme.tokens(colors, dark, lowPowerMode = false)
            assertEquals(if (dark) Color(0xFF80BAFF) else Color(0xFF005EC4), colors.primary)
            assertEquals(if (dark) Color(0xFFFFAAA1) else Color(0xFFB52A27), colors.error)
            assertEquals(colors.primary, tokens.aiContent)
            assertEquals(colors.primaryContainer, tokens.aiContainer)
            assertEquals(colors.surface, tokens.cardSurface)
            assertEquals(0.dp, tokens.border.cardWidth)
            assertEquals(0.dp, tokens.border.subtleWidth)
            assertEquals(0.dp, tokens.elevation.floatingBar)
            assertEquals(18.dp, tokens.spacing.screenHorizontal)
            assertFalse(tokens.motion.useBouncySprings)
            assertTrue(contrastRatio(colors.primary, colors.background) >= 4.5f)
            assertTrue(contrastRatio(colors.onSurfaceVariant, colors.background) >= 4.5f)
            assertTrue(contrastRatio(colors.onError, colors.error) >= 4.5f)
        }
    }

    @Test
    fun allRegisteredThemesMeetWcagTextContrastInLightAndDark() {
        for (def in RainThemeRegistry.allThemes() + com.rainclass.pro.core.designsystem.theme.ClearBlueTheme) {
            for (dark in listOf(false, true)) {
                val scheme = def.colorScheme(dark)
                val tokens = def.tokens(scheme, dark, lowPowerMode = false)
                val effectiveCardBg = tokens.cardSurface.compositeOver(scheme.background)

                val bodyContrast = contrastRatio(scheme.onSurface, effectiveCardBg)
                val mutedContrast = contrastRatio(scheme.onSurfaceVariant, effectiveCardBg)
                val primaryBtnContrast = contrastRatio(scheme.onPrimary, scheme.primary)
                val warningContrast = contrastRatio(tokens.warningContent, tokens.warningContainer.compositeOver(effectiveCardBg))
                val successContrast = contrastRatio(tokens.successContent, tokens.successContainer.compositeOver(effectiveCardBg))
                val warningSolidContrast = contrastRatio(tokens.onWarningSolid, tokens.warningSolid)
                val successSolidContrast = contrastRatio(tokens.onSuccessSolid, tokens.successSolid)
                val aiContrast = contrastRatio(tokens.aiContent, tokens.aiContainer.compositeOver(effectiveCardBg))
                val codeContrast = contrastRatio(scheme.onSurface, tokens.codeSurface.compositeOver(effectiveCardBg))
                val subtleContrast = contrastRatio(scheme.onSurface, tokens.subtleSurface.compositeOver(effectiveCardBg))

                assertTrue(
                    "${def.descriptor.id} (dark=$dark) onSurface contrast too low: $bodyContrast",
                    bodyContrast >= 7.0f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) onSurfaceVariant contrast too low: $mutedContrast",
                    mutedContrast >= 4.5f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) primary button contrast too low: $primaryBtnContrast",
                    primaryBtnContrast >= 4.5f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) warning badge contrast too low: $warningContrast",
                    warningContrast >= 4.2f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) success badge contrast too low: $successContrast",
                    successContrast >= 4.2f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) warningSolid badge contrast too low: $warningSolidContrast",
                    warningSolidContrast >= 4.5f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) successSolid badge contrast too low: $successSolidContrast",
                    successSolidContrast >= 4.5f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) ai badge contrast too low: $aiContrast",
                    aiContrast >= 4.5f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) codeSurface contrast too low: $codeContrast",
                    codeContrast >= 7.0f,
                )
                assertTrue(
                    "${def.descriptor.id} (dark=$dark) subtleSurface contrast too low: $subtleContrast",
                    subtleContrast >= 4.5f,
                )
            }
        }
    }

    @Test
    fun themeRegistrySupportsFutureThemeRegistrationAndSafeUnknownFallback() {
        val customId = "test_nordic_ink"
        val customDef = object : RainThemeDefinition {
            override val descriptor = ThemeDescriptor(
                id = customId,
                displayName = "Nordic Ink",
                tagline = "北欧冷墨 · 清晰留白",
                description = "测试扩展主题注册与回退能力。",
                capabilities = ThemeCapabilities(supportsDynamicColor = false),
            )

            override fun colorScheme(isDark: Boolean): ColorScheme =
                if (isDark) RainDarkColorScheme else RainLightColorScheme

            override fun typography(): Typography = RainTypography

            override fun tokens(colorScheme: ColorScheme, isDark: Boolean, lowPowerMode: Boolean): RainClassTokens =
                RainThemeRegistry.defaultTheme.tokens(colorScheme, isDark, lowPowerMode).copy(themeId = customId)

            override fun previewSwatches(isDark: Boolean): List<Color> =
                listOf(Color.White, Color.LightGray, Color.Gray, Color.DarkGray, Color.Black)
        }

        try {
            RainThemeRegistry.register(customDef)
            assertEquals(customId, RainThemeRegistry.resolve(customId).descriptor.id)
            val prefs = ThemePreferences().selectTheme(customId)
            assertEquals(customId, prefs.effectiveThemeId)
            assertTrue(RainThemeRegistry.allThemes().any { it.descriptor.id == customId })
        } finally {
            assertTrue(RainThemeRegistry.unregister(customId))
        }

        // Removed or unknown theme IDs safely fall back to default theme without crashing
        assertEquals(RainThemeRegistry.defaultTheme.descriptor.id, RainThemeRegistry.resolve(customId).descriptor.id)
        assertEquals(RainThemeRegistry.defaultTheme.descriptor.id, RainThemeRegistry.resolve("removed_legacy_id").descriptor.id)
    }

    @Test
    fun courseDisplayFormatterSimplifiesSystemGeneratedNamesWhileKeepingDetails() {
        val messy = CourseDisplayFormatter.format(
            rawName = "[2025-2026-2] 大学物理(A)(上)-01020304-教学班01",
            rawClassName = "202520262-01020304-01",
            rawTermName = "",
            skuId = "sku_99",
        )
        assertEquals("大学物理(A)(上)", messy.displayTitle)
        assertTrue(messy.hasHiddenDetails)
        assertEquals("01020304", messy.courseCode)
        assertTrue(messy.secondaryMeta.contains("教学班01"))
        assertTrue(messy.secondaryMeta.contains("2025-2026-2"))

        val clean = CourseDisplayFormatter.format(
            rawName = "微积分 (A)",
            rawClassName = "2026春 1班",
            rawTermName = "2026春",
        )
        assertEquals("微积分 (A)", clean.displayTitle)
        assertEquals("1班 · 2026春", clean.secondaryMeta)
    }

    @Test
    fun deckTitleFormatterStripsSystemCodesAndRedundantCoursePrefix() {
        val formatted = DeckTitleFormatter.format(
            rawTitle = "[2025-2026-2] 微积分(A)-第3讲_拉格朗日中值定理.pptx",
            courseName = "[2025-2026-2] 微积分(A)-01020304",
        )
        assertEquals("第3讲 拉格朗日中值定理", formatted.displayTitle)
        assertTrue(formatted.hasTrimmedPrefix)
        assertEquals("[2025-2026-2] 微积分(A)-第3讲_拉格朗日中值定理.pptx", formatted.originalTitle)

        val dateStamped = DeckTitleFormatter.format(
            rawTitle = "20260312_01020304_第三章 矩阵分解.pdf",
            courseName = "线性代数",
        )
        assertEquals("第三章 矩阵分解", dateStamped.displayTitle)
    }

    @Test
    fun safeSurfaceShadowElevationPreventsTranslucentShadowCutoutArtifact() {
        // Translucent colors (such as Frosted Glass Aura or alpha-tinted selected cards) must never cast HWUI shadow
        assertEquals(0.dp, safeSurfaceShadowElevation(8.dp, Color(0xCCFFFFFF)))
        assertEquals(0.dp, safeSurfaceShadowElevation(2.dp, Color(0x5C2555D4)))
        assertEquals(0.dp, safeSurfaceShadowElevation(14.dp, Color(0xF7FFFFFF)))

        // Opaque colors preserve full native elevation shadows
        assertEquals(8.dp, safeSurfaceShadowElevation(8.dp, Color(0xFFFFFFFF)))
        assertEquals(14.dp, safeSurfaceShadowElevation(14.dp, Color(0xFF1A202E)))

        // All non-glass themes keep opaque cardSurface & navContainer so native shadows stay cutout-free
        for (style in AppVisualStyle.entries) {
            for (dark in listOf(false, true)) {
                val scheme = resolveStaticColorScheme(style, dark)
                val tokens = resolveRainClassTokens(style, scheme, dark)
                if (!tokens.usesGlassSurface) {
                    assertEquals("Opaque cardSurface expected for $style (dark=$dark)", 1f, tokens.cardSurface.alpha, 0.001f)
                    assertEquals("Opaque navContainer expected for $style (dark=$dark)", 1f, tokens.navContainer.alpha, 0.001f)
                } else {
                    assertEquals(0.dp, safeSurfaceShadowElevation(6.dp, tokens.cardSurface))
                    assertEquals(0.dp, safeSurfaceShadowElevation(14.dp, tokens.navContainer))
                }
            }
        }
    }

    private fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = fg.compositeOver(bg).luminance()
        val l2 = bg.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
