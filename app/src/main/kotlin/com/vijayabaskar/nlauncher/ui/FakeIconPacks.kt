package com.vijayabaskar.nlauncher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.IconRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LARGE_PACK = "com.vijayabaskar.nlauncher.fake.large"
private const val SMALL_PACK = "com.vijayabaskar.nlauncher.fake.small"

/** Variants per base name, so the large pack holds more than ten thousand drawables. */
private const val LARGE_PACK_VARIANTS = 200
private const val SMALL_PACK_SIZE = 24
private const val HUE_DEGREES = 360
private const val TILE_SATURATION = 0.55f
private const val TILE_VALUE = 0.8f
private const val TILE_CORNER_FRACTION = 0.24f
private const val GLYPH_TEXT_FRACTION = 0.5f
private const val GLYPH_COLOR = android.graphics.Color.WHITE

private val baseNames = listOf(
    "calculator", "calendar", "camera", "chrome", "clock", "contacts", "drive", "files", "gallery",
    "gmail", "keep", "maps", "messages", "music", "news", "notes", "phone", "photos", "play_store",
    "podcasts", "settings", "slack", "spotify", "telegram", "translate", "weather", "whatsapp",
    "youtube", "youtube_music", "zoom", "google_maps", "google_photos", "google_lens", "recorder",
    "reddit", "signal", "terminal", "authenticator", "banking", "books", "browser", "compass",
    "downloads", "email", "fitness", "flashlight", "games", "health", "home", "journal", "mail",
    "markets", "netflix", "outlook", "pay", "radio", "reader", "scanner", "shopping", "sound",
)

/**
 * FAKE: stands in for the icon engine until it is merged, because the emulator has no icon pack
 * installed. The large pack has over ten thousand generated drawables, including one duplicate,
 * so the picker's lazy grid, filter and de-duplication can be exercised. Each drawable is drawn as
 * a coloured tile with its initial.
 */
object FakeIconPacks {
    val packs: List<IconPack> = listOf(
        IconPack(packageName = LARGE_PACK, label = "Glyphs (fake, 12k)"),
        IconPack(packageName = SMALL_PACK, label = "Minimal (fake)"),
    )

    suspend fun packIcons(packPackage: String): List<IconRef> = withContext(Dispatchers.Default) {
        when (packPackage) {
            LARGE_PACK -> buildList {
                for (base in baseNames) {
                    add(IconRef(packPackage, base))
                    for (variant in 1..LARGE_PACK_VARIANTS) add(IconRef(packPackage, "${base}_$variant"))
                }
                // Real packs repeat names; the picker must survive it.
                add(IconRef(packPackage, baseNames.first()))
            }
            SMALL_PACK -> baseNames.take(SMALL_PACK_SIZE).map { name -> IconRef(packPackage, name) }
            else -> emptyList()
        }
    }

    suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = withContext(Dispatchers.Default) {
        if (packs.none { pack -> pack.packageName == icon.packPackage }) return@withContext null
        drawTile(icon.drawableName, sizePx)
    }

    private fun drawTile(name: String, sizePx: Int): ImageBitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val hue = Math.floorMod(name.hashCode(), HUE_DEGREES).toFloat()
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.HSVToColor(floatArrayOf(hue, TILE_SATURATION, TILE_VALUE))
        }
        val corner = sizePx * TILE_CORNER_FRACTION
        canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), corner, corner, tilePaint)

        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GLYPH_COLOR
            textSize = sizePx * GLYPH_TEXT_FRACTION
            textAlign = Paint.Align.CENTER
        }
        val baseline = sizePx / 2f - (glyphPaint.descent() + glyphPaint.ascent()) / 2f
        canvas.drawText(name.first().uppercase(), sizePx / 2f, baseline, glyphPaint)
        return bitmap.asImageBitmap()
    }
}
