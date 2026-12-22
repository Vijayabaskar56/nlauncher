package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.ui.glyph

/** Line glyphs for the media card, on the same 24-unit grid as the rest of the launcher. */
internal object MediaGlyphs {
    val Play: ImageVector = glyph("media-play") {
        moveTo(8f, 5f)
        lineTo(19f, 12f)
        lineTo(8f, 19f)
        close()
    }

    val Pause: ImageVector = glyph("media-pause") {
        moveTo(8f, 5f)
        lineTo(8f, 19f)
        moveTo(16f, 5f)
        lineTo(16f, 19f)
    }

    /** A bar, then a triangle pointing at it. */
    val Previous: ImageVector = glyph("media-previous") {
        moveTo(6f, 6f)
        lineTo(6f, 18f)
        moveTo(18f, 6f)
        lineTo(9f, 12f)
        lineTo(18f, 18f)
        close()
    }

    val Next: ImageVector = glyph("media-next") {
        moveTo(18f, 6f)
        lineTo(18f, 18f)
        moveTo(6f, 6f)
        lineTo(15f, 12f)
        lineTo(6f, 18f)
        close()
    }
}
