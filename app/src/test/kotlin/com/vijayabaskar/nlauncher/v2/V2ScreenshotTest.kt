package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in v2 screenshot recording. The normal unit test gate skips these tests; run
 * `./gradlew :app:recordRoborazziDebug --tests '*V2ScreenshotTest*'` to write PNGs into
 * `app/build/outputs/roborazzi/v2/` and then `scripts/v2-diff.sh <screen>` to compare.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class V2ScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "v2 screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    @Test
    @Config(qualifiers = "w1700dp-h937dp-mdpi")
    fun componentSheet_placeholder() {
        V2Screenshot.capture(
            rule = composeRule,
            screen = "components-v2",
            widthDp = 1700,
            heightDp = 937,
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopStart) {
                Text("Components v2", color = Color.White)
            }
        }
    }
}
