package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vijayabaskar.nlauncher.settings.ThemeMode
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in screenshots of tags, favourites and hidden items, light and dark:
 * `./gradlew :app:recordRoborazziDebug --tests '*TagsScreenshotTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class TagsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun requireRecording() {
        assumeTrue(
            "tag screenshots record only through recordRoborazziDebug",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    @Test
    fun searchChipsAndMixedFavouritesDark() = searchChips(ThemeMode.Dark, "search-tag-chips-dark")

    @Test
    fun searchChipsAndMixedFavouritesLight() = searchChips(ThemeMode.Light, "search-tag-chips-light")

    @Test
    fun searchTagSelectedDark() = searchChips(ThemeMode.Dark, "search-tag-selected-dark", selectTag = "People")

    @Test
    fun searchTagSelectedLight() = searchChips(ThemeMode.Light, "search-tag-selected-light", selectTag = "People")

    @Test
    fun searchManyTagChipsDark() = searchChips(ThemeMode.Dark, "search-tag-chips-many-dark", manyTags = true)

    @Test
    fun searchManyTagChipsLight() = searchChips(ThemeMode.Light, "search-tag-chips-many-light", manyTags = true)

    /** Scrolled to the middle of the line: both edges fade, nothing wraps, and the edit button stays put. */
    @Test
    fun searchManyTagChipsScrolledDark() = V2Screenshot.capture(
        rule = composeRule,
        screen = "search-tag-chips-many-scrolled-dark",
        wallpaper = true,
        blurredWallpaper = true,
        interact = { onNodeWithText("Finance").performScrollTo() },
    ) {
        SearchTagChipsFixture(ThemeMode.Dark, manyTags = true)
    }

    @Test
    fun tagManagerPickAnyKindDark() = capturePage("tag-manager-pick-any-dark") {
        TagManagerFixture(ThemeMode.Dark, openTag = "Travel", picking = true, pickQuery = "ma")
    }

    @Test
    fun tagManagerPickAnyKindLight() = capturePage("tag-manager-pick-any-light") {
        TagManagerFixture(ThemeMode.Light, openTag = "Travel", picking = true, pickQuery = "ma")
    }

    @Test
    fun tagManagerDark() = capturePage("tag-manager-dark") { TagManagerFixture(ThemeMode.Dark) }

    @Test
    fun tagManagerLight() = capturePage("tag-manager-light") { TagManagerFixture(ThemeMode.Light) }

    @Test
    fun tagManagerTagDark() = capturePage("tag-manager-tag-dark") { TagManagerFixture(ThemeMode.Dark, openTag = "Travel") }

    @Test
    fun tagManagerTagLight() = capturePage("tag-manager-tag-light") { TagManagerFixture(ThemeMode.Light, openTag = "Travel") }

    @Test
    fun tagManagerPickDark() = capturePage("tag-manager-pick-dark") { TagManagerFixture(ThemeMode.Dark, openTag = "Travel", picking = true) }

    @Test
    fun tagManagerPickLight() = capturePage("tag-manager-pick-light") { TagManagerFixture(ThemeMode.Light, openTag = "Travel", picking = true) }

    @Test
    fun tagManagerFavouritesDark() = capturePage("tag-manager-favourites-dark", interact = { onNodeWithText("Favourites").performClick() }) {
        TagManagerFixture(ThemeMode.Dark)
    }

    @Test
    fun tagManagerFavouritesLight() = capturePage("tag-manager-favourites-light", interact = { onNodeWithText("Favourites").performClick() }) {
        TagManagerFixture(ThemeMode.Light)
    }

    @Test
    fun itemTagEditorDark() = capturePage("item-tag-editor-dark", interact = { onNodeWithText("Edit tags").performClick() }) {
        ContactTagEditorFixture(ThemeMode.Dark)
    }

    @Test
    fun itemTagEditorLight() = capturePage("item-tag-editor-light", interact = { onNodeWithText("Edit tags").performClick() }) {
        ContactTagEditorFixture(ThemeMode.Light)
    }

    @Test
    fun itemActionsDark() = capturePage("item-actions-dark") { ContactTagEditorFixture(ThemeMode.Dark) }

    @Test
    fun hiddenItemsDark() = capturePage("hidden-items-dark") { HiddenItemsFixture(ThemeMode.Dark) }

    @Test
    fun hiddenItemsLight() = capturePage("hidden-items-light") { HiddenItemsFixture(ThemeMode.Light) }

    private fun searchChips(mode: ThemeMode, screen: String, selectTag: String? = null, manyTags: Boolean = false) {
        V2Screenshot.capture(
            rule = composeRule,
            screen = screen,
            wallpaper = true,
            blurredWallpaper = true,
            interact = { selectTag?.let { tag -> onNodeWithText(tag).performClick() } },
        ) {
            SearchTagChipsFixture(mode, manyTags)
        }
    }

    private fun capturePage(
        screen: String,
        interact: androidx.compose.ui.test.junit4.ComposeContentTestRule.() -> Unit = {},
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        V2Screenshot.capture(rule = composeRule, screen = screen, interact = interact, content = content)
    }
}
