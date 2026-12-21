package com.vijayabaskar.nlauncher.theme

/** Tokens for one [palette] in both appearances, so a test can pin the palette it checks. */
internal fun resolveTokens(
    palette: PaletteColors,
    spec: ThemeSpec,
    isDark: Boolean,
    surface: V2Surface = V2Surface.Page,
): LauncherTokens = resolveTokens(spec.copy(darkPalette = palette, lightPalette = palette), isDark, surface)
