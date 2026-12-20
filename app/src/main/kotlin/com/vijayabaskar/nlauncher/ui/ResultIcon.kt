package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/**
 * A row's icon. An app or a shortcut shows its drawn icon, loaded through [icons]. A setting or a
 * command shows a line glyph on a plate, which needs no loading.
 */
@Composable
internal fun ResultIcon(
    result: LauncherResult,
    size: Dp,
    icons: RowIcons,
    iconStyleKey: Any?,
    modifier: Modifier = Modifier,
) {
    when (result) {
        is SettingResult -> GlyphIcon(glyph = SettingGlyphs.forCategory(result.setting.category), size = size, modifier = modifier)
        is CommandResult -> GlyphIcon(glyph = CommandGlyphs.forCommand(result.command), size = size, modifier = modifier)
        is AccessResult -> GlyphIcon(glyph = V2Glyphs.ShieldCheck, size = size, modifier = modifier)
        is ProviderResult -> if (result.hasImage) {
            AsyncIcon(
                key = Pair(result.id, iconStyleKey),
                size = size,
                load = { sizePx -> icons.load(result, sizePx) },
                // A loader hands back a square picture; the row crops it to a circle.
                modifier = modifier.clip(CircleShape),
                cached = { sizePx -> icons.cached(result, sizePx) },
                placeholder = { GlyphIcon(glyph = providerGlyph(result), size = size) },
            )
        } else {
            GlyphIcon(glyph = providerGlyph(result), size = size, modifier = modifier)
        }
        is AppResult, is ShortcutResult -> AsyncIcon(
            key = Pair(result.id, iconStyleKey),
            size = size,
            load = { sizePx -> icons.load(result, sizePx) },
            modifier = modifier,
            cached = { sizePx -> icons.cached(result, sizePx) },
            lastShown = { icons.lastShown(result) },
        )
    }
}

/** A line glyph on a plate, in theme colours so it follows the palette like the rest of the list. */
@Composable
private fun GlyphIcon(glyph: ImageVector, size: Dp, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(LauncherTheme.shapes.pill)
            .background(colors.glass2),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = null,
            tint = colors.text,
            modifier = Modifier.size(GlyphSize),
        )
    }
}
