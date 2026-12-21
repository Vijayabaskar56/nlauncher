package com.vijayabaskar.nlauncher.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** How strongly a hue tints the secondary surface to form a Material "container" colour. */
private const val CONTAINER_TINT_ALPHA = 0.24f

/** Neutral fill of slider tracks and tonal containers: visible on a sheet, quiet behind text. */
private const val NEUTRAL_CONTAINER_ALPHA = 0.16f

/**
 * Every Material 3 colour role, mapped from the launcher colours so Material components placed
 * inside [NLauncherTheme] carry the palette instead of Material's baseline purple. Surfaces stay
 * within the three palette surfaces, so text derived for them stays readable on Material ones.
 */
internal fun LauncherColors.toMaterialColorScheme(): ColorScheme {
    val surface = background.copy(alpha = 1f)
    val primaryContainer = accent.copy(alpha = CONTAINER_TINT_ALPHA).compositeOver(backgroundSecondary)
    val secondary = textSecondary.compositeOver(backgroundSecondary)
    val secondaryContainer = text.copy(alpha = NEUTRAL_CONTAINER_ALPHA).compositeOver(backgroundSecondary)
    val tertiaryContainer = blue.copy(alpha = CONTAINER_TINT_ALPHA).compositeOver(backgroundSecondary)
    val errorContainer = red.copy(alpha = CONTAINER_TINT_ALPHA).compositeOver(backgroundSecondary)
    val surfaceIsDarkerThanSelection = surface.luminance() <= selection.luminance()
    val surfaceDim = if (surfaceIsDarkerThanSelection) surface else selection
    val surfaceBright = if (surfaceIsDarkerThanSelection) selection else surface

    return ColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = primaryContainer,
        onPrimaryContainer = text,
        inversePrimary = accent,
        secondary = secondary,
        onSecondary = blackOrWhiteOn(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = text,
        tertiary = blue,
        onTertiary = blackOrWhiteOn(blue),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = text,
        background = surface,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = backgroundSecondary,
        onSurfaceVariant = textSecondary,
        // Tonal elevation blends surfaceTint into surface; the surface itself keeps panels flat.
        surfaceTint = surface,
        inverseSurface = text,
        inverseOnSurface = surface,
        error = red,
        onError = blackOrWhiteOn(red),
        errorContainer = errorContainer,
        onErrorContainer = text,
        outline = textTertiary,
        outlineVariant = separator,
        scrim = Color.Black,
        surfaceBright = surfaceBright,
        surfaceDim = surfaceDim,
        surfaceContainer = backgroundSecondary,
        surfaceContainerHigh = selection,
        surfaceContainerHighest = selection,
        surfaceContainerLow = backgroundSecondary,
        surfaceContainerLowest = surface,
        primaryFixed = primaryContainer,
        primaryFixedDim = accent,
        onPrimaryFixed = text,
        onPrimaryFixedVariant = textSecondary,
        secondaryFixed = secondaryContainer,
        secondaryFixedDim = secondary,
        onSecondaryFixed = text,
        onSecondaryFixedVariant = textSecondary,
        tertiaryFixed = tertiaryContainer,
        tertiaryFixedDim = blue,
        onTertiaryFixed = text,
        onTertiaryFixedVariant = textSecondary,
    )
}
