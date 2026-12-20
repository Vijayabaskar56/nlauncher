package com.vijayabaskar.nlauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF

/** The greyed icon's opacity: clearly out of use, still recognisable. */
private const val GREYED_ALPHA = 150

/** Same disc as [ProfileBadge], so the two read as one family; it sits at the other corner. */
private const val BADGE_SHARE = 0.44f
private const val RING_SHARE = 0.07f

/** Each pause bar's width and height, and the gap between them, as shares of the badge. */
private const val BAR_WIDTH = 0.13f
private const val BAR_HEIGHT = 0.4f
private const val BAR_GAP = 0.12f

/**
 * A suspended app's icon: greyed and faded, with a pause badge at the bottom-start corner in the
 * theme's plate and glyph colours. A paused app stays listed but will not open until unpaused.
 */
object SuspendedBadge {
    fun draw(icon: Bitmap, plateArgb: Int, glyphArgb: Int): Bitmap {
        val output = Bitmap.createBitmap(icon.width, icon.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val grey = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            alpha = GREYED_ALPHA
        }
        canvas.drawBitmap(icon, 0f, 0f, grey)

        val size = minOf(icon.width, icon.height).toFloat()
        val diameter = size * BADGE_SHARE
        val centerX = diameter / 2f
        val centerY = icon.height - diameter / 2f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.color = glyphArgb
        canvas.drawCircle(centerX, centerY, diameter / 2f, fill)
        fill.color = plateArgb
        canvas.drawCircle(centerX, centerY, diameter / 2f - size * RING_SHARE / 2f, fill)

        fill.color = glyphArgb
        val barWidth = diameter * BAR_WIDTH
        val barHeight = diameter * BAR_HEIGHT
        val gap = diameter * BAR_GAP
        val top = centerY - barHeight / 2f
        val radius = barWidth / 2f
        canvas.drawRoundRect(RectF(centerX - gap / 2f - barWidth, top, centerX - gap / 2f, top + barHeight), radius, radius, fill)
        canvas.drawRoundRect(RectF(centerX + gap / 2f, top, centerX + gap / 2f + barWidth, top + barHeight), radius, radius, fill)
        return output
    }
}
