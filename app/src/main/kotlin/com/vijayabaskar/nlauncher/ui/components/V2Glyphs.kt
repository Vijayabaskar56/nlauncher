package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The bundled line glyphs for v2 components. Components take icon slots, so screens can pass their own. */
object V2Glyphs {
    val Signal: ImageVector = v2Glyph("signal") {
        moveTo(4f, 19f); lineTo(4f, 15f)
        moveTo(9.3f, 19f); lineTo(9.3f, 11f)
        moveTo(14.7f, 19f); lineTo(14.7f, 7f)
        moveTo(20f, 19f); lineTo(20f, 4f)
    }

    val Wifi: ImageVector = v2Glyph("wifi") {
        moveTo(3.5f, 9.5f)
        curveTo(8.2f, 5f, 15.8f, 5f, 20.5f, 9.5f)
        moveTo(6.5f, 13f)
        curveTo(9.6f, 10f, 14.4f, 10f, 17.5f, 13f)
        moveTo(9.5f, 16.5f)
        curveTo(11f, 15f, 13f, 15f, 14.5f, 16.5f)
        moveTo(12f, 20f); lineTo(12f, 20f)
    }

    val Battery: ImageVector = v2Glyph("battery") {
        moveTo(4f, 8f); lineTo(17f, 8f); lineTo(17f, 16f); lineTo(4f, 16f); close()
        moveTo(20f, 10f); lineTo(20f, 14f)
    }

    val Mic: ImageVector = v2Glyph("mic") {
        moveTo(12f, 4f)
        arcToRelative(3f, 3f, 0f, false, true, 3f, 3f)
        lineTo(15f, 11f)
        arcToRelative(3f, 3f, 0f, false, true, -6f, 0f)
        lineTo(9f, 7f)
        arcToRelative(3f, 3f, 0f, false, true, 3f, -3f)
        moveTo(6f, 11f)
        curveTo(6f, 15.2f, 8.7f, 17.5f, 12f, 17.5f)
        curveTo(15.3f, 17.5f, 18f, 15.2f, 18f, 11f)
        moveTo(12f, 17.5f); lineTo(12f, 21f)
        moveTo(8.5f, 21f); lineTo(15.5f, 21f)
    }

    val Return: ImageVector = v2Glyph("return") {
        moveTo(19f, 5f)
        lineTo(19f, 12f)
        lineTo(7f, 12f)
        moveTo(11f, 8f)
        lineTo(7f, 12f)
        lineTo(11f, 16f)
    }

    val ArrowLeft: ImageVector = v2Glyph("arrow-left", autoMirror = true) {
        moveTo(19f, 12f); lineTo(5f, 12f)
        moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
    }

    val Search: ImageVector = v2Glyph("search") {
        moveTo(9.2f, 3.8f)
        arcToRelative(5.4f, 5.4f, 0f, true, true, 0f, 10.8f)
        arcToRelative(5.4f, 5.4f, 0f, true, true, 0f, -10.8f)
        moveTo(13.3f, 13.3f); lineTo(18.5f, 18.5f)
    }

    val Chromecast: ImageVector = v2Glyph("cast") {
        moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 18f); lineTo(14f, 18f)
        moveTo(4f, 12f); lineTo(4f, 18f)
        moveTo(4f, 14.5f)
        curveTo(6f, 14.5f, 7.5f, 16f, 7.5f, 18f)
        moveTo(4f, 11f)
        curveTo(7.9f, 11f, 11f, 14.1f, 11f, 18f)
    }

    val Chrome: ImageVector = v2Glyph("chrome") {
        moveTo(12f, 3f)
        arcToRelative(9f, 9f, 0f, true, true, 0f, 18f)
        arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
        moveTo(12f, 8f)
        arcToRelative(4f, 4f, 0f, true, true, 0f, 8f)
        arcToRelative(4f, 4f, 0f, true, true, 0f, -8f)
        moveTo(12f, 3f); lineTo(16f, 10f)
        moveTo(20.6f, 8f); lineTo(12f, 8f)
        moveTo(20.6f, 16f); lineTo(16f, 10f)
        moveTo(12f, 21f); lineTo(16f, 14f)
        moveTo(3.4f, 16f); lineTo(12f, 16f)
        moveTo(3.4f, 8f); lineTo(8f, 14f)
        moveTo(12f, 3f); lineTo(8f, 10f)
    }

    val Mail: ImageVector = v2Glyph("mail") {
        moveTo(3.5f, 6f); lineTo(20.5f, 6f); lineTo(20.5f, 18f); lineTo(3.5f, 18f); close()
        moveTo(4f, 7f); lineTo(12f, 13f); lineTo(20f, 7f)
    }

    val Star: ImageVector = v2Glyph("star") {
        moveTo(12f, 3.8f); lineTo(14.5f, 9f); lineTo(20.2f, 9.7f); lineTo(16f, 13.6f)
        lineTo(17.2f, 19.3f); lineTo(12f, 16.5f); lineTo(6.8f, 19.3f); lineTo(8f, 13.6f)
        lineTo(3.8f, 9.7f); lineTo(9.5f, 9f); close()
    }

    val Grid: ImageVector = v2Glyph("grid") {
        moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
        moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
        moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
        moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
    }

    val Palette: ImageVector = v2Glyph("palette") {
        moveTo(12f, 3.5f)
        curveTo(6.8f, 3.5f, 3.5f, 7.2f, 3.5f, 12f)
        curveTo(3.5f, 16.7f, 7f, 20.5f, 11.5f, 20.5f)
        curveTo(13.2f, 20.5f, 14.2f, 19.4f, 14.2f, 18f)
        curveTo(14.2f, 16.7f, 15.1f, 16f, 16.4f, 16f)
        lineTo(18.2f, 16f)
        curveTo(20f, 16f, 20.5f, 14.4f, 20.5f, 12.8f)
        curveTo(20.5f, 7.5f, 16.8f, 3.5f, 12f, 3.5f)
        close()
        moveTo(8f, 9.5f); arcToRelative(1f, 1f, 0f, true, true, 0f, 2f); arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
        moveTo(12f, 7f); arcToRelative(1f, 1f, 0f, true, true, 0f, 2f); arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
        moveTo(16f, 9.5f); arcToRelative(1f, 1f, 0f, true, true, 0f, 2f); arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
    }

    val ChevronRight: ImageVector = v2Glyph("chevron-right", autoMirror = true) {
        moveTo(9f, 5.5f); lineTo(15.5f, 12f); lineTo(9f, 18.5f)
    }

    val Settings: ImageVector = v2Glyph("settings") {
        moveTo(12f, 8.5f); arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, 7f); arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, -7f)
        moveTo(12f, 3.5f); lineTo(12f, 6f); moveTo(12f, 18f); lineTo(12f, 20.5f)
        moveTo(3.5f, 12f); lineTo(6f, 12f); moveTo(18f, 12f); lineTo(20.5f, 12f)
        moveTo(6f, 6f); lineTo(7.8f, 7.8f); moveTo(16.2f, 16.2f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(16.2f, 7.8f); moveTo(7.8f, 16.2f); lineTo(6f, 18f)
    }

    val Home: ImageVector = v2Glyph("home") {
        moveTo(4f, 11f); lineTo(12f, 4f); lineTo(20f, 11f)
        lineTo(20f, 20f); lineTo(14.5f, 20f); lineTo(14.5f, 14.5f); lineTo(9.5f, 14.5f)
        lineTo(9.5f, 20f); lineTo(4f, 20f); close()
    }

    val Bell: ImageVector = v2Glyph("bell") {
        moveTo(4.5f, 18f); lineTo(19.5f, 18f)
        moveTo(6.5f, 18f); lineTo(6.5f, 11.5f)
        curveTo(6.5f, 7.2f, 8.8f, 4.5f, 12f, 4.5f)
        curveTo(15.2f, 4.5f, 17.5f, 7.2f, 17.5f, 11.5f)
        lineTo(17.5f, 18f)
        moveTo(12f, 2.5f); lineTo(12f, 4.5f)
        moveTo(10f, 20.5f); curveTo(10.6f, 22f, 13.4f, 22f, 14f, 20.5f)
    }

    val Cloud: ImageVector = v2Glyph("cloud") {
        moveTo(6.2f, 18.5f)
        curveTo(3.5f, 18.5f, 1.5f, 16.4f, 1.5f, 13.8f)
        curveTo(1.5f, 11.5f, 3f, 9.8f, 5.2f, 9.4f)
        curveTo(5.6f, 6.2f, 8.2f, 4f, 11.5f, 4f)
        curveTo(15f, 4f, 17.8f, 6.2f, 18.2f, 9.8f)
        curveTo(20.8f, 10f, 22.5f, 11.8f, 22.5f, 14.2f)
        curveTo(22.5f, 16.6f, 20.8f, 18.5f, 18f, 18.5f)
        lineTo(6.2f, 18.5f)
        close()
        moveTo(12f, 19.5f); lineTo(12f, 10.5f)
        moveTo(8.5f, 14f); lineTo(12f, 10.5f); lineTo(15.5f, 14f)
    }

    val Info: ImageVector = v2Glyph("info") {
        moveTo(12f, 3f); arcToRelative(9f, 9f, 0f, true, true, 0f, 18f); arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
        moveTo(12f, 11f); lineTo(12f, 16.5f)
        moveTo(12f, 7.5f); lineTo(12f, 7.5f)
    }

    val Tag: ImageVector = v2Glyph("tag") {
        moveTo(4f, 4f); lineTo(11f, 4f); lineTo(20f, 13f); lineTo(13f, 20f); lineTo(4f, 11f); close()
        moveTo(8f, 7f); arcToRelative(1f, 1f, 0f, true, true, 0f, 2f); arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
    }

    val Check: ImageVector = v2Glyph("check") {
        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
    }

    val Play: ImageVector = v2Glyph("play") {
        moveTo(7f, 4.5f); lineTo(19f, 12f); lineTo(7f, 19.5f); close()
    }

    val Gallery: ImageVector = v2Glyph("gallery") {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
        moveTo(5.5f, 16f); lineTo(9.5f, 12f); lineTo(13f, 15f); lineTo(16f, 11.5f); lineTo(19f, 16f)
        moveTo(9f, 9f); arcToRelative(1f, 1f, 0f, true, true, 0f, 2f); arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
    }

    val Flashlight: ImageVector = v2Glyph("flashlight") {
        moveTo(8f, 3.5f); lineTo(16f, 3.5f); lineTo(15f, 9f); lineTo(9f, 9f); close()
        moveTo(9f, 9f); lineTo(9f, 20f); lineTo(15f, 20f); lineTo(15f, 9f)
        moveTo(12f, 12f); lineTo(12f, 15f)
    }

    val Note: ImageVector = v2Glyph("note") {
        moveTo(5f, 4f); lineTo(19f, 4f); lineTo(19f, 20f); lineTo(5f, 20f); close()
        moveTo(8f, 8.5f); lineTo(16f, 8.5f); moveTo(8f, 12f); lineTo(16f, 12f); moveTo(8f, 15.5f); lineTo(13f, 15.5f)
    }

    val Timer: ImageVector = v2Glyph("timer") {
        moveTo(12f, 6f); arcToRelative(7f, 7f, 0f, true, true, 0f, 14f); arcToRelative(7f, 7f, 0f, true, true, 0f, -14f)
        moveTo(12f, 9.5f); lineTo(12f, 13f); lineTo(14.5f, 15f)
        moveTo(9.5f, 3.5f); lineTo(14.5f, 3.5f)
    }

    val Calculator: ImageVector = v2Glyph("calculator") {
        moveTo(6f, 3.5f); lineTo(18f, 3.5f); lineTo(18f, 20.5f); lineTo(6f, 20.5f); close()
        moveTo(8.5f, 7f); lineTo(15.5f, 7f)
        moveTo(9f, 11.5f); lineTo(9f, 11.5f); moveTo(12f, 11.5f); lineTo(12f, 11.5f); moveTo(15f, 11.5f); lineTo(15f, 11.5f)
        moveTo(9f, 15.5f); lineTo(9f, 15.5f); moveTo(12f, 15.5f); lineTo(12f, 15.5f); moveTo(15f, 15.5f); lineTo(15f, 15.5f)
    }

    val Shift: ImageVector = v2Glyph("shift") {
        moveTo(12f, 4f); lineTo(20f, 12.5f); lineTo(15.5f, 12.5f); lineTo(15.5f, 20f); lineTo(8.5f, 20f)
        lineTo(8.5f, 12.5f); lineTo(4f, 12.5f); close()
    }

    val Backspace: ImageVector = v2Glyph("backspace") {
        moveTo(9f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(9f, 19f); lineTo(4f, 12f); close()
        moveTo(12f, 9f); lineTo(17f, 15f); moveTo(17f, 9f); lineTo(12f, 15f)
    }

    val MoreDots: ImageVector = v2Glyph("more-dots") {
        moveTo(6f, 6f); lineTo(6f, 6f); moveTo(12f, 6f); lineTo(12f, 6f); moveTo(18f, 6f); lineTo(18f, 6f)
        moveTo(6f, 12f); lineTo(6f, 12f); moveTo(12f, 12f); lineTo(12f, 12f); moveTo(18f, 12f); lineTo(18f, 12f)
        moveTo(6f, 18f); lineTo(6f, 18f); moveTo(12f, 18f); lineTo(12f, 18f); moveTo(18f, 18f); lineTo(18f, 18f)
    }

    /** Three stacked dots, each a small stroked ring so it reads at 20 dp, unlike [MoreDots]. */
    val MoreVertical: ImageVector = v2Glyph("more-vertical") {
        moveTo(12f, 4.25f); arcToRelative(1.25f, 1.25f, 0f, true, true, 0f, 2.5f); arcToRelative(1.25f, 1.25f, 0f, true, true, 0f, -2.5f)
        moveTo(12f, 10.75f); arcToRelative(1.25f, 1.25f, 0f, true, true, 0f, 2.5f); arcToRelative(1.25f, 1.25f, 0f, true, true, 0f, -2.5f)
        moveTo(12f, 17.25f); arcToRelative(1.25f, 1.25f, 0f, true, true, 0f, 2.5f); arcToRelative(1.25f, 1.25f, 0f, true, true, 0f, -2.5f)
    }

    val Globe: ImageVector = v2Glyph("globe") {
        moveTo(12f, 4f); arcToRelative(8f, 8f, 0f, true, true, 0f, 16f); arcToRelative(8f, 8f, 0f, true, true, 0f, -16f)
        moveTo(4f, 12f); lineTo(20f, 12f)
        moveTo(12f, 4f); arcToRelative(4f, 8f, 0f, true, true, 0f, 16f); arcToRelative(4f, 8f, 0f, true, true, 0f, -16f)
    }

    val Folder: ImageVector = v2Glyph("folder") {
        moveTo(3.5f, 6f); lineTo(9.5f, 6f); lineTo(11.5f, 8.5f); lineTo(20.5f, 8.5f); lineTo(20.5f, 18.5f); lineTo(3.5f, 18.5f); close()
    }

    val Remove: ImageVector = v2Glyph("remove") {
        moveTo(6f, 12f); lineTo(18f, 12f)
    }

    val Copy: ImageVector = v2Glyph("copy") {
        moveTo(9f, 9f); lineTo(19f, 9f); lineTo(19f, 20f); lineTo(9f, 20f); close()
        moveTo(15f, 9f); lineTo(15f, 4f); lineTo(5f, 4f); lineTo(5f, 15f); lineTo(9f, 15f)
    }

    val Send: ImageVector = v2Glyph("send") {
        moveTo(4f, 5f); lineTo(20f, 12f); lineTo(4f, 19f); lineTo(7.5f, 12f); close()
        moveTo(7.5f, 12f); lineTo(20f, 12f)
    }

    val Edit: ImageVector = v2Glyph("edit") {
        moveTo(4f, 20f); lineTo(4f, 16f); lineTo(15f, 5f); lineTo(19f, 9f); lineTo(8f, 20f); close()
        moveTo(12.5f, 7.5f); lineTo(16.5f, 11.5f)
    }

    val Calendar: ImageVector = v2Glyph("calendar") {
        moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 20f); lineTo(4f, 20f); close()
        moveTo(4f, 10f); lineTo(20f, 10f)
        moveTo(8f, 3.5f); lineTo(8f, 7f); moveTo(16f, 3.5f); lineTo(16f, 7f)
    }

    val Contact: ImageVector = v2Glyph("contact") {
        moveTo(12f, 4f); arcToRelative(4f, 4f, 0f, true, true, 0f, 8f); arcToRelative(4f, 4f, 0f, true, true, 0f, -8f)
        moveTo(4.5f, 20f); curveTo(4.5f, 16.5f, 7.5f, 14.5f, 12f, 14.5f); curveTo(16.5f, 14.5f, 19.5f, 16.5f, 19.5f, 20f)
    }

    val Monochrome: ImageVector = ImageVector.Builder(
        name = "monochrome",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = SolidColor(Color.Black),
        pathBuilder = {
            moveTo(12f, 3f)
            arcToRelative(9f, 9f, 0f, false, false, 0f, 18f)
            close()
        },
    ).path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.5f,
        pathBuilder = {
            moveTo(12f, 3f)
            arcToRelative(9f, 9f, 0f, true, true, 0f, 18f)
            arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
        },
    ).build()

    val Gestures: ImageVector = v2Glyph("gestures") {
        moveTo(8.8f, 11.2f)
        lineTo(8.8f, 5.6f)
        arcToRelative(1.3f, 1.3f, 0f, false, true, 2.6f, 0f)
        lineTo(11.4f, 11f)
        moveTo(11.4f, 10.6f)
        arcToRelative(1.3f, 1.3f, 0f, false, true, 2.6f, 0f)
        lineTo(14f, 12f)
        moveTo(14f, 11.8f)
        arcToRelative(1.3f, 1.3f, 0f, false, true, 2.6f, 0f)
        lineTo(16.6f, 15.2f)
        curveTo(16.6f, 18f, 15f, 20f, 12.2f, 20f)
        curveTo(9.8f, 20f, 8.4f, 18.6f, 7.2f, 16.6f)
        lineTo(6.2f, 14.4f)
        arcToRelative(1.2f, 1.2f, 0f, false, true, 2f, -1.3f)
        lineTo(8.8f, 14f)
        moveTo(5.2f, 8.6f)
        curveTo(5.6f, 6.4f, 7f, 5f, 8.8f, 4.4f)
        moveTo(15.2f, 4.4f)
        curveTo(17f, 5f, 18.4f, 6.4f, 18.8f, 8.6f)
        moveTo(18.8f, 8.6f)
        lineTo(17.4f, 7.4f)
        moveTo(18.8f, 8.6f)
        lineTo(20f, 7.2f)
        moveTo(5.2f, 8.6f)
        lineTo(6.6f, 7.4f)
        moveTo(5.2f, 8.6f)
        lineTo(4f, 7.2f)
    }

    val Widgets: ImageVector = v2Glyph("widgets") {
        moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
        moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
        moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
        moveTo(16f, 3.4f); lineTo(19.7f, 7.1f); lineTo(16f, 10.8f); lineTo(12.3f, 7.1f); close()
    }

    val DotMatrix: ImageVector = filledGlyph("dot-matrix") {
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val x = 5f + col * 7f
                val y = 5f + row * 7f
                moveTo(x - 1.6f, y)
                arcToRelative(1.6f, 1.6f, 0f, true, true, 3.2f, 0f)
                arcToRelative(1.6f, 1.6f, 0f, true, true, -3.2f, 0f)
            }
        }
    }

    val CornerRadius: ImageVector = v2Glyph("corner-radius") {
        moveTo(4f, 6.5f); lineTo(4f, 4f)
        moveTo(8f, 4f); lineTo(10.5f, 4f)
        moveTo(14.5f, 4f); lineTo(17f, 4f)
        curveTo(19f, 4f, 20f, 5f, 20f, 7f)
        lineTo(20f, 9.5f)
        moveTo(20f, 13.5f); lineTo(20f, 16f)
        moveTo(20f, 20f); lineTo(17.5f, 20f)
        moveTo(13.5f, 20f); lineTo(11f, 20f)
        moveTo(7f, 20f); lineTo(4f, 20f)
        moveTo(4f, 17.5f); lineTo(4f, 15f)
        moveTo(4f, 11f); lineTo(4f, 8.5f)
    }

    val ShapeCircle: ImageVector = v2Glyph("shape-circle") {
        moveTo(12f, 3f)
        arcToRelative(9f, 9f, 0f, true, true, 0f, 18f)
        arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
    }

    val TypeGlyph: ImageVector = v2Glyph("type") {
        moveTo(9.5f, 5f); lineTo(20.5f, 5f)
        moveTo(14.8f, 5f); lineTo(14.8f, 19.5f)
        moveTo(2.5f, 10.5f); lineTo(9.5f, 10.5f)
        moveTo(6.5f, 10.5f); lineTo(6.5f, 19.5f)
    }

    val Labels: ImageVector = v2Glyph("labels") {
        moveTo(3.2f, 5.4f); lineTo(13.8f, 5.4f); lineTo(20.2f, 12f); lineTo(13.8f, 18.6f); lineTo(3.2f, 18.6f); close()
    }

    val BriefLines: ImageVector = v2Glyph("brief-lines") {
        moveTo(5f, 9.2f); lineTo(18f, 9.2f)
        moveTo(5f, 13.6f); lineTo(11.5f, 13.6f)
    }

    val StackedRows: ImageVector = v2Glyph("stacked-rows") {
        moveTo(3f, 14f); lineTo(3f, 3f); lineTo(13f, 3f)
        moveTo(7.2f, 18.6f); lineTo(7.2f, 7f); lineTo(16.2f, 7f)
        moveTo(10.2f, 13.2f); lineTo(10.2f, 12.7f)
        curveTo(10.2f, 11.3f, 11.3f, 10.2f, 12.7f, 10.2f)
        lineTo(18.3f, 10.2f)
        curveTo(19.7f, 10.2f, 20.8f, 11.3f, 20.8f, 12.7f)
        lineTo(20.8f, 18.3f)
        curveTo(20.8f, 19.7f, 19.7f, 20.8f, 18.3f, 20.8f)
        lineTo(12.7f, 20.8f)
        curveTo(11.3f, 20.8f, 10.2f, 19.7f, 10.2f, 18.3f)
        close()
    }

    val Map: ImageVector = v2Glyph("map") {
        moveTo(3.5f, 6.5f); lineTo(9f, 4.5f); lineTo(15f, 7f); lineTo(20.5f, 5f); lineTo(20.5f, 17.5f)
        lineTo(15f, 19.5f); lineTo(9f, 17f); lineTo(3.5f, 19f); close()
        moveTo(9f, 4.5f); lineTo(9f, 17f)
        moveTo(15f, 7f); lineTo(15f, 19.5f)
    }

    val Music: ImageVector = v2Glyph("music") {
        moveTo(9f, 18f); lineTo(9f, 5.5f); lineTo(19f, 3.5f); lineTo(19f, 15.5f)
        moveTo(9f, 18f); arcToRelative(2.5f, 2f, 0f, true, true, -5f, 0f); arcToRelative(2.5f, 2f, 0f, true, true, 5f, 0f)
        moveTo(19f, 15.5f); arcToRelative(2.5f, 2f, 0f, true, true, -5f, 0f); arcToRelative(2.5f, 2f, 0f, true, true, 5f, 0f)
        moveTo(9f, 9f); lineTo(19f, 7f)
    }

    val Camera: ImageVector = v2Glyph("camera") {
        moveTo(4f, 7.5f); lineTo(8.5f, 7.5f); lineTo(10f, 5f); lineTo(14f, 5f); lineTo(15.5f, 7.5f); lineTo(20f, 7.5f)
        lineTo(20f, 19f); lineTo(4f, 19f); close()
        moveTo(12f, 10f); arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, 7f); arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, -7f)
    }

    val CircleMinus: ImageVector = v2Glyph("circle-minus") {
        moveTo(12f, 4f); arcToRelative(8f, 8f, 0f, true, true, 0f, 16f); arcToRelative(8f, 8f, 0f, true, true, 0f, -16f)
        moveTo(8f, 12f); lineTo(16f, 12f)
    }

    val Navigation: ImageVector = v2Glyph("navigation") {
        moveTo(12f, 3.5f); lineTo(19.5f, 20f); lineTo(12f, 16f); lineTo(4.5f, 20f); close()
    }

    val Video: ImageVector = v2Glyph("video") {
        moveTo(3.5f, 7f); lineTo(14.5f, 7f); lineTo(14.5f, 17f); lineTo(3.5f, 17f); close()
        moveTo(14.5f, 10.5f); lineTo(20.5f, 7f); lineTo(20.5f, 17f); lineTo(14.5f, 13.5f)
    }

    val Chat: ImageVector = v2Glyph("chat") {
        moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 16f); lineTo(11f, 16f); lineTo(7f, 20f); lineTo(7f, 16f); lineTo(4f, 16f); close()
        moveTo(8f, 10f); lineTo(16f, 10f); moveTo(8f, 13f); lineTo(13f, 13f)
    }

    val Bulb: ImageVector = v2Glyph("bulb") {
        moveTo(9f, 17f); lineTo(15f, 17f); moveTo(10f, 20f); lineTo(14f, 20f)
        moveTo(12f, 3.5f); curveTo(8.4f, 3.5f, 6f, 6.2f, 6f, 9.5f); curveTo(6f, 12f, 7.4f, 13.4f, 8.5f, 14.6f); lineTo(8.5f, 17f); lineTo(15.5f, 17f); lineTo(15.5f, 14.6f)
        curveTo(16.6f, 13.4f, 18f, 12f, 18f, 9.5f); curveTo(18f, 6.2f, 15.6f, 3.5f, 12f, 3.5f); close()
    }

    val Close: ImageVector = v2Glyph("close") {
        moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
        moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
    }

    val Plus: ImageVector = v2Glyph("plus") {
        moveTo(12f, 5f); lineTo(12f, 19f)
        moveTo(5f, 12f); lineTo(19f, 12f)
    }

    val Resize: ImageVector = v2Glyph("resize") {
        moveTo(4.5f, 9f); lineTo(4.5f, 4.5f); lineTo(9f, 4.5f)
        moveTo(15f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 9f)
        moveTo(19.5f, 15f); lineTo(19.5f, 19.5f); lineTo(15f, 19.5f)
        moveTo(9f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 15f)
    }

    val Document: ImageVector = v2Glyph("document") {
        moveTo(6f, 3.5f); lineTo(14f, 3.5f); lineTo(18.5f, 8f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
        moveTo(14f, 3.5f); lineTo(14f, 8f); lineTo(18.5f, 8f)
        moveTo(9f, 12f); lineTo(15.5f, 12f); moveTo(9f, 15.5f); lineTo(15.5f, 15.5f)
    }

    val Walk: ImageVector = v2Glyph("walk") {
        moveTo(12.5f, 5f); lineTo(12.5f, 5f)
        moveTo(13f, 8f); lineTo(9.5f, 12f); lineTo(11.5f, 14.5f); lineTo(10.5f, 19.5f)
        moveTo(13f, 8f); lineTo(16f, 12f); lineTo(19f, 12f)
        moveTo(13f, 8f); lineTo(11.5f, 14.5f); lineTo(15f, 16.5f); lineTo(15f, 20f)
    }

    val Sheet: ImageVector = v2Glyph("sheet") {
        moveTo(4.5f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 19.5f); lineTo(4.5f, 19.5f); close()
        moveTo(4.5f, 9.5f); lineTo(19.5f, 9.5f); moveTo(4.5f, 14.5f); lineTo(19.5f, 14.5f)
        moveTo(10f, 4.5f); lineTo(10f, 19.5f); moveTo(15f, 4.5f); lineTo(15f, 19.5f)
    }

    val Scan: ImageVector = v2Glyph("scan") {
        moveTo(4f, 8f); lineTo(4f, 4f); lineTo(8f, 4f)
        moveTo(16f, 4f); lineTo(20f, 4f); lineTo(20f, 8f)
        moveTo(20f, 16f); lineTo(20f, 20f); lineTo(16f, 20f)
        moveTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f)
        moveTo(8f, 9f); lineTo(10f, 9f); moveTo(14f, 9f); lineTo(16f, 9f)
        moveTo(8f, 15f); lineTo(10f, 15f); moveTo(14f, 15f); lineTo(16f, 15f)
        moveTo(10f, 12f); lineTo(14f, 12f)
    }

    val Phone: ImageVector = v2Glyph("phone") {
        moveTo(7f, 4f); lineTo(10f, 4f); lineTo(11f, 9f); lineTo(9f, 10.5f)
        curveTo(10f, 13.5f, 11.5f, 15f, 14f, 16f)
        lineTo(15.5f, 14f); lineTo(20f, 15f); lineTo(20f, 18f)
        curveTo(20f, 19.3f, 19f, 20f, 17.7f, 20f)
        curveTo(10.5f, 19.7f, 4.3f, 13.5f, 4f, 6.3f)
        curveTo(4f, 5f, 4.7f, 4f, 6f, 4f); close()
    }

    val Message: ImageVector = v2Glyph("message") {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(10f, 16f)
        lineTo(5f, 20f); lineTo(5f, 16f); lineTo(4f, 16f); close()
        moveTo(8f, 10.5f); lineTo(16f, 10.5f)
    }

    val Clock: ImageVector = v2Glyph("clock") {
        moveTo(12f, 4f); arcToRelative(8f, 8f, 0f, true, true, 0f, 16f)
        arcToRelative(8f, 8f, 0f, true, true, 0f, -16f)
        moveTo(12f, 8f); lineTo(12f, 12f); lineTo(15.5f, 14f)
    }

    val Weather: ImageVector = v2Glyph("weather") {
        moveTo(7f, 17f); lineTo(17f, 17f)
        curveTo(20f, 17f, 20f, 12f, 17f, 12f)
        curveTo(16.8f, 8f, 11.5f, 7.5f, 10f, 10.5f)
        curveTo(7f, 10f, 5.5f, 15f, 7f, 17f); close()
        moveTo(17.5f, 7.5f); lineTo(17.5f, 5f)
        moveTo(20f, 8f); lineTo(21.5f, 6.5f)
        moveTo(15f, 8f); lineTo(13.5f, 6.5f)
    }

    val Podcasts: ImageVector = v2Glyph("podcasts") {
        moveTo(12f, 11f); arcToRelative(2f, 2f, 0f, true, true, 0f, 4f); arcToRelative(2f, 2f, 0f, true, true, 0f, -4f)
        moveTo(7.5f, 16.5f); arcToRelative(6.5f, 6.5f, 0f, true, true, 9f, 0f)
        moveTo(5f, 18.5f); arcToRelative(10f, 10f, 0f, true, true, 14f, 0f)
        moveTo(12f, 15f); lineTo(12f, 20f)
    }

    val Lightbulb: ImageVector = v2Glyph("lightbulb") {
        moveTo(8.5f, 15f)
        curveTo(8.5f, 12.5f, 6.5f, 11.5f, 6.5f, 9f)
        curveTo(6.5f, 6f, 9f, 4f, 12f, 4f)
        curveTo(15f, 4f, 17.5f, 6f, 17.5f, 9f)
        curveTo(17.5f, 11.5f, 15.5f, 12.5f, 15.5f, 15f); close()
        moveTo(9f, 17.5f); lineTo(15f, 17.5f)
        moveTo(10.5f, 20f); lineTo(13.5f, 20f)
    }

    val Store: ImageVector = v2Glyph("store") {
        moveTo(4f, 9f); lineTo(6f, 4f); lineTo(18f, 4f); lineTo(20f, 9f)
        curveTo(20f, 11f, 16f, 11f, 16f, 9f)
        curveTo(16f, 11f, 12f, 11f, 12f, 9f)
        curveTo(12f, 11f, 8f, 11f, 8f, 9f)
        curveTo(8f, 11f, 4f, 11f, 4f, 9f); close()
        moveTo(5f, 11f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 11f)
        moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f)
    }

    val Charging: ImageVector = v2Glyph("charging") {
        moveTo(8f, 4f); lineTo(15f, 4f); lineTo(15f, 8f); lineTo(17f, 8f)
        lineTo(17f, 20f); lineTo(7f, 20f); lineTo(7f, 8f); lineTo(8f, 8f); close()
        moveTo(12.5f, 9f); lineTo(10.5f, 13f); lineTo(13.5f, 13f); lineTo(11.5f, 18f)
    }

    val Incognito: ImageVector = v2Glyph("incognito") {
        moveTo(4f, 10f); lineTo(20f, 10f)
        moveTo(7f, 10f); curveTo(8f, 6f, 16f, 6f, 17f, 10f)
        moveTo(7f, 15.5f); arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, 5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, -5f)
        moveTo(17f, 15.5f); arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, 5f)
        arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, -5f)
        moveTo(9.5f, 18f); lineTo(14.5f, 18f)
    }

    val Chess: ImageVector = v2Glyph("chess") {
        moveTo(7f, 20f); lineTo(17f, 20f)
        moveTo(8f, 17f); lineTo(16f, 17f); lineTo(16f, 11f); lineTo(8f, 11f); close()
        moveTo(6f, 11f); lineTo(18f, 11f); lineTo(16f, 8f); lineTo(8f, 8f); close()
        moveTo(9f, 8f); lineTo(12f, 4f); lineTo(15f, 8f)
    }

    val ShieldCheck: ImageVector = v2Glyph("shield-check") {
        moveTo(12f, 3.5f); lineTo(19f, 6.5f); lineTo(19f, 11.5f)
        curveTo(19f, 16f, 16f, 19f, 12f, 20.5f)
        curveTo(8f, 19f, 5f, 16f, 5f, 11.5f); lineTo(5f, 6.5f); close()
        moveTo(9f, 12f); lineTo(11.2f, 14.2f); lineTo(15f, 10.2f)
    }

    val Bank: ImageVector = v2Glyph("bank") {
        moveTo(4f, 9f); lineTo(12f, 4.5f); lineTo(20f, 9f); close()
        moveTo(6f, 10f); lineTo(6f, 17f); moveTo(10f, 10f); lineTo(10f, 17f)
        moveTo(14f, 10f); lineTo(14f, 17f); moveTo(18f, 10f); lineTo(18f, 17f)
        moveTo(4f, 18f); lineTo(20f, 18f); moveTo(3.5f, 20.5f); lineTo(20.5f, 20.5f)
    }

    val Book: ImageVector = v2Glyph("book") {
        moveTo(12f, 7f)
        curveTo(10f, 5.5f, 7.5f, 5f, 4f, 5.5f); lineTo(4f, 18.5f)
        curveTo(7.5f, 18f, 10f, 18.5f, 12f, 20f)
        curveTo(14f, 18.5f, 16.5f, 18f, 20f, 18.5f); lineTo(20f, 5.5f)
        curveTo(16.5f, 5f, 14f, 5.5f, 12f, 7f); lineTo(12f, 20f)
    }
}

/** A single filled black path glyph, tinted by [V2Icon] like every other v2 glyph. */
internal fun filledGlyph(name: String, pathBuilder: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
        .path(
            fill = SolidColor(Color.Black),
            pathBuilder = pathBuilder,
        )
        .build()


/** Draws one of the bundled v2 glyphs in [tint]. */
@Composable
fun V2Icon(vector: ImageVector, size: Dp, tint: Color, modifier: Modifier = Modifier) {
    Icon(
        imageVector = vector,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/** A 24-unit line glyph in the palette's stroke; callers tint it through [V2Icon]. */
internal fun v2Glyph(
    name: String,
    autoMirror: Boolean = false,
    pathBuilder: PathBuilder.() -> Unit,
): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    )
        .path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder,
        )
        .build()
