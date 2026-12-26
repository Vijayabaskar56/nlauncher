package com.vijayabaskar.nlauncher.v2

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of the typed list's cards. `testDebugUnitTest` verifies the baselines under
 * `app/src/test/screenshots/v2/`; re-record with
 * `scripts/gate.sh :app:recordRoborazziDebug --tests '*ResultCardsScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ResultCardsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mixedDark() = search("cards-mixed-dark") { CardsMixedFixture(dark = true) }

    @Test
    fun mixedLight() = search("cards-mixed-light") { CardsMixedFixture(dark = false) }

    @Test
    fun mixedGrid() = search("cards-mixed-grid") { CardsMixedFixture(dark = true, grid = true) }

    @Test
    fun manyApps() = search("cards-apps-list") { CardsManyAppsFixture(grid = false) }

    @Test
    fun manyAppsGrid() = search("cards-apps-grid") { CardsManyAppsFixture(grid = true) }

    @Test
    fun oneApp() = search("cards-one-app") { CardsOneAppFixture() }

    @Test
    fun person() = search("cards-person") { CardsPersonFixture() }

    @Test
    fun litShortcutDark() = search("cards-lit-shortcut-dark") { CardsLitShortcutFixture(dark = true) }

    @Test
    fun litShortcutLight() = search("cards-lit-shortcut-light") { CardsLitShortcutFixture(dark = false) }

    /** The lit row answers to a swipe as its neighbours do. */
    @Test
    fun litShortcutSwiped() = swiped("cards-lit-shortcut-swiped", hasText("Maya Patel") and isSelected()) { CardsLitShortcutFixture(dark = false) }

    /** Half a card is wide enough for the plate and its word. */
    @Test
    fun oneAppShortcutSwiped() = swiped("cards-one-app-swiped", hasText("Home")) { CardsOneAppFixture() }

    @Test
    fun notesDark() = search("cards-notes-dark") { CardsNotesFixture(dark = true) }

    @Test
    fun notesLight() = search("cards-notes-light") { CardsNotesFixture(dark = false) }

    @Test
    fun photos() = search("cards-photos") { CardsPhotosFixture() }

    @Test
    fun onePhoto() = search("cards-photo-one") { CardsPhotosFixture(count = 1) }

    @Test
    fun photosLoading() = search("cards-photos-loading") { CardsPhotosFixture(loaded = false) }

    @Test
    fun photosShareMore() = search("cards-photos-share-more") { CardsPhotosFixture(shareMore = true) }

    @Test
    fun filesOnly() = search("cards-files-only") { CardsFilesOnlyFixture() }

    @Test
    fun documents() = search("cards-documents") { CardsDocumentsFixture() }

    @Test
    fun audio() = search("cards-audio") { CardsAudioFixture() }

    @Test
    fun online() = search("cards-online") { CardsOnlineFixture() }

    @Test
    fun access() = search("cards-access") { CardsAccessFixture() }

    @Test
    fun noMatch() = search("cards-no-match") { CardsNoMatchFixture(filtered = false) }

    @Test
    fun noFile() = search("cards-no-file") { CardsNoMatchFixture(filtered = true) }

    /** [row] held far enough to the right that letting go runs its action. */
    private fun swiped(screen: String, row: SemanticsMatcher, content: @Composable () -> Unit) = V2Screenshot.capture(
        rule = composeRule,
        screen = screen,
        wallpaper = true,
        blurredWallpaper = true,
        interact = {
            onNode(row).performTouchInput {
                down(center)
                repeat(10) { moveBy(Offset(14f, 0f)) }
            }
        },
        content = content,
    )

    private fun search(screen: String, content: @Composable () -> Unit) {
        V2Screenshot.capture(rule = composeRule, screen = screen, wallpaper = true, blurredWallpaper = true, content = content)
    }
}
