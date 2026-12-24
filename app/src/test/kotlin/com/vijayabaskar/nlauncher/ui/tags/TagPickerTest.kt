package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.ui.AccessResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.QuickActionResult
import com.vijayabaskar.nlauncher.ui.SettingResult
import com.vijayabaskar.nlauncher.ui.withName
import org.junit.Assert.assertEquals
import org.junit.Test

class TagPickerTest {
    private val maya = ContactResult(ContactItem("k1", "content://c/k1", "Maya Patel", phones = listOf("+44 20 7946 0102")))
    private val mapFile = FileResult(FileItem("content://media/external/file/3", "Map of Lisbon.pdf"))
    private val wallpaper = SettingResult(
        SettingDestination(
            id = "setting:wallpaper",
            title = "Wallpaper",
            keywords = listOf("background"),
            target = SettingTarget.Launcher(LauncherSettingsSection.Search),
            category = SettingCategory.Display,
        ),
    )
    private val candidates = listOf<SearchCandidate<LauncherResult>>(
        SearchCandidate(wallpaper, id = "setting:wallpaper", label = "Wallpaper", kindOrder = 2),
        // A tagged contact, found by its tag; its provider's row stands for it instead.
        SearchCandidate(maya, id = maya.id, label = maya.title, tags = listOf("ma"), kindOrder = 3),
    )

    private fun rows(query: String, providerRows: List<LauncherResult>) =
        pickerRows(query, apps = listOf(wallpaper), candidates = candidates, providerRows = providerRows, usage = UsageHistory(), nowMs = 0L)

    @Test
    fun withNothingTypedItOffersTheApps() {
        assertEquals(listOf(wallpaper), rows(" ", providerRows = listOf(maya)))
    }

    @Test
    fun aTypedQueryOffersEveryKindItFindsOnceAndOnlyWhatCanBeTagged() {
        val providerRows = listOf(
            maya,
            mapFile,
            QuickActionResult(QuickAction.Call("123"), "123"),
            AccessResult(listOf(RequiredAccess.Calendar)),
        )

        assertEquals(listOf<LauncherResult>(maya, mapFile), rows("ma", providerRows))
        assertEquals(listOf<LauncherResult>(wallpaper), rows("wall", providerRows = emptyList()))
    }

    @Test
    fun aRenamedContactIsOfferedByItsNewNameWhichItsProviderDoesNotKnow() {
        val renamed = maya.withName("Sis")
        val candidate = SearchCandidate<LauncherResult>(renamed, id = maya.id, label = "Sis", originalLabel = maya.title)

        assertEquals(listOf(renamed), pickerRows("sis", emptyList(), listOf(candidate), providerRows = emptyList(), usage = UsageHistory(), nowMs = 0L))
        assertEquals(listOf(renamed), pickerRows("maya", emptyList(), listOf(candidate), providerRows = listOf(renamed), usage = UsageHistory(), nowMs = 0L))
    }
}
