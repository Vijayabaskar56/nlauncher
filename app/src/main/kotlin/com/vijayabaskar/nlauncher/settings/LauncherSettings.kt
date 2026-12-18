package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.SearchEngine
import kotlinx.serialization.Serializable

/**
 * Everything the user can change, stored as one document. Every field has a default, so a file
 * written by an older build still loads.
 */
@Serializable
data class LauncherSettings(
    val theme: ThemeSettings = ThemeSettings(),
    val icons: IconSettings = IconSettings(),
    /** Keyed by `InstalledApp.id`. */
    val appOverrides: Map<String, AppOverride> = emptyMap(),
    /** `InstalledApp.id`s in the order the user starred them. They lead the list while nothing is typed. */
    val favoriteApps: List<String> = emptyList(),
    /** `InstalledApp.id`s kept out of the list and out of search. */
    val hiddenApps: Set<String> = emptySet(),
    /** The user's own words for an app, keyed by `InstalledApp.id`. Typing one finds the app. */
    val appTags: Map<String, List<String>> = emptyMap(),
    /** The engine an unprefixed web search uses. A typed prefix still picks its own. */
    val searchEngine: SearchEngine = SearchEngine.Google,
    /** The order of the blank-query Applications list. Typed results always rank by match. */
    val appListOrder: AppListOrder = AppListOrder.Alphabetical,
    /** Whether the All apps screen draws its rows as a list or as a grid of app circles. */
    val allAppsLayout: AllAppsLayout = AllAppsLayout.List,
    /** When false, launches and picks are not recorded, and stored history does not affect the list. */
    val learnFromUsage: Boolean = true,
    val home: HomeSettings = HomeSettings(),
)

/** How the Applications list is ordered while nothing is typed. */
@Serializable
enum class AppListOrder { Alphabetical, ReverseAlphabetical, MostUsed }

/** How the All apps screen lays out its apps: the lettered rows or a grid of circles. */
@Serializable
enum class AllAppsLayout { List, Grid }

@Serializable
data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.System,
    /** A [PaletteIds] constant or a [CustomPalette.id], used while the appearance is dark. */
    val darkPaletteId: String = PaletteIds.DARK,
    /** A [PaletteIds] constant or a [CustomPalette.id], used while the appearance is light. */
    val lightPaletteId: String = PaletteIds.LIGHT,
    val customPalettes: List<CustomPalette> = emptyList(),
    /** How much of the wallpaper the launcher panel hides: 0 shows it fully, 1 hides it. */
    val backgroundOpacity: Float = DEFAULT_BACKGROUND_OPACITY,
    /** Blur applied to the wallpaper behind the panel: 0 uses the launcher's default search backdrop blur, a positive value sets the strength. */
    val wallpaperBlurDp: Int = 0,
    /** Base corner radius. Rows, fields and panels scale from it. */
    val cornerRadiusDp: Int = DEFAULT_CORNER_RADIUS_DP,
    val density: LayoutDensity = LayoutDensity.Comfortable,
    val font: FontChoice = FontChoice.System,
    val textScale: Float = 1f,
) {
    companion object {
        const val DEFAULT_BACKGROUND_OPACITY = 0.88f
        const val DEFAULT_CORNER_RADIUS_DP = 16
        const val MAX_CORNER_RADIUS_DP = 28
        const val MAX_WALLPAPER_BLUR_DP = 40
        const val MIN_TEXT_SCALE = 0.7f
        const val MAX_TEXT_SCALE = 1.3f
    }
}

enum class ThemeMode { System, Light, Dark }

enum class LayoutDensity { Compact, Comfortable, Spacious }

enum class FontChoice { System, Monospace, Serif }

/** Ids of the palettes that ship with the app. Their colours live in `theme/Palettes.kt`. */
object PaletteIds {
    const val DARK = "builtin:dark"
    const val LIGHT = "builtin:light"
    const val BLACK = "builtin:black"

    /** Derived from the wallpaper at runtime, so it has a light and a dark form. */
    const val WALLPAPER = "builtin:wallpaper"
}

/**
 * The twelve colours a palette is made of. Every other colour on screen is derived from these.
 * Values are ARGB ints so this file stays free of Android and Compose imports.
 */
@Serializable
data class PaletteColors(
    val background: Int,
    val backgroundSecondary: Int,
    val text: Int,
    val selection: Int,
    val accent: Int,
    val red: Int,
    val orange: Int,
    val yellow: Int,
    val green: Int,
    val blue: Int,
    val purple: Int,
    val magenta: Int,
)

/** A palette the user made or imported. [isDark] decides which appearance it can be picked for. */
@Serializable
data class CustomPalette(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val colors: PaletteColors,
)

@Serializable
data class IconSettings(
    /** Package name of the chosen icon pack. Null uses each app's own icon. */
    val iconPackPackage: String? = null,
    /** Draw an icon's monochrome layer in theme colours when the app ships one. */
    val themedIcons: Boolean = false,
    val shape: IconShape = IconShape.Circle,
)

/** [System] keeps the mask the device already uses. */
enum class IconShape { System, Circle, Squircle, RoundedSquare, Square }

/** One drawable inside an icon pack. */
@Serializable
data class IconRef(
    val packPackage: String,
    val drawableName: String,
)

/** What the user changed for one app. A null field keeps the app's own value. */
@Serializable
data class AppOverride(
    val label: String? = null,
    val icon: IconRef? = null,
)
