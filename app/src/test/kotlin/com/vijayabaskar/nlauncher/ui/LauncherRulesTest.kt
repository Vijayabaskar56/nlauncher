package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val PACK = "com.example.pack"

private fun icon(name: String) = IconRef(packPackage = PACK, drawableName = name)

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
}
