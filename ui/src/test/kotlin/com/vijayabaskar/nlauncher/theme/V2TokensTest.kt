package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V2TokensTest {
    private fun colors(isDark: Boolean) = resolveTokens(
        if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors,
        ThemeSpec(),
        isDark = isDark,
    ).colors

    private fun assertArgb(expected: Long, actual: Color) {
        assertEquals(expected, (actual.toArgb().toLong() and 0xFFFFFFFFL))
    }

    @Test
    fun darkTokensMatchNothingOs() {
        val c = colors(isDark = true)
        assertArgb(0xFF000000, c.bg)
        assertArgb(0xFF1B1B1B, c.tile)
        assertArgb(0xFF303030, c.tile2)
        assertArgb(0xFF474747, c.tile3)
        assertArgb(0x30FFFFFF, c.line)
        assertArgb(0xFFF1F1F1, c.text)
        // Nothing draws #919191, which misses 4.5:1 on tile-2.
        assertArgb(0xFF999999, c.text2)
        assertArgb(0xFF858585, c.text3)
        assertArgb(0x2BFFFFFF, c.dotOff)
        assertArgb(0xFFF33A42, c.accent)
        assertArgb(0xFF000000, c.onAccent)
        assertArgb(0xFFFFFFFF, c.inverse)
        assertArgb(0xFF121212, c.onInverse)
        assertArgb(0xFF5E5E5E, c.onInverse2)
        assertArgb(0x30000000, c.onInverseDot)
        assertArgb(0xFF929292, c.controlOff)
        assertArgb(0xC7000000, c.scrim)
        assertArgb(0xE01B1B1B, c.glass)
        assertArgb(0x17FFFFFF, c.glass2)
        assertArgb(0x0FFFFFFF, c.glassLine)
        assertArgb(0x73000000, c.scrimGlass)
        assertArgb(0x0D000000, c.wallpaperDim)
        assertArgb(0xFF000000, c.kbd)
        assertArgb(0xFF303030, c.key)
        assertArgb(0xFF1B1B1B, c.key2)
    }

    @Test
    fun darkTertiaryTextClearsContrastOnTheTileSurface() {
        val c = colors(isDark = true)
        assertTrue(contrastRatio(c.text3, c.tile) >= 4.5f)
        assertTrue(contrastRatio(c.text2, c.tile) >= 4.5f)
        assertTrue(contrastRatio(c.text2, c.tile2) >= 4.5f)
        assertTrue(contrastRatio(c.accent, c.tile) >= 4.5f)
        assertTrue(contrastRatio(c.onAccent, c.accent) >= 4.5f)
    }

    @Test
    fun lightTokensMatchNothingOs() {
        val c = colors(isDark = false)
        assertArgb(0xFFF1F1F1, c.bg)
        assertArgb(0xFFFCFCFC, c.tile)
        assertArgb(0xFFEAEAEA, c.tile2)
        assertArgb(0xFFC6C6C6, c.tile3)
        assertArgb(0x37000000, c.line)
        assertArgb(0xFF1B1B1B, c.text)
        // Nothing draws #777777, which misses 4.5:1 on the page.
        assertArgb(0xFF666666, c.text2)
        assertArgb(0xFF686868, c.text3)
        assertArgb(0x24000000, c.dotOff)
        assertArgb(0xFFC4141B, c.accent)
        assertArgb(0xFFFFFFFF, c.onAccent)
        assertArgb(0xFF1B1B1B, c.inverse)
        assertArgb(0xFFFCFCFC, c.onInverse)
        assertArgb(0xFFA6A6A6, c.onInverse2)
        assertArgb(0x38FFFFFF, c.onInverseDot)
        assertArgb(0xFF929292, c.controlOff)
        assertArgb(0x80000000, c.scrim)
        assertArgb(0xE0FCFCFC, c.glass)
        assertArgb(0x0F000000, c.glass2)
        assertArgb(0x14000000, c.glassLine)
        assertArgb(0x40FFFFFF, c.scrimGlass)
        assertArgb(0x0D000000, c.wallpaperDim)
        assertArgb(0xFFE2E2E2, c.kbd)
        assertArgb(0xFFFCFCFC, c.key)
        assertArgb(0xFFD1D1D1, c.key2)
    }

    @Test
    fun builtInPalettesAreTheV2LightAndDarkValues() {
        assertEquals(0xFF000000.toInt(), BuiltInPalettes.Dark.colors.background)
        assertEquals(0xFF1B1B1B.toInt(), BuiltInPalettes.Dark.colors.backgroundSecondary)
        assertEquals(0xFF303030.toInt(), BuiltInPalettes.Dark.colors.selection)
        assertEquals(0xFFF1F1F1.toInt(), BuiltInPalettes.Dark.colors.text)
        assertEquals(0xFFF33A42.toInt(), BuiltInPalettes.Dark.colors.accent)

        assertEquals(0xFFF1F1F1.toInt(), BuiltInPalettes.Light.colors.background)
        assertEquals(0xFFFCFCFC.toInt(), BuiltInPalettes.Light.colors.backgroundSecondary)
        assertEquals(0xFFEAEAEA.toInt(), BuiltInPalettes.Light.colors.selection)
        assertEquals(0xFF1B1B1B.toInt(), BuiltInPalettes.Light.colors.text)
        assertEquals(0xFFC4141B.toInt(), BuiltInPalettes.Light.colors.accent)
    }

    @Test
    fun lightTertiaryAndAccentClearContrastOnThePageGround() {
        val c = colors(isDark = false)
        assertTrue(contrastRatio(c.text3, c.bg) >= 4.5f)
        assertTrue(contrastRatio(c.text3, c.tile2) >= 4.5f)
        assertTrue(contrastRatio(c.text2, c.tile2) >= 4.5f)
        assertTrue(contrastRatio(c.accent, c.bg) >= 4.5f)
    }

    @Test
    fun blurRadiiAreTheV2Values() {
        assertEquals(28, V2Blur.glass)
        assertEquals(30, V2Blur.backdrop)
    }

    @Test
    fun launcherSurfaceIsAlwaysDarkWhateverTheModeOrSystemTheme() {
        assertTrue(isDarkForSurface(V2Surface.Launcher, ThemeMode.Light, systemIsDark = false))
        assertTrue(isDarkForSurface(V2Surface.Launcher, ThemeMode.System, systemIsDark = false))
        assertTrue(isDarkForSurface(V2Surface.Launcher, ThemeMode.Dark, systemIsDark = false))

        assertFalse(isDarkForSurface(V2Surface.Page, ThemeMode.Light, systemIsDark = true))
        assertTrue(isDarkForSurface(V2Surface.Page, ThemeMode.Dark, systemIsDark = false))
        assertTrue(isDarkForSurface(V2Surface.Page, ThemeMode.System, systemIsDark = true))
        assertFalse(isDarkForSurface(V2Surface.Page, ThemeMode.System, systemIsDark = false))
    }

    @Test
    fun surfaceChoiceIsCarriedIntoTheTokens() {
        val settings = ThemeSpec(mode = ThemeMode.Light)
        val launcher = resolveTokens(
            BuiltInPalettes.Dark.colors,
            settings,
            isDarkForSurface(V2Surface.Launcher, settings.mode, systemIsDark = false),
            surface = V2Surface.Launcher,
        )
        assertEquals(V2Surface.Launcher, launcher.surface)
        assertEquals(0xFF000000.toInt(), launcher.colors.bg.toArgb())
        assertEquals(0xE01B1B1B, launcher.colors.glass.toArgb().toLong() and 0xFFFFFFFFL)

        val page = resolveTokens(
            BuiltInPalettes.Light.colors,
            settings,
            isDarkForSurface(V2Surface.Page, settings.mode, systemIsDark = false),
            surface = V2Surface.Page,
        )
        assertEquals(V2Surface.Page, page.surface)
        assertEquals(0xFFF1F1F1.toInt(), page.colors.bg.toArgb())
        assertEquals(0xFFFCFCFC.toInt(), page.colors.tile.toArgb())
    }

    @Test
    fun spacingTokensMatchTheDesign() {
        assertEquals(412.dp, V2Spacing.screenWidth)
        assertEquals(915.dp, V2Spacing.screenHeight)
        assertEquals(36.dp, V2Spacing.statusBarHeight)
        assertEquals(24.dp, V2Spacing.homeMargin)
        assertEquals(82.dp, V2Spacing.homeCell)
        assertEquals(12.dp, V2Spacing.gridGap)
        assertEquals(176.dp, V2Spacing.twoCellTile)
        assertEquals(64.dp, V2Spacing.appCircle)
        assertEquals(12.dp, V2Spacing.pageMargin)
        assertEquals(56.dp, V2Spacing.askPillHeight)
        assertEquals(56.dp, V2Spacing.resultRowHeight)
        assertEquals(52.dp, V2Spacing.settingsRowHeight)
        assertEquals(36.dp, V2Spacing.chipHeight)
        assertEquals(42.dp, V2Spacing.keyHeight)
        assertEquals(40.dp, V2Spacing.leadingPlate)
        assertEquals(52.dp, V2Spacing.menuItemHeight)
        assertEquals(48.dp, V2Spacing.folderCircle)
        assertEquals(44.dp, V2Spacing.lens)
        assertEquals(44.dp, V2Spacing.enter)
        assertEquals(36.dp, V2Spacing.smallIcon)
        assertEquals(28.dp, V2Spacing.switchHeight)
        assertEquals(40.dp, V2Spacing.switchWidth)
        assertEquals(24.dp, V2Spacing.switchThumb)
        // 24 + 4 * 82 + 3 * 12 + 24 = 412.
        assertEquals(412.dp, V2Spacing.homeMargin * 2 + V2Spacing.homeCell * 4 + V2Spacing.gridGap * 3)
    }

    @Test
    fun theDialsMarkIsYellowInDarkAndInkInLight() {
        assertArgb(0xFFFFD60A, colors(isDark = true).dialMark)
        assertEquals(colors(isDark = false).text, colors(isDark = false).dialMark)
    }

    @Test
    fun typeRolesUseTheirV2FamiliesSizesAndTracking() {
        val t = resolveTokens(BuiltInPalettes.Dark.colors, ThemeSpec(), isDark = true).typography

        assertEquals(LauncherFonts.ui, t.query.fontFamily)
        assertEquals(18.sp, t.query.fontSize)
        assertEquals(18.sp, t.queryActive.fontSize)
        assertEquals(500, t.queryActive.fontWeight!!.weight)
        assertEquals(18.sp, t.title.fontSize)
        assertEquals(500, t.titleStrong.fontWeight!!.weight)
        assertEquals(14.sp, t.subtitle.fontSize)
        assertEquals(15.sp, t.menuItem.fontSize)
        assertEquals(15.sp, t.body.fontSize)
        assertEquals(15.sp, t.button.fontSize)
        assertEquals(500, t.button.fontWeight!!.weight)
        assertEquals(17.sp, t.key.fontSize)
        assertEquals(22.sp, t.key.lineHeight)

        assertEquals(LauncherFonts.dotRound, t.pageTitle.fontFamily)
        assertEquals(36.sp, t.pageTitle.fontSize)
        assertEquals(30.sp, t.pageTitleCompact.fontSize)
        assertEquals(24.sp, t.folderTitle.fontSize)
        assertEquals(20.sp, t.cardHeader.fontSize)
        assertEquals(20.sp, t.widgetTitle.fontSize)
        assertEquals(18.sp, t.smallTitle.fontSize)

        assertEquals(LauncherFonts.dotRound, t.clock.fontFamily)
        assertEquals(900, t.clock.fontWeight!!.weight)
        assertEquals(112.sp, t.clock.fontSize)
        assertEquals((-2f).sp, t.clock.letterSpacing)
        assertEquals(900, t.answerValue.fontWeight!!.weight)
        assertEquals(60.sp, t.answerValue.fontSize)
        assertEquals((-1f).sp, t.answerValue.letterSpacing)
        assertEquals(900, t.statusValue.fontWeight!!.weight)
        assertEquals(64.sp, t.statusValue.fontSize)
        assertEquals(900, t.widgetFigure.fontWeight!!.weight)
        assertEquals(40.sp, t.widgetFigure.fontSize)
        assertEquals(216.sp, t.clockPage.fontSize)
        assertEquals(900, t.answerFigure.fontWeight!!.weight)
        assertEquals(44.sp, t.answerFigure.fontSize)

        assertEquals(LauncherFonts.mono, t.section.fontFamily)
        assertEquals(11.sp, t.section.fontSize)
        assertEquals(1.sp, t.section.letterSpacing)
        assertEquals(11.sp, t.accessory.fontSize)
        assertEquals(1.sp, t.accessory.letterSpacing)
        assertEquals(0.6f.sp.value, t.caption.letterSpacing.value, 0.001f)
        assertEquals(10.sp, t.railLetter.fontSize)
        assertEquals(13.sp, t.eventTime.fontSize)
        assertEquals("tnum", t.data.fontFeatureSettings)
    }
}
