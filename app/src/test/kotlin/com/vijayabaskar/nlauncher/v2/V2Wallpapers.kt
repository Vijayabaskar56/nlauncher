package com.vijayabaskar.nlauncher.v2

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.theme.wallpaperToneFor
import com.vijayabaskar.nlauncher.ui.home.wallpaperDimAlpha

/**
 * Whether fixtures draw the light wallpaper instead of the dark red one, so a screenshot can
 * show launcher chrome over both ends of what a user might set.
 */
internal val LocalLightWallpaper = staticCompositionLocalOf { false }

/**
 * A wallpaper whose top differs from the rest, so the one ink Home picks for the whole screen sits
 * on the wrong tone under the clock. Null draws the plain dark or light fixture.
 */
internal val LocalMixedWallpaper = staticCompositionLocalOf<MixedWallpaper?> { null }

/**
 * - [LightTop]: a pale sky over a dark night, like the emulator's default. Mostly dark, so Home
 *   draws white ink, and the clock lands on the pale part.
 * - [DarkTop]: a dark band over a pale page. Mostly light, so Home draws dark ink over the band.
 */
enum class MixedWallpaper(val tone: WallpaperTone) {
    LightTop(WallpaperTone.Dark),
    DarkTop(WallpaperTone.Light),
}

private const val LightWallpaperWidth = 1125
private const val LightWallpaperHeight = 2000

/** The dark test wallpaper from resources, a bright pastel one with a near-white band, or a [mixed] one. */
internal fun fixtureWallpaper(light: Boolean, mixed: MixedWallpaper? = null): Bitmap? {
    if (mixed != null) return mixedWallpaper(mixed)
    if (light) return lightWallpaper()
    return Thread.currentThread().contextClassLoader
        ?.getResourceAsStream("wallpaper.png")
        ?.use { stream -> BitmapFactory.decodeStream(stream) }
}

/** The tone Home's fixtures give their ink: a mixed wallpaper's verdict, else the plain fixture's. */
internal fun fixtureTone(light: Boolean, mixed: MixedWallpaper?): WallpaperTone =
    mixed?.tone ?: if (light) WallpaperTone.Light else WallpaperTone.Dark

/** The "Dim wallpaper" percent Home's fixtures draw over their wallpaper; 0 draws none. */
internal val LocalFixtureWallpaperDim = staticCompositionLocalOf { 0 }

/** The light fixture's palest stop, standing in for the primary colour `WallpaperColors` would report. */
private val LightFixturePrimary = Color(0xFFF6F1E7)

/**
 * [fixtureTone] under a dim of [dimPercent], through the production rule. A plain light fixture
 * reports [LightFixturePrimary]'s luminance, as the system would report its primary colour.
 */
internal fun fixtureTone(light: Boolean, mixed: MixedWallpaper?, dimPercent: Int): WallpaperTone {
    val plain = fixtureTone(light, mixed)
    if (dimPercent == 0 || plain == WallpaperTone.Dark) return plain
    return wallpaperToneFor(colorHints = null, primaryLuminance = LightFixturePrimary.luminance(), dim = wallpaperDimAlpha(dimPercent))
}

private fun lightWallpaper(): Bitmap {
    val width = LightWallpaperWidth.toFloat()
    val height = LightWallpaperHeight.toFloat()
    val bitmap = Bitmap.createBitmap(LightWallpaperWidth, LightWallpaperHeight, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width, height,
            intArrayOf(0xFFF6F1E7.toInt(), 0xFFFFFFFF.toInt(), 0xFFD9E7EF.toInt(), 0xFFF3E2D3.toInt()),
            floatArrayOf(0f, 0.35f, 0.7f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    Canvas(bitmap).drawRect(0f, 0f, width, height, paint)
    return bitmap
}

/**
 * The top quarter in one tone with a slanted, wavy edge into the other, so the clock's left digits
 * and the date sit on the top tone and its right end crosses the edge.
 */
private fun mixedWallpaper(kind: MixedWallpaper): Bitmap {
    val width = LightWallpaperWidth.toFloat()
    val height = LightWallpaperHeight.toFloat()
    val bitmap = Bitmap.createBitmap(LightWallpaperWidth, LightWallpaperHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val (top, topEdge, rest) = when (kind) {
        MixedWallpaper.LightTop -> Triple(0xFFF0F0F6.toInt(), 0xFF8FA8E0.toInt(), 0xFF12121C.toInt())
        MixedWallpaper.DarkTop -> Triple(0xFF15161C.toInt(), 0xFF3A2E52.toInt(), 0xFFF4F1EA.toInt())
    }
    canvas.drawColor(rest)
    val band = Path().apply {
        moveTo(0f, 0f)
        lineTo(width, 0f)
        lineTo(width, height * 0.12f)
        cubicTo(width * 0.8f, height * 0.2f, width * 0.55f, height * 0.16f, width * 0.45f, height * 0.24f)
        cubicTo(width * 0.3f, height * 0.33f, width * 0.12f, height * 0.36f, 0f, height * 0.36f)
        close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, 0f, height * 0.36f, intArrayOf(top, top, topEdge), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    }
    canvas.drawPath(band, paint)
    return bitmap
}
