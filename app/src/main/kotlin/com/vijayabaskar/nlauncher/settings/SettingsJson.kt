package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.SearchEngine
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
private const val HOME_KEY = "home"
private const val WIDGETS_KEY = "widgets"
private const val GESTURES_KEY = "gestures"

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
        if (text.isBlank()) return LauncherSettings()

        val root = try {
            json.parseToJsonElement(text)
        } catch (error: SerializationException) {
            throw UnreadableSettingsException("Settings are not JSON", error)
        }
        if (root !is JsonObject) throw UnreadableSettingsException("Settings are not a JSON object")

        val settings = decodeOrNull(LauncherSettings.serializer(), root) ?: salvageSettings(root)
        return settings.sanitized()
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
        val home = (root[HOME_KEY] as? JsonObject)?.let(::salvageHome) ?: HomeSettings()
        return LauncherSettings(
            theme = theme,
            icons = icons,
            appOverrides = overrides,
            favoriteApps = favorites,
            hiddenApps = hidden.toSet(),
            appTags = tags,
            searchEngine = searchEngine,
            home = home,
        )
    }

    /** Widgets and gestures are kept entry by entry, so one this build cannot read costs only itself. */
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
        val otherFields = JsonObject(homeObject - WIDGETS_KEY - GESTURES_KEY)
        return salvageFields(otherFields, HomeSettings.serializer()).copy(widgets = widgets, gestures = gestures)
    }

    private fun salvageTheme(themeObject: JsonObject): ThemeSettings {
        val palettes = (themeObject[CUSTOM_PALETTES_KEY] as? JsonArray)
            ?.mapNotNull { element -> decodeOrNull(CustomPalette.serializer(), element) }
            .orEmpty()
        val otherFields = JsonObject(themeObject - CUSTOM_PALETTES_KEY)
        return salvageFields(otherFields, ThemeSettings.serializer()).copy(customPalettes = palettes)
    }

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
    }
}

/** Pulls every number back into the range the screens and theme were built for. */
fun LauncherSettings.sanitized(): LauncherSettings = copy(
    theme = theme.sanitized(),
    // A list key must be unique, and a favourite listed twice would be drawn twice.
    favoriteApps = favoriteApps.distinct(),
    appTags = appTags
        .mapValues { (_, tags) -> tags.map(String::trim).filter(String::isNotEmpty).distinct() }
        .filterValues { tags -> tags.isNotEmpty() },
    home = home.sanitized(),
)

private fun HomeSettings.sanitized(): HomeSettings = copy(
    // A widget id names one view, and a list key must be unique.
    widgets = widgets
        .filter { widget -> widget.provider.isNotBlank() }
        .distinctBy { widget -> widget.appWidgetId }
        .map { widget -> widget.copy(heightDp = widget.heightDp.coerceIn(PlacedWidget.MIN_HEIGHT_DP, PlacedWidget.MAX_HEIGHT_DP)) },
)

private fun ThemeSettings.sanitized(): ThemeSettings = copy(
    backgroundOpacity = backgroundOpacity.finiteOr(ThemeSettings.DEFAULT_BACKGROUND_OPACITY).coerceIn(0f, 1f),
    wallpaperBlurDp = wallpaperBlurDp.coerceIn(0, ThemeSettings.MAX_WALLPAPER_BLUR_DP),
    cornerRadiusDp = cornerRadiusDp.coerceIn(0, ThemeSettings.MAX_CORNER_RADIUS_DP),
    textScale = textScale.finiteOr(1f).coerceIn(ThemeSettings.MIN_TEXT_SCALE, ThemeSettings.MAX_TEXT_SCALE),
)

private fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback
