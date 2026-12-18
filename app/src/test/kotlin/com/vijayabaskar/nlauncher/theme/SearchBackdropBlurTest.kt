package com.vijayabaskar.nlauncher.theme

import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertEquals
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
}
