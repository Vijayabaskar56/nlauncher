package com.vijayabaskar.nlauncher.theme

import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchBackdropBlurTest {
    @Test
    fun defaultSettingAsksForTheDesignBackdropBlur() {
        assertEquals(V2Blur.backdrop, searchBackdropBlurDp(ThemeSettings().wallpaperBlurDp))
        assertEquals(V2Blur.backdrop, searchBackdropBlurDp(0))
    }

    @Test
    fun aChosenSettingIsTheStrengthUsed() {
        assertEquals(12, searchBackdropBlurDp(12))
        assertEquals(ThemeSettings.MAX_WALLPAPER_BLUR_DP, searchBackdropBlurDp(99))
    }

    @Test
    fun theWallpaperBlurFollowsSearchPresenceInFewSteps() {
        val radii = (0..100).map { percent -> wallpaperBlurStepPx(fullRadiusPx = 90, presence = percent / 100f) }

        assertEquals("hidden Search blurs nothing", 0, radii.first())
        assertEquals("shown Search blurs fully", 90, radii.last())
        assertTrue("never shrinks as Search comes in", radii.zipWithNext().all { (before, after) -> after >= before })
        assertTrue("few enough window writes for one transition", radii.distinct().size <= WallpaperBlurSteps + 1)
        assertTrue("a sliver of Search already blurs a little", wallpaperBlurStepPx(fullRadiusPx = 90, presence = 0.02f) > 0)
    }

    @Test
    fun aDraggedCloseClearsTheBlurBeforeSearchIsGone() {
        assertTrue(wallpaperBlurStepPx(fullRadiusPx = 90, presence = 0.5f) < 90)
        assertEquals(0, wallpaperBlurStepPx(fullRadiusPx = 90, presence = -0.1f))
        assertEquals(90, wallpaperBlurStepPx(fullRadiusPx = 90, presence = 1.2f))
        assertEquals(0, wallpaperBlurStepPx(fullRadiusPx = 0, presence = 1f))
    }
}
