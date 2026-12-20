package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.PaletteColors
import kotlin.math.max
import kotlin.math.min

/** WCAG AA for body text. Secondary text must reach it on every surface text is drawn on. */
internal const val MIN_TEXT_CONTRAST = 4.5f

/** WCAG AA for large text and UI parts; placeholders and disabled text aim for at least this. */
internal const val MIN_TERTIARY_TEXT_CONTRAST = 3f

/** Alphas move in this step while searching for a readable one. */
internal const val TEXT_ALPHA_STEP = 0.04f

internal const val SECONDARY_TEXT_ALPHA = 0.64f
internal const val TERTIARY_TEXT_ALPHA = 0.4f

/** WCAG relative-luminance offset that models the flare of a real screen. */
private const val LUMINANCE_FLARE = 0.05f

/** How far custom-palette v2-tile-3 leans from v2-tile-2 toward text. */
private const val TILE_3_MIX = 0.07f

/** Custom-palette on-inverse-2 leans this far from on-inverse toward inverse. */
private const val ON_INVERSE_2_MIX = 0.36f

/**
 * WCAG contrast ratio of [foreground] drawn on [background], from 1 to 21. A translucent
 * foreground is composited first; [background] should be opaque.
 */
internal fun contrastRatio(foreground: Color, background: Color): Float {
    val opaqueBackground = background.copy(alpha = 1f)
    val drawn = foreground.compositeOver(opaqueBackground)
    val lighter = max(drawn.luminance(), opaqueBackground.luminance())
    val darker = min(drawn.luminance(), opaqueBackground.luminance())
    return (lighter + LUMINANCE_FLARE) / (darker + LUMINANCE_FLARE)
}

/**
 * [from] moved [fraction] of the way to [to], channel by channel in sRGB, so a mix lands on the
 * hex a designer computed. Compose's own lerp mixes in Oklab, which reads darker on dark colours.
 */
internal fun mixSrgb(from: Color, to: Color, fraction: Float): Color = Color(
    red = from.red + (to.red - from.red) * fraction,
    green = from.green + (to.green - from.green) * fraction,
    blue = from.blue + (to.blue - from.blue) * fraction,
    alpha = from.alpha + (to.alpha - from.alpha) * fraction,
)

/** Black or white, whichever reads better on [fill]. */
internal fun blackOrWhiteOn(fill: Color): Color {
    val onBlack = contrastRatio(Color.Black, fill)
    val onWhite = contrastRatio(Color.White, fill)
    return if (onBlack >= onWhite) Color.Black else Color.White
}

/**
 * The alpha [text] needs to reach [minContrast] on every one of [surfaces], starting from
 * [preferredAlpha] and only ever raising it. When the palette's own text already misses
 * [MIN_TEXT_CONTRAST] on a surface, no alpha can rescue it, so the result stays within one
 * [TEXT_ALPHA_STEP] of full text instead of dimming an already faint palette further.
 */
internal fun readableTextAlpha(
    text: Color,
    surfaces: List<Color>,
    preferredAlpha: Float,
    minContrast: Float,
): Float {
    val opaqueText = text.copy(alpha = 1f)
    val paletteTextIsTooClose = surfaces.any { surface -> contrastRatio(opaqueText, surface) < MIN_TEXT_CONTRAST }
    if (paletteTextIsTooClose) return max(preferredAlpha, 1f - TEXT_ALPHA_STEP)

    var alpha = preferredAlpha
    while (alpha < 1f && surfaces.any { surface -> contrastRatio(opaqueText.copy(alpha = alpha), surface) < minContrast }) {
        alpha = min(1f, alpha + TEXT_ALPHA_STEP)
    }
    return alpha
}

/** True when [palette] is the exact v2 built-in palette for [isDark]. */
internal fun isV2BuiltInPalette(palette: PaletteColors, isDark: Boolean): Boolean =
    palette == if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors

/**
 * Every v2 colour token. Built-in dark and light palettes produce the exact values in
 * variables-v2.json. A custom palette overrides the palette-driven tokens (ground, tiles, text,
 * accent and hues) and derives readable secondary text and the remaining tokens from them.
 */
internal fun deriveColors(
    palette: PaletteColors,
    backgroundOpacity: Float,
    isDark: Boolean,
): LauncherColors {
    val exact = isV2BuiltInPalette(palette, isDark)
    val tokens = v2ColorSet(isDark)
    fun token(name: String): Color = Color(tokens[name])

    val paletteBg = Color(palette.background).copy(alpha = 1f)
    val paletteTile = Color(palette.backgroundSecondary).copy(alpha = 1f)
    val paletteTile2 = Color(palette.selection).copy(alpha = 1f)
    val paletteText = Color(palette.text).copy(alpha = 1f)
    val paletteAccent = Color(palette.accent).copy(alpha = 1f)

    val bg: Color
    val tile: Color
    val tile2: Color
    val tile3: Color
    val line: Color
    val text: Color
    val text2: Color
    val text3: Color
    val accent: Color
    val onAccent: Color
    val inverse: Color
    val onInverse: Color
    val onInverse2: Color

    if (exact) {
        bg = paletteBg
        tile = paletteTile
        tile2 = paletteTile2
        tile3 = token("v2-tile-3")
        line = token("v2-line")
        text = paletteText
        text2 = token("v2-text-2")
        text3 = token("v2-text-3")
        accent = paletteAccent
        onAccent = token("v2-on-accent")
        inverse = token("v2-inverse")
        onInverse = token("v2-on-inverse")
        onInverse2 = token("v2-on-inverse-2")
    } else {
        bg = paletteBg
        tile = paletteTile
        tile2 = paletteTile2
        tile3 = mixSrgb(paletteTile2, paletteText, TILE_3_MIX)
        line = paletteText.copy(alpha = if (isDark) 0.188f else 0.216f)
        text = paletteText
        val surfaces = listOf(paletteBg, paletteTile, paletteTile2)
        val secondaryAlpha = readableTextAlpha(paletteText, surfaces, SECONDARY_TEXT_ALPHA, MIN_TEXT_CONTRAST)
        val tertiaryAlpha = readableTextAlpha(paletteText, surfaces, TERTIARY_TEXT_ALPHA, MIN_TERTIARY_TEXT_CONTRAST)
        text2 = paletteText.copy(alpha = secondaryAlpha)
        text3 = paletteText.copy(alpha = tertiaryAlpha)
        accent = paletteAccent
        onAccent = blackOrWhiteOn(paletteAccent)
        inverse = paletteText
        onInverse = blackOrWhiteOn(paletteText)
        onInverse2 = mixSrgb(onInverse, inverse, ON_INVERSE_2_MIX)
    }

    return LauncherColors(
        bg = bg,
        tile = tile,
        tile2 = tile2,
        tile3 = tile3,
        line = line,
        text = text,
        text2 = text2,
        text3 = text3,
        dotOff = token("v2-dot-off"),
        accent = accent,
        onAccent = onAccent,
        inverse = inverse,
        onInverse = onInverse,
        onInverse2 = onInverse2,
        onInverseDot = token("v2-on-inverse-dot"),
        controlOff = token("v2-control-off"),
        scrim = token("v2-scrim"),
        glass = token("v2-glass"),
        glass2 = token("v2-glass-2"),
        glassLine = token("v2-glass-line"),
        scrimGlass = token("v2-scrim-glass"),
        wallpaperDim = token("v2-wallpaper-dim"),
        kbd = token("v2-kbd"),
        key = token("v2-key"),
        key2 = token("v2-key-2"),
        red = Color(palette.red),
        orange = Color(palette.orange),
        yellow = Color(palette.yellow),
        green = Color(palette.green),
        blue = Color(palette.blue),
        purple = Color(palette.purple),
        magenta = Color(palette.magenta),
        isDark = isDark,
        iconLabelShadow = LauncherShadow(
            color = if (isDark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.65f),
            offsetY = 1.dp,
            blurRadius = 2.dp,
        ),
        backgroundOpacity = backgroundOpacity,
    )
}
