package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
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
    private fun LauncherTypography.uiStyles() = listOf(
        query, queryActive, title, titleStrong, subtitle, option, optionSelected,
        menuItem, menuItemStrong, body, button, smallLabel, heading, iconLabel, key, badge,
        statusClock, chipLabel, chipLabelSelected, compactOption, compactOptionSelected,
        paragraph, fontSample,
    )

    /** The styles whose family is part of the design: serif titles, dot figures, mono labels. */
    private fun LauncherTypography.roleStyles() = listOf(
        section, accessory, caption, railLetter, eventTime, data,
        clock, clockPage, answerValue, answerFigure, statusValue, widgetFigure, compactFigure, miniFigure,
        pageTitle, pageTitleCompact, folderTitle, sheetTitle, cardHeader, widgetTitle, smallTitle,
        previewFigure,
    )

    @Test
    fun defaultCornerRadiusGivesTheExactV2Radii() {
        assertEquals(16, ThemeSettings.DEFAULT_CORNER_RADIUS_DP)
        val shapes = tokensFor(ThemeSettings()).shapes
        assertEquals(RoundedCornerShape(32.dp), shapes.widget)
        assertEquals(RoundedCornerShape(28.dp), shapes.card)
        assertEquals(RoundedCornerShape(24.dp), shapes.group)
        assertEquals(RoundedCornerShape(24.dp), shapes.panel)
        assertEquals(RoundedCornerShape(18.dp), shapes.row)
        assertEquals(RoundedCornerShape(8.dp), shapes.key)
        assertEquals(RoundedCornerShape(6.dp), shapes.hint)
        assertEquals(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), shapes.sheet)
    }

    @Test
    fun cornerRadiusSettingScalesTheV2Shapes() {
        val shapes = tokensFor(ThemeSettings(cornerRadiusDp = 8)).shapes
        assertEquals(RoundedCornerShape(16.dp), shapes.widget)
        assertEquals(RoundedCornerShape(14.dp), shapes.card)
        assertEquals(RoundedCornerShape(12.dp), shapes.group)
        assertEquals(RoundedCornerShape(9.dp), shapes.row)
        assertEquals(RoundedCornerShape(4.dp), shapes.key)
        assertEquals(RoundedCornerShape(3.dp), shapes.hint)
        assertEquals(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp), shapes.sheet)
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
        assertEquals(RoundedCornerShape(0.dp), square.widget)
        assertEquals(RoundedCornerShape(0.dp), square.row)
    }

    @Test
    fun cornerRadiusIsClampedToZeroAndTheMaximum() {
        assertEquals(tokensFor(ThemeSettings(cornerRadiusDp = 0)).shapes, tokensFor(ThemeSettings(cornerRadiusDp = -5)).shapes)
        val max = ThemeSettings.MAX_CORNER_RADIUS_DP
        assertEquals(tokensFor(ThemeSettings(cornerRadiusDp = max)).shapes, tokensFor(ThemeSettings(cornerRadiusDp = 400)).shapes)
        assertNotEquals(tokensFor(ThemeSettings(cornerRadiusDp = 16)).shapes, tokensFor(ThemeSettings(cornerRadiusDp = max)).shapes)
    }

    @Test
    fun comfortableHasTheV2Metrics() {
        val expected = LauncherMetrics(
            screenEdgePadding = 16.dp,
            searchFieldHeight = 60.dp,
            rowHeight = 56.dp,
            rowIconSize = 40.dp,
            rowHorizontalPadding = 14.dp,
            rowIconGap = 12.dp,
            sectionHeaderHeight = 30.dp,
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
            assertEquals(LauncherFonts.mono, typography.accessory.fontFamily)
            assertEquals(LauncherFonts.mono, typography.data.fontFamily)
            assertEquals(LauncherFonts.mono, typography.caption.fontFamily)
            assertEquals(LauncherFonts.mono, typography.railLetter.fontFamily)
            assertEquals(LauncherFonts.mono, typography.eventTime.fontFamily)
            assertEquals(LauncherFonts.dot, typography.clock.fontFamily)
            assertEquals(LauncherFonts.dot, typography.answerValue.fontFamily)
            assertEquals(LauncherFonts.dot, typography.answerFigure.fontFamily)
            assertEquals(LauncherFonts.dot, typography.statusValue.fontFamily)
            assertEquals(LauncherFonts.dot, typography.widgetFigure.fontFamily)
            assertEquals(LauncherFonts.dot, typography.clockPage.fontFamily)
            assertEquals(LauncherFonts.serif, typography.pageTitle.fontFamily)
            assertEquals(LauncherFonts.serif, typography.pageTitleCompact.fontFamily)
            assertEquals(LauncherFonts.serif, typography.folderTitle.fontFamily)
            assertEquals(LauncherFonts.serif, typography.sheetTitle.fontFamily)
            assertEquals(LauncherFonts.serif, typography.cardHeader.fontFamily)
            assertEquals(LauncherFonts.serif, typography.widgetTitle.fontFamily)
            assertEquals(LauncherFonts.serif, typography.smallTitle.fontFamily)
        }
    }

    @Test
    fun labelsAreTrackedInSpAndFiguresAreWeight800() {
        val typography = tokensFor(ThemeSettings()).typography

        assertEquals(1.sp, typography.section.letterSpacing)
        assertTrue(!typography.section.letterSpacing.isEm)
        assertEquals(1.sp, typography.accessory.letterSpacing)
        assertEquals(0.6f, typography.caption.letterSpacing.value, 0.001f)
        for (figure in listOf(
            typography.clock, typography.clockPage, typography.answerValue, typography.answerFigure,
            typography.statusValue, typography.widgetFigure, typography.compactFigure, typography.miniFigure,
        )) {
            assertEquals(FontWeight.ExtraBold, figure.fontWeight)
            assertEquals(LauncherFonts.dot, figure.fontFamily)
        }
        assertEquals("tnum", typography.data.fontFeatureSettings)
    }

    @Test
    fun textScaleScalesEveryStyle() {
        val base = tokensFor(ThemeSettings(textScale = 1f)).typography.all()
        val scaled = tokensFor(ThemeSettings(textScale = 1.2f)).typography.all()

        assertEquals(18.sp, tokensFor(ThemeSettings()).typography.query.fontSize)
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
    fun homeTypographyUsesTheV2SizesAndLineHeights() {
        val typography = tokensFor(ThemeSettings()).typography

        assertEquals(12f, typography.iconLabel.fontSize.value, 0.001f)
        assertEquals(15f, typography.iconLabel.lineHeight.value, 0.001f)
        assertEquals(FontWeight.Normal, typography.iconLabel.fontWeight)
        assertEquals(112f, typography.clock.fontSize.value, 0.001f)
        assertEquals(117.6f, typography.clock.lineHeight.value, 0.01f)
        assertEquals(FontWeight.ExtraBold, typography.clock.fontWeight)
        assertEquals(60f, typography.answerValue.fontSize.value, 0.001f)
        assertEquals(42f, typography.pageTitle.fontSize.value, 0.001f)
        assertEquals(10f, typography.badge.fontSize.value, 0.001f)
    }

    @Test
    fun homeTypographyFollowsTextScale() {
        val scaled = tokensFor(ThemeSettings(textScale = 1.2f)).typography

        assertEquals(14.4f, scaled.iconLabel.fontSize.value, 0.001f)
        assertEquals(18f, scaled.iconLabel.lineHeight.value, 0.001f)
        assertEquals(134.4f, scaled.clock.fontSize.value, 0.001f)
        assertEquals(12f, scaled.badge.fontSize.value, 0.001f)
    }

    @Test
    fun legacyAliasesMapToTheV2Tokens() {
        for (isDark in listOf(true, false)) {
            val colors = tokensFor(ThemeSettings(), isDark = isDark).colors
            assertEquals(colors.bg.copy(alpha = ThemeSettings.DEFAULT_BACKGROUND_OPACITY), colors.background)
            assertEquals(colors.tile, colors.backgroundSecondary)
            assertEquals(colors.tile2, colors.surfaceVariant)
            assertEquals(colors.tile2, colors.selection)
            assertEquals(colors.line, colors.separator)
            assertEquals(colors.text2, colors.textSecondary)
            assertEquals(colors.text3, colors.textTertiary)
            assertEquals(colors.glass2, colors.glassStrong)
            assertEquals(colors.glass, colors.glassLite)
            assertEquals(colors.accent.copy(alpha = 0.15f), colors.accentSoft)
            assertEquals(colors.scrimGlass, colors.scrimSoft)
        }
    }

    @Test
    fun panelOpaqueRemovesTheBackgroundOpacity() {
        val colors = tokensFor(ThemeSettings(backgroundOpacity = 0.5f)).colors

        assertEquals(0.5f, colors.background.alpha, 1f / 255f)
        assertEquals(1f, colors.panelOpaque.alpha, 1f / 255f)
        assertEquals(colors.bg, colors.panelOpaque)
    }

    @Test
    fun iconLabelShadowFollowsTheAppearance() {
        val dark = tokensFor(ThemeSettings()).colors.iconLabelShadow
        assertEquals(androidx.compose.ui.graphics.Color.Black, dark.color.copy(alpha = 1f))
        assertEquals(0.55f, dark.color.alpha, 0.001f)
        assertEquals(1.dp, dark.offsetY)
        assertEquals(2.dp, dark.blurRadius)

        val light = tokensFor(ThemeSettings(), isDark = false).colors.iconLabelShadow
        assertEquals(androidx.compose.ui.graphics.Color.White, light.color.copy(alpha = 1f))
        assertEquals(0.65f, light.color.alpha, 0.001f)
        assertEquals(1.dp, light.offsetY)
        assertEquals(2.dp, light.blurRadius)
    }

    @Test
    fun homeMetricsUseTheV2GridSpacing() {
        assertEquals(24.dp, HomeMetrics.padH)
        assertEquals(12.dp, HomeMetrics.gap)
        assertEquals(8.dp, HomeMetrics.labelGap)
        assertEquals(64.dp, HomeMetrics.baseIcon)
        assertEquals(60.dp, HomeMetrics.searchButton)
        assertEquals(16.dp, HomeMetrics.indicatorBand)
        assertEquals(8.dp, HomeMetrics.dockVerticalPadding)
        assertEquals(32.dp, HomeMetrics.edgeFlipBandWidth)
        assertEquals(8.dp, HomeMetrics.edgeFlipRearmDistance)
        assertEquals(72.dp, HomeMetrics.verticalSwipeThreshold)
        assertEquals(380.dp, HomeMetrics.folderCardMaxWidth)
        assertEquals(6.dp, HomeMetrics.pageDotSize)
        assertEquals(16.dp, HomeMetrics.pageActiveDotWidth)
        assertEquals(6.dp, HomeMetrics.pageDotGap)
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
