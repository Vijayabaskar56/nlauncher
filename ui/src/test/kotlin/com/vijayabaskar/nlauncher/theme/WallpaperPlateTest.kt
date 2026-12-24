package com.vijayabaskar.nlauncher.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A window 400 wide and 800 high, over a wallpaper twice as wide that is red left of its middle and blue right of it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-mdpi")
class WallpaperPlateTest {
    @get:Rule
    val rule = createComposeRule()

    private val glass = mutableStateOf<WallpaperGlass?>(redThenBlue())
    private val x = mutableIntStateOf(0)
    private val pageScale = mutableFloatStateOf(1f)
    private var contentDraws = 0

    private fun redThenBlue(): WallpaperGlass {
        val pixels = IntArray(100 * 100) { index -> if (index % 100 < 50) 0xFFFF0000.toInt() else 0xFF0000FF.toInt() }
        val image = android.graphics.Bitmap.createBitmap(pixels, 100, 100, android.graphics.Bitmap.Config.ARGB_8888)
        return WallpaperGlass(image.asImageBitmap(), darkest = Color.Black, lightest = Color.Magenta)
    }

    private fun setPlate() = rule.setContent {
        NLauncherHomeTheme(ThemeSpec(mode = ThemeMode.Dark), WallpaperTone.Dark) {
            CompositionLocalProvider(LocalWallpaperGlass provides glass.value) {
                Box(Modifier.fillMaxSize().graphicsLayer { scaleX = pageScale.floatValue; scaleY = pageScale.floatValue }) {
                    WallpaperPlate(RoundedCornerShape(0.dp), Modifier.offset { IntOffset(x.intValue, 300) }.size(100.dp)) {
                        SideEffect { contentDraws++ }
                        val births = remember { ++plateBirths }
                        Box(Modifier.fillMaxSize().testTag("content-$births").clickable {})
                    }
                }
            }
        }
    }

    private var plateBirths = 0

    private fun pixel(atX: Int, atY: Int = 350): Color {
        rule.waitForIdle()
        return rule.onRoot().captureToImage().toPixelMap()[atX, atY]
    }

    private fun Color.isReddish() = red > blue + 0.1f
    private fun Color.isBluish() = blue > red + 0.1f

    @Test
    fun aPlateShowsThePartOfTheWallpaperItCoversAsItMoves() {
        setPlate()
        assertTrue(pixel(50).isReddish())
        rule.waitForIdle()
        val drawsBefore = contentDraws

        for (step in 1..30) {
            rule.runOnIdle { x.intValue = step * 10 }
            rule.waitForIdle()
        }

        assertTrue(pixel(350).isBluish())
        rule.runOnIdle { x.intValue = 150 }
        // The seam stays at the middle of the window: the picture is cropped to fill it, not squeezed.
        assertTrue(pixel(190).isReddish())
        assertTrue(pixel(210).isBluish())
        assertEquals("moving a plate recomposes nothing", drawsBefore, contentDraws)
    }

    /** Edit mode draws the pages smaller. The wallpaper behind them does not shrink. */
    @Test
    fun aPlateOnAShrunkPageStillLinesUpWithTheWallpaper() {
        x.intValue = 160
        setPlate()
        assertTrue(pixel(190).isReddish())

        rule.runOnIdle { pageScale.floatValue = 0.5f }

        // The plate now covers 180 to 230.
        assertTrue(pixel(195, atY = 375).isReddish())
        assertTrue(pixel(205, atY = 375).isBluish())
    }

    @Test
    fun theContentKeepsItsStateWhenTheGlassArrives() {
        val still = glass.value
        glass.value = null
        setPlate()
        rule.onNodeWithTag("content-1").assertExists()

        rule.runOnIdle { glass.value = still }

        assertTrue(pixel(50).isReddish())
        rule.onNodeWithTag("content-1").assertExists()
    }

    @Test
    fun aPressShowsOverTheGlass() {
        setPlate()
        val atRest = pixel(50)

        rule.onNodeWithTag("content-1").performTouchInput { down(center) }

        assertNotEquals(atRest, pixel(50))
    }
}
