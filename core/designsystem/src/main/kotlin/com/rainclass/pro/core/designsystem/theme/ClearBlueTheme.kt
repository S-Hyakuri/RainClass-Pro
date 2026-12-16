package com.rainclass.pro.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainclass.pro.core.model.ThemeDescriptor

/**
 * Product appearance — Apple Scheme A ("清晰蓝").
 * Keep stored legacy theme IDs readable in preferences without applying legacy palettes.
 */
object ClearBlueTheme : RainThemeDefinition {
    override val descriptor = ThemeDescriptor(
        id = "clear_blue",
        displayName = "清晰蓝",
        tagline = "专注课堂",
        description = "蓝色标识操作与选择，课件保留原色。",
    )

    private val HeadingWeight = FontWeight(650)

    private val clearBlueTypography: Typography = RainTypography.copy(
        headlineLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = HeadingWeight,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.8).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = HeadingWeight,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.8).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = HeadingWeight,
            fontSize = 20.sp,
            lineHeight = 27.sp,
            letterSpacing = (-0.3).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = HeadingWeight,
            fontSize = 17.sp,
            lineHeight = 23.sp,
            letterSpacing = (-0.1).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 21.sp,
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
            lineHeight = 22.sp,
            letterSpacing = 0.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            letterSpacing = 0.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            letterSpacing = 0.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
        ),
    )

    private fun palette(dark: Boolean): ColorScheme {
        val base = if (dark) RainDarkColorScheme else RainLightColorScheme
        val bg = if (dark) Color(0xFF101115) else Color(0xFFF1F3F7)
        val panel = if (dark) Color(0xFF1D1F25) else Color.White
        val ink = if (dark) Color(0xFFF6F7F9) else Color(0xFF161A22)
        val secondaryText = if (dark) Color(0xFFB9C3D0) else Color(0xFF555F70)
        val action = if (dark) Color(0xFF80BAFF) else Color(0xFF005EC4)
        val onAction = if (dark) Color(0xFF061D37) else Color.White
        val selection = if (dark) Color(0xFF1B3454) else Color(0xFFE5EFFF)
        val line = if (dark) Color(0xFF30343C) else Color(0xFFDCE1E9)
        val alert = if (dark) Color(0xFFFFAAA1) else Color(0xFFB52A27)
        val onAlert = if (dark) panel else Color.White
        val alertContainer = if (dark) Color(0xFF431E1E) else Color(0xFFFDECEB)
        val onAlertContainer = if (dark) Color(0xFFFFD8D3) else Color(0xFF8C1C19)
        return base.copy(
            primary = action, onPrimary = onAction, primaryContainer = selection, onPrimaryContainer = action,
            secondary = action, onSecondary = onAction, secondaryContainer = selection, onSecondaryContainer = action,
            tertiary = action, onTertiary = onAction, tertiaryContainer = selection, onTertiaryContainer = action,
            background = bg, onBackground = ink, surface = panel, onSurface = ink, surfaceTint = action,
            surfaceVariant = bg, onSurfaceVariant = secondaryText, surfaceContainerLowest = panel,
            surfaceContainerLow = bg, surfaceContainer = panel, surfaceContainerHigh = bg,
            surfaceContainerHighest = line, outlineVariant = line, outline = secondaryText,
            error = alert, onError = onAlert, errorContainer = alertContainer, onErrorContainer = onAlertContainer,
            inverseSurface = ink, inverseOnSurface = bg, inversePrimary = onAction,
        )
    }

    private val light = palette(false)
    private val dark = palette(true)
    override fun colorScheme(isDark: Boolean) = if (isDark) dark else light
    override fun typography(): Typography = clearBlueTypography
    override fun previewSwatches(isDark: Boolean) = with(colorScheme(isDark)) {
        listOf(primary, onSurface, onSurfaceVariant, primaryContainer, background)
    }

    override fun tokens(colorScheme: ColorScheme, isDark: Boolean, lowPowerMode: Boolean): RainClassTokens {
        val base = Material3ExpressiveThemeDefinition.tokens(colorScheme, isDark, lowPowerMode)
        val warnFg = if (isDark) Color(0xFFFFCC83) else Color(0xFF974400)
        val warnBg = if (isDark) Color(0xFF412E19) else Color(0xFFFFF1D7)
        val okFg = if (isDark) Color(0xFF73DBA7) else Color(0xFF08704E)
        val okBg = if (isDark) Color(0xFF123326) else Color(0xFFE6F6EF)
        return base.copy(
            themeId = descriptor.id,
            heroCardRadius = 18.dp,
            cardRadius = 18.dp,
            controlRadius = 13.dp,
            pillRadius = 10.dp,
            navIndicatorRadius = 12.dp,
            floatingNavBar = false,
            subtleSurface = colorScheme.background,
            navContainer = colorScheme.surface,
            warningContainer = warnBg,
            warningContent = warnFg,
            warningSolid = warnFg,
            onWarningSolid = if (isDark) Color(0xFF1D1306) else Color.White,
            successContainer = okBg,
            successContent = okFg,
            successSolid = okFg,
            onSuccessSolid = if (isDark) Color(0xFF052116) else Color.White,
            spacing = base.spacing.copy(
                screenHorizontal = 18.dp,
                sectionGap = 16.dp,
                itemGap = 10.dp,
                cardPadding = 16.dp,
                compactCardPadding = 14.dp,
                listRowHorizontal = 14.dp,
                listRowVertical = 10.dp,
            ),
            density = base.density.copy(
                courseAvatarSize = 42.dp,
                feedAvatarSize = 42.dp,
                navBarHeight = 64.dp,
                segmentedHeight = 44.dp,
                actionIconVisualSize = 40.dp,
                bottomDockClearance = 84.dp,
            ),
            elevation = base.elevation.copy(
                card = 0.dp,
                cardElevated = 0.dp,
                floatingBar = 0.dp,
                segmentedThumb = 0.dp,
            ),
            border = base.border.copy(
                cardWidth = 0.dp,
                subtleWidth = 0.dp,
                dividerThickness = 0.85.dp,
                cardColor = Color.Transparent,
                subtleColor = Color.Transparent,
                dividerColor = colorScheme.outlineVariant,
                pillWidth = 0.dp,
                pillColor = Color.Transparent,
            ),
            motion = base.motion.copy(
                tabTransitionMs = 140,
                navStretchAmplitude = 0f,
                useBouncySprings = false,
                springDamping = 1f,
                pressDamping = 1f,
                pressedScale = 0.985f,
            ),
            components = base.components.copy(
                navChrome = RainNavChromeStyle.FLUSH_HAIRLINE,
                maxCardRadiusCap = 18.dp,
                buttonRadius = 13.dp,
                chipRadius = 10.dp,
                chipShowBorder = false,
                inputRadius = 13.dp,
                segmentedIndicatorRadius = 10.dp,
                optionBadgeRadius = 999.dp,
            ),
        )
    }
}
