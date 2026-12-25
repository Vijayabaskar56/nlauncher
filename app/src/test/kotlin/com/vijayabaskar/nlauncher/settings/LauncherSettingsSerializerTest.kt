package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.theme.PaletteColors
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.theme.LayoutDensity
import com.vijayabaskar.nlauncher.theme.ThemeMode
import androidx.datastore.core.CorruptionException
import com.vijayabaskar.nlauncher.commands.SearchEngine
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSettingsSerializerTest {
    private val defaults = LauncherSettings(home = HomeSettings(tiles = emptyList())).sanitized()
    private val samplePalette = CustomPalette(
        id = "custom:one",
        name = "Ocean",
        isDark = true,
        colors = PaletteColors(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
    )

    private val customised = LauncherSettings(
        theme = ThemeSettings(
            mode = ThemeMode.Dark,
            darkPaletteId = samplePalette.id,
            customPalettes = listOf(samplePalette),
            backgroundOpacity = 0.5f,
            wallpaperBlurDp = 12,
            wallpaperDimPercent = 35,
            cornerRadiusDp = 20,
            density = LayoutDensity.Compact,
            font = FontChoice.Monospace,
            textScale = 1.1f,
        ),
        icons = IconSettings(iconPackPackage = "com.example.pack", themedIcons = true, shape = IconShape.Squircle),
        appOverrides = mapOf("app/one" to AppOverride(label = "One", icon = IconRef("com.example.pack", "one"))),
        favoriteApps = listOf("app/two", "app/one"),
        hiddenApps = setOf("app/three"),
        appTags = mapOf("app/one" to listOf("work", "chat")),
        searchEngine = SearchEngine.DuckDuckGo,
        appListOrder = AppListOrder.MostUsed,
        allAppsLayout = AllAppsLayout.Grid,
        learnFromUsage = false,
        home = HomeSettings(
            showClock = false,
            showMedia = false,
            showBadges = false,
            glassWidgets = true,
            widgets = listOf(
                PlacedWidget(
                    appWidgetId = 7,
                    provider = "com.example/.Widget",
                    heightDp = 200,
                    page = 0,
                    x = 0,
                    y = 0,
                    spanX = 2,
                    spanY = 2,
                ),
            ),
            gestures = mapOf(HomeGesture.PullDown to GestureAction.QuickSettings, HomeGesture.DoubleTap to GestureAction.LockScreen),
            pageCount = 2,
            layout = HomeLayout(columns = 5, rows = 6, iconScalePercent = 110, showLabels = false),
            tiles = listOf(
                HomeTile(kind = TileKind.App, page = 0, x = 1, y = 2, appId = "app/two"),
                HomeTile(
                    kind = TileKind.Folder,
                    page = 1,
                    x = 0,
                    y = 0,
                    folder = HomeFolder(id = "folder-1", title = "Work", appIds = listOf("app/one", "app/four")),
                ),
            ),
        ),
    )

    private fun read(text: String): LauncherSettings = readBytes(text.encodeToByteArray())

    private fun readBytes(bytes: ByteArray): LauncherSettings = runBlocking {
        LauncherSettingsSerializer.readFrom(ByteArrayInputStream(bytes))
    }

    @Test
    fun roundTripKeepsEveryField() = runTest {
        val output = ByteArrayOutputStream()
        LauncherSettingsSerializer.writeTo(customised, output)

        val readBack = LauncherSettingsSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))

        assertEquals(customised, readBack)
    }

    @Test
    fun emptyFileReadsAsDefaults() {
        assertEquals(defaults, read(""))
    }

    @Test
    fun emptyObjectReadsAsDefaults() {
        assertEquals(defaults, read("{}"))
    }

    @Test
    fun missingFieldsTakeDefaults() {
        val olderFile = """{"theme":{"mode":"Dark"},"icons":{}}"""

        val settings = read(olderFile)

        assertEquals(defaults.copy(theme = ThemeSettings(mode = ThemeMode.Dark)), settings)
    }

    @Test
    fun unknownKeysAreIgnored() {
        val newerFile = """
            {"theme":{"mode":"Light","glassEffect":true},"icons":{"shape":"Circle","badge":{"on":1}},
             "widgets":[1,2,3]}
        """.trimIndent()

        val settings = read(newerFile)

        assertEquals(ThemeMode.Light, settings.theme.mode)
        assertEquals(IconShape.Circle, settings.icons.shape)
    }

    @Test
    fun unknownThemeModeTakesDefaultAndKeepsTheRest() {
        val settings = read("""{"theme":{"mode":"Sepia","cornerRadiusDp":20}}""")

        assertEquals(ThemeMode.System, settings.theme.mode)
        assertEquals(20, settings.theme.cornerRadiusDp)
    }

    @Test
    fun unknownDensityTakesDefault() {
        assertEquals(LayoutDensity.Comfortable, read("""{"theme":{"density":"Huge"}}""").theme.density)
    }

    @Test
    fun unknownFontTakesDefault() {
        assertEquals(FontChoice.System, read("""{"theme":{"font":"Handwriting"}}""").theme.font)
    }

    @Test
    fun missingOrUnknownSearchEngineTakesGoogleAndKeepsTheRest() {
        assertEquals(SearchEngine.Google, read("""{"theme":{"mode":"Dark"}}""").searchEngine)

        val unknown = read("""{"searchEngine":"Bing","theme":{"mode":"Dark"},"favoriteApps":["a"]}""")
        assertEquals(SearchEngine.Google, unknown.searchEngine)
        assertEquals(ThemeMode.Dark, unknown.theme.mode)
        assertEquals(listOf("a"), unknown.favoriteApps)

        val wrongType = read("""{"searchEngine":7,"favoriteApps":["a"]}""")
        assertEquals(SearchEngine.Google, wrongType.searchEngine)
        assertEquals(listOf("a"), wrongType.favoriteApps)
    }

    @Test
    fun searchEngineSurvivesABrokenFieldElsewhere() {
        val settings = read(
            """{"searchEngine":"duckduckgo","theme":{"backgroundOpacity":"lots"},"favoriteApps":["a"]}""",
        )

        assertEquals(SearchEngine.DuckDuckGo, settings.searchEngine)
        assertEquals(ThemeSettings.DEFAULT_BACKGROUND_OPACITY, settings.theme.backgroundOpacity)
        assertEquals(listOf("a"), settings.favoriteApps)

        val unknownEngine = read("""{"searchEngine":"Bing","theme":{"backgroundOpacity":"lots"},"favoriteApps":["a"]}""")
        assertEquals(SearchEngine.Google, unknownEngine.searchEngine)
        assertEquals(listOf("a"), unknownEngine.favoriteApps)
    }

    @Test
    fun unknownIconShapeTakesDefaultAndKeepsTheRest() {
        val settings = read("""{"icons":{"shape":"Hexagon","themedIcons":true}}""")

        assertEquals(IconShape.Circle, settings.icons.shape)
        assertEquals(true, settings.icons.themedIcons)
    }

    @Test
    fun freshInstallDefaultsHideLabelsAndUseCircleIcons() {
        val defaults = LauncherSettings()

        assertEquals(false, defaults.home.layout.showLabels)
        assertEquals(IconShape.Circle, defaults.icons.shape)
        assertEquals(false, read("{}").home.layout.showLabels)
        assertEquals(IconShape.Circle, read("{}").icons.shape)
    }

    @Test
    fun oneBrokenCustomPaletteDoesNotCostTheOthersOrOtherSettings() {
        val goodPalette = SettingsJson.json.encodeToString(CustomPalette.serializer(), samplePalette)
        val text = """
            {"theme":{"mode":"Dark","customPalettes":[$goodPalette,{"id":"custom:two","name":"Half"}]},
             "icons":{"themedIcons":true}}
        """.trimIndent()

        val settings = read(text)

        assertEquals(listOf(samplePalette), settings.theme.customPalettes)
        assertEquals(ThemeMode.Dark, settings.theme.mode)
        assertEquals(true, settings.icons.themedIcons)
    }

    @Test
    fun fieldWithWrongTypeTakesDefaultAndKeepsTheRest() {
        val settings = read("""{"theme":{"backgroundOpacity":"lots","mode":"Light"},"appOverrides":{"a":{"label":"A"},"b":7}}""")

        assertEquals(ThemeSettings.DEFAULT_BACKGROUND_OPACITY, settings.theme.backgroundOpacity)
        assertEquals(ThemeMode.Light, settings.theme.mode)
        assertEquals(mapOf("a" to AppOverride(label = "A")), settings.appOverrides)
    }

    @Test
    fun appMarksSurviveABrokenFieldElsewhere() {
        val settings = read(
            """{"theme":{"backgroundOpacity":"lots"},"favoriteApps":["a","b"],"hiddenApps":["c"],"appTags":{"a":["work"],"b":7}}""",
        )

        assertEquals(listOf("a", "b"), settings.favoriteApps)
        assertEquals(setOf("c"), settings.hiddenApps)
        assertEquals(mapOf("a" to listOf("work")), settings.appTags)
    }

    @Test
    fun repeatedFavouritesAndBlankTagsAreDropped() {
        val settings = read("""{"favoriteApps":["a","b","a"],"appTags":{"a":[" work ","","work"],"b":[" "]}}""")

        assertEquals(listOf("a", "b"), settings.favoriteApps)
        assertEquals(mapOf("a" to listOf("work")), settings.appTags)
    }

    @Test
    fun homeSurvivesABrokenFieldElsewhereAndKeepsItsReadableEntries() {
        val settings = read(
            """
            {"theme":{"backgroundOpacity":"lots"},
             "home":{"showClock":false,"showBadges":"sometimes",
                     "widgets":[{"appWidgetId":3,"provider":"a/b","heightDp":200},{"appWidgetId":"x"}],
                     "gestures":{"PullDown":"QuickSettings","DoubleTap":"Teleport","Shake":"None"}}}
            """.trimIndent(),
        )

        assertEquals(false, settings.home.showClock)
        assertEquals(true, settings.home.showBadges)
        assertEquals(
            listOf(
                PlacedWidget(
                    appWidgetId = 3,
                    provider = "a/b",
                    heightDp = 200,
                    page = 0,
                    x = 0,
                    y = 1,
                    spanX = 4,
                    spanY = 2,
                ),
            ),
            settings.home.widgets,
        )
        assertEquals(mapOf(HomeGesture.PullDown to GestureAction.QuickSettings), settings.home.gestures)
    }

    @Test
    fun repeatedWidgetsAreDroppedAndTheirHeightsClamped() {
        val settings = read(
            """
            {"home":{"widgets":[{"appWidgetId":1,"provider":"a/b","heightDp":5},{"appWidgetId":1,"provider":"a/b","heightDp":90},
                                {"appWidgetId":2,"provider":"a/c","heightDp":9000},{"appWidgetId":4,"provider":" "}]}}
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                PlacedWidget(
                    appWidgetId = 1,
                    provider = "a/b",
                    heightDp = PlacedWidget.MIN_HEIGHT_DP,
                    page = 0,
                    x = 0,
                    y = 2,
                    spanX = 4,
                    spanY = 1,
                ),
                PlacedWidget(
                    appWidgetId = 2,
                    provider = "a/c",
                    heightDp = PlacedWidget.MAX_HEIGHT_DP,
                    page = 1,
                    x = 0,
                    y = 0,
                    spanX = 4,
                    spanY = 5,
                ),
            ),
            settings.home.widgets.filterNot(PlacedWidget::isBuiltin),
        )
        assertEquals(2, settings.home.pageCount)
    }

    @Test
    fun aGestureNobodySetTakesItsDefault() {
        val home = HomeSettings(gestures = mapOf(HomeGesture.PullDown to GestureAction.None))

        assertEquals(GestureAction.None, home.actionFor(HomeGesture.PullDown))
        assertEquals(GestureAction.HomeMenu, home.actionFor(HomeGesture.LongPress))
        assertEquals(GestureAction.Notifications, HomeSettings().actionFor(HomeGesture.PullDown))
        assertEquals(GestureAction.OpenSearch, HomeSettings().actionFor(HomeGesture.SwipeUp))
        assertEquals(GestureAction.None, HomeSettings().actionFor(HomeGesture.DoubleTap))
    }

    @Test
    fun missingTilesBecomesAnEmptyListSoTheDockSeedsOnlyOnce() {
        assertEquals(emptyList<HomeTile>(), read("""{"home":{}}""").home.tiles)
        assertEquals(emptyList<HomeTile>(), read("""{"home":{"tiles":[]}}""").home.tiles)
    }

    @Test
    fun salvageDropsOnlyTheUnreadableTileAndKeepsTheRestOfHome() {
        val settings = read(
            """
            {"home":{"showClock":false,"widgets":[{"appWidgetId":2,"provider":"a/b"}],
                     "tiles":[{"kind":"App","page":0,"x":0,"y":1,"appId":"a/b"},
                              {"kind":"Sticker","page":0,"x":1,"y":1},
                              {"kind":"App","x":2,"y":1},
                              {"kind":"Folder","page":0,"x":2,"y":1,"folder":{"id":"f1","appIds":["a","b"]}}]}}
            """.trimIndent(),
        )

        assertEquals(false, settings.home.showClock)
        assertEquals(listOf(2), settings.home.widgets.map { it.appWidgetId })
        assertEquals(
            listOf(
                HomeTile(kind = TileKind.App, page = 0, x = 0, y = 1, appId = "a/b"),
                HomeTile(kind = TileKind.Folder, page = 0, x = 2, y = 1, folder = HomeFolder(id = "f1", appIds = listOf("a", "b"))),
            ),
            settings.home.tiles,
        )
    }

    @Test
    fun layoutIsSalvagedFieldByFieldAndClamped() {
        val settings = read(
            """{"home":{"showClock":false,"layout":{"columns":"wide","rows":99,"iconScalePercent":118,"showLabels":false}}}""",
        )

        assertEquals(false, settings.home.showClock)
        assertEquals(HomeLayout(columns = 4, rows = 7, iconScalePercent = 120, showLabels = false), settings.home.layout)
    }

    @Test
    fun pageCountWidgetPageAndSpansAreClamped() {
        val settings = read(
            """{"home":{"showClock":false,"showMedia":false,"pageCount":99,"layout":{"columns":2,"rows":20},
                 "widgets":[{"appWidgetId":1,"provider":"a/b","page":-4,"x":0,"y":0,"spanX":9,"spanY":0}]}}""",
        )

        assertEquals(HomeSettings.MAX_PAGES, settings.home.pageCount)
        assertEquals(HomeLayout(columns = 3, rows = 7), settings.home.layout)
        val widget = settings.home.widgets.single()
        assertEquals(0, widget.page)
        assertEquals(3, widget.spanX)
        assertEquals(1, widget.spanY)
    }

    @Test
    fun `an explicit empty tiles array is never seeded from favourites`() {
        val settings = read("""{"favoriteApps":["a","b"],"home":{"tiles":[]}}""")

        assertEquals(emptyList<HomeTile>(), settings.home.tiles)
        assertEquals(listOf("a", "b"), settings.favoriteApps)
    }

    @Test
    fun `a bad layout column value falls back to four and keeps the tiles`() {
        val settings = read(
            """{"home":{"showClock":false,"showMedia":false,"layout":{"columns":"wide","rows":5},
                 "tiles":[{"kind":"App","page":0,"x":1,"y":2,"appId":"a"}]}}""",
        )

        assertEquals(4, settings.home.layout.columns)
        val tile = settings.home.tiles!!.single()
        assertEquals("a", tile.appId)
        assertEquals(1, tile.x)
        assertEquals(2, tile.y)
    }

    @Test
    fun `tile pages, pageCount and icon scale are clamped`() {
        val settings = read(
            """{"home":{"pageCount":0,"layout":{"iconScalePercent":113},"tiles":[
                 {"kind":"App","page":99,"x":0,"y":0,"appId":"a"},
                 {"kind":"App","page":-5,"x":1,"y":1,"appId":"b"}]}}""",
        )

        assertEquals(HomeSettings.MAX_PAGES, settings.home.pageCount)
        assertEquals(HomeLayout(columns = 4, rows = 5, iconScalePercent = 115), settings.home.layout)
        val tiles = settings.home.tiles!!
        assertEquals(7, tiles.first { tile -> tile.appId == "a" }.page)
        assertEquals(0, tiles.first { tile -> tile.appId == "b" }.page)
    }

    @Test
    fun `an unknown tile kind with no default fails to decode instead of coercing to App`() {
        val element = SettingsJson.json.parseToJsonElement("""{"kind":"Sticker","page":0,"x":0,"y":0}""")
        val direct = runCatching { SettingsJson.json.decodeFromJsonElement(HomeTile.serializer(), element) }
        assertTrue("An unknown tile kind must not coerce to App", direct.isFailure)

        val settings = read(
            """{"home":{"showClock":false,"showMedia":false,"tiles":[
                 {"kind":"App","page":0,"x":0,"y":0,"appId":"a"},
                 {"kind":"Sticker","page":0,"x":1,"y":0}]}}""",
        )
        assertEquals(listOf("a"), settings.home.tiles!!.map { tile -> tile.appId })
    }

    @Test
    fun oldSidewaysGesturesAreDroppedAlone() {
        val settings = read(
            """
            {"home":{"showClock":false,
                     "widgets":[{"appWidgetId":1,"provider":"a/b"}],
                     "gestures":{"PullDown":"QuickSettings","SwipeLeft":"Notifications","SwipeRight":"QuickSettings","SwipeUp":"QuickSettings"}}}
            """.trimIndent(),
        )

        assertEquals(false, settings.home.showClock)
        assertEquals(1, settings.home.widgets.size)
        assertEquals(
            mapOf(
                HomeGesture.PullDown to GestureAction.QuickSettings,
                HomeGesture.SwipeUp to GestureAction.QuickSettings,
            ),
            settings.home.gestures,
        )
    }

    @Test
    fun outOfRangeNumbersAreClamped() {
        val settings = read("""{"theme":{"backgroundOpacity":4,"wallpaperBlurDp":-3,"wallpaperDimPercent":95,"cornerRadiusDp":500,"textScale":0.1}}""")

        assertEquals(1f, settings.theme.backgroundOpacity)
        assertEquals(0, settings.theme.wallpaperBlurDp)
        assertEquals(ThemeSettings.MAX_WALLPAPER_DIM_PERCENT, settings.theme.wallpaperDimPercent)
        assertEquals(0, read("""{"theme":{"wallpaperDimPercent":-10}}""").theme.wallpaperDimPercent)
        assertEquals(ThemeSettings.MAX_CORNER_RADIUS_DP, settings.theme.cornerRadiusDp)
        assertEquals(ThemeSettings.MIN_TEXT_SCALE, settings.theme.textScale)
    }

    @Test
    fun corruptBytesAreACorruption() {
        val garbage = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x00, 0x13, 0x7B)

        assertThrows(CorruptionException::class.java) {
            readBytes(garbage)
        }
    }

    @Test
    fun truncatedJsonIsACorruption() {
        assertThrows(CorruptionException::class.java) { read("""{"theme":{"mode":"Da""") }
    }

    @Test
    fun jsonThatIsNotAnObjectIsACorruption() {
        assertThrows(CorruptionException::class.java) { read("[1,2,3]") }
    }

    @Test
    fun missingUsageControlsTakeDefaults() {
        val settings = read("""{"searchEngine":"duckduckgo","favoriteApps":["a"]}""")

        assertEquals(AppListOrder.Alphabetical, settings.appListOrder)
        assertEquals(AllAppsLayout.List, settings.allAppsLayout)
        assertEquals(true, settings.learnFromUsage)
        assertEquals(SearchEngine.DuckDuckGo, settings.searchEngine)
    }

    @Test
    fun allAppsLayoutRoundTripsAndDefaultsToList() = runTest {
        assertEquals(AllAppsLayout.List, LauncherSettings().allAppsLayout)
        assertEquals(AllAppsLayout.List, read("{}").allAppsLayout)

        val output = ByteArrayOutputStream()
        LauncherSettingsSerializer.writeTo(customised, output)
        val readBack = LauncherSettingsSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))
        assertEquals(AllAppsLayout.Grid, readBack.allAppsLayout)

        val olderFile = """{"allAppsLayout":"Graph"}"""
        val older = read(olderFile)
        assertEquals(AllAppsLayout.List, older.allAppsLayout)
        assertEquals(AllAppsLayout.List, read("""{"allAppsLayout":7}""").allAppsLayout)
    }

    @Test
    fun defaultFiltersAndGridColumnsRoundTripAndDefault() = runTest {
        assertEquals(emptySet<String>(), read("{}").searchFiltersOff)
        assertEquals(LauncherSettings.DEFAULT_APP_GRID_COLUMNS, read("{}").appGridColumns)

        val stored = LauncherSettings(searchFiltersOff = setOf("files", "articles"), appGridColumns = 6)
        val output = ByteArrayOutputStream()
        LauncherSettingsSerializer.writeTo(stored, output)
        val readBack = LauncherSettingsSerializer.readFrom(ByteArrayInputStream(output.toByteArray()))
        assertEquals(setOf("files", "articles"), readBack.searchFiltersOff)
        assertEquals(6, readBack.appGridColumns)
    }

    @Test
    fun aBrokenFilterEntryOrColumnCountCostsOnlyItself() {
        val settings = read("""{"searchFiltersOff":["files",3],"appGridColumns":"many","onlineResults":true}""")

        assertEquals(setOf("files"), settings.searchFiltersOff)
        assertEquals(LauncherSettings.DEFAULT_APP_GRID_COLUMNS, settings.appGridColumns)
        assertEquals(true, settings.onlineResults)
    }

    @Test
    fun gridColumnsAreKeptBetweenFourAndSix() {
        assertEquals(4, LauncherSettings(appGridColumns = 2).sanitized().appGridColumns)
        assertEquals(6, LauncherSettings(appGridColumns = 9).sanitized().appGridColumns)
        assertEquals(5, LauncherSettings(appGridColumns = 5).sanitized().appGridColumns)
    }

    @Test
    fun allAppsLayoutSurvivesABrokenFieldElsewhere() {
        val settings = read(
            """{"allAppsLayout":"Grid","theme":{"backgroundOpacity":"lots"},"favoriteApps":["a"]}""",
        )

        assertEquals(AllAppsLayout.Grid, settings.allAppsLayout)
        assertEquals(listOf("a"), settings.favoriteApps)
    }

    @Test
    fun appListOrderAndLearnFromUsageSurviveABrokenFieldElsewhere() {
        val settings = read(
            """{"appListOrder":"MostUsed","learnFromUsage":false,"theme":{"backgroundOpacity":"lots"},"favoriteApps":["a"]}""",
        )

        assertEquals(AppListOrder.MostUsed, settings.appListOrder)
        assertEquals(false, settings.learnFromUsage)
        assertEquals(listOf("a"), settings.favoriteApps)
    }

    @Test
    fun unknownAppListOrderTakesDefaultAndKeepsTheRest() {
        val settings = read("""{"appListOrder":"Random","learnFromUsage":false,"favoriteApps":["a"]}""")

        assertEquals(AppListOrder.Alphabetical, settings.appListOrder)
        assertEquals(false, settings.learnFromUsage)
        assertEquals(listOf("a"), settings.favoriteApps)
    }

    @Test
    fun wrongTypeUsageControlsTakeDefaultsAndKeepTheRest() {
        val settings = read("""{"appListOrder":7,"learnFromUsage":"yes","favoriteApps":["a"]}""")

        assertEquals(AppListOrder.Alphabetical, settings.appListOrder)
        assertEquals(true, settings.learnFromUsage)
        assertEquals(listOf("a"), settings.favoriteApps)
    }

    @Test
    fun anObjectWhereASearchEngineBelongsCostsOnlyThatField() {
        val settings = read("""{"searchEngine":{},"theme":{"mode":"Dark"},"favoriteApps":["a"],"hiddenResults":["1:file:f"]}""")

        assertEquals(SearchEngine.Google, settings.searchEngine)
        assertEquals(ThemeMode.Dark, settings.theme.mode)
        assertEquals(listOf("a"), settings.favoriteApps)
        assertEquals(setOf("1:file:f"), settings.hiddenResults)
    }

    @Test
    fun aListWhereASingleValueBelongsCostsOnlyThatField() {
        val settings = read(
            """
            {"learnFromUsage":[],"appGridColumns":[6],"wikipediaUrl":[[]],"appListOrder":["MostUsed"],
             "theme":{"mode":[],"cornerRadiusDp":20},"icons":{"shape":[],"themedIcons":true},
             "allAppsLayout":"Grid","favoriteApps":["a"]}
            """.trimIndent(),
        )

        assertEquals(true, settings.learnFromUsage)
        assertEquals(LauncherSettings.DEFAULT_APP_GRID_COLUMNS, settings.appGridColumns)
        assertEquals("", settings.wikipediaUrl)
        assertEquals(AppListOrder.Alphabetical, settings.appListOrder)
        assertEquals(ThemeSettings(cornerRadiusDp = 20), settings.theme)
        assertEquals(IconSettings(themedIcons = true), settings.icons)
        assertEquals(AllAppsLayout.Grid, settings.allAppsLayout)
        assertEquals(listOf("a"), settings.favoriteApps)
    }

    @Test
    fun aNestedListInAListOfResultKeysCostsOnlyThatItem() {
        val onlyBad = read("""{"hiddenResults":[[]],"searchEngine":"duckduckgo"}""")
        assertEquals(emptySet<String>(), onlyBad.hiddenResults)
        assertEquals(SearchEngine.DuckDuckGo, onlyBad.searchEngine)

        val mixed = read("""{"hiddenResults":["1:file:f",[],{}],"favoriteResults":[["x"],"1:file:g"]}""")
        assertEquals(setOf("1:file:f"), mixed.hiddenResults)
        assertEquals(listOf("1:file:g"), mixed.favoriteResults)
    }

    @Test
    fun aNestedListInAListOfAppsOrTagsCostsOnlyThatItem() {
        val settings = read(
            """
            {"favoriteApps":["a",[],"b"],"hiddenApps":[{},"c"],
             "appTags":{"a":["work",[]],"b":{}},"resultTags":{"1:file:f":[[],"tax"],"1:file:g":7}}
            """.trimIndent(),
        )

        assertEquals(listOf("a", "b"), settings.favoriteApps)
        assertEquals(setOf("c"), settings.hiddenApps)
        assertEquals(mapOf("a" to listOf("work")), settings.appTags)
        assertEquals(mapOf("1:file:f" to listOf("tax")), settings.resultTags)
    }

    @Test
    fun aSingleValueWhereAnObjectBelongsCostsOnlyThatField() {
        val settings = read(
            """
            {"theme":7,"icons":"round","appOverrides":true,"resultTags":"work","home":{"layout":4,"weather":"sunny","showBadges":false},
             "searchEngine":"duckduckgo","favoriteApps":["a"]}
            """.trimIndent(),
        )

        assertEquals(ThemeSettings(), settings.theme)
        assertEquals(IconSettings(), settings.icons)
        assertEquals(emptyMap<String, AppOverride>(), settings.appOverrides)
        assertEquals(emptyMap<String, List<String>>(), settings.resultTags)
        assertEquals(HomeLayout(), settings.home.layout)
        assertEquals(WeatherSettings(), settings.home.weather)
        assertEquals(false, settings.home.showBadges)
        assertEquals(SearchEngine.DuckDuckGo, settings.searchEngine)
        assertEquals(listOf("a"), settings.favoriteApps)

        val brokenHome = read("""{"home":7,"favoriteApps":["a"]}""")
        assertEquals(1, brokenHome.home.pageCount)
        assertEquals(listOf("a"), brokenHome.favoriteApps)
    }

    @Test
    fun wrongShapesInsideHomeCostOnlyTheirOwnTileWidgetOrGesture() {
        val settings = read(
            """
            {"searchEngine":"duckduckgo",
             "home":{"showClock":false,"showMedia":false,"showBadges":[],"glassWidgets":true,
               "tiles":[{"kind":"App","page":0,"x":0,"y":4,"appId":"a"},
                        {"kind":{},"page":0,"x":1,"y":4,"appId":"b"},
                        {"kind":"App","page":[],"x":1,"y":4,"appId":"c"},
                        {"kind":"App","page":0,"x":1,"y":4,"appId":{}},
                        {"kind":"Folder","page":0,"x":1,"y":4,"folder":7},
                        {"kind":"Folder","page":0,"x":1,"y":4,"folder":{"id":[],"appIds":["a","b"]}},
                        [],7],
               "widgets":[{"appWidgetId":{},"provider":"a/b"},{"appWidgetId":2,"provider":[]},
                          {"appWidgetId":3,"provider":"a/b","x":0,"y":0,"spanX":2,"spanY":2},[],"clock"],
               "gestures":{"PullDown":"QuickSettings","DoubleTap":{},"SwipeUp":[],"LongPress":7},
               "gestureTargets":{"PullDown":"1:app:a","DoubleTap":{},"SwipeUp":[[]]}}}
            """.trimIndent(),
        )

        assertEquals(listOf(HomeTile(kind = TileKind.App, page = 0, x = 0, y = 4, appId = "a")), settings.home.tiles)
        assertEquals(listOf(3), settings.home.widgets.map(PlacedWidget::appWidgetId))
        assertEquals(mapOf(HomeGesture.PullDown to GestureAction.QuickSettings), settings.home.gestures)
        assertEquals(mapOf(HomeGesture.PullDown to "1:app:a"), settings.home.gestureTargets)
        assertEquals(true, settings.home.showBadges)
        assertEquals(true, settings.home.glassWidgets)
        assertEquals(SearchEngine.DuckDuckGo, settings.searchEngine)
    }

    /** Covers fields added later too: every top-level field in turn, holding each shape it may not expect. */
    @Test
    fun noTopLevelFieldOfAnyWrongShapeChangesAnotherField() {
        val stored = SettingsJson.json.parseToJsonElement(SettingsJson.encode(customised)) as JsonObject
        val shapes = listOf("{}", "[]", "[[]]", "[{}]", """{"a":{}}""", """{"a":[[]]}""", "7", "\"text\"", "true", "null")

        for (field in stored.keys) {
            for (shape in shapes) {
                val broken = JsonObject(stored + (field to SettingsJson.json.parseToJsonElement(shape)))
                val readBack = SettingsJson.json.parseToJsonElement(SettingsJson.encode(read(broken.toString()))) as JsonObject

                assertEquals("$field as $shape", JsonObject(stored - field), JsonObject(readBack - field))
            }
        }
    }
}
