package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.customActionProblems
import com.vijayabaskar.nlauncher.commands.isPackageName
import com.vijayabaskar.nlauncher.homegrid.normalized
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.SearchProviderId
import java.util.Locale
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val THEME_KEY = "theme"
private const val ICONS_KEY = "icons"
private const val APP_OVERRIDES_KEY = "appOverrides"
private const val CUSTOM_PALETTES_KEY = "customPalettes"
private const val FAVORITE_APPS_KEY = "favoriteApps"
private const val HIDDEN_APPS_KEY = "hiddenApps"
private const val APP_TAGS_KEY = "appTags"
private const val SEARCH_ENGINE_KEY = "searchEngine"
private const val APP_LIST_ORDER_KEY = "appListOrder"
private const val ALL_APPS_LAYOUT_KEY = "allAppsLayout"
private const val LEARN_FROM_USAGE_KEY = "learnFromUsage"
private const val HOME_KEY = "home"
private const val WIDGETS_KEY = "widgets"
private const val GESTURES_KEY = "gestures"
private const val TILES_KEY = "tiles"
private const val LAYOUT_KEY = "layout"
private const val GESTURE_TARGETS_KEY = "gestureTargets"
private const val WEATHER_KEY = "weather"
private const val IGNORED_PLAYERS_KEY = "ignoredPlayers"
private const val SEARCH_PROVIDERS_KEY = "searchProviders"
private const val ONLINE_RESULTS_KEY = "onlineResults"
private const val WEB_ENGINES_KEY = "webEngines"
private const val RESULT_TAGS_KEY = "resultTags"
private const val FAVORITE_RESULTS_KEY = "favoriteResults"
private const val HIDDEN_RESULTS_KEY = "hiddenResults"
private const val QUICK_ACTIONS_KEY = "quickActions"
private const val SEARCH_IN_APPS_KEY = "searchInApps"
private const val CUSTOM_INTENT_ACTIONS_KEY = "customIntentActions"
private const val TAG_LIST_KEY = "tagList"
private const val SAVED_RESULTS_KEY = "savedResults"
private const val RESULT_NAMES_KEY = "resultNames"
private const val WIKIPEDIA_URL_KEY = "wikipediaUrl"
private const val SEARCH_ACCESS_ROW_KEY = "searchAccessRow"
private const val SEARCH_OPENS_KEYBOARD_KEY = "searchOpensKeyboard"
private const val SAVED_TITLE_KEY = "title"
private const val PROFILES_HIDDEN_FROM_SEARCH_KEY = "profilesHiddenFromSearch"
private const val SEARCH_FILTERS_OFF_KEY = "searchFiltersOff"
private const val APP_GRID_COLUMNS_KEY = "appGridColumns"

private val appIdList = ListSerializer(String.serializer())

/** Thrown when stored text is not a settings document at all, so nothing in it can be kept. */
class UnreadableSettingsException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Reads and writes [LauncherSettings] as JSON. Reading keeps every part of a document it can read
 * and uses defaults for the rest, so a file from an older or newer build never costs the user the
 * settings that are still valid.
 */
object SettingsJson {
    val json = Json {
        ignoreUnknownKeys = true
        // Turns an enum value this build does not know, or a null where a value belongs, into the default.
        coerceInputValues = true
        encodeDefaults = true
    }

    fun encode(settings: LauncherSettings): String = json.encodeToString(LauncherSettings.serializer(), settings)

    /** Empty text is a document nobody has written yet, so it reads as defaults. */
    fun decode(text: String): LauncherSettings {
        if (text.isBlank()) return LauncherSettings().sanitized()

        val root = try {
            json.parseToJsonElement(text)
        } catch (error: SerializationException) {
            throw UnreadableSettingsException("Settings are not JSON", error)
        }
        if (root !is JsonObject) throw UnreadableSettingsException("Settings are not a JSON object")

        val settings = decodeOrNull(LauncherSettings.serializer(), root) ?: salvageSettings(root)
        return settings.sanitized().copy(holdsOldSnapshots = root.holdsOldSnapshots())
    }

    /** Whether a saved result holds more than its name, as builds before the slim snapshot wrote. */
    private fun JsonObject.holdsOldSnapshots(): Boolean =
        (get(SAVED_RESULTS_KEY) as? JsonObject)?.values?.any { saved -> saved is JsonObject && saved.keys.any { key -> key != SAVED_TITLE_KEY } } == true

    /** How many entries the stored home widget list holds, or null when the text has none to count. */
    fun storedWidgetEntries(text: String): Int? {
        val root = try {
            json.parseToJsonElement(text)
        } catch (_: SerializationException) {
            return null
        }
        val home = (root as? JsonObject)?.get(HOME_KEY) as? JsonObject ?: return null
        return (home[WIDGETS_KEY] as? JsonArray)?.size
    }

    private fun salvageSettings(root: JsonObject): LauncherSettings {
        val theme = (root[THEME_KEY] as? JsonObject)?.let(::salvageTheme) ?: ThemeSettings()
        val icons = (root[ICONS_KEY] as? JsonObject)
            ?.let { iconsObject -> salvageFields(iconsObject, IconSettings.serializer()) }
            ?: IconSettings()
        val overrides = (root[APP_OVERRIDES_KEY] as? JsonObject)
            ?.mapNotNull { (appId, value) -> decodeOrNull(AppOverride.serializer(), value)?.let { appId to it } }
            ?.toMap()
            .orEmpty()
        val favorites = root[FAVORITE_APPS_KEY]?.let { element -> decodeOrNull(appIdList, element) }.orEmpty()
        val hidden = root[HIDDEN_APPS_KEY]?.let { element -> decodeOrNull(appIdList, element) }.orEmpty()
        val tags = (root[APP_TAGS_KEY] as? JsonObject)
            ?.mapNotNull { (appId, value) -> decodeOrNull(appIdList, value)?.let { appId to it } }
            ?.toMap()
            .orEmpty()
        val searchEngine = root[SEARCH_ENGINE_KEY]
            ?.let { element -> decodeOrNull(SearchEngine.serializer(), element) }
            ?: SearchEngine.Google
        val appListOrder = root[APP_LIST_ORDER_KEY]
            ?.let { element -> decodeOrNull(AppListOrder.serializer(), element) }
            ?: AppListOrder.Alphabetical
        val allAppsLayout = root[ALL_APPS_LAYOUT_KEY]
            ?.let { element -> decodeOrNull(AllAppsLayout.serializer(), element) }
            ?: AllAppsLayout.List
        val learnFromUsage = root[LEARN_FROM_USAGE_KEY]
            ?.let { element -> decodeOrNull(Boolean.serializer(), element) }
            ?: true
        val home = (root[HOME_KEY] as? JsonObject)?.let(::salvageHome) ?: HomeSettings()
        val searchProviders = (root[SEARCH_PROVIDERS_KEY] as? JsonObject)
            ?.mapNotNull { (provider, enabled) ->
                val readProvider = decodeOrNull(SearchProviderId.serializer(), JsonPrimitive(provider)) ?: return@mapNotNull null
                decodeOrNull(Boolean.serializer(), enabled)?.let { readEnabled -> readProvider to readEnabled }
            }
            ?.toMap()
            .orEmpty()
        val onlineResults = root[ONLINE_RESULTS_KEY]
            ?.let { element -> decodeOrNull(Boolean.serializer(), element) }
            ?: false
        val webEngines = (root[WEB_ENGINES_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(WebEngine.serializer(), element) }
            .orEmpty()
        val resultTags = (root[RESULT_TAGS_KEY] as? JsonObject)
            ?.mapNotNull { (key, value) -> decodeOrNull(appIdList, value)?.let { key to it } }
            ?.toMap()
            .orEmpty()
        val quickActions = (root[QUICK_ACTIONS_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(QuickActionEntry.serializer(), element) }
            .orEmpty()
        val customIntentActions = (root[CUSTOM_INTENT_ACTIONS_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(CustomIntentAction.serializer(), element) }
            .orEmpty()
        val tagList = (root[TAG_LIST_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(TagEntry.serializer(), element) }
            .orEmpty()
        val savedResults = (root[SAVED_RESULTS_KEY] as? JsonObject)
            ?.mapNotNull { (key, value) -> decodeOrNull(SavedResult.serializer(), value)?.let { key to it } }
            ?.toMap()
            .orEmpty()
        val resultNames = (root[RESULT_NAMES_KEY] as? JsonObject)
            ?.mapNotNull { (key, value) -> decodeOrNull(String.serializer(), value)?.let { key to it } }
            ?.toMap()
            .orEmpty()
        val searchAccessRow = root[SEARCH_ACCESS_ROW_KEY]
            ?.let { element -> decodeOrNull(Boolean.serializer(), element) }
            ?: true
        return LauncherSettings(
            theme = theme,
            icons = icons,
            appOverrides = overrides,
            favoriteApps = favorites,
            hiddenApps = hidden.toSet(),
            appTags = tags,
            searchEngine = searchEngine,
            appListOrder = appListOrder,
            allAppsLayout = allAppsLayout,
            learnFromUsage = learnFromUsage,
            home = home,
            searchProviders = searchProviders,
            onlineResults = onlineResults,
            webEngines = webEngines,
            resultTags = resultTags,
            favoriteResults = salvageStrings(root[FAVORITE_RESULTS_KEY]),
            hiddenResults = salvageStrings(root[HIDDEN_RESULTS_KEY]).toSet(),
            quickActions = quickActions,
            searchInApps = salvageStrings(root[SEARCH_IN_APPS_KEY]),
            customIntentActions = customIntentActions,
            tagList = tagList,
            savedResults = savedResults,
            resultNames = resultNames,
            wikipediaUrl = root[WIKIPEDIA_URL_KEY]?.let { element -> decodeOrNull(String.serializer(), element) }.orEmpty(),
            searchAccessRow = searchAccessRow,
            searchOpensKeyboard = root[SEARCH_OPENS_KEYBOARD_KEY]
                ?.let { element -> decodeOrNull(Boolean.serializer(), element) }
                ?: true,
            profilesHiddenFromSearch = salvageStrings(root[PROFILES_HIDDEN_FROM_SEARCH_KEY]).toSet(),
            searchFiltersOff = salvageStrings(root[SEARCH_FILTERS_OFF_KEY]).toSet(),
            appGridColumns = root[APP_GRID_COLUMNS_KEY]
                ?.let { element -> decodeOrNull(Int.serializer(), element) }
                ?: LauncherSettings.DEFAULT_APP_GRID_COLUMNS,
        )
    }

    /**
     * Widgets, tiles and gestures are kept entry by entry, so one this build cannot read costs
     * only itself. Layout is kept field by field for the same reason.
     */
    private fun salvageHome(homeObject: JsonObject): HomeSettings {
        val widgets = (homeObject[WIDGETS_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(PlacedWidget.serializer(), element) }
            .orEmpty()
        val gestures = (homeObject[GESTURES_KEY] as? JsonObject)
            ?.mapNotNull { (gesture, action) ->
                val readGesture = decodeOrNull(HomeGesture.serializer(), JsonPrimitive(gesture)) ?: return@mapNotNull null
                decodeOrNull(GestureAction.serializer(), action)?.let { readAction -> readGesture to readAction }
            }
            ?.toMap()
            .orEmpty()
        // Kept null when the document has no tiles array, so the dock still seeds on first read.
        val tiles = (homeObject[TILES_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(HomeTile.serializer(), element) }
        val gestureTargets = (homeObject[GESTURE_TARGETS_KEY] as? JsonObject)
            ?.mapNotNull { (gesture, target) ->
                val readGesture = decodeOrNull(HomeGesture.serializer(), JsonPrimitive(gesture)) ?: return@mapNotNull null
                decodeOrNull(String.serializer(), target)?.let { readTarget -> readGesture to readTarget }
            }
            ?.toMap()
            .orEmpty()
        val layout = (homeObject[LAYOUT_KEY] as? JsonObject)
            ?.let { layoutObject -> salvageFields(layoutObject, HomeLayout.serializer()) }
            ?: HomeLayout()
        val weather = (homeObject[WEATHER_KEY] as? JsonObject)
            ?.let { weatherObject -> salvageFields(weatherObject, WeatherSettings.serializer()) }
            ?: WeatherSettings()
        val otherFields = JsonObject(homeObject - WIDGETS_KEY - GESTURES_KEY - TILES_KEY - LAYOUT_KEY - GESTURE_TARGETS_KEY - WEATHER_KEY - IGNORED_PLAYERS_KEY)
        return salvageFields(otherFields, HomeSettings.serializer()).copy(
            widgets = widgets,
            gestures = gestures,
            tiles = tiles,
            layout = layout,
            gestureTargets = gestureTargets,
            weather = weather,
            ignoredPlayers = salvageStrings(homeObject[IGNORED_PLAYERS_KEY]).toSet(),
        )
    }

    private fun salvageTheme(themeObject: JsonObject): ThemeSettings {
        val palettes = (themeObject[CUSTOM_PALETTES_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(CustomPalette.serializer(), element) }
            .orEmpty()
        val otherFields = JsonObject(themeObject - CUSTOM_PALETTES_KEY)
        return salvageFields(otherFields, ThemeSettings.serializer()).copy(customPalettes = palettes)
    }

    /** Every string in [element] when it is an array, skipping entries that are not strings. */
    private fun salvageStrings(element: JsonElement?): List<String> =
        (element as? JsonArray)?.mapNotNull { entry -> decodeOrNull(String.serializer(), entry) }.orEmpty()

    /** Keeps each field that reads on its own. Only valid for classes whose every field has a default. */
    private fun <T> salvageFields(source: JsonObject, serializer: KSerializer<T>): T {
        val readable = source.filter { (key, value) -> decodeOrNull(serializer, JsonObject(mapOf(key to value))) != null }
        return json.decodeFromJsonElement(serializer, JsonObject(readable))
    }

    private fun <T> decodeOrNull(serializer: KSerializer<T>, element: JsonElement): T? = try {
        json.decodeFromJsonElement(serializer, element)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IndexOutOfBoundsException) {
        // What the library throws, instead of its own error, for a list or object where a lone string belongs.
        null
    }
}

/** Pulls every number back into the range the screens and theme were built for. */
fun LauncherSettings.sanitized(): LauncherSettings {
    // A list key must be unique, and a favourite listed twice would be drawn twice.
    val favorites = favoriteApps.distinct()
    return copy(
        theme = theme.sanitized(),
        favoriteApps = favorites,
        appGridColumns = appGridColumns.coerceIn(LauncherSettings.MIN_APP_GRID_COLUMNS, LauncherSettings.MAX_APP_GRID_COLUMNS),
        appTags = appTags.sanitizedTags(),
        home = home.sanitized(favorites),
        resultTags = resultTags.filterKeys(String::isNotBlank).sanitizedTags(),
        favoriteResults = favoriteResults.filter(String::isNotBlank).distinct(),
        hiddenResults = hiddenResults.filterTo(LinkedHashSet(), String::isNotBlank),
        // An id names one engine, and an engine needs a name and a place for the terms.
        webEngines = webEngines
            .filter { engine -> engine.id.isNotBlank() && engine.name.isNotBlank() && WebEngine.TERMS_PLACEHOLDER in engine.urlTemplate }
            .distinctBy { engine -> engine.id },
        quickActions = quickActions.distinctBy { entry -> entry.kind },
        searchInApps = searchInApps.filter(::isPackageName).distinct(),
        // An id names one action, and one that could never be offered is not kept.
        customIntentActions = customIntentActions
            .filter { action -> action.id.isNotBlank() && customActionProblems(action).isEmpty() }
            .distinctBy { action -> action.id },
        // A tag is one tag whatever its case, as search treats it.
        tagList = tagList
            .map { entry -> entry.copy(name = entry.name.trim()) }
            .filter { entry -> entry.name.isNotEmpty() }
            .distinctBy { entry -> entry.name.lowercase(Locale.ROOT) },
        savedResults = savedResults
            .filterKeys { key -> key in favoriteResults || key in resultTags || key in hiddenResults }
            // Older builds saved a nameless contact under its number or address.
            .filterNot { (key, saved) -> ResultKey.parse(key)?.kind == ResultKind.Contact && isNumberOrAddress(saved.title) },
        resultNames = resultNames.sanitizedNames(),
    )
}

/** A key of a kind this build does not know keeps its name, for the newer build that wrote it. */
private fun Map<String, String>.sanitizedNames(): Map<String, String> =
    mapValues { (_, name) -> name.trim() }.filter { (key, name) ->
        val kind = ResultKey.parse(key)?.kind
        val isNamed = key.isNotBlank() && name.isNotEmpty()
        isNamed && (kind == null || kind in RenameableKinds) && !(kind == ResultKind.Contact && isNumberOrAddress(name))
    }

private fun Map<String, List<String>>.sanitizedTags(): Map<String, List<String>> =
    mapValues { (_, tags) -> tags.map(String::trim).filter(String::isNotEmpty).distinct() }
        .filterValues { tags -> tags.isNotEmpty() }

private fun HomeSettings.sanitized(favoriteApps: List<String>): HomeSettings {
    val keptLayout = layout.sanitized()
    val clamped = copy(
        pageCount = pageCount.coerceIn(1, HomeSettings.MAX_PAGES),
        layout = keptLayout,
        weather = weather.sanitized(),
        ignoredPlayers = ignoredPlayers.filter(::isPackageName).toSet(),
        // A widget id names one view, and a list key must be unique.
        widgets = widgets
            .filter { widget -> widget.provider.isNotBlank() }
            .distinctBy { widget -> widget.appWidgetId }
            .map { widget ->
                widget.copy(
                    heightDp = widget.heightDp.coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP),
                    page = widget.page.coerceIn(0, HomeSettings.MAX_PAGES - 1),
                    spanX = widget.spanX.coerceIn(1, keptLayout.columns),
                    spanY = widget.spanY.coerceIn(1, keptLayout.rows),
                )
            },
    )
    return clamped.normalized(favoriteApps)
}

private fun HomeLayout.sanitized(): HomeLayout = copy(
    columns = columns.coerceIn(HomeLayout.MIN_COLUMNS, HomeLayout.MAX_COLUMNS),
    rows = rows.coerceIn(HomeLayout.MIN_ROWS, HomeLayout.MAX_ROWS),
    // Nearest step inside the range, so a hand-edited value still lands on a slider stop.
    iconScalePercent = (iconScalePercent.coerceIn(HomeLayout.MIN_ICON_SCALE, HomeLayout.MAX_ICON_SCALE) +
        HomeLayout.ICON_SCALE_STEP / 2) / HomeLayout.ICON_SCALE_STEP * HomeLayout.ICON_SCALE_STEP,
)

private fun ThemeSettings.sanitized(): ThemeSettings = copy(
    backgroundOpacity = backgroundOpacity.finiteOr(ThemeSettings.DEFAULT_BACKGROUND_OPACITY).coerceIn(0f, 1f),
    wallpaperBlurDp = wallpaperBlurDp.coerceIn(0, ThemeSettings.MAX_WALLPAPER_BLUR_DP),
    wallpaperDimPercent = wallpaperDimPercent.coerceIn(0, ThemeSettings.MAX_WALLPAPER_DIM_PERCENT),
    cornerRadiusDp = cornerRadiusDp.coerceIn(0, ThemeSettings.MAX_CORNER_RADIUS_DP),
    textScale = textScale.finiteOr(1f).coerceIn(ThemeSettings.MIN_TEXT_SCALE, ThemeSettings.MAX_TEXT_SCALE),
)

private fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback
