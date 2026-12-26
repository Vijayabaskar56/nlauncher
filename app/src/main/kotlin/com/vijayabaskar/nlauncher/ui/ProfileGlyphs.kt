package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** The kit glyphs for the phone's profiles. */
internal object ProfileGlyphs {
    val Work: ImageVector get() = V2Glyphs.Work

    fun forKind(kind: ProfileKind): ImageVector = when (kind) {
        ProfileKind.Personal -> V2Glyphs.Contact
        ProfileKind.Work -> Work
        ProfileKind.Private -> V2Glyphs.Lock
    }
}
