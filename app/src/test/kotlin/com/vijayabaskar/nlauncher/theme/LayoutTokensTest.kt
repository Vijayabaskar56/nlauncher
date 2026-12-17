package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.settings.FontChoice
import com.vijayabaskar.nlauncher.settings.LayoutDensity
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTokensTest {
    private fun tokensFor(settings: ThemeSettings, isDark: Boolean = true) = resolveTokens(
        if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors,
        settings,
        isDark = isDark,
    )

    private fun LauncherTypography.all() = uiStyles() + roleStyles()

    /** The styles that follow the Font setting. */
    private fun LauncherTypography.uiStyles() =
        listOf(query, title, subtitle, accessory, body, heading, iconLabel, badge)

    /** The styles whose family is part of the design: serif headlines, dot figures, mono labels. */
    private fun LauncherTypography.roleStyles() =
        listOf(section, clock, pageTitle, cardHeader, widgetTitle, answerValue, data, caption)

    @Test
    fun cornerRadiusScalesTheRoundedShapes() {
        val shapes = tokensFor(ThemeSettings(cornerRadiusDp = 8)).shapes

        assertEquals(RoundedCornerShape(12.dp), shapes.panel)
        assertEquals(RoundedCornerShape(8.dp), shapes.row)
        assertEquals(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp), shapes.sheet)
        assertEquals(RoundedCornerShape(4.dp), shapes.badge)
    }

    @Test
    fun fieldsChipsAndPillsAreFullyRoundedUnlessCornersAreSquare() {
        val rounded = tokensFor(ThemeSettings(cornerRadiusDp = 8)).shapes
        assertEquals(RoundedCornerShape(50), rounded.pill)
        assertEquals(rounded.pill, rounded.field)
        assertEquals(rounded.pill, rounded.chip)

        val square = tokensFor(ThemeSettings(cornerRadiusDp = 0)).shapes
        assertEquals(RoundedCornerShape(0.dp), square.pill)
        assertEquals(square.pill, square.field)
        assertEquals(square.pill, square.chip)
    }

    @Test
    fun theDefaultCornerRadiusGivesTwentyFourDpTiles() {
        assertEquals(16, ThemeSettings.DEFAULT_CORNER_RADIUS_DP)
        assertEquals(RoundedCornerShape(24.dp), tokensFor(ThemeSettings()).shapes.panel)
    }

    @Test
    fun cornerRadiusIsClampedToZeroAndTheMaximum() {
        assertEquals(tokensFor(ThemeSettings(cornerRadiusDp = 0)).shapes, tokensFor(ThemeSettings(cornerRadiusDp = -5)).shapes)
        assertEquals(RoundedCornerShape(0.dp), tokensFor(ThemeSettings(cornerRadiusDp = -5)).shapes.row)

        val max = ThemeSettings.MAX_CORNER_RADIUS_DP
        assertEquals(tokensFor(ThemeSettings(cornerRadiusDp = max)).shapes, tokensFor(ThemeSettings(cornerRadiusDp = 400)).shapes)
        assertEquals(RoundedCornerShape(max.dp), tokensFor(ThemeSettings(cornerRadiusDp = 400)).shapes.row)
    }

    @Test
    fun comfortableHasTheDesignMetrics() {
        val expected = LauncherMetrics(
            screenEdgePadding = 16.dp,
            searchFieldHeight = 56.dp,
            rowHeight = 52.dp,
            rowIconSize = 36.dp,
            rowHorizontalPadding = 12.dp,
            rowIconGap = 12.dp,
            sectionHeaderHeight = 32.dp,
        )

        assertEquals(expected, tokensFor(ThemeSettings(density = LayoutDensity.Comfortable)).metrics)
    }

    @Test
    fun eachDensityGivesDistinctMetricsGrowingFromCompactToSpacious() {
        val compact = tokensFor(ThemeSettings(density = LayoutDensity.Compact)).metrics
        val comfortable = tokensFor(ThemeSettings(density = LayoutDensity.Comfortable)).metrics
        val spacious = tokensFor(ThemeSettings(density = LayoutDensity.Spacious)).metrics

        assertEquals(3, setOf(compact, comfortable, spacious).size)
        assertTrue(compact.rowHeight < comfortable.rowHeight && comfortable.rowHeight < spacious.rowHeight)
        assertTrue(compact.rowIconSize < comfortable.rowIconSize && comfortable.rowIconSize < spacious.rowIconSize)
    }

    @Test
    fun compactNeverDropsATouchTargetBelowMinimum() {
        val compact = tokensFor(ThemeSettings(density = LayoutDensity.Compact)).metrics

        assertTrue(compact.rowHeight >= MIN_TOUCH_TARGET_DP.dp)
        assertTrue(compact.searchFieldHeight >= MIN_TOUCH_TARGET_DP.dp)
    }

    @Test
    fun fontChoiceSetsTheFamilyOnEveryUiStyle() {
        val expected = mapOf(
            FontChoice.System to LauncherFonts.ui,
            FontChoice.Monospace to LauncherFonts.mono,
            FontChoice.Serif to FontFamily.Serif,
        )
        for ((font, family) in expected) {
            for (style in tokensFor(ThemeSettings(font = font)).typography.uiStyles()) {
                assertEquals(font.name, family, style.fontFamily)
            }
        }
    }

    @Test
    fun roleStylesKeepTheirFamilyWhateverTheFontChoice() {
        for (font in FontChoice.entries) {
            val typography = tokensFor(ThemeSettings(font = font)).typography
            assertEquals(LauncherFonts.mono, typography.section.fontFamily)
            assertEquals(LauncherFonts.mono, typography.data.fontFamily)
            assertEquals(LauncherFonts.mono, typography.caption.fontFamily)
            assertEquals(LauncherFonts.dot, typography.clock.fontFamily)
            assertEquals(LauncherFonts.dot, typography.answerValue.fontFamily)
            assertEquals(LauncherFonts.serif, typography.pageTitle.fontFamily)
            assertEquals(LauncherFonts.serif, typography.cardHeader.fontFamily)
            assertEquals(LauncherFonts.serif, typography.widgetTitle.fontFamily)
        }
    }

    @Test
    fun dataUsesTabularFiguresAndLabelsAreTracked() {
        val typography = tokensFor(ThemeSettings()).typography

        assertEquals("tnum", typography.data.fontFeatureSettings)
        assertEquals(0.08f, typography.section.letterSpacing.value, 0.001f)
        assertTrue(typography.section.letterSpacing.isEm)
    }

    @Test
    fun textScaleScalesEveryStyle() {
        val base = tokensFor(ThemeSettings(textScale = 1f)).typography.all()
        val scaled = tokensFor(ThemeSettings(textScale = 1.2f)).typography.all()

        assertEquals(20.sp, tokensFor(ThemeSettings()).typography.query.fontSize)
        for ((original, larger) in base.zip(scaled)) {
            assertEquals(original.fontSize.value * 1.2f, larger.fontSize.value, 0.001f)
            assertEquals(original.fontWeight, larger.fontWeight)
        }
    }

    @Test
    fun materialTypeScaleFollowsFontAndTextScale() {
        val base = Typography()
        val adapted = materialTypographyFor(FontChoice.Serif, 1.2f)
        val styleGetters = Typography::class.java.methods
            .filter { method -> method.parameterCount == 0 && method.returnType == TextStyle::class.java }

        assertTrue("found ${styleGetters.size} styles", styleGetters.size >= 30)
        for (getter in styleGetters) {
            val original = getter.invoke(base) as TextStyle
            val style = getter.invoke(adapted) as TextStyle
            assertEquals(getter.name, FontFamily.Serif, style.fontFamily)
            assertEquals(getter.name, original.fontSize.value * 1.2f, style.fontSize.value, 0.001f)
        }
    }

    @Test
    fun textScaleIsClampedToItsRange() {
        val baseQuery = tokensFor(ThemeSettings()).typography.query.fontSize.value
        fun querySize(scale: Float) = tokensFor(ThemeSettings(textScale = scale)).typography.query.fontSize.value

        assertEquals(baseQuery * ThemeSettings.MIN_TEXT_SCALE, querySize(0.1f), 0.001f)
        assertEquals(baseQuery * ThemeSettings.MAX_TEXT_SCALE, querySize(5f), 0.001f)
        assertEquals(baseQuery, querySize(Float.NaN), 0.001f)
        assertNotEquals(querySize(ThemeSettings.MIN_TEXT_SCALE), querySize(ThemeSettings.MAX_TEXT_SCALE))
    }

    @Test
    fun homeTypographyHasItsOwnSizesAndLineHeight() {
        val typography = tokensFor(ThemeSettings()).typography

        assertEquals(12f, typography.iconLabel.fontSize.value, 0.001f)
        assertEquals(16f, typography.iconLabel.lineHeight.value, 0.001f)
        assertEquals(FontWeight.Medium, typography.iconLabel.fontWeight)
        assertEquals(48f, typography.clock.fontSize.value, 0.001f)
        assertEquals(FontWeight.Bold, typography.clock.fontWeight)
        assertEquals(44f, typography.answerValue.fontSize.value, 0.001f)
        assertEquals(40f, typography.pageTitle.fontSize.value, 0.001f)
        assertEquals(10f, typography.badge.fontSize.value, 0.001f)
        assertEquals(FontWeight.SemiBold, typography.badge.fontWeight)
    }

    @Test
    fun homeTypographyFollowsTextScale() {
        val scaled = tokensFor(ThemeSettings(textScale = 1.2f)).typography

        assertEquals(14.4f, scaled.iconLabel.fontSize.value, 0.001f)
        assertEquals(19.2f, scaled.iconLabel.lineHeight.value, 0.001f)
        assertEquals(57.6f, scaled.clock.fontSize.value, 0.001f)
        assertEquals(12f, scaled.badge.fontSize.value, 0.001f)
    }

    @Test
    fun inverseAndGlassComeFromThePalette() {
        for (isDark in listOf(true, false)) {
            val colors = tokensFor(ThemeSettings(), isDark = isDark).colors

            assertEquals(colors.text, colors.inverse)
            assertEquals(colors.panelOpaque, colors.onInverse)
            for (glass in listOf(colors.glassLite, colors.glass, colors.glassStrong)) {
                assertEquals(colors.backgroundSecondary.copy(alpha = 1f), glass.copy(alpha = 1f))
            }
            assertTrue(colors.glassLite.alpha < colors.glass.alpha && colors.glass.alpha < colors.glassStrong.alpha)
            assertEquals(colors.accent.copy(alpha = 1f), colors.accentSoft.copy(alpha = 1f))
            assertEquals(0.15f, colors.accentSoft.alpha, 0.01f)
            assertEquals(Color.Black.copy(alpha = 0.5f), colors.scrim)
            assertEquals(Color.Black.copy(alpha = 0.4f), colors.scrimSoft)
            assertNotEquals(colors.backgroundSecondary, colors.surfaceVariant)
        }
    }

    @Test
    fun glassIsMoreOpaqueInDarkThanInLight() {
        val light = tokensFor(ThemeSettings(), isDark = false).colors
        val dark = tokensFor(ThemeSettings(), isDark = true).colors

        assertEquals(0.42f, light.glass.alpha, 0.01f)
        assertEquals(0.84f, light.glassStrong.alpha, 0.01f)
        assertEquals(0.27f, light.glassLite.alpha, 0.01f)
        assertEquals(0.65f, dark.glass.alpha, 0.01f)
        assertEquals(0.90f, dark.glassStrong.alpha, 0.01f)
        assertEquals(0.35f, dark.glassLite.alpha, 0.01f)
    }

    @Test
    fun theVariantSurfaceMatchesTheDesignSystem() {
        fun Color.hex() = String.format("%06X", toArgb() and 0xFFFFFF)
        fun close(expected: Int, actual: Color) {
            val e = Color(expected)
            for ((x, y) in listOf(e.red to actual.red, e.green to actual.green, e.blue to actual.blue)) {
                assertEquals("${actual.hex()} vs ${e.hex()}", x, y, 4f / 255f)
            }
        }
        close(0xFFEAE7E3.toInt(), tokensFor(ThemeSettings(), isDark = false).colors.surfaceVariant)
        close(0xFF24211E.toInt(), tokensFor(ThemeSettings(), isDark = true).colors.surfaceVariant)
    }

    @Test
    fun panelOpaqueRemovesTheBackgroundOpacity() {
        val colors = tokensFor(ThemeSettings(backgroundOpacity = 0.5f)).colors

        assertEquals(0.5f, colors.background.alpha, 1f / 255f)
        assertEquals(1f, colors.panelOpaque.alpha, 1f / 255f)
        assertEquals(colors.background.copy(alpha = 1f), colors.panelOpaque)
    }

    @Test
    fun iconLabelShadowFollowsTheAppearance() {
        val dark = tokensFor(ThemeSettings()).colors.iconLabelShadow
        assertEquals(Color.Black, dark.color.copy(alpha = 1f))
        assertEquals(0.55f, dark.color.alpha, 0.001f)
        assertEquals(1.dp, dark.offsetY)
        assertEquals(2.dp, dark.blurRadius)

        val light = tokensFor(ThemeSettings(), isDark = false).colors.iconLabelShadow
        assertEquals(Color.White, light.color.copy(alpha = 1f))
        assertEquals(0.65f, light.color.alpha, 0.001f)
        assertEquals(1.dp, light.offsetY)
        assertEquals(2.dp, light.blurRadius)
    }

    @Test
    fun homeMetricsKeepTheDesignSpacing() {
        assertEquals(16.dp, HomeMetrics.padH)
        assertEquals(8.dp, HomeMetrics.gap)
        assertEquals(4.dp, HomeMetrics.labelGap)
        assertEquals(48.dp, HomeMetrics.baseIcon)
        assertEquals(48.dp, HomeMetrics.searchButton)
        assertEquals(16.dp, HomeMetrics.indicatorBand)
        assertEquals(8.dp, HomeMetrics.dockVerticalPadding)
        assertEquals(32.dp, HomeMetrics.edgeFlipBandWidth)
        assertEquals(8.dp, HomeMetrics.edgeFlipRearmDistance)
        assertEquals(72.dp, HomeMetrics.verticalSwipeThreshold)
        assertEquals(360.dp, HomeMetrics.folderCardMaxWidth)
        assertEquals(6.dp, HomeMetrics.pageDotSize)
        assertEquals(16.dp, HomeMetrics.pageActiveDotWidth)
        assertEquals(8.dp, HomeMetrics.pageDotGap)
        assertEquals(5.dp, HomeMetrics.badgeOverhang)
    }

    @Test
    fun motionTokensHaveTheirDurationsAndEasing() {
        assertEquals(220, LauncherMotion.searchEnterMs)
        assertEquals(180, LauncherMotion.searchExitMs)
        assertEquals(220, LauncherMotion.folderOpenMs)
        assertEquals(180, LauncherMotion.folderCloseMs)
        assertEquals(400, LauncherMotion.folderDragOutMs)
        assertEquals(150, LauncherMotion.scrimInMs)
        assertEquals(120, LauncherMotion.scrimOutMs)
        assertEquals(150, LauncherMotion.indicatorMs)
        assertEquals(500, LauncherMotion.pageFlipDwellMs)
        assertEquals(FastOutSlowInEasing, LauncherMotion.easing)
    }
}
