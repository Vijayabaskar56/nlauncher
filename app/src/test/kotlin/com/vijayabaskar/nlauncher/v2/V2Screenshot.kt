package com.vijayabaskar.nlauncher.v2

import android.graphics.Bitmap
import android.graphics.Canvas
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
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File

/**
 * Renders a v2 screen or component sheet at exact DP size and density 1.0 (1 dp = 1 px) into
 * `app/src/test/screenshots/v2/<screen>.png`. `testDebugUnitTest` verifies the committed baseline
 * there; `recordRoborazziDebug` rewrites it.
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

    /**
     * The baselines are recorded on a Mac and must match exactly there. GitHub checks them on Linux,
     * which rounds shadows and blends up to 5 of 255 away per channel; 0.04 allows about 6.
     */
    private val compareOptions = if (System.getProperty("os.name") == "Linux") {
        RoborazziOptions.CompareOptions(imageComparator = SimpleImageComparator(maxDistance = 0.04f))
    } else {
        RoborazziOptions.CompareOptions()
    }

    fun outputFile(screen: String): File =
        File("src/test/screenshots/v2/$screen.png").absoluteFile

    @Composable
    fun Frame(
        widthDp: Int,
        heightDp: Int,
        wallpaper: Boolean,
        blurredWallpaper: Boolean = false,
        lightWallpaper: Boolean = false,
        mixedWallpaper: MixedWallpaper? = null,
        density: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        val wallpaperBitmap = if (wallpaper) rememberWallpaper(widthDp, heightDp, blurredWallpaper, lightWallpaper, mixedWallpaper) else null
        CompositionLocalProvider(
            LocalDensity provides Density(density, 1f),
            LocalLightWallpaper provides lightWallpaper,
            LocalMixedWallpaper provides mixedWallpaper,
        ) {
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
                        contentScale = if (blurredWallpaper) ContentScale.FillBounds else ContentScale.Crop,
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
        blurredWallpaper: Boolean = false,
        lightWallpaper: Boolean = false,
        mixedWallpaper: MixedWallpaper? = null,
        density: Float = 1f,
        interact: ComposeContentTestRule.() -> Unit = {},
        settleAfterInteract: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            Frame(
                widthDp = widthDp,
                heightDp = heightDp,
                wallpaper = wallpaper,
                blurredWallpaper = blurredWallpaper,
                lightWallpaper = lightWallpaper,
                mixedWallpaper = mixedWallpaper,
                density = density,
                content = content,
            )
        }
        rule.waitForIdle()
        rule.interact()
        if (settleAfterInteract) rule.waitForIdle()
        rule.onNodeWithTag(ROOT_TAG).captureRoboImage(
            filePath = outputFile(screen + wallpaperSuffix(lightWallpaper, mixedWallpaper)).path,
            roborazziOptions = RoborazziOptions(compareOptions = compareOptions),
        )
    }

    /** Captures every window on screen: a dialog or sheet is its own window, which [capture]'s root node misses. */
    @OptIn(ExperimentalRoborazziApi::class)
    fun captureScreen(screen: String) = captureScreenRoboImage(
        filePath = outputFile(screen).path,
        roborazziOptions = RoborazziOptions(compareOptions = compareOptions),
    )

    private fun wallpaperSuffix(light: Boolean, mixed: MixedWallpaper?): String = when {
        mixed == MixedWallpaper.LightTop -> "-mixed-wallpaper"
        mixed == MixedWallpaper.DarkTop -> "-mixed-dark-top-wallpaper"
        light -> "-light-wallpaper"
        else -> ""
    }

    @Composable
    private fun rememberWallpaper(widthDp: Int, heightDp: Int, blurred: Boolean, light: Boolean, mixed: MixedWallpaper?): ImageBitmap? =
        remember(widthDp, heightDp, blurred, light, mixed) {
            val source = fixtureWallpaper(light, mixed) ?: return@remember null
            if (!blurred) {
                source.asImageBitmap()
            } else {
                boxBlurredCrop(source, widthDp, heightDp).asImageBitmap()
            }
        }

    /** Center-crops the wallpaper to the screen like ContentScale.Crop, then blurs it for the shell. */
    private fun boxBlurredCrop(source: Bitmap, width: Int, height: Int): Bitmap {
        val scale = maxOf(width.toFloat() / source.width, height.toFloat() / source.height)
        val scaledWidth = (source.width * scale).toInt().coerceAtLeast(width)
        val scaledHeight = (source.height * scale).toInt().coerceAtLeast(height)
        val scaled = Bitmap.createScaledBitmap(source, scaledWidth, scaledHeight, true)
        val cropLeft = ((scaledWidth - width) / 2).coerceAtLeast(0)
        val cropTop = ((scaledHeight - height) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(cropped).drawBitmap(scaled, -cropLeft.toFloat(), -cropTop.toFloat(), null)
        val pixels = IntArray(width * height)
        cropped.getPixels(pixels, 0, width, 0, 0, width, height)
        var rgb = FloatArray(width * height * 3)
        for (i in pixels.indices) {
            val color = pixels[i]
            rgb[i * 3] = ((color shr 16) and 0xFF).toFloat()
            rgb[i * 3 + 1] = ((color shr 8) and 0xFF).toFloat()
            rgb[i * 3 + 2] = (color and 0xFF).toFloat()
        }
        val buffer = FloatArray(width * height * 3)
        repeat(3) {
            boxBlur(rgb, buffer, width, height, horizontal = true)
            boxBlur(buffer, rgb, width, height, horizontal = false)
        }
        for (i in pixels.indices) {
            val r = rgb[i * 3].toInt().coerceIn(0, 255)
            val g = rgb[i * 3 + 1].toInt().coerceIn(0, 255)
            val b = rgb[i * 3 + 2].toInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        cropped.setPixels(pixels, 0, width, 0, 0, width, height)
        return cropped
    }

    private fun boxBlur(source: FloatArray, target: FloatArray, width: Int, height: Int, horizontal: Boolean) {
        val radius = 9
        val window = radius * 2 + 1
        val lineCount = if (horizontal) height else width
        val lineLength = if (horizontal) width else height
        for (line in 0 until lineCount) {
            val base = if (horizontal) line * width else line
            fun offset(index: Int): Int {
                val clamped = index.coerceIn(0, lineLength - 1)
                val pixel = if (horizontal) base + clamped else base + clamped * width
                return pixel * 3
            }
            var sumR = 0f
            var sumG = 0f
            var sumB = 0f
            for (k in -radius..radius) {
                val o = offset(k)
                sumR += source[o]
                sumG += source[o + 1]
                sumB += source[o + 2]
            }
            for (position in 0 until lineLength) {
                val out = offset(position)
                target[out] = sumR / window
                target[out + 1] = sumG / window
                target[out + 2] = sumB / window
                val leaving = offset(position - radius)
                val entering = offset(position + radius + 1)
                sumR += source[entering] - source[leaving]
                sumG += source[entering + 1] - source[leaving + 1]
                sumB += source[entering + 2] - source[leaving + 2]
            }
        }
    }
}
