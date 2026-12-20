package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2Glyph

/** Line glyphs for profiles and the Search tile, in the stroke every settings glyph shares. */
internal object ProfileGlyphs {
    /** Two people, the second behind the first: every profile on the phone. */
    val Profiles: ImageVector = v2Glyph("profiles") {
        ring(9.5f, 8f, 3.5f)
        moveTo(3f, 19.5f)
        curveTo(3f, 16.3f, 5.6f, 14.5f, 9.5f, 14.5f)
        curveTo(13.4f, 14.5f, 16f, 16.3f, 16f, 19.5f)
        moveTo(15f, 4.8f)
        arcToRelative(3.5f, 3.5f, 0f, false, true, 0f, 6.4f)
        moveTo(18f, 14.9f)
        curveTo(20f, 15.6f, 21f, 17.2f, 21f, 19.5f)
    }

    /** A briefcase. */
    val Work: ImageVector = v2Glyph("profile_work") {
        rounded(left = 3.5f, top = 8f, width = 17f, height = 12f, radius = 2.5f)
        moveTo(9f, 8f)
        lineTo(9f, 6f)
        arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f)
        lineTo(13.5f, 4.5f)
        arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f)
        lineTo(15f, 8f)
        moveTo(3.5f, 13f)
        lineTo(20.5f, 13f)
        moveTo(12f, 12f)
        lineTo(12f, 14f)
    }

    /** A small padlock inside a rounded square: a space of its own, locked. */
    val Private: ImageVector = v2Glyph("profile_private") {
        rounded(left = 3.5f, top = 3.5f, width = 17f, height = 17f, radius = 4.5f)
        rounded(left = 8.5f, top = 11f, width = 7f, height = 5.5f, radius = 1f)
        moveTo(10f, 11f)
        lineTo(10f, 9.5f)
        arcToRelative(2f, 2f, 0f, false, true, 4f, 0f)
        lineTo(14f, 11f)
    }

    /** A quick settings tile: a pill with a magnifier at its start. */
    val SearchTile: ImageVector = v2Glyph("search_tile") {
        rounded(left = 2.5f, top = 6.5f, width = 19f, height = 11f, radius = 5.5f)
        ring(8f, 11.5f, 2f)
        moveTo(9.5f, 13f)
        lineTo(10.8f, 14.3f)
        moveTo(13.5f, 12f)
        lineTo(17.5f, 12f)
    }

    fun forKind(kind: ProfileKind): ImageVector = when (kind) {
        ProfileKind.Personal -> V2Glyphs.Contact
        ProfileKind.Work -> Work
        ProfileKind.Private -> Private
    }
}

private fun PathBuilder.ring(centerX: Float, centerY: Float, radius: Float) {
    moveTo(centerX, centerY - radius)
    arcToRelative(radius, radius, 0f, true, true, 0f, 2 * radius)
    arcToRelative(radius, radius, 0f, true, true, 0f, -2 * radius)
}

private fun PathBuilder.rounded(left: Float, top: Float, width: Float, height: Float, radius: Float) {
    moveTo(left + radius, top)
    horizontalLineToRelative(width - 2 * radius)
    arcToRelative(radius, radius, 0f, false, true, radius, radius)
    verticalLineToRelative(height - 2 * radius)
    arcToRelative(radius, radius, 0f, false, true, -radius, radius)
    horizontalLineToRelative(-(width - 2 * radius))
    arcToRelative(radius, radius, 0f, false, true, -radius, -radius)
    verticalLineToRelative(-(height - 2 * radius))
    arcToRelative(radius, radius, 0f, false, true, radius, -radius)
    close()
}
