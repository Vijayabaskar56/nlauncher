package com.vijayabaskar.nlauncher.v2

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.ContactResult
import com.vijayabaskar.nlauncher.ui.FileResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A result row held aside by a finger, and a contact's row asking which number to use. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h420dp-mdpi")
class RowSwipeScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val numbers = listOf(ContactNumber("+44 20 7946 0958", "Mobile"), ContactNumber("+44 20 7946 0142", "Work"))
    private val maya = ContactResult(
        ContactItem(lookupKey = "k1", lookupUri = "content://contacts/k1", name = "Maya Patel", phones = numbers.map(ContactNumber::number), numbers = numbers),
        titleHighlights = listOf(0..3),
    )
    private val plan = FileResult(FileItem(contentUri = "content://media/1", name = "maya-plan.pdf", detail = "1.2 MB · Today 09:05"), titleHighlights = listOf(0..3))
    private val web = CommandResult(WebSearch(engineName = "Google", terms = "maya", url = "https://www.google.com/search?q=maya"))
    private val sections = listOf(
        ResultSection(ResultSectionKind.Contacts, listOf(maya)),
        ResultSection(ResultSectionKind.Files, listOf(plan)),
        ResultSection(ResultSectionKind.Web, listOf(web)),
    )

    @Composable
    private fun Search() = NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        LauncherScreen(
            query = "maya",
            sections = sections,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 0.dp,
            navigationBarInset = 0.dp,
            imeInset = 0.dp,
        )
    }

    private fun ComposeContentTestRule.drag(title: String, dx: Float, lift: Boolean = false) {
        onNodeWithText(title).performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(dx / 10, 0f)) }
            if (lift) up()
        }
    }

    private fun capture(screen: String, interact: ComposeContentTestRule.() -> Unit) = V2Screenshot.capture(
        rule = composeRule,
        screen = screen,
        heightDp = 420,
        wallpaper = true,
        blurredWallpaper = true,
        interact = interact,
    ) { Search() }

    @Test
    fun onItsWay() = capture("search-swipe-partial") { drag("Maya Patel", 80f) }

    @Test
    fun armedToTheRight() = capture("search-swipe-right") { drag("Maya Patel", 140f) }

    @Test
    fun armedToTheLeft() = capture("search-swipe-left") { drag("Maya Patel", -140f) }

    /** The longest word on a plate, which wraps. */
    @Test
    fun aLongWordWraps() = capture("search-swipe-long-word") { drag("maya-plan.pdf", 120f) }

    @Test
    fun whichNumber() = capture("search-swipe-numbers") { drag("Maya Patel", 140f, lift = true) }
}
