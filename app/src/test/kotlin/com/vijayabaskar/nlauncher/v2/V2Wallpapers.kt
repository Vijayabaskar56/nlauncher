package com.vijayabaskar.nlauncher.v2

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether fixtures draw the light wallpaper instead of the dark red one, so a screenshot can
 * show launcher chrome over both ends of what a user might set.
 */
internal val LocalLightWallpaper = staticCompositionLocalOf { false }

private const val LightWallpaperWidth = 1125
private const val LightWallpaperHeight = 2000

/** The dark test wallpaper from resources, or a bright pastel one with a near-white band. */
internal fun fixtureWallpaper(light: Boolean): Bitmap? {
    if (light) return lightWallpaper()
    return Thread.currentThread().contextClassLoader
        ?.getResourceAsStream("wallpaper.png")
        ?.use { stream -> BitmapFactory.decodeStream(stream) }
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
