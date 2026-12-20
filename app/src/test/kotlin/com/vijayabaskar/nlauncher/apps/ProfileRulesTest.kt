package com.vijayabaskar.nlauncher.apps

import com.vijayabaskar.nlauncher.settings.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PERSONAL_SERIAL = 0L
private const val WORK_SERIAL = 10L
private const val PRIVATE_SERIAL = 11L

private val personal = LauncherProfile(PERSONAL_SERIAL, ProfileKind.Personal, isLocked = false)
private val workOn = LauncherProfile(WORK_SERIAL, ProfileKind.Work, isLocked = false)
private val workPaused = workOn.copy(isLocked = true)
private val privateOpen = LauncherProfile(PRIVATE_SERIAL, ProfileKind.Private, isLocked = false)
private val privateLocked = privateOpen.copy(isLocked = true)

class ProfileRulesTest {
    @Test
    fun personalAndWorkApps_showWhateverTheProfileState() {
        val profiles = listOf(personal, workPaused)

        assertTrue(ProfileRules.isShown(ProfileKind.Personal, PERSONAL_SERIAL, profiles))
        // A paused work app stays listed; opening it asks the system to resume work apps.
        assertTrue(ProfileRules.isShown(ProfileKind.Work, WORK_SERIAL, profiles))
    }

    @Test
    fun privateApps_showOnlyWhileTheSpaceIsUnlocked() {
        assertTrue(ProfileRules.isShown(ProfileKind.Private, PRIVATE_SERIAL, listOf(personal, privateOpen)))
        assertFalse(ProfileRules.isShown(ProfileKind.Private, PRIVATE_SERIAL, listOf(personal, privateLocked)))
    }

    @Test
    fun privateApps_stayHiddenUntilTheProfilesAreKnown() {
        assertFalse(ProfileRules.isShown(ProfileKind.Private, PRIVATE_SERIAL, profiles = null))
        assertTrue(ProfileRules.isShown(ProfileKind.Personal, PERSONAL_SERIAL, profiles = null))
    }

    @Test
    fun privateApps_stayHiddenWhenTheirProfileIsMissingFromTheList() {
        assertFalse(ProfileRules.isShown(ProfileKind.Private, PRIVATE_SERIAL, listOf(personal)))
    }

    @Test
    fun searchHides_onlyTheKindsTheUserTurnedOff() {
        val hidden = setOf(ProfileKind.Work.token)

        assertFalse(ProfileRules.isSearchable(ProfileKind.Work, hidden))
        assertTrue(ProfileRules.isSearchable(ProfileKind.Private, hidden))
        assertTrue(ProfileRules.isSearchable(ProfileKind.Personal, hidden))
    }

    @Test
    fun personal_isAlwaysSearchable() {
        assertTrue(ProfileRules.isSearchable(ProfileKind.Personal, setOf(ProfileKind.Personal.token)))
    }

    @Test
    fun showInSearch_isStoredAsAnOverride() {
        val off = LauncherSettings().withProfileInSearch(ProfileKind.Work, shown = false)
        assertEquals(setOf("work"), off.profilesHiddenFromSearch)

        val backOn = off.withProfileInSearch(ProfileKind.Work, shown = true)
        assertEquals(emptySet<String>(), backOn.profilesHiddenFromSearch)
    }

    @Test
    fun settingsRows_listPersonalThenWorkThenPrivate() {
        val rows = ProfileRules.settingsRows(listOf(privateOpen, workOn, personal))

        assertEquals(listOf(ProfileKind.Personal, ProfileKind.Work, ProfileKind.Private), rows.map(LauncherProfile::kind))
    }

    @Test
    fun settingsRows_leaveOutALockedSpaceThatHidesItsEntry() {
        val hiding = privateLocked.copy(hidesWhileLocked = true)

        assertEquals(listOf(personal), ProfileRules.settingsRows(listOf(personal, hiding)))
        // Unlocked, the space shows even when it hides itself while locked.
        assertEquals(2, ProfileRules.settingsRows(listOf(personal, hiding.copy(isLocked = false))).size)
    }

    @Test
    fun theSameShortcutInTwoProfiles_hasTwoIdentities() {
        val personalTab = shortcutTileId("com.android.chrome", "new_tab", PERSONAL_SERIAL)
        val workTab = shortcutTileId("com.android.chrome", "new_tab", WORK_SERIAL)

        assertTrue(personalTab != workTab)
    }

    @Test
    fun shortcutTileId_roundTrips() {
        val id = shortcutTileId("com.example.maps", "home/route:1@x", WORK_SERIAL)

        assertEquals(ShortcutRef("com.example.maps", "home/route:1@x", WORK_SERIAL), parseShortcutTileId(id))
    }

    @Test
    fun shortcutTileId_matchesTheShortcutSearchId() {
        // A pinned tile and a search row name the same shortcut the same way, so tags and history line up.
        assertEquals("shortcut:com.example.maps/home@0", shortcutTileId("com.example.maps", "home", PERSONAL_SERIAL))
    }

    @Test
    fun parseShortcutTileId_readsAnythingElseAsNull() {
        assertNull(parseShortcutTileId("com.android.chrome/com.google.android.apps.chrome.Main@0"))
        assertNull(parseShortcutTileId("shortcut:no-serial"))
        assertNull(parseShortcutTileId("shortcut:com.example/id@notanumber"))
        assertNull(parseShortcutTileId("shortcut:/id@0"))
        assertNull(parseShortcutTileId("shortcut:com.example/@0"))
    }
}
