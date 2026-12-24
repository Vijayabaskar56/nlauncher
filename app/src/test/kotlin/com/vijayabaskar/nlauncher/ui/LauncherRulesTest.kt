package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.search.ItemUsage
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.HomeFolder
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val PACK = "com.example.pack"

private fun icon(name: String) = IconRef(packPackage = PACK, drawableName = name)

private fun appTile(page: Int, x: Int, y: Int, appId: String) =
    HomeTile(kind = TileKind.App, page = page, x = x, y = y, appId = appId)

private data class TestApp(val id: String, val label: String)

private fun testApp(id: String, label: String) = TestApp(id, label)

private fun folderTile(page: Int, x: Int, y: Int, folderId: String, appIds: List<String>) =
    HomeTile(kind = TileKind.Folder, page = page, x = x, y = y, folder = HomeFolder(folderId, appIds = appIds))

class LauncherRulesTest {
    @Test
    fun launchTarget_isTheTopResultEvenForABlankQuery() {
        assertEquals("Camera", launchTarget(listOf("Camera", "Chrome")))
    }

    @Test
    fun launchTarget_isNullWithoutResults() {
        assertNull(launchTarget(emptyList<String>()))
    }

    @Test
    fun homeGroups_keepFavouritesInStarredOrder() {
        val groups = homeGroups(listOf("Camera", "Chrome", "Maps"), { it }, listOf("Maps", "Camera"), emptyList(), suggestedLimit = 4)

        assertEquals(listOf("Maps", "Camera"), groups.favorites)
    }

    @Test
    fun homeGroups_suggestMostUsedAppsThatAreNotFavourites() {
        val groups = homeGroups(
            items = listOf("Camera", "Chrome", "Clock", "Maps"),
            idOf = { it },
            favoriteIds = listOf("Maps"),
            mostUsedIds = listOf("Maps", "Clock", "setting:wifi", "Chrome", "Camera"),
            suggestedLimit = 2,
        )

        assertEquals(listOf("Clock", "Chrome"), groups.suggested)
    }

    @Test
    fun homeGroups_skipAppsThatAreNoLongerListed() {
        val groups = homeGroups(listOf("Camera"), { it }, listOf("Gone", "Camera"), listOf("Gone"), suggestedLimit = 4)

        assertEquals(HomeGroups(favorites = listOf("Camera"), suggested = emptyList()), groups)
    }

    @Test
    fun homeGroups_keepRecentInOrderSkippingFavouritesDuplicatesAndMissingApps() {
        val groups = homeGroups(
            items = listOf("Camera", "Chrome", "Clock", "Maps"),
            idOf = { it },
            favoriteIds = listOf("Camera"),
            mostUsedIds = emptyList(),
            suggestedLimit = 4,
            recentIds = listOf("Maps", "Gone", "Camera", "Chrome", "Maps", "Clock"),
            recentLimit = 3,
        )

        assertEquals(listOf("Maps", "Chrome", "Clock"), groups.recent)
    }

    @Test
    fun homeGroups_haveNoRecentUntilSomethingWasLaunched() {
        val groups = homeGroups(
            items = listOf("Camera"),
            idOf = { it },
            favoriteIds = listOf("Camera"),
            mostUsedIds = listOf("Camera"),
            suggestedLimit = 4,
        )

        assertEquals(emptyList<String>(), groups.recent)
    }

    @Test
    fun homeGroups_suggestionsSkipRecentAppsAsWellAsFavourites() {
        val groups = homeGroups(
            items = listOf("Camera", "Chrome", "Clock", "Maps"),
            idOf = { it },
            favoriteIds = listOf("Camera"),
            mostUsedIds = listOf("Chrome", "Maps", "Clock"),
            suggestedLimit = 2,
            recentIds = listOf("Chrome"),
            recentLimit = 4,
        )

        assertEquals(listOf("Chrome"), groups.recent)
        assertEquals(listOf("Maps", "Clock"), groups.suggested)
    }

    @Test
    fun alphabetRailLetter_foldsLettersAndGroupsDigitsAndSymbols() {
        assertEquals("A", alphabetRailLetter("Ángel"))
        assertEquals("A", alphabetRailLetter("alpha"))
        assertEquals("M", alphabetRailLetter("Maps"))
        assertEquals("#", alphabetRailLetter("3D Gallery"))
        assertEquals("#", alphabetRailLetter("+ Messenger"))
        assertEquals("#", alphabetRailLetter("   "))
    }

    @Test
    fun alphabetRailLetter_keepsNonLatinLeadingLettersAsTheirOwnBuckets() {
        assertEquals("カ", alphabetRailLetter("カメラ"))
        assertEquals("邮", alphabetRailLetter("邮件"))
        assertEquals("ا", alphabetRailLetter("الخرائط"))
        assertEquals("Γ", alphabetRailLetter("Γάμμα"))
        assertEquals("К", alphabetRailLetter("Карты"))
    }

    @Test
    fun alphabetJumps_listsNonLatinBucketsBeforeTheSymbolsBucket() {
        val labels = listOf(
            "alpha", "Beta", "Γάμμα", "カメラ", "الخرائط", "Delta",
            "Echo", "Foxtrot", "Golf", "Hotel", "India", "3D",
        )

        assertEquals(
            listOf(
                AlphabetJump("A", 0),
                AlphabetJump("B", 1),
                AlphabetJump("D", 5),
                AlphabetJump("E", 6),
                AlphabetJump("F", 7),
                AlphabetJump("G", 8),
                AlphabetJump("H", 9),
                AlphabetJump("I", 10),
                AlphabetJump("Γ", 2),
                AlphabetJump("カ", 3),
                AlphabetJump("ا", 4),
                AlphabetJump("#", 11),
            ),
            alphabetJumps(labels),
        )
    }

    @Test
    fun alphabetJumps_listsPresentLettersInOrderWithTheirFirstRow() {
        val labels = listOf(
            "alpha", "Amp", "Beta", "3D", "Gamma", "#tag", "Delta",
            "Echo", "Foxtrot", "Golf", "Hotel", "India",
        )

        assertEquals(
            listOf(
                AlphabetJump("A", 0),
                AlphabetJump("B", 2),
                AlphabetJump("D", 6),
                AlphabetJump("E", 7),
                AlphabetJump("F", 8),
                AlphabetJump("G", 4),
                AlphabetJump("H", 10),
                AlphabetJump("I", 11),
                AlphabetJump("#", 3),
            ),
            alphabetJumps(labels),
        )
    }

    @Test
    fun alphabetJumps_isEmptyWhenTheListIsShort() {
        assertEquals(emptyList<AlphabetJump>(), alphabetJumps(listOf("Camera", "Chrome", "Clock")))
    }

    @Test
    fun orderApplications_alphabeticalIgnoresCase() {
        val apps = listOf(testApp("1", "beta"), testApp("2", "Alpha"), testApp("3", "charlie"))

        assertEquals(
            listOf("Alpha", "beta", "charlie"),
            orderApplications(apps, TestApp::id, TestApp::label, emptyList(), AppListOrder.Alphabetical).map(TestApp::label),
        )
    }

    @Test
    fun orderApplications_reverseAlphabeticalIsDescending() {
        val apps = listOf(testApp("1", "Alpha"), testApp("2", "beta"), testApp("3", "charlie"))

        assertEquals(
            listOf("charlie", "beta", "Alpha"),
            orderApplications(apps, TestApp::id, TestApp::label, emptyList(), AppListOrder.ReverseAlphabetical).map(TestApp::label),
        )
    }

    @Test
    fun orderApplications_mostUsedComesFirstAndTheRestStayAlphabetical() {
        val apps = listOf(
            testApp("camera", "Camera"),
            testApp("chrome", "Chrome"),
            testApp("clock", "Clock"),
            testApp("maps", "Maps"),
        )

        assertEquals(
            listOf("Maps", "Clock", "Camera", "Chrome"),
            orderApplications(
                apps,
                TestApp::id,
                TestApp::label,
                mostUsedIds = listOf("gone", "maps", "clock"),
                order = AppListOrder.MostUsed,
            ).map(TestApp::label),
        )
    }

    @Test
    fun effectiveUsage_isEmptiedWhenLearningIsOff() {
        val history = UsageHistory(items = mapOf("maps" to ItemUsage(launches = 1, lastLaunchedAtMs = 10)))

        assertEquals(UsageHistory(), effectiveUsage(history, learnFromUsage = false))
        assertEquals(history, effectiveUsage(history, learnFromUsage = true))
    }

    @Test
    fun highlightedResult_isNullForABlankQuery() {
        assertNull(highlightedResult("  ", listOf("Camera", "Chrome")))
    }

    @Test
    fun highlightedResult_isTheTopResultWhileTyping() {
        assertEquals("Chrome", highlightedResult("ch", listOf("Chrome", "Clock")))
    }

    @Test
    fun highlightedResult_isNullWithoutResults() {
        assertNull(highlightedResult("zz", emptyList<String>()))
    }

    @Test
    fun normalizedOverride_dropsABlankName() {
        assertEquals(AppOverride(icon = icon("camera")), normalizedOverride("Camera", "   ", icon("camera")))
    }

    @Test
    fun normalizedOverride_dropsTheAppsOwnName() {
        assertNull(normalizedOverride("Camera", " Camera ", icon = null))
    }

    @Test
    fun normalizedOverride_keepsATrimmedNewName() {
        assertEquals(AppOverride(label = "Snaps"), normalizedOverride("Camera", " Snaps ", icon = null))
    }

    @Test
    fun normalizedOverride_isNullWhenNothingChanged() {
        assertNull(normalizedOverride("Camera", "", icon = null))
    }

    @Test
    fun normalizedOverride_keepsBothFields() {
        assertEquals(
            AppOverride(label = "Snaps", icon = icon("camera")),
            normalizedOverride("Camera", "Snaps", icon("camera")),
        )
    }

    @Test
    fun appIsOnHome_findsAppTilesDockTilesAndFolderMembers() {
        val home = HomeSettings(
            tiles = listOf(
                appTile(page = 0, x = 0, y = 2, appId = "camera"),
                appTile(page = HomeTile.DOCK_PAGE, x = 1, y = 0, appId = "phone"),
                folderTile(page = 1, x = 0, y = 0, folderId = "folder", appIds = listOf("maps", "clock")),
            ),
        )

        assertEquals(true, appIsOnHome(home, "camera"))
        assertEquals(true, appIsOnHome(home, "phone"))
        assertEquals(true, appIsOnHome(home, "maps"))
        assertEquals(false, appIsOnHome(home, "chrome"))
        assertEquals(false, appIsOnHome(HomeSettings(tiles = null), "camera"))
    }

    @Test
    fun homeWarmOrder_startsWithTheDockThenTheCurrentPageThenTheNextPage() {
        val home = HomeSettings(
            pageCount = 4,
            tiles = listOf(
                appTile(page = 3, x = 0, y = 0, appId = "page3"),
                appTile(page = 1, x = 0, y = 1, appId = "page1b"),
                appTile(page = 0, x = 0, y = 0, appId = "page0"),
                appTile(page = HomeTile.DOCK_PAGE, x = 1, y = 0, appId = "dockB"),
                appTile(page = 2, x = 0, y = 0, appId = "page2"),
                appTile(page = 1, x = 0, y = 0, appId = "page1a"),
                appTile(page = HomeTile.DOCK_PAGE, x = 0, y = 0, appId = "dockA"),
            ),
        )

        assertEquals(
            listOf("dockA", "dockB", "page1a", "page1b", "page2", "page0", "page3"),
            homeWarmOrder(home, currentPage = 1),
        )
    }

    @Test
    fun homeWarmOrder_includesFolderMembersOnce() {
        val home = HomeSettings(
            tiles = listOf(
                appTile(page = 0, x = 0, y = 0, appId = "camera"),
                folderTile(page = 0, x = 1, y = 0, folderId = "folder", appIds = listOf("maps", "clock")),
                appTile(page = 0, x = 2, y = 0, appId = "maps"),
            ),
        )

        assertEquals(listOf("camera", "maps", "clock"), homeWarmOrder(home, currentPage = 0))
    }

    @Test
    fun homeWarmOrder_isEmptyWithoutTiles() {
        assertEquals(emptyList<String>(), homeWarmOrder(HomeSettings(), currentPage = 0))
    }

    @Test
    fun gridIconSizeDp_scalesTheBaseIconAndKeepsTheFloor() {
        assertEquals(48, gridIconSizeDp(HomeSettings()))
        assertEquals(38, gridIconSizeDp(HomeSettings(layout = HomeLayout(iconScalePercent = 80))))
        assertEquals(58, gridIconSizeDp(HomeSettings(layout = HomeLayout(iconScalePercent = 120))))
    }

    @Test
    fun filterPackIcons_returnsEverythingForABlankFilter() {
        val icons = listOf(icon("camera"), icon("clock"))
        assertEquals(icons, filterPackIcons(icons, " "))
    }

    @Test
    fun filterPackIcons_matchesIgnoringCase() {
        val icons = listOf(icon("Camera_Pro"), icon("clock"))
        assertEquals(listOf(icon("Camera_Pro")), filterPackIcons(icons, "CAM"))
    }

    @Test
    fun filterPackIcons_treatsSpacesAsUnderscores() {
        val icons = listOf(icon("google_maps"), icon("maps_google_go"), icon("google_photos"))
        assertEquals(listOf(icon("google_maps"), icon("maps_google_go")), filterPackIcons(icons, "google maps"))
    }

    @Test
    fun filterPackIcons_removesDuplicates() {
        val icons = listOf(icon("camera"), icon("camera"), icon("clock"))
        assertEquals(listOf(icon("camera"), icon("clock")), filterPackIcons(icons, ""))
    }

    @Test
    fun normalizedOverride_keepsShortcutsTurnedOffOnTheirOwn() {
        assertEquals(AppOverride(shortcutsInSearch = false), normalizedOverride("Camera", "", icon = null, shortcutsInSearch = false))
        assertNull(normalizedOverride("Camera", "", icon = null, shortcutsInSearch = true))
    }
}
