package com.vijayabaskar.nlauncher.backup

import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.LayoutDensity
import com.vijayabaskar.nlauncher.theme.PaletteColors
import com.vijayabaskar.nlauncher.settings.PaletteSharing
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.SettingsJson
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.settings.TagMigration
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import java.time.LocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFileTest {
    private val opaqueColors = PaletteColors(
        background = 0xFF101010.toInt(),
        backgroundSecondary = 0xFF202020.toInt(),
        text = 0xFF303030.toInt(),
        selection = 0xFF404040.toInt(),
        accent = 0xFF505050.toInt(),
        red = 0xFF606060.toInt(),
        orange = 0xFF707070.toInt(),
        yellow = 0xFF808080.toInt(),
        green = 0xFF909090.toInt(),
        blue = 0xFFA0A0A0.toInt(),
        purple = 0xFFB0B0B0.toInt(),
        magenta = 0xFFC0C0C0.toInt(),
    )

    private val samplePalette = CustomPalette(
        id = "custom:one",
        name = "Ocean",
        isDark = true,
        colors = opaqueColors,
    )

    // Same fixture as LauncherSettingsSerializerTest's round trip, with opaque colours since a
    // backup forces every palette colour opaque.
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
        learnFromUsage = false,
        searchInApps = listOf("com.google.android.youtube"),
        customIntentActions = listOf(
            CustomIntentAction(id = "c1", label = "DuckDuckGo", uriTemplate = "https://duckduckgo.com/?q={query}", packageName = "com.duckduckgo.mobile.android"),
        ),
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

    @Test
    fun aBlankAppIdInTheOldFieldsStillReads() {
        val backup = readOrFail(envelope("""{"favoriteApps":["","app/one"],"appTags":{"":["work"],"app/two":["chat"]}}"""))

        assertEquals(1, backup.counts.favorites)
        assertEquals(1, backup.counts.taggedItems)
    }

    private val migrated = LauncherSettings(
        home = HomeSettings(showClock = false, tiles = emptyList()),
        resultTags = mapOf(
            "1:app:app/one" to listOf("work", "chat"),
            "1:contact:k1" to listOf("people"),
            "1:app:app/two" to listOf("travel"),
        ),
        favoriteResults = listOf("1:contact:k1", "1:app:app/two", "1:app:app/one"),
        tagList = listOf(TagEntry("work")),
    )

    private fun exportedSettings(settings: LauncherSettings): JsonObject =
        (SettingsJson.json.parseToJsonElement(BackupFile.encode(settings, 0L, "0.1.0").decodeToString()) as JsonObject)
            .getValue("settings") as JsonObject

    @Test
    fun anExportMirrorsAppTagsAndFavouritesIntoTheFieldsOlderBuildsRead() {
        val exported = exportedSettings(migrated)

        assertEquals(
            SettingsJson.json.parseToJsonElement("""{"app/one":["work","chat"],"app/two":["travel"]}"""),
            exported["appTags"],
        )
        // Apps only, in the favourites' order.
        assertEquals(SettingsJson.json.parseToJsonElement("""["app/two","app/one"]"""), exported["favoriteApps"])
    }

    @Test
    fun anOlderBuildReadingAnExportGetsTheAppTagsAndFavourites() {
        // An older build knows none of the result-keyed fields, so it reads only the old ones.
        val olderView = JsonObject(exportedSettings(migrated) - setOf("resultTags", "favoriteResults", "tagList", "savedResults"))

        val read = SettingsJson.decode(olderView.toString())

        assertEquals(mapOf("app/one" to listOf("work", "chat"), "app/two" to listOf("travel")), read.appTags)
        assertEquals(listOf("app/two", "app/one"), read.favoriteApps)
    }

    @Test
    fun reimportingAnExportGivesBackTheSameSettingsWithNothingCountedTwice() {
        val backup = readOrFail(BackupFile.encode(migrated, 0L, "0.1.0"))

        assertEquals(migrated, backup.settings)
        assertEquals(3, backup.counts.favorites)
        assertEquals(3, backup.counts.taggedItems)
        assertEquals(0, backup.leftOutEntries)
    }

    @Test
    fun aBackupFromBeforeTheMoveKeepsItsAppTagsBesideEmptyResultFields() {
        val backup = readOrFail(envelope("""{"favoriteApps":["app/one"],"appTags":{"app/one":["work"]},"resultTags":{},"favoriteResults":[]}"""))

        assertEquals(mapOf("app/one" to listOf("work")), backup.settings.appTags)
        assertEquals(listOf("app/one"), backup.settings.favoriteApps)
        assertEquals(0, backup.leftOutEntries)
    }

    @Test
    fun anOldFatSnapshotInABackupIsReadAsItsNameOnly() {
        val backup = readOrFail(
            envelope(
                """{"favoriteResults":["1:contact:k1","1:contact:k2"],"savedResults":{""" +
                    """"1:contact:k1":{"title":"Ada","subtitle":"+44 20 7946 0102","uri":"content://contacts/k1"},""" +
                    """"1:contact:k2":{"title":"ben@example.com","subtitle":"ben@example.com"}}}""",
            ),
        )

        val restored = SettingsJson.encode(TagMigration.migrate(backup.settings))

        assertEquals(mapOf("1:contact:k1" to SavedResult("Ada")), backup.settings.savedResults)
        assertFalse("7946" in restored)
        assertFalse("content://contacts" in restored)
        assertFalse("ben@" in restored)
    }

    private fun envelope(settings: String): String =
        """{"format":"nlauncher-backup","formatVersion":1,"createdAtMs":1797250800000,"appVersion":"0.1.0","settings":$settings}"""

    private fun readOrFail(bytes: ByteArray): Backup = when (val read = BackupFile.decode(bytes)) {
        is BackupRead.Read -> read.backup
        is BackupRead.Refused -> throw AssertionError("Expected a backup, was refused as ${read.reason}")
    }

    private fun readOrFail(text: String): Backup = readOrFail(text.encodeToByteArray())

    private fun assertRefused(reason: BackupRefusal, bytes: ByteArray) {
        assertEquals(BackupRead.Refused(reason), BackupFile.decode(bytes))
    }

    private fun assertRefused(reason: BackupRefusal, text: String) {
        assertRefused(reason, text.encodeToByteArray())
    }

    private fun paletteJson(palette: CustomPalette): String =
        SettingsJson.json.encodeToString(CustomPalette.serializer(), palette)

    @Test
    fun roundTripKeepsEveryField() {
        val bytes = BackupFile.encode(customised, 1797250800000L, "0.1.0")

        val backup = readOrFail(bytes)

        assertEquals(customised, backup.settings)
        assertEquals(1797250800000L, backup.createdAtMs)
        assertEquals("0.1.0", backup.appVersion)
    }

    @Test
    fun envelopeHasExactlyTheAgreedKeysAndSettings() {
        val bytes = BackupFile.encode(customised, 1797250800000L, "0.1.0")

        val root = SettingsJson.json.parseToJsonElement(bytes.decodeToString()) as JsonObject

        assertEquals(setOf("format", "formatVersion", "createdAtMs", "appVersion", "settings"), root.keys)
        assertEquals("nlauncher-backup", (root.getValue("format") as JsonPrimitive).content)
        assertEquals(1, (root.getValue("formatVersion") as JsonPrimitive).int)
        assertEquals(1797250800000L, (root.getValue("createdAtMs") as JsonPrimitive).long)
        assertEquals("0.1.0", (root.getValue("appVersion") as JsonPrimitive).content)
        assertEquals(SettingsJson.json.parseToJsonElement(SettingsJson.encode(customised)), root["settings"])
    }

    @Test
    fun emptyBlankTruncatedAndNonObjectTextAreNotABackup() {
        assertRefused(BackupRefusal.NotABackup, byteArrayOf())
        assertRefused(BackupRefusal.NotABackup, "   \n\t")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1""")
        assertRefused(BackupRefusal.NotABackup, "[]")
        assertRefused(BackupRefusal.NotABackup, "\"text\"")
    }

    @Test
    fun emptyObjectIsNotABackup() {
        assertRefused(BackupRefusal.NotABackup, "{}")
    }

    @Test
    fun bareSettingsDocumentIsNotABackup() {
        assertRefused(BackupRefusal.NotABackup, SettingsJson.encode(customised))
    }

    @Test
    fun bareHomeDocumentIsNotABackup() {
        assertRefused(BackupRefusal.NotABackup, """{"home":{"showClock":false}}""")
    }

    @Test
    fun anOlderBackupWithoutUsageControlsLoadsTheirDefaults() {
        val backup = readOrFail(envelope("""{"searchEngine":"Google","favoriteApps":["a"]}"""))

        assertEquals(AppListOrder.Alphabetical, backup.settings.appListOrder)
        assertEquals(true, backup.settings.learnFromUsage)
        assertEquals(listOf("a"), backup.settings.favoriteApps)
    }

    @Test
    fun aBackupCarryingOnlyTheNewUsageControlsIsAccepted() {
        val backup = readOrFail(envelope("""{"appListOrder":"MostUsed"}"""))

        assertEquals(AppListOrder.MostUsed, backup.settings.appListOrder)
        assertEquals(true, backup.settings.learnFromUsage)
    }

    @Test
    fun paletteExportIsNotABackup() {
        assertRefused(BackupRefusal.NotABackup, PaletteSharing.export(samplePalette))
    }

    @Test
    fun wrongOrMissingFormatIsNotABackup() {
        assertRefused(BackupRefusal.NotABackup, """{"formatVersion":1,"settings":{"theme":{}}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":7,"formatVersion":1,"settings":{"theme":{}}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-palette","formatVersion":1,"settings":{"theme":{}}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":null,"formatVersion":1,"settings":{"theme":{}}}""")
    }

    @Test
    fun wrongOrMissingFormatVersionIsNotABackup() {
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","settings":{"theme":{}}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":0,"settings":{"theme":{}}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":-1,"settings":{"theme":{}}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":"1","settings":{"theme":{}}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1.5,"settings":{"theme":{}}}""")
    }

    @Test
    fun missingOrUnusableSettingsIsNotABackup() {
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1,"settings":null}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1,"settings":[]}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1,"settings":7}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1,"settings":{}}""")
        assertRefused(BackupRefusal.NotABackup, """{"format":"nlauncher-backup","formatVersion":1,"settings":{"shelf":1}}""")
    }

    @Test
    fun newerFormatVersionIsRefusedAsNewerFormat() {
        assertRefused(
            BackupRefusal.NewerFormat,
            """{"format":"nlauncher-backup","formatVersion":2,"settings":{"theme":{}}}""",
        )
    }

    @Test
    fun moreThanOneMiBIsTooLargeEvenWhenValid() {
        val valid = BackupFile.encode(customised, 0L, "").decodeToString()
        val padded = valid + " ".repeat(MAX_BACKUP_BYTES)

        assertTrue(padded.encodeToByteArray().size > MAX_BACKUP_BYTES)
        assertRefused(BackupRefusal.TooLarge, padded)
    }

    @Test
    fun invalidUtf8IsNotText() {
        assertRefused(BackupRefusal.NotText, byteArrayOf(0xC3.toByte(), 0x28))
    }

    @Test
    fun leadingUtf8BomReads() {
        val valid = BackupFile.encode(customised, 0L, "0.1.0")
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + valid

        assertEquals(customised, readOrFail(withBom).settings)
    }

    @Test
    fun unknownTopLevelKeysAreIgnored() {
        val text = """
            {"format":"nlauncher-backup","formatVersion":1,"createdAtMs":5,"appVersion":"1",
             "usage":{"queries":["secret"]},"settings":{"theme":{"mode":"Dark"}}}
        """.trimIndent()

        val backup = readOrFail(text)

        assertEquals(ThemeMode.Dark, backup.settings.theme.mode)
        assertEquals(5L, backup.createdAtMs)
        assertEquals("1", backup.appVersion)
        assertEquals(0, backup.leftOutEntries)
    }

    @Test
    fun searchEngineAloneMakesASettingsObjectABackup() {
        val backup = readOrFail(envelope("""{"searchEngine":"duckduckgo"}"""))

        assertEquals(SearchEngine.DuckDuckGo, backup.settings.searchEngine)
    }

    @Test
    fun unknownSettingsKeyIsIgnored() {
        val backup = readOrFail(envelope("""{"theme":{"mode":"Light","glassEffect":true},"shelf":1}"""))

        assertEquals(ThemeMode.Light, backup.settings.theme.mode)
        assertEquals(0, backup.leftOutEntries)
    }

    @Test
    fun unknownGestureKeyOrActionDropsOnlyThatEntryAndCountsIt() {
        val backup = readOrFail(
            envelope("""{"home":{"showClock":false,"gestures":{"PullDown":"QuickSettings","DoubleTap":"Teleport","Shake":"None"}}}"""),
        )

        assertEquals(false, backup.settings.home.showClock)
        assertEquals(mapOf(HomeGesture.PullDown to GestureAction.QuickSettings), backup.settings.home.gestures)
        assertEquals(2, backup.leftOutEntries)
    }

    @Test
    fun oneBadWidgetOrFavouriteCostsOnlyItselfAndIsCounted() {
        val widgetsBackup = readOrFail(
            envelope(
                """{"home":{"widgets":[{"appWidgetId":1,"provider":"a/b","heightDp":100},{"appWidgetId":2,"provider":"a/c"},{"appWidgetId":"x"}]}}""",
            ),
        )
        assertEquals(listOf(1, 2), widgetsBackup.settings.home.widgets.filterNot(PlacedWidget::isBuiltin).map { it.appWidgetId })
        assertEquals(1, widgetsBackup.leftOutEntries)

        val favoritesBackup = readOrFail(envelope("""{"favoriteApps":["app/one",7,"app/two"]}"""))
        assertEquals(listOf("app/one", "app/two"), favoritesBackup.settings.favoriteApps)
        assertEquals(1, favoritesBackup.leftOutEntries)
    }

    @Test
    fun duplicatePalettesKeepTheFirstAndColoursComeBackOpaque() {
        val transparent = PaletteColors(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        val first = CustomPalette(id = "custom:same", name = "First", isDark = true, colors = transparent)
        val second = CustomPalette(id = "custom:same", name = "Second", isDark = false, colors = opaqueColors)
        val palettes = "${paletteJson(first)},${paletteJson(second)}"

        val backup = readOrFail(
            """{"format":"nlauncher-backup","formatVersion":1,"settings":{"theme":{"customPalettes":[$palettes]}}}""",
        )

        val kept = backup.settings.theme.customPalettes.single()
        assertEquals("First", kept.name)
        assertEquals(1, backup.leftOutEntries)
        val opaque = 0xFF000000.toInt()
        assertEquals(
            PaletteColors(opaque, opaque, opaque, opaque, opaque, opaque, opaque, opaque, opaque, opaque, opaque, opaque),
            kept.colors,
        )
    }

    @Test
    fun numbersAreClampedAndIdsAndProvidersStayVerbatim() {
        val backup = readOrFail(
            envelope(
                """{"theme":{"cornerRadiusDp":500},"favoriteApps":["a","b","a"],
                    "home":{"widgets":[{"appWidgetId":7,"provider":"com.example/.Widget","heightDp":5000}]}}""",
            ),
        )

        assertEquals(28, backup.settings.theme.cornerRadiusDp)
        assertEquals(listOf("a", "b"), backup.settings.favoriteApps)
        assertEquals(
            listOf(
                PlacedWidget(
                    appWidgetId = 7,
                    provider = "com.example/.Widget",
                    heightDp = 640,
                    page = 1,
                    x = 0,
                    y = 0,
                    spanX = 4,
                    spanY = 5,
                ),
            ),
            backup.settings.home.widgets.filterNot(PlacedWidget::isBuiltin),
        )
        assertEquals(listOf("a", "b"), backup.settings.home.tiles!!.map { tile -> tile.appId })
        assertEquals(1, backup.leftOutEntries)
    }

    @Test
    fun createdAtAndAppVersionAreReadLeniently() {
        val missing = readOrFail("""{"format":"nlauncher-backup","formatVersion":1,"settings":{"theme":{}}}""")
        assertEquals(0L, missing.createdAtMs)
        assertEquals("", missing.appVersion)

        val wrongTyped = readOrFail(
            """{"format":"nlauncher-backup","formatVersion":1,"createdAtMs":"soon","appVersion":7,"settings":{"theme":{}}}""",
        )
        assertEquals(0L, wrongTyped.createdAtMs)
        assertEquals("", wrongTyped.appVersion)
    }

    @Test
    fun backupFileNameUsesLocalTimeAndRootLocale() {
        assertEquals(
            "nlauncher-backup-2026-12-15-1432.json",
            backupFileName(LocalDateTime.of(2026, 12, 15, 14, 32)),
        )
    }

    @Test
    fun aVersionOneBackupFixtureWithoutTilesStillDecodes() {
        val fixture = """
            {"format":"nlauncher-backup","formatVersion":1,"createdAtMs":1797250800000,"appVersion":"0.1.0",
             "settings":{"theme":{"mode":"Dark"},"favoriteApps":["app/one","app/two"],
                         "home":{"showClock":false,
                                 "widgets":[{"appWidgetId":7,"provider":"com.example/.Widget","heightDp":200}],
                                 "gestures":{"PullDown":"QuickSettings"}}}}
        """.trimIndent()

        val backup = readOrFail(fixture)

        assertEquals(1, BACKUP_FORMAT_VERSION)
        assertEquals(ThemeMode.Dark, backup.settings.theme.mode)
        assertEquals(listOf("app/one", "app/two"), backup.settings.favoriteApps)
        assertEquals(false, backup.settings.home.showClock)
        assertEquals(
            listOf(
                PlacedWidget(
                    appWidgetId = 7,
                    provider = "com.example/.Widget",
                    heightDp = 200,
                    page = 0,
                    x = 0,
                    y = 1,
                    spanX = 4,
                    spanY = 2,
                ),
            ),
            backup.settings.home.widgets,
        )
        assertEquals(mapOf(HomeGesture.PullDown to GestureAction.QuickSettings), backup.settings.home.gestures)
        assertEquals(listOf("app/one", "app/two"), backup.settings.home.tiles!!.map { tile -> tile.appId })
        assertEquals(0, backup.leftOutEntries)
    }

    @Test
    fun `a version one backup with a legacy home round trips with version one and nothing left out`() {
        val fixture = """
            {"format":"nlauncher-backup","formatVersion":1,"createdAtMs":1797250800000,"appVersion":"0.1.0",
             "settings":{"theme":{"mode":"Dark"},"favoriteApps":["app/one","app/two"],
                         "home":{"showClock":false,
                                 "widgets":[{"appWidgetId":7,"provider":"com.example/.Widget","heightDp":200}],
                                 "gestures":{"PullDown":"QuickSettings"}}}}
        """.trimIndent()

        val first = readOrFail(fixture)
        assertEquals(1, BACKUP_FORMAT_VERSION)
        assertEquals(0, first.leftOutEntries)

        val bytes = BackupFile.encode(first.settings, first.createdAtMs, first.appVersion)
        val root = SettingsJson.json.parseToJsonElement(bytes.decodeToString()) as JsonObject
        assertEquals(1, (root.getValue("formatVersion") as JsonPrimitive).int)

        val second = readOrFail(bytes)
        assertEquals(first.settings, second.settings)
        assertEquals(0, second.leftOutEntries)
    }

    @Test
    fun `a new backup keeps the home widget fields older builds read`() {
        val bytes = BackupFile.encode(customised, 1797250800000L, "0.1.0")

        val root = SettingsJson.json.parseToJsonElement(bytes.decodeToString()) as JsonObject
        val settings = root.getValue("settings") as JsonObject
        val home = settings.getValue("home") as JsonObject
        val widgets = home.getValue("widgets") as JsonArray
        val widget = widgets.single() as JsonObject

        assertEquals(7, (widget.getValue("appWidgetId") as JsonPrimitive).int)
        assertEquals("com.example/.Widget", (widget.getValue("provider") as JsonPrimitive).content)
        assertEquals(200, (widget.getValue("heightDp") as JsonPrimitive).int)
    }

    @Test
    fun `a dropped gesture is still counted when the dock seed makes the tiles term negative`() {
        val fixture = """
            {"format":"nlauncher-backup","formatVersion":1,"createdAtMs":1,"appVersion":"1",
             "settings":{"favoriteApps":["a","b","c"],
                         "home":{"gestures":{"SwipeLeft":"QuickSettings"}}}}
        """.trimIndent()

        val backup = readOrFail(fixture)

        assertEquals(3, backup.settings.favoriteApps.size)
        assertEquals(3, backup.settings.home.tiles!!.size)
        assertEquals(emptyMap<HomeGesture, GestureAction>(), backup.settings.home.gestures)
        assertEquals(1, backup.leftOutEntries)
    }

    @Test
    fun `an unreadable home tile drops only itself and is counted as left out`() {
        val backup = readOrFail(
            envelope(
                """{"home":{"showClock":false,"showMedia":false,"tiles":[
                       {"kind":"App","page":0,"x":0,"y":0,"appId":"a"},
                       {"kind":"Sticker","page":0,"x":1,"y":0},
                       {"kind":"App","page":0,"x":2,"y":0,"appId":"b"}]}}""",
            ),
        )

        assertEquals(listOf("a", "b"), backup.settings.home.tiles!!.map { tile -> tile.appId })
        assertEquals(2, backup.counts.homeTiles)
        assertEquals(1, backup.leftOutEntries)
    }

    @Test
    fun aBackupWithWrongShapesRestoresEveryGoodFieldAndCountsWhatItLeftOut() {
        val backup = readOrFail(
            envelope(
                """{"searchEngine":{},"hiddenResults":[[],"1:file:f"],"favoriteApps":["app/one",[]],"learnFromUsage":false,""" +
                    """"theme":{"mode":"Dark","font":[]},"home":{"showClock":false,"showMedia":false,""" +
                    """"tiles":[{"kind":"App","page":0,"x":1,"y":2,"appId":"app/two"},{"kind":{},"page":0,"x":0,"y":0}],""" +
                    """"widgets":[{"appWidgetId":[],"provider":"a/b"}],"gestures":{"PullDown":"QuickSettings","DoubleTap":{}}}}""",
            ),
        )

        assertEquals(SearchEngine.Google, backup.settings.searchEngine)
        assertEquals(setOf("1:file:f"), backup.settings.hiddenResults)
        assertEquals(listOf("app/one"), backup.settings.favoriteApps)
        assertFalse(backup.settings.learnFromUsage)
        assertEquals(ThemeSettings(mode = ThemeMode.Dark), backup.settings.theme)
        assertEquals(listOf("app/two"), backup.settings.home.tiles?.map(HomeTile::appId))
        assertEquals(emptyList<PlacedWidget>(), backup.settings.home.widgets)
        assertEquals(mapOf(HomeGesture.PullDown to GestureAction.QuickSettings), backup.settings.home.gestures)
        // One each of: hidden result, favourite, tile, widget and gesture.
        assertEquals(5, backup.leftOutEntries)
    }
}
