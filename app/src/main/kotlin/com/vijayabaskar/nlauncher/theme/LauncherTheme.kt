package com.vijayabaskar.nlauncher.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.PaletteColors
import com.vijayabaskar.nlauncher.settings.PaletteIds
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings

private const val SECONDARY_TEXT_ALPHA = 0.64f
private const val TERTIARY_TEXT_ALPHA = 0.4f
private const val SEPARATOR_ALPHA = 0.1f
private const val LIGHT_ACCENT_LUMINANCE = 0.5f

private val LocalLauncherTokens = staticCompositionLocalOf<LauncherTokens> {
    error("LauncherTheme was read outside NLauncherTheme")
}

/** Reads the current design tokens. */
object LauncherTheme {
    val colors: LauncherColors
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.colors

    val shapes: LauncherShapes
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.shapes

    val typography: LauncherTypography
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.typography

    val metrics: LauncherMetrics
        @Composable @ReadOnlyComposable get() = LocalLauncherTokens.current.metrics
}

/**
 * Provides [LauncherTheme] and a matching Material colour scheme, so Material components placed
 * inside follow the same palette.
 */
@Composable
fun NLauncherTheme(
    settings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit,
) {
    val isDark = when (settings.mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val paletteId = if (isDark) settings.darkPaletteId else settings.lightPaletteId
    val palette = remember(context, paletteId, settings.customPalettes, isDark) {
        resolvePalette(context, paletteId, settings.customPalettes, isDark)
    }
    val tokens = remember(palette, settings, isDark) { resolveTokens(palette, settings, isDark) }

    CompositionLocalProvider(LocalLauncherTokens provides tokens) {
        MaterialTheme(colorScheme = tokens.colors.toMaterialColorScheme(), content = content)
    }
}

/**
 * The colours of [paletteId] for one appearance. An id that no longer exists, or a custom palette
 * made for the other appearance, falls back to the built-in palette for [isDark].
 */
fun resolvePalette(
    context: Context,
    paletteId: String,
    customPalettes: List<CustomPalette>,
    isDark: Boolean,
): PaletteColors {
    val fallback = if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors
    if (paletteId == PaletteIds.WALLPAPER) return wallpaperPalette(context, isDark) ?: fallback

    val builtIn = BuiltInPalettes.all.firstOrNull { palette -> palette.id == paletteId && palette.isDark == isDark }
    val custom = customPalettes.firstOrNull { palette -> palette.id == paletteId && palette.isDark == isDark }
    return builtIn?.colors ?: custom?.colors ?: fallback
}

/** Turns a palette and the theme settings into every token a screen reads. */
fun resolveTokens(palette: PaletteColors, settings: ThemeSettings, isDark: Boolean): LauncherTokens {
    val text = Color(palette.text)
    val accent = Color(palette.accent)
    val cornerRadius = settings.cornerRadiusDp.dp

    return LauncherTokens(
        colors = LauncherColors(
            background = Color(palette.background).copy(alpha = settings.backgroundOpacity),
            backgroundSecondary = Color(palette.backgroundSecondary),
            text = text,
            textSecondary = text.copy(alpha = SECONDARY_TEXT_ALPHA),
            textTertiary = text.copy(alpha = TERTIARY_TEXT_ALPHA),
            selection = Color(palette.selection),
            separator = text.copy(alpha = SEPARATOR_ALPHA),
            accent = accent,
            onAccent = if (accent.luminance() > LIGHT_ACCENT_LUMINANCE) Color.Black else Color.White,
            red = Color(palette.red),
            orange = Color(palette.orange),
            yellow = Color(palette.yellow),
            green = Color(palette.green),
            blue = Color(palette.blue),
            purple = Color(palette.purple),
            magenta = Color(palette.magenta),
            isDark = isDark,
        ),
        shapes = LauncherShapes(
            panel = RoundedCornerShape(cornerRadius * 1.5f),
            row = RoundedCornerShape(cornerRadius * 0.75f),
            field = RoundedCornerShape(cornerRadius),
            chip = RoundedCornerShape(cornerRadius * 0.5f),
        ),
        typography = LauncherTypography(
            query = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Normal),
            title = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
            subtitle = TextStyle(fontSize = 13.sp),
            section = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            accessory = TextStyle(fontSize = 13.sp),
            body = TextStyle(fontSize = 15.sp),
            heading = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
        ),
        metrics = LauncherMetrics(
            screenEdgePadding = 16.dp,
            searchFieldHeight = 56.dp,
            rowHeight = 52.dp,
            rowIconSize = 32.dp,
            rowHorizontalPadding = 12.dp,
            rowIconGap = 12.dp,
            sectionHeaderHeight = 32.dp,
        ),
    )
}

private fun wallpaperPalette(context: Context, isDark: Boolean): PaletteColors? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null

    val scheme = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val base = if (isDark) BuiltInPalettes.Dark.colors else BuiltInPalettes.Light.colors
    return base.copy(
        background = scheme.surface.toArgb(),
        backgroundSecondary = scheme.surfaceContainerHigh.toArgb(),
        text = scheme.onSurface.toArgb(),
        selection = scheme.surfaceContainerHighest.toArgb(),
        accent = scheme.primary.toArgb(),
    )
}

private fun LauncherColors.toMaterialColorScheme(): ColorScheme {
    val opaqueBackground = background.copy(alpha = 1f)
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        background = opaqueBackground,
        onBackground = text,
        surface = opaqueBackground,
        onSurface = text,
        surfaceVariant = backgroundSecondary,
        onSurfaceVariant = textSecondary,
        surfaceContainer = backgroundSecondary,
        surfaceContainerHigh = backgroundSecondary,
        surfaceContainerHighest = selection,
        outline = textTertiary,
        outlineVariant = separator,
        error = red,
    )
}
