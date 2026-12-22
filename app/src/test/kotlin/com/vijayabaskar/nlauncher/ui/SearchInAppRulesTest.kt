package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.SearchableApp
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Which apps a query searches inside, and how their rows sit beside app matches; Robolectric only to build apps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchInAppRulesTest {
    private fun app(packageName: String, label: String, profile: ProfileKind = ProfileKind.Personal) = InstalledApp(
        component = ComponentName(packageName, ".Main"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = if (profile == ProfileKind.Personal) 0L else 10L,
        label = label,
        profile = profile,
    )

    @Test
    fun addedAppsAreNamedAsTheAppListNamesThemInTheUsersOrder() {
        val installed = listOf(app("com.android.vending", "Play Store"), app("com.google.android.youtube", "My Tube"))
        val settings = LauncherSettings(searchInApps = listOf("com.google.android.youtube", "com.android.vending"))

        assertEquals(
            listOf(SearchableApp("com.google.android.youtube", "My Tube"), SearchableApp("com.android.vending", "Play Store")),
            settings.searchableApps(installed),
        )
    }

    @Test
    fun anAppNoLongerInstalledOrOnlyInAWorkProfileIsLeftOut() {
        val installed = listOf(app("com.work.only", "Work", ProfileKind.Work), app("com.android.vending", "Play Store"))
        val settings = LauncherSettings(searchInApps = listOf("com.gone", "com.work.only", "com.android.vending"))

        assertEquals(listOf("com.android.vending"), settings.searchableApps(installed).map(SearchableApp::packageName))
    }

    private val context = QuickActionContext(
        order = defaultQuickActionOrder,
        engine = SearchEngine.Google,
        customEngines = emptyList(),
        today = LocalDate.of(2026, 12, 20),
        zone = ZoneOffset.UTC,
        dayFirst = true,
        searchApps = listOf(SearchableApp("com.google.android.youtube", "YouTube")),
        customActions = listOf(CustomIntentAction(id = "d", label = "DuckDuckGo", uriTemplate = "https://duckduckgo.com/?q={query}")),
    )

    @Test
    fun anAppMatchKeepsEnterOverAppSearchesAndCustomActions() {
        val youTubeApp = AppResult(app("com.google.android.youtube", "YouTube"))
        val quickActions = quickActionSection("youtube", context)!!
        val sections = listOf(ResultSection(ResultSectionKind.Results, listOf(youTubeApp)), quickActions)

        assertEquals(listOf(youTubeApp), enterCandidates(sections))
    }

    @Test
    fun withNoAppMatchTheirRowsStillLeaveEnterToTheWebSearch() {
        val quickActions = quickActionSection("lofi beats", context)!!

        assertTrue(quickActions.results.none { row -> (row as QuickActionResult).takesEnter })
    }

    @Test
    fun eachAppAndCustomActionIsItsOwnRow() {
        val rows = quickActionSection("lofi beats", context)!!.results.map { row -> row as QuickActionResult }
        val search = rows.first { row -> row.action is QuickAction.SearchInApp }
        val custom = rows.first { row -> row.action is QuickAction.CustomIntent }

        assertNotEquals(search.key, custom.key)
        assertEquals(rows.size, rows.map(QuickActionResult::key).distinct().size)
        assertTrue(search.hasImage)
    }
}
