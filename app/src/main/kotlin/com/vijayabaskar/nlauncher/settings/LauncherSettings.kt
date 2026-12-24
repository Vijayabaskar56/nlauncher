package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.theme.LayoutDensity
import com.vijayabaskar.nlauncher.theme.PaletteColors
import com.vijayabaskar.nlauncher.theme.PaletteIds
import com.vijayabaskar.nlauncher.theme.ThemeLimits
import com.vijayabaskar.nlauncher.theme.ThemeMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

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
    /** Whether Search's app list and the All apps screen draw apps as rows or as a grid of icon tiles. */
    val allAppsLayout: AllAppsLayout = AllAppsLayout.List,
    /** Columns in the app grid, [MIN_APP_GRID_COLUMNS] to [MAX_APP_GRID_COLUMNS]. */
    val appGridColumns: Int = DEFAULT_APP_GRID_COLUMNS,
    /** When false, launches and picks are not recorded, and stored history does not affect the list. */
    val learnFromUsage: Boolean = true,
    val home: HomeSettings = HomeSettings(),
    /** Only the providers the user switched. Read through [isProviderEnabled], which fills in the defaults. */
    val searchProviders: Map<SearchProviderId, Boolean> = emptyMap(),
    /** The gate for every online provider. Nothing leaves the phone while it is off, and it starts off. */
    val onlineResults: Boolean = false,
    /** Engines the user added, in their order, after the built-in [SearchEngine]s. */
    val webEngines: List<WebEngine> = emptyList(),
    /** The user's tags on any result, keyed by `ResultKey.serialized`. Kept beside [appTags] until those move here. */
    val resultTags: Map<String, List<String>> = emptyMap(),
    /** Starred results of any kind, as `ResultKey.serialized`, in the order starred. Beside [favoriteApps] until those move here. */
    val favoriteResults: List<String> = emptyList(),
    /** Results of any kind kept out of search, as `ResultKey.serialized`. Beside [hiddenApps] until those move here. */
    val hiddenResults: Set<String> = emptySet(),
    /** The user's order and switches for quick actions. Read through [effectiveQuickActions]. */
    val quickActions: List<QuickActionEntry> = emptyList(),
    /** Packages whose own search a typed query offers as quick actions, in the user's order. None by default. */
    val searchInApps: List<String> = emptyList(),
    /** The user's own intents offered as quick actions, in their order. Templates only, never a query. */
    val customIntentActions: List<CustomIntentAction> = emptyList(),
    /** The user's tags in their order, with which are pinned as chips. Tags only on items are added on read; see `ui/tags/TagRules.kt`. */
    val tagList: List<TagEntry> = emptyList(),
    /** How each tagged, starred or hidden result looked, keyed by `ResultKey.serialized`; entries nothing marks are dropped on write. */
    val savedResults: Map<String, SavedResult> = emptyMap(),
    /** The user's own names for results of [RenameableKinds], keyed by `ResultKey.serialized`. An app's is in [appOverrides]. */
    val resultNames: Map<String, String> = emptyMap(),
    /** The user's own MediaWiki to search instead of their language's Wikipedia; blank for Wikipedia. */
    val wikipediaUrl: String = "",
    /**
     * Whether Search shows its one row offering to find contacts, events and files while that
     * access is missing. The row's dismiss button turns it off; Settings → Search turns it back on.
     */
    val searchAccessRow: Boolean = true,
    /** Whether the keyboard comes up as Search opens; off, the field waits for a tap. */
    val searchOpensKeyboard: Boolean = true,
    /**
     * True for a document read with snapshot fields older builds stored, such as a contact's number.
     * The reader drops them; [TagMigration] clears this, which makes the store write the file again
     * without them. Never written.
     */
    @Transient
    val holdsOldSnapshots: Boolean = false,
    /** `ProfileKind.token`s whose apps Search leaves out; only the kinds the user turned off are stored. */
    val profilesHiddenFromSearch: Set<String> = emptySet(),
    /**
     * `ResultFilter.token`s the default filters leave out of Search. Only the kinds turned off are
     * stored, so a kind added later shows for users who never changed the defaults.
     */
    val searchFiltersOff: Set<String> = emptySet(),
) {
    companion object {
        const val DEFAULT_APP_GRID_COLUMNS = 5
        const val MIN_APP_GRID_COLUMNS = 4
        const val MAX_APP_GRID_COLUMNS = 6
    }

    fun isProviderEnabled(id: SearchProviderId): Boolean = searchProviders[id] ?: id.defaultEnabled

    /** [id] switched to [enabled]. A provider back on its default is dropped from the stored map, so a new default reaches it. */
    fun withProviderEnabled(id: SearchProviderId, enabled: Boolean): LauncherSettings =
        copy(searchProviders = if (enabled == id.defaultEnabled) searchProviders - id else searchProviders + (id to enabled))

    /**
     * Every quick action in the user's order: the stored entries first, then any kind they have
     * never ordered (a new build's), switched on, in [defaultQuickActionOrder].
     */
    fun effectiveQuickActions(): List<QuickActionEntry> {
        val stored = quickActions.distinctBy { entry -> entry.kind }
        val storedKinds = stored.mapTo(HashSet()) { entry -> entry.kind }
        return stored + defaultQuickActionOrder.filterNot { kind -> kind in storedKinds }.map { kind -> QuickActionEntry(kind) }
    }
}

/** A web search site the user added. [urlTemplate] holds [TERMS_PLACEHOLDER] where the encoded terms go. */
@Serializable
data class WebEngine(
    /** Stable and unique among the user's engines; never shown. */
    val id: String,
    val name: String,
    val urlTemplate: String,
    /** Typed as the query's first word, it picks this engine. Blank: none. */
    val prefix: String = "",
    val enabled: Boolean = true,
) {
    companion object {
        const val TERMS_PLACEHOLDER = "{terms}"
    }
}

/** One quick action in the user's list: which kind, and whether it is offered. */
@Serializable
data class QuickActionEntry(
    val kind: QuickActionKind,
    val enabled: Boolean = true,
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
    /** How dark a black layer makes the wallpaper behind Home and Search, 0 (off) to [MAX_WALLPAPER_DIM_PERCENT]. */
    val wallpaperDimPercent: Int = 0,
    /** Base corner radius. Rows, fields and panels scale from it. */
    val cornerRadiusDp: Int = DEFAULT_CORNER_RADIUS_DP,
    val density: LayoutDensity = LayoutDensity.Comfortable,
    val font: FontChoice = FontChoice.System,
    val textScale: Float = ThemeLimits.DEFAULT_TEXT_SCALE,
) {
    companion object {
        const val DEFAULT_BACKGROUND_OPACITY = ThemeLimits.DEFAULT_BACKGROUND_OPACITY
        const val DEFAULT_CORNER_RADIUS_DP = ThemeLimits.DEFAULT_CORNER_RADIUS_DP
        const val MAX_CORNER_RADIUS_DP = ThemeLimits.MAX_CORNER_RADIUS_DP
        const val MAX_WALLPAPER_BLUR_DP = ThemeLimits.MAX_WALLPAPER_BLUR_DP
        const val MAX_WALLPAPER_DIM_PERCENT = ThemeLimits.MAX_WALLPAPER_DIM_PERCENT
        const val MIN_TEXT_SCALE = ThemeLimits.MIN_TEXT_SCALE
        const val MAX_TEXT_SCALE = ThemeLimits.MAX_TEXT_SCALE
    }
}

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
    /** With [themedIcons], give an app without a monochrome layer one made from its icon. */
    val forceThemedIcons: Boolean = false,
    /** The clock app's icon shows the time and the calendar app's today's date. */
    val liveIcons: Boolean = true,
    /** Extra room around a legacy (non-adaptive) icon on its plate, in percent, 0 to [MAX_LEGACY_ICON_INSET]. */
    val legacyIconInset: Int = 0,
) {
    companion object {
        const val MAX_LEGACY_ICON_INSET = 30
    }
}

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
    /** Whether typing in Search finds the app's shortcuts. Its long-press menu lists them either way. */
    val shortcutsInSearch: Boolean = true,
)
