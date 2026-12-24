package com.vijayabaskar.nlauncher.v2

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.settings.NotificationsSection
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionPage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings → Notifications → Music players: which apps the sheet lists and what its switches store. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class MusicPlayersTest {
    @get:Rule
    val rule = createComposeRule()

    private val home = mutableStateOf(HomeSettings(ignoredPlayers = setOf(YOUTUBE)))

    @After
    fun forgetPlayers() = NotificationState.clear()

    private fun openSheet(mode: ThemeMode = ThemeMode.Light) {
        // One player seen playing, and one app this phone no longer has.
        NotificationState.addPlayers(listOf(SPOTIFY, "com.example.gone"))
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
                SettingsSectionPage(title = "Notifications", onBack = {}) {
                    NotificationsSection(
                        home = home.value,
                        onHomeChange = { transform -> home.value = transform(home.value) },
                        showTitle = false,
                        players = searchAppChoices,
                    )
                }
            }
        }
        rule.onNodeWithText("Music players").performClick()
        // The installed players are read off the main thread.
        rule.waitUntil { rule.onAllNodesWithText("Spotify").fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }

    private fun switch(app: String) = rule.onNode(hasText(app) and isToggleable())

    @Test
    fun theSheetListsPlayersSeenAndPlayersOff() {
        openSheet()

        switch("Spotify").assertIsOn()
        switch("YouTube").assertIsOff()
        rule.onNodeWithText("Contacts").assertDoesNotExist()
    }

    @Test
    fun aSwitchStoresOnlyThePlayersLeftOut() {
        openSheet()

        switch("Spotify").performClick()
        assertEquals(setOf(YOUTUBE, SPOTIFY), home.value.ignoredPlayers)

        // A player turned back on keeps its row while the sheet is open.
        switch("YouTube").performClick()
        assertEquals(setOf(SPOTIFY), home.value.ignoredPlayers)
        switch("YouTube").assertIsOn()
    }

    @Test
    fun sheetLight() = captureSheet(ThemeMode.Light, "settings-music-players")

    @Test
    fun sheetDark() = captureSheet(ThemeMode.Dark, "settings-music-players-dark")

    /** The sheet has its own window, so the whole screen is captured, not the page's root. */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun captureSheet(mode: ThemeMode, screen: String) {
        openSheet(mode)
        captureScreenRoboImage(V2Screenshot.outputFile(screen).path)
    }

    private companion object {
        const val YOUTUBE = "com.google.android.youtube"
        const val SPOTIFY = "com.spotify.music"
    }
}
