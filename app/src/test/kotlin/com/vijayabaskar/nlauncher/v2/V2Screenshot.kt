package com.vijayabaskar.nlauncher.v2

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File

/**
 * Renders a v2 screen or component sheet at exact DP size and density 1.0 (1 dp = 1 px) and
 * writes it to `app/build/outputs/roborazzi/v2/<screen>.png` when recording is enabled.
 *
 * Tests using it must be annotated `@Config(qualifiers = "w412dp-h915dp-mdpi")` (or the sheet's
 * size) so the test window and density match; [capture] also pins [LocalDensity] to 1.0.
 */
object V2Screenshot {
    const val SCREEN_WIDTH_DP = 412
    const val SCREEN_HEIGHT_DP = 915

    /** Wallpaper dim laid over the wallpaper before any launcher content: v2-wallpaper-dim. */
    private val WallpaperDim = Color(0x26000000)

    private const val ROOT_TAG = "v2-screenshot-root"

    fun outputFile(screen: String): File =
        File("build/outputs/roborazzi/v2/$screen.png").absoluteFile

    @Composable
    fun Frame(
        widthDp: Int,
        heightDp: Int,
        wallpaper: Boolean,
        content: @Composable () -> Unit,
    ) {
        val wallpaperBitmap = if (wallpaper) rememberWallpaper() else null
        CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
            Box(
                modifier = Modifier
                    .testTag(ROOT_TAG)
                    .semantics {}
                    .clipToBounds()
                    .background(if (wallpaper) Color.Black else Color.Transparent)
                    .size(widthDp.dp, heightDp.dp),
            ) {
                if (wallpaperBitmap != null) {
                    Image(
                        bitmap = wallpaperBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(Modifier.fillMaxSize().background(WallpaperDim))
                }
                content()
            }
        }
    }

    fun capture(
        rule: ComposeContentTestRule,
        screen: String,
        widthDp: Int = SCREEN_WIDTH_DP,
        heightDp: Int = SCREEN_HEIGHT_DP,
        wallpaper: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            Frame(widthDp = widthDp, heightDp = heightDp, wallpaper = wallpaper, content = content)
        }
        rule.waitForIdle()
        rule.onNodeWithTag(ROOT_TAG).captureRoboImage(filePath = outputFile(screen).path)
    }

    @Composable
    private fun rememberWallpaper(): ImageBitmap? = remember {
        Thread.currentThread().contextClassLoader
            ?.getResourceAsStream("wallpaper.png")
            ?.use { stream -> BitmapFactory.decodeStream(stream)?.asImageBitmap() }
    }
}
