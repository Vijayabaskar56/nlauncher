package com.vijayabaskar.nlauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.vijayabaskar.nlauncher.apps.ProfileKind

/** The badge's diameter as a share of the icon: large enough to read at row size, clear of the app's mark. */
private const val BADGE_SHARE = 0.44f

/** The ring in the glyph's colour that parts the badge from an icon of the plate's colour. */
private const val RING_SHARE = 0.07f

/** The glyph's box inside the badge, in a 24-unit viewport. */
private const val GLYPH_SHARE = 0.64f
private const val GLYPH_VIEWPORT = 24f
private const val GLYPH_STROKE = 2.4f

/**
 * A work or private-space app's own badge: a monochrome disc at the icon's bottom-end corner
 * with a briefcase or a padlock, in the theme's plate and glyph colours rather than the system's
 * coloured briefcase. The id already tells two profiles apart; this shows the user which is which.
 */
object ProfileBadge {
    /** [icon] with [kind]'s badge; a personal app's icon is returned as it is. */
    fun draw(icon: Bitmap, kind: ProfileKind, plateArgb: Int, glyphArgb: Int): Bitmap {
        if (kind == ProfileKind.Personal) return icon
        val output = icon.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val size = minOf(icon.width, icon.height).toFloat()
        val diameter = size * BADGE_SHARE
        val centerX = icon.width - diameter / 2f
        val centerY = icon.height - diameter / 2f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        fill.color = glyphArgb
        canvas.drawCircle(centerX, centerY, diameter / 2f, fill)
        fill.color = plateArgb
        canvas.drawCircle(centerX, centerY, diameter / 2f - size * RING_SHARE / 2f, fill)

        val glyphBox = diameter * GLYPH_SHARE
        val scale = glyphBox / GLYPH_VIEWPORT
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = GLYPH_STROKE
            color = glyphArgb
        }
        canvas.save()
        canvas.translate(centerX - glyphBox / 2f, centerY - glyphBox / 2f)
        canvas.scale(scale, scale)
        canvas.drawPath(glyphFor(kind), stroke)
        canvas.restore()
        return output
    }

    private fun glyphFor(kind: ProfileKind): Path = when (kind) {
        ProfileKind.Work -> briefcase()
        ProfileKind.Private, ProfileKind.Personal -> padlock()
    }

    private fun briefcase(): Path = Path().apply {
        addRoundRect(RectF(3f, 8f, 21f, 20f), 2.5f, 2.5f, Path.Direction.CW)
        moveTo(9f, 8f)
        lineTo(9f, 5f)
        lineTo(15f, 5f)
        lineTo(15f, 8f)
        moveTo(3f, 13.5f)
        lineTo(21f, 13.5f)
    }

    private fun padlock(): Path = Path().apply {
        addRoundRect(RectF(5f, 11f, 19f, 21f), 2f, 2f, Path.Direction.CW)
        moveTo(8f, 11f)
        lineTo(8f, 7.5f)
        arcTo(RectF(8f, 3.5f, 16f, 11.5f), 180f, 180f)
        lineTo(16f, 11f)
        moveTo(12f, 15f)
        lineTo(12f, 17f)
    }
}
