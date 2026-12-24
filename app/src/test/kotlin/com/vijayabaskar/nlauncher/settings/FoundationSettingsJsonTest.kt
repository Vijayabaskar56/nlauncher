package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.search.SearchProviderId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The settings added for search providers, result keys, quick actions, built-in widgets and new gestures. */
class FoundationSettingsJsonTest {
    private val engine = WebEngine(id = "e1", name = "Kagi", urlTemplate = "https://kagi.com/search?q={terms}", prefix = "k")

    private val customised = LauncherSettings(
        home = HomeSettings(
            showClock = false,
            tiles = emptyList(),
            gestures = mapOf(HomeGesture.EdgeSwipeLeft to GestureAction.LaunchResult, HomeGesture.HomeButton to GestureAction.Recents),
            gestureTargets = mapOf(HomeGesture.EdgeSwipeLeft to "1:app:com.example/.Main@0"),
            widgets = listOf(
                PlacedWidget(
                    appWidgetId = -1,
                    provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Weather),
                    page = 0,
                    x = 0,
                    y = 2,
                    spanX = 2,
                    spanY = 1,
                ),
            ),
        ),
        searchProviders = mapOf(SearchProviderId.Contacts to false, SearchProviderId.Wikipedia to false),
        onlineResults = true,
        webEngines = listOf(engine),
        resultTags = mapOf("1:contact:abc" to listOf("family")),
        favoriteResults = listOf("1:file:content://media/1", "1:contact:abc"),
        hiddenResults = setOf("1:setting:wifi"),
        quickActions = listOf(QuickActionEntry(QuickActionKind.Email, enabled = false), QuickActionEntry(QuickActionKind.Call)),
        searchInApps = listOf("com.google.android.youtube", "com.android.vending"),
        customIntentActions = listOf(
            CustomIntentAction(id = "c1", label = "DuckDuckGo", uriTemplate = "https://duckduckgo.com/?q={query}"),
            CustomIntentAction(id = "c2", label = "Maps", intentAction = "android.intent.action.VIEW", uriTemplate = "geo:0,0?q={query}", packageName = "com.google.android.apps.maps"),
        ),
    )

    private fun read(text: String): LauncherSettings = SettingsJson.decode(text)

    @Test
    fun roundTripKeepsEveryNewField() {
        assertEquals(customised, read(SettingsJson.encode(customised)))
    }

    @Test
    fun defaultsGateOnlineResultsAndKeepLocalProvidersOn() {
        val settings = read("{}")
        assertFalse(settings.onlineResults)
        assertTrue(settings.isProviderEnabled(SearchProviderId.Contacts))
        assertTrue(settings.isProviderEnabled(SearchProviderId.Calendar))
        assertTrue(settings.isProviderEnabled(SearchProviderId.Files))
        assertTrue(settings.webEngines.isEmpty())
        assertTrue(settings.resultTags.isEmpty())
        assertTrue(settings.favoriteResults.isEmpty())
        assertTrue(settings.hiddenResults.isEmpty())
        assertEquals(defaultQuickActionOrder, settings.effectiveQuickActions().map { entry -> entry.kind })
        assertTrue(settings.searchInApps.isEmpty())
        assertTrue(settings.customIntentActions.isEmpty())
    }

    @Test
    fun appSearchesAndCustomActionsKeepEveryReadableEntryAndSkipTheRest() {
        val text = """
            {
              "theme": "not an object",
              "searchInApps": ["com.google.android.youtube", 4, "not a package", "com.android.vending", "com.google.android.youtube"],
              "customIntentActions": [
                {"id": "c1", "label": "DuckDuckGo", "uriTemplate": "https://duckduckgo.com/?q={query}"},
                {"id": "c2", "label": "", "uriTemplate": "https://x.com/{query}"},
                {"id": "c3", "label": "No placeholder", "uriTemplate": "https://x.com/"},
                {"label": "No id", "uriTemplate": "https://x.com/{query}"},
                "not an object",
                {"id": "c1", "label": "Same id", "uriTemplate": "https://y.com/{query}"},
                {"id": "c4", "label": "Maps", "intentAction": "android.intent.action.VIEW", "uriTemplate": "geo:0,0?q={query}", "packageName": "com.google.android.apps.maps", "fromTheFuture": 1}
              ]
            }
        """.trimIndent()

        val settings = read(text)

        assertEquals(listOf("com.google.android.youtube", "com.android.vending"), settings.searchInApps)
        assertEquals(listOf("c1", "c4"), settings.customIntentActions.map { action -> action.id })
        assertEquals("DuckDuckGo", settings.customIntentActions.first().label)
    }

    /** One bad entry in each new field, beside good ones, and a broken field elsewhere that forces salvage. */
    @Test
    fun salvageKeepsEveryReadableEntryOfEachNewField() {
        val text = """
            {
              "theme": "not an object",
              "searchProviders": {"Contacts": false, "Hologram": true, "Calendar": "maybe", "Files": false},
              "onlineResults": true,
              "webEngines": [
                {"id": "e1", "name": "Kagi", "urlTemplate": "https://kagi.com/search?q={terms}", "prefix": "k"},
                {"id": 7},
                {"id": "e2", "name": "Ecosia", "urlTemplate": "https://www.ecosia.org/search?q={terms}"}
              ],
              "resultTags": {"1:contact:abc": ["family"], "1:file:x": 5, "1:place:y": ["home"]},
              "favoriteResults": ["1:contact:abc", 3, "1:file:x"],
              "hiddenResults": ["1:setting:wifi", null],
              "quickActions": [{"kind": "Email", "enabled": false}, {"kind": "Teleport"}, {"kind": "Call"}],
              "home": {
                "showClock": false,
                "gestures": {"EdgeSwipeRight": "PowerMenu", "EdgeSwipeLeft": "Levitate"},
                "gestureTargets": {"EdgeSwipeRight": "1:app:a/.B@0", "Nod": "1:app:c/.D@0", "EdgeSwipeLeft": 4},
                "widgets": [
                  {"appWidgetId": -1, "provider": "nlauncher:builtin:music", "x": 0, "y": 0},
                  {"appWidgetId": "x", "provider": "com.example/.W"}
                ]
              }
            }
        """.trimIndent()

        val settings = read(text)

        assertEquals(mapOf(SearchProviderId.Contacts to false, SearchProviderId.Files to false), settings.searchProviders)
        assertTrue(settings.onlineResults)
        assertEquals(listOf("e1", "e2"), settings.webEngines.map { webEngine -> webEngine.id })
        assertEquals(mapOf("1:contact:abc" to listOf("family"), "1:place:y" to listOf("home")), settings.resultTags)
        assertEquals(listOf("1:contact:abc", "1:file:x"), settings.favoriteResults)
        assertEquals(setOf("1:setting:wifi"), settings.hiddenResults)
        assertEquals(
            listOf(QuickActionEntry(QuickActionKind.Email, enabled = false), QuickActionEntry(QuickActionKind.Call)),
            settings.quickActions,
        )
        assertEquals(mapOf(HomeGesture.EdgeSwipeRight to GestureAction.PowerMenu), settings.home.gestures)
        assertEquals(mapOf(HomeGesture.EdgeSwipeRight to "1:app:a/.B@0"), settings.home.gestureTargets)
        assertEquals(listOf(BuiltinWidgetKind.Music), settings.home.widgets.map { widget -> widget.builtinKind })
    }

    @Test
    fun repeatedAndBlankEntriesAreDropped() {
        val settings = LauncherSettings(
            favoriteResults = listOf("1:contact:a", "", "1:contact:a"),
            resultTags = mapOf("1:contact:a" to listOf(" work ", "work", ""), "" to listOf("x"), "1:file:b" to listOf(" ")),
            webEngines = listOf(engine, engine.copy(name = "Again"), engine.copy(id = "e3", urlTemplate = "https://no.terms/")),
            quickActions = listOf(QuickActionEntry(QuickActionKind.Call), QuickActionEntry(QuickActionKind.Call, enabled = false)),
        ).sanitized()

        assertEquals(listOf("1:contact:a"), settings.favoriteResults)
        assertEquals(mapOf("1:contact:a" to listOf("work")), settings.resultTags)
        assertEquals(listOf(engine), settings.webEngines)
        assertEquals(listOf(QuickActionEntry(QuickActionKind.Call)), settings.quickActions)
    }

    @Test
    fun aProviderSwitchStoresOnlyWhatDiffersFromItsDefault() {
        val off = LauncherSettings().withProviderEnabled(SearchProviderId.Contacts, enabled = false)
        assertEquals(mapOf(SearchProviderId.Contacts to false), off.searchProviders)
        assertFalse(off.isProviderEnabled(SearchProviderId.Contacts))

        val backOn = off.withProviderEnabled(SearchProviderId.Contacts, enabled = true)
        assertEquals(emptyMap<SearchProviderId, Boolean>(), backOn.searchProviders)
        assertTrue(backOn.isProviderEnabled(SearchProviderId.Contacts))
    }

    @Test
    fun quickActionsKeepTheUserOrderAndAppendKindsTheyNeverOrdered() {
        val settings = LauncherSettings(quickActions = listOf(QuickActionEntry(QuickActionKind.Share, enabled = false)))

        val effective = settings.effectiveQuickActions()

        assertEquals(QuickActionEntry(QuickActionKind.Share, enabled = false), effective.first())
        assertEquals(QuickActionKind.entries.toSet(), effective.map { entry -> entry.kind }.toSet())
        assertEquals(QuickActionKind.entries.size, effective.size)
    }

    @Test
    fun builtInWidgetsSurviveSanitisingBesideAppWidgets() {
        val appWidget = PlacedWidget(appWidgetId = 1, provider = "com.example/.W", page = 0, x = 0, y = 0)
        val builtin = PlacedWidget(
            appWidgetId = PlacedWidget.nextBuiltinId(listOf(appWidget)),
            provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Calendar),
            page = 0,
            x = 0,
            y = 2,
        )
        val home = read(SettingsJson.encode(LauncherSettings(home = HomeSettings(showClock = false, tiles = emptyList(), widgets = listOf(appWidget, builtin))))).home

        assertEquals(listOf(1, -1), home.widgets.map { widget -> widget.appWidgetId })
        assertEquals(BuiltinWidgetKind.Calendar, home.widgets.last().builtinKind)
        assertFalse(home.widgets.first().isBuiltin)
    }

    @Test
    fun builtInIdsAreNegativeAndNeverReused() {
        assertEquals(-1, PlacedWidget.nextBuiltinId(emptyList()))
        val placed = listOf(
            PlacedWidget(appWidgetId = 12, provider = "a/.W"),
            PlacedWidget(appWidgetId = -3, provider = PlacedWidget.builtinProvider(BuiltinWidgetKind.Notes)),
        )
        assertEquals(-4, PlacedWidget.nextBuiltinId(placed))
    }

    @Test
    fun aBuiltInKindFromANewerBuildStaysBuiltIn() {
        val widget = PlacedWidget(appWidgetId = -2, provider = PlacedWidget.BUILTIN_PROVIDER_PREFIX + "aquarium")
        assertTrue(widget.isBuiltin)
        assertEquals(null, widget.builtinKind)
    }
}
