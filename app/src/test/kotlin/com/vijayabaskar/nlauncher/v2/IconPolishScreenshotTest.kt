package com.vijayabaskar.nlauncher.v2

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.icons.GeneratedThemedIcon
import com.vijayabaskar.nlauncher.icons.IconArt
import com.vijayabaskar.nlauncher.icons.IconPainter
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.icons.LiveIconArt
import com.vijayabaskar.nlauncher.icons.ProfileBadge
import com.vijayabaskar.nlauncher.icons.SuspendedBadge
import com.vijayabaskar.nlauncher.icons.calendarFace
import com.vijayabaskar.nlauncher.icons.toArt
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/**
 * Batch 12's icons through the real painter, in each theme: forced themed icons beside their
 * originals for icons shaped like real ones (no brand art), legacy icons on their plate, the live
 * clock and calendar, and a suspended app. Opt-in:
 * `./gradlew :app:recordRoborazziDebug --tests '*IconPolishScreenshotTest*'`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class IconPolishScreenshotTest(private val theme: ThemeMode) {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue("icon screenshots record only through recordRoborazziDebug", System.getProperty("roborazzi.test.record") == "true")
    }

    private val suffix = theme.name.lowercase()

    @Test
    fun forcedThemedIcons() {
        V2Screenshot.capture(rule = composeRule, screen = "icons-forced-themed-$suffix", heightDp = 915) {
            Sheet(theme) { style ->
                Caption("Original → themed for every app (circle, squircle)")
                fixtures.forEach { (name, make) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconCell(render(make().toArtForOriginal(), IconShape.Circle))
                        IconCell(render(GeneratedThemedIcon.art(make(), style, name, ICON_PX), IconShape.Circle))
                        IconCell(render(GeneratedThemedIcon.art(make(), style, name, ICON_PX), IconShape.Squircle))
                        Text(name, color = LauncherTheme.colors.textSecondary, fontSize = 12.sp, modifier = Modifier.width(110.dp))
                    }
                }
            }
        }
    }

    @Test
    fun forcedThemedIconsAtPhoneSize() {
        // A Home icon on a phone is drawn at about 190 px; the mask must stay crisp there.
        V2Screenshot.capture(rule = composeRule, screen = "icons-forced-themed-192-$suffix", heightDp = 915) {
            Sheet(theme) { style ->
                Caption("At 192 px, as on a phone's Home")
                fixtures.take(4).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (name, make) ->
                            val bitmap = IconPainter.render(GeneratedThemedIcon.art(make(), style, name, LARGE_PX), LARGE_PX, IconShape.Circle)
                            Image(bitmap = remember(bitmap) { bitmap.asImageBitmap() }, contentDescription = null, modifier = Modifier.size(LARGE_PX.dp))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun liveAndBadgedIcons() {
        V2Screenshot.capture(rule = composeRule, screen = "icons-live-badges-$suffix", heightDp = 620) {
            Sheet(theme) { style ->
                val context = LocalContext.current
                val dot = remember { ResourcesCompat.getFont(context, R.font.doto) }
                val face = calendarFace(LocalDate.of(2026, 12, 20), Locale.UK)
                Caption("Live clock and calendar: plain, themed, squircle")
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconCell(render(LiveIconArt.clock(LocalTime.of(10, 9), style.copy(settings = IconSettings())), IconShape.Circle))
                    IconCell(render(LiveIconArt.clock(LocalTime.of(10, 9), style), IconShape.Circle))
                    IconCell(render(LiveIconArt.clock(LocalTime.of(16, 42), style), IconShape.Squircle))
                    IconCell(render(LiveIconArt.calendar(face, style.copy(settings = IconSettings()), dot), IconShape.Circle))
                    IconCell(render(LiveIconArt.calendar(face, style, dot), IconShape.Circle))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconCell(render(LiveIconArt.calendar(calendarFace(LocalDate.of(2027, 3, 3), Locale.UK), style, dot), IconShape.Squircle))
                    IconCell(render(LiveIconArt.calendar(calendarFace(LocalDate.of(2027, 3, 3), Locale.FRANCE), style, dot), IconShape.Circle))
                    IconCell(render(LiveIconArt.clock(LocalTime.of(10, 9), style), IconShape.System))
                }
                Caption("Suspended: plain, themed, work app")
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val plain = render(video().toArtForOriginal(), IconShape.Circle)
                    val themed = render(GeneratedThemedIcon.art(chat(), style, "Chat", ICON_PX), IconShape.Circle)
                    IconCell(plain)
                    IconCell(SuspendedBadge.draw(plain, style.themedForegroundArgb, style.themedBackgroundArgb))
                    IconCell(SuspendedBadge.draw(themed, style.themedForegroundArgb, style.themedBackgroundArgb))
                    IconCell(
                        SuspendedBadge.draw(
                            ProfileBadge.draw(plain, ProfileKind.Work, style.themedForegroundArgb, style.themedBackgroundArgb),
                            style.themedForegroundArgb,
                            style.themedBackgroundArgb,
                        ),
                    )
                }
                Caption("Legacy icons on their plate: inset 0, 15 and 30; system shape")
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconCell(render(IconPainter.legacyOnPlate(legacySquare(), IconShape.Circle, 0), IconShape.Circle))
                    IconCell(render(IconPainter.legacyOnPlate(legacySquare(), IconShape.Circle, 15), IconShape.Circle))
                    IconCell(render(IconPainter.legacyOnPlate(legacySquare(), IconShape.Circle, 30), IconShape.Circle))
                    IconCell(render(IconPainter.legacyOnPlate(bareLogo(), IconShape.Squircle, 15), IconShape.Squircle))
                    IconCell(render(IconPainter.legacyOnPlate(legacyRound(), IconShape.System, 0), IconShape.System))
                }
            }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes(): List<Array<Any>> = listOf(arrayOf(ThemeMode.Dark), arrayOf(ThemeMode.Light))
    }
}

private const val ICON_PX = 64
private const val LARGE_PX = 180

private fun render(art: IconArt, shape: IconShape): Bitmap = IconPainter.render(art, ICON_PX, shape)

/** An original is drawn as the launcher draws it: legacy icons on their plate. */
private fun Drawable.toArtForOriginal(): IconArt = when (val art = toArt()) {
    is IconArt.Adaptive -> art
    is IconArt.Legacy -> IconPainter.legacyOnPlate(art.drawable, IconShape.Circle, 0)
}

@Composable
private fun Sheet(theme: ThemeMode, content: @Composable (IconStyle) -> Unit) {
    NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
        val colors = LauncherTheme.colors
        val style = IconStyle(
            settings = IconSettings(themedIcons = true, forceThemedIcons = true),
            themedBackgroundArgb = colors.backgroundSecondary.toArgb(),
            themedForegroundArgb = colors.text.toArgb(),
        )
        Column(
            modifier = Modifier.fillMaxSize().background(colors.bg).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content(style)
        }
    }
}

@Composable
private fun Caption(text: String) {
    Spacer(Modifier.height(4.dp))
    Text(text, color = LauncherTheme.colors.text, fontSize = 13.sp)
}

@Composable
private fun IconCell(bitmap: Bitmap) {
    Image(bitmap = remember(bitmap) { bitmap.asImageBitmap() }, contentDescription = null, modifier = Modifier.size(ICON_PX.dp))
}

// Icons drawn in the 108-unit adaptive layer grid, shaped like common real ones.

private const val LAYER_PX = 432
private const val UNIT = LAYER_PX / 108f

private fun layer(draw: Canvas.(Paint) -> Unit): BitmapDrawable {
    val bitmap = Bitmap.createBitmap(LAYER_PX, LAYER_PX, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(UNIT, UNIT)
    canvas.draw(Paint(Paint.ANTI_ALIAS_FLAG))
    return BitmapDrawable(null, bitmap)
}

private fun adaptive(background: Drawable, foreground: Drawable) = AdaptiveIconDrawable(background, foreground)

private fun solid(argb: Int) = ColorDrawable(argb)

/** A white speech bubble on green. */
private fun chat() = adaptive(
    solid(0xFF25D366.toInt()),
    layer { paint ->
        paint.color = 0xFFFFFFFF.toInt()
        drawCircle(54f, 52f, 20f, paint)
        drawPath(Path().apply { moveTo(38f, 62f); lineTo(34f, 76f); lineTo(48f, 70f); close() }, paint)
        paint.color = 0xFF25D366.toInt()
        drawCircle(54f, 52f, 15f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        drawRoundRect(RectF(46f, 46f, 62f, 58f), 4f, 4f, paint)
    },
)

/** Four coloured petals on white. */
private fun pinwheel() = adaptive(
    solid(0xFFFFFFFF.toInt()),
    layer { paint ->
        val colours = listOf(0xFFEA4335, 0xFFFBBC05, 0xFF34A853, 0xFF4285F4).map(Long::toInt)
        colours.forEachIndexed { index, colour ->
            paint.color = colour
            save()
            rotate(index * 90f, 54f, 54f)
            drawPath(Path().apply { moveTo(54f, 54f); lineTo(54f, 34f); quadTo(72f, 34f, 72f, 54f); close() }, paint)
            restore()
        }
    },
)

/** A red rounded button with a white play triangle, on white. */
private fun video() = adaptive(
    solid(0xFFFFFFFF.toInt()),
    layer { paint ->
        paint.color = 0xFFFF0033.toInt()
        drawRoundRect(RectF(30f, 39f, 78f, 69f), 9f, 9f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        drawPath(Path().apply { moveTo(49f, 46f); lineTo(62f, 54f); lineTo(49f, 62f); close() }, paint)
    },
)

/** A white outline camera on a warm gradient. */
private fun camera() = adaptive(
    layer { paint ->
        paint.shader = LinearGradient(0f, 108f, 108f, 0f, 0xFFFEDA75.toInt(), 0xFF962FBF.toInt(), Shader.TileMode.CLAMP)
        drawRect(0f, 0f, 108f, 108f, paint)
    },
    layer { paint ->
        paint.color = 0xFFFFFFFF.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        drawRoundRect(RectF(36f, 36f, 72f, 72f), 10f, 10f, paint)
        drawCircle(54f, 54f, 8.5f, paint)
        paint.style = Paint.Style.FILL
        drawCircle(64f, 44f, 2.4f, paint)
    },
)

/** Everything in an opaque foreground: a blue square with a white envelope, over black. */
private fun fullBleed() = adaptive(
    solid(0xFF000000.toInt()),
    layer { paint ->
        paint.color = 0xFF1A73E8.toInt()
        drawRect(0f, 0f, 108f, 108f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        drawRoundRect(RectF(36f, 42f, 72f, 66f), 3f, 3f, paint)
        paint.color = 0xFF1A73E8.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        drawPath(Path().apply { moveTo(37f, 44f); lineTo(54f, 57f); lineTo(71f, 44f) }, paint)
    },
)

/** White letters on teal. */
private fun lettering() = adaptive(
    solid(0xFF00897B.toInt()),
    layer { paint ->
        paint.color = 0xFFFFFFFF.toInt()
        paint.textSize = 30f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        drawText("Aa", 54f, 64f, paint)
    },
)

/** A pale grey mark on white, the hard case for any threshold. */
private fun faint() = adaptive(
    solid(0xFFFFFFFF.toInt()),
    layer { paint ->
        paint.color = 0xFFC8CCD0.toInt()
        drawRoundRect(RectF(38f, 38f, 70f, 70f), 6f, 6f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        drawRect(46f, 46f, 62f, 62f, paint)
    },
)

private fun legacy(draw: Canvas.(Paint) -> Unit): BitmapDrawable {
    val bitmap = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(288 / 48f, 288 / 48f)
    canvas.draw(Paint(Paint.ANTI_ALIAS_FLAG))
    return BitmapDrawable(null, bitmap)
}

/** An old round icon: a white disc with a soft shadow and a coloured mark. */
private fun legacyRound() = legacy { paint ->
    paint.color = 0x33000000
    drawCircle(24.6f, 25.4f, 22f, paint)
    paint.color = 0xFFFFFFFF.toInt()
    drawCircle(24f, 24f, 21f, paint)
    paint.color = 0xFF6A1B9A.toInt()
    drawPath(Path().apply { moveTo(14f, 16f); lineTo(19f, 33f); lineTo(24f, 22f); lineTo(29f, 33f); lineTo(34f, 16f) }, paint.apply { style = Paint.Style.STROKE; strokeWidth = 3.2f; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND })
}

/** An old full-bleed square icon with its own corners. */
private fun legacySquare() = legacy { paint ->
    paint.color = 0xFF1B2A49.toInt()
    drawRoundRect(RectF(2f, 2f, 46f, 46f), 9f, 9f, paint)
    paint.color = 0xFFFFC107.toInt()
    drawPath(
        Path().apply {
            moveTo(24f, 11f); lineTo(27.5f, 20f); lineTo(37f, 20.5f); lineTo(29.5f, 26.5f); lineTo(32f, 36f)
            lineTo(24f, 30.5f); lineTo(16f, 36f); lineTo(18.5f, 26.5f); lineTo(11f, 20.5f); lineTo(20.5f, 20f); close()
        },
        paint,
    )
}

/** A bare logo with nothing behind it. */
private fun bareLogo() = legacy { paint ->
    paint.color = 0xFFFF6D00.toInt()
    drawPath(Path().apply { moveTo(24f, 6f); quadTo(38f, 22f, 34f, 32f); quadTo(30f, 42f, 24f, 42f); quadTo(14f, 42f, 14f, 31f); quadTo(14f, 20f, 24f, 6f) }, paint)
    paint.color = 0xFFFFD180.toInt()
    drawCircle(24f, 33f, 5f, paint)
}

private val fixtures: List<Pair<String, () -> Drawable>> = listOf(
    "Chat" to ::chat,
    "Pinwheel" to ::pinwheel,
    "Video" to ::video,
    "Camera" to ::camera,
    "Full bleed" to ::fullBleed,
    "Lettering" to ::lettering,
    "Faint mark" to ::faint,
    "Legacy round" to ::legacyRound,
    "Legacy square" to ::legacySquare,
    "Bare logo" to ::bareLogo,
)
