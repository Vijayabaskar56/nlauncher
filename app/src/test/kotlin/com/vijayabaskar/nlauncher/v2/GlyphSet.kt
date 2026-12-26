package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** Every glyph in the kit by its name in [V2Glyphs], read off the object so a new one is never missed. */
internal fun everyGlyph(): List<Pair<String, ImageVector>> =
    V2Glyphs::class.java.methods
        .filter { method -> method.returnType == ImageVector::class.java && method.parameterCount == 0 }
        .map { method -> method.name.removePrefix("get") to method.invoke(V2Glyphs) as ImageVector }
        .sortedBy { (name, _) -> name }
