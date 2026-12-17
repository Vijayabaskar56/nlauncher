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
private const val SEPARATOR_ALPHA = 0.1f

/**
 * How far the variant surface leans from the panel toward the text colour. A dark panel needs a
 * bigger step for the same visible difference.
 */
private const val SURFACE_VARIANT_MIX_LIGHT = 0.045f
private const val SURFACE_VARIANT_MIX_DARK = 0.1f

/** Glass alphas over blur, per appearance; dark glass needs more body to read as a surface. */
private const val GLASS_ALPHA_LIGHT = 0.42f
private const val GLASS_ALPHA_DARK = 0.65f
private const val GLASS_STRONG_ALPHA_LIGHT = 0.84f
private const val GLASS_STRONG_ALPHA_DARK = 0.9f
private const val GLASS_LITE_ALPHA_LIGHT = 0.27f
private const val GLASS_LITE_ALPHA_DARK = 0.35f

private const val ACCENT_SOFT_ALPHA = 0.15f
private const val SCRIM_ALPHA = 0.5f
private const val SCRIM_SOFT_ALPHA = 0.4f

/** WCAG relative-luminance offset that models the flare of a real screen. */
private const val LUMINANCE_FLARE = 0.05f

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

/**
 * Every colour token, derived from the twelve palette colours. Text contrast is measured against
 * the opaque surfaces text sits on (panel, secondary surface, selected row), not against the
 * wallpaper showing through a translucent panel.
 */
internal fun deriveColors(palette: PaletteColors, backgroundOpacity: Float, isDark: Boolean): LauncherColors {
    val background = Color(palette.background).copy(alpha = 1f)
    val backgroundSecondary = Color(palette.backgroundSecondary).copy(alpha = 1f)
    val selection = Color(palette.selection).copy(alpha = 1f)
    val text = Color(palette.text).copy(alpha = 1f)
    val accent = Color(palette.accent).copy(alpha = 1f)
    val textSurfaces = listOf(background, backgroundSecondary, selection)

    val secondaryAlpha = readableTextAlpha(text, textSurfaces, SECONDARY_TEXT_ALPHA, MIN_TEXT_CONTRAST)
    val tertiaryAlpha = readableTextAlpha(text, textSurfaces, TERTIARY_TEXT_ALPHA, MIN_TERTIARY_TEXT_CONTRAST)

    return LauncherColors(
        background = background.copy(alpha = backgroundOpacity),
        backgroundSecondary = backgroundSecondary,
        surfaceVariant = mixSrgb(background, text, if (isDark) SURFACE_VARIANT_MIX_DARK else SURFACE_VARIANT_MIX_LIGHT),
        inverse = text,
        onInverse = background,
        glass = backgroundSecondary.copy(alpha = if (isDark) GLASS_ALPHA_DARK else GLASS_ALPHA_LIGHT),
        glassStrong = backgroundSecondary.copy(alpha = if (isDark) GLASS_STRONG_ALPHA_DARK else GLASS_STRONG_ALPHA_LIGHT),
        glassLite = backgroundSecondary.copy(alpha = if (isDark) GLASS_LITE_ALPHA_DARK else GLASS_LITE_ALPHA_LIGHT),
        accentSoft = accent.copy(alpha = ACCENT_SOFT_ALPHA),
        scrim = Color.Black.copy(alpha = SCRIM_ALPHA),
        scrimSoft = Color.Black.copy(alpha = SCRIM_SOFT_ALPHA),
        text = text,
        textSecondary = text.copy(alpha = secondaryAlpha),
        textTertiary = text.copy(alpha = tertiaryAlpha),
        selection = selection,
        separator = text.copy(alpha = SEPARATOR_ALPHA),
        accent = accent,
        onAccent = blackOrWhiteOn(accent),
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
    )
}
