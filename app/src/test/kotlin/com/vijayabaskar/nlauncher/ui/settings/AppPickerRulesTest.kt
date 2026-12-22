package com.vijayabaskar.nlauncher.ui.settings

import com.vijayabaskar.nlauncher.settings.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class AppPickerRulesTest {
    private val groups = listOf(
        AppChoiceGroup("Apps", listOf(AppChoice("1", "maps"), AppChoice("2", "Camera"), AppChoice("3", "Mail"))),
        AppChoiceGroup("Shortcuts", listOf(AppChoice("4", "New mail", subtitle = "Mail"), AppChoice("5", "Selfie", subtitle = "Camera"))),
    )

    private fun shown(filter: String) =
        groups.matching(filter).map { group -> group.title to group.choices.map(AppChoice::label) }

    @Test
    fun withNothingTypedEveryChoiceShowsInAlphabeticalOrderWhateverItsCase() {
        assertEquals(listOf("Apps" to listOf("Camera", "Mail", "maps"), "Shortcuts" to listOf("New mail", "Selfie")), shown(" "))
    }

    @Test
    fun aFilterMatchesNamesInAnyCaseAndLeavesOutEmptyGroups() {
        assertEquals(listOf("Apps" to listOf("Mail"), "Shortcuts" to listOf("New mail")), shown("MAIL "))
        assertEquals(listOf("Shortcuts" to listOf("Selfie")), shown("self"))
        assertEquals(emptyList<Pair<String?, List<String>>>(), shown("zzz"))
    }

    @Test
    fun aRemovedSearchAppGoesBackWhereItWas() {
        val settings = LauncherSettings(searchInApps = listOf("com.a", "com.b", "com.c"))

        fun withoutThenBack(name: String, at: Int, left: List<String> = settings.searchInApps - name) =
            settings.copy(searchInApps = left).withSearchAppRestored(name, at).searchInApps

        assertEquals(settings.searchInApps, withoutThenBack("com.a", at = 0))
        assertEquals(settings.searchInApps, withoutThenBack("com.b", at = 1))
        assertEquals(settings.searchInApps, withoutThenBack("com.c", at = 2))
        assertEquals("last when the list grew shorter", listOf("com.a", "com.c"), withoutThenBack("com.c", at = 2, left = listOf("com.a")))
        assertEquals("an app added again meanwhile stays where it is", settings, settings.withSearchAppRestored("com.c", at = 0))
    }
}
