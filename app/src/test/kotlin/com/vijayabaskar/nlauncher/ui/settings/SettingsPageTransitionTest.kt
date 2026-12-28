package com.vijayabaskar.nlauncher.ui.settings

import android.content.ContentResolver
import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class SettingsPageTransitionTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f

    private val paper = CustomPalette(
        id = "custom:paper",
        name = "Paper",
        isDark = false,
        colors = BuiltInPalettes.Light.colors.copy(accent = 0xFF0A66D8.toInt()),
    )

    @Before
    fun enableAnimations() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreAnimations() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
    }

    private fun setSettingsScreen(initialSection: LauncherSettingsSection? = LauncherSettingsSection.Appearance) {
        val settings = mutableStateOf(
            LauncherSettings(
                theme = ThemeSettings(
                    mode = ThemeMode.Light,
                    lightPaletteId = paper.id,
                    customPalettes = listOf(paper),
                ),
            ),
        )
        rule.setContent {
            NLauncherTheme(settings.value.theme, surface = V2Surface.Page) {
                SettingsScreen(
                    settings = settings.value,
                    iconPacks = emptyList(),
                    onSettingsChange = { transform -> settings.value = transform(settings.value) },
                    onBack = {},
                    initialSection = initialSection,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun openPaletteEditor() {
        rule.onNodeWithText("For light appearance").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Copy as JSON").assertExists()
    }

    @Test
    fun colourEditorKeepsItsContentWhileSlidingOutOnBack() {
        setSettingsScreen()
        openPaletteEditor()

        rule.onNodeWithContentDescription("Edit Accent", substring = true).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Saturation and brightness").assertExists()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Back").performClick()
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithContentDescription("Saturation and brightness").assertExists()
    }

    @Test
    fun paletteEditorKeepsItsContentWhileSlidingOutOnBack() {
        setSettingsScreen()
        openPaletteEditor()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Back").performClick()
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithText("Copy as JSON").assertExists()
    }

    @Test
    fun paletteEditorKeepsItsContentWhileSlidingOutAfterDelete() {
        setSettingsScreen()
        openPaletteEditor()

        rule.onNodeWithText("Delete palette").performScrollTo().performClick()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Delete").performClick()
        // The dialog leaves first; the palette goes, and the page with it, once it has.
        rule.mainClock.advanceTimeUntil { rule.onAllNodesWithText("Delete Paper?").fetchSemanticsNodes().isEmpty() }
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithText("Copy as JSON").assertExists()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Copy as JSON").assertDoesNotExist()
    }

    private fun topOf(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    /** The system Back, for a page scrolled down past its own back arrow. */
    private fun pressBack() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    @Config(qualifiers = "w412dp-h500dp-mdpi")
    fun backReturnsToTheSamePlaceOnThePage() {
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Backup").performScrollTo()
        val before = topOf("Backup")

        rule.onNodeWithText("Backup").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Gestures").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()

        assertEquals(before.value, topOf("Backup").value, 0.5f)
    }

    @Test
    fun aPageOpenedAgainStartsAtItsTop() {
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()
        val top = topOf("Shape")
        rule.onNodeWithText("Icon pack").performScrollTo()

        pressBack()
        rule.waitForIdle()
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()

        assertEquals(top.value, topOf("Shape").value, 0.5f)
    }

    @Test
    fun theRowsOfAnArrivingPageDoNotMoveInsideIt() {
        setSettingsScreen(initialSection = null)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Appearance").performClick()
        rule.mainClock.advanceTimeBy(48)
        val labelMidway = topOf("Shape")
        val rowMidway = topOf("Corner radius")
        rule.mainClock.advanceTimeBy(2_000)

        assertTrue("the page itself is still on its way", labelMidway > topOf("Shape"))
        assertEquals((topOf("Corner radius") - topOf("Shape")).value, (rowMidway - labelMidway).value, 0.5f)
    }

    @Test
    fun aPageTurnedBackMidwayLeavesFromWhereItIs() {
        setSettingsScreen(initialSection = null)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Appearance").performClick()
        rule.mainClock.advanceTimeBy(64)
        val interruptedAt = topOf("Shape")

        pressBack()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }

        assertEquals("no jump when turned back", interruptedAt.value, topOf("Shape").value, 10f)
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Shape").assertDoesNotExist()
        rule.onNodeWithText("Gestures").assertExists()
    }

    @Test
    fun withAnimationsOffAPageIsThereAtOnce() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        setSettingsScreen(initialSection = null)
        rule.mainClock.autoAdvance = false

        rule.onNodeWithText("Appearance").performClick()
        // Delivers the click with the clock stopped: with no motion, nothing else schedules a frame here.
        rule.waitForIdle()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val first = topOf("Shape")
        rule.onNodeWithText("Gestures").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(1_000)

        assertEquals(topOf("Shape").value, first.value, 0f)
    }

    @Test
    fun aRowTappedRightAfterBackOpensItsPage() {
        setSettingsScreen(initialSection = null)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Appearance").performClick()
        rule.mainClock.advanceTimeBy(64)
        pressBack()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }

        rule.onNodeWithText("Gestures").performClick()
        rule.mainClock.advanceTimeBy(2_000)

        rule.onNodeWithText("Appearance").assertDoesNotExist()
        rule.onNodeWithText("Gestures").assertExists()
    }

    // A Back swipe

    private fun leftOf(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().left.value

    /** Draws a Back swipe held at [progress]. */
    private fun swipeBackTo(progress: Float, edge: Int = BackEventCompat.EDGE_LEFT) {
        fun at(progress: Float) = BackEventCompat(touchX = 0f, touchY = 500f, progress = progress, swipeEdge = edge)
        rule.runOnUiThread {
            rule.activity.onBackPressedDispatcher.dispatchOnBackStarted(at(0f))
            rule.activity.onBackPressedDispatcher.dispatchOnBackProgressed(at(progress))
        }
        rule.waitForIdle()
    }

    private fun callOffTheSwipe() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.dispatchOnBackCancelled() }
        rule.waitForIdle()
    }

    @Test
    fun aPageFollowsABackSwipeAndReturnsWhenItIsCalledOff() {
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()
        val opened = leftOf("Shape")

        swipeBackTo(0.5f)
        assertTrue("away from the finger's edge", leftOf("Shape") > opened + 20f)
        rule.onNodeWithText("Gestures").assertExists()

        callOffTheSwipe()
        assertEquals(opened, leftOf("Shape"), 0.5f)
        rule.onNodeWithText("Gestures").assertDoesNotExist()

        swipeBackTo(0.5f, edge = BackEventCompat.EDGE_RIGHT)
        assertTrue("and the other way from the other edge", leftOf("Shape") < opened)
    }

    @Test
    fun aPageLetGoOfLeavesToTheSideFromTheFinger() {
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()
        swipeBackTo(0.5f)
        val held = leftOf("Shape")

        rule.mainClock.autoAdvance = false
        pressBack()
        rule.waitForIdle()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        val first = leftOf("Shape")
        rule.mainClock.advanceTimeBy(64)
        assertTrue("on from $held: $first, then ${leftOf("Shape")}", first >= held && leftOf("Shape") > first)

        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Shape").assertDoesNotExist()
        rule.onNodeWithText("Gestures").assertExists()
    }

    @Test
    fun aPageOpenedAgainAfterASwipeCalledOffComesAndGoesAsBefore() {
        setSettingsScreen(initialSection = null)
        val main = topOf("Gestures").value
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()
        swipeBackTo(0.3f)
        callOffTheSwipe()
        swipeBackTo(0.3f)
        pressBack()
        rule.waitForIdle()
        assertEquals("whole again", main, topOf("Gestures").value, 0.5f)

        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Gestures").assertDoesNotExist()
        rule.onNodeWithText("Shape").assertExists()
    }

    @Test
    @Config(qualifiers = "w412dp-h500dp-mdpi")
    fun aPageLetGoOfGoesOnFromTheFingerToThePlaceBeneathWasLeftAt() {
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Backup").performScrollTo()
        val left = topOf("Backup").value
        rule.onNodeWithText("Backup").performClick()
        rule.waitForIdle()

        swipeBackTo(0.5f)
        val held = topOf("Gestures").value
        rule.mainClock.autoAdvance = false
        pressBack()
        rule.waitForIdle()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("no jump when let go", held, topOf("Gestures").value, 6f)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(left, topOf("Backup").value, 0.5f)
        assertEquals("only the main page is left", 1, rule.onAllNodesWithText("Backup").fetchSemanticsNodes().size)
    }

    @Test
    fun aBackSwipeFromTheColourEditorShowsThePaletteItBelongsTo() {
        setSettingsScreen()
        openPaletteEditor()
        rule.onNodeWithContentDescription("Edit Accent", substring = true).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Copy as JSON").assertDoesNotExist()

        swipeBackTo(0.5f)
        rule.onNodeWithText("Copy as JSON").assertExists()
        callOffTheSwipe()
        rule.onNodeWithText("Copy as JSON").assertDoesNotExist()
        rule.onNodeWithContentDescription("Saturation and brightness").assertExists()

        swipeBackTo(0.5f)
        pressBack()
        rule.waitForIdle()
        rule.onNodeWithText("Copy as JSON").assertExists()
        rule.onNodeWithContentDescription("Saturation and brightness").assertDoesNotExist()
    }

    @Test
    fun withAnimationsOffABackSwipeMovesNothingUntilItIsLetGo() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        setSettingsScreen(initialSection = null)
        rule.onNodeWithText("Appearance").performClick()
        rule.waitForIdle()
        val opened = topOf("Shape")

        swipeBackTo(0.5f)
        assertEquals(opened.value, topOf("Shape").value, 0f)
        rule.onNodeWithText("Gestures").assertDoesNotExist()

        pressBack()
        rule.waitForIdle()
        rule.onNodeWithText("Shape").assertDoesNotExist()
        rule.onNodeWithText("Gestures").assertExists()
    }

    // Which page a tap reaches while one gives way to another

    private enum class TestPage { List, Detail }

    private val testPage = mutableStateOf(TestPage.List)
    private val taps = mutableListOf<String>()

    /** Two pages with one button each, both across the top; [TestPage.Detail] has another below it. */
    private fun setTwoPages() {
        rule.setContent {
            NLauncherTheme(ThemeSettings(), surface = V2Surface.Page) {
                SettingsPageHost(
                    page = testPage.value,
                    state = testPage.value,
                    pages = TestPage.entries,
                    depthOf = { it.ordinal },
                    back = if (testPage.value == TestPage.Detail) SettingsPageBack(TestPage.List, TestPage.List) { testPage.value = TestPage.List } else null,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().height(200.dp).clickable { taps += page.name })
                        if (page == TestPage.Detail) Box(Modifier.fillMaxWidth().height(200.dp).clickable { taps += "Detail, lower" })
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun show(page: TestPage) {
        rule.runOnUiThread { testPage.value = page }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }

    private fun tapAt(y: Float) = rule.onRoot().performTouchInput { click(Offset(100f, y)) }

    @Test
    fun aPageTakesATapFromItsFirstFrame() {
        setTwoPages()
        show(TestPage.Detail)
        tapAt(100f)
        assertEquals(listOf("Detail"), taps)
    }

    @Test
    fun aPageTurnedBackToTakesATapAtOnceAndTheLeavingOneNone() {
        setTwoPages()
        show(TestPage.Detail)
        rule.mainClock.advanceTimeBy(64)
        show(TestPage.List)
        tapAt(100f)
        tapAt(300f)
        assertEquals("the lower button is on the leaving page alone", listOf("List"), taps)
    }

    @Test
    fun aPageSwipedBackToTakesATapAtOnceAndTheLeavingOneNone() {
        setTwoPages()
        show(TestPage.Detail)
        rule.mainClock.advanceTimeBy(2_000)
        swipeBackTo(0.2f)
        pressBack()
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        tapAt(100f)
        tapAt(300f)
        assertEquals(listOf("List"), taps)
    }

    @Test
    fun aPageOpenedAgainWhileItLeavesTakesATapAtOnce() {
        setTwoPages()
        show(TestPage.Detail)
        rule.mainClock.advanceTimeBy(2_000)
        show(TestPage.List)
        rule.mainClock.advanceTimeBy(48)
        show(TestPage.Detail)
        tapAt(100f)
        assertEquals(listOf("Detail"), taps)
    }

    // The tag manager over Settings

    /** Sets [value] where composition will see it: a write from the test thread is only noticed on the next idle. */
    private fun MutableState<Boolean>.set(value: Boolean) {
        rule.runOnUiThread { this.value = value }
        rule.waitForIdle()
    }

    private fun setOverlay(): MutableState<Boolean> {
        val visible = mutableStateOf(false)
        rule.setContent {
            NLauncherTheme(ThemeSettings(), surface = V2Surface.Page) {
                Box(Modifier.fillMaxSize()) {
                    BasicText("Beneath", Modifier.fillMaxSize().clickable { taps += "Beneath" })
                    SettingsOverlayPage(visible = visible.value, onBack = { visible.value = false }) { BasicText("Over", Modifier.clickable { taps += "Over" }) }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        return visible
    }

    @Test
    fun anOverlayPageSlidesInAndTurnsBackFromWhereItIs() {
        val visible = setOverlay()
        visible.set(true)
        rule.mainClock.advanceTimeBy(64)
        val midway = topOf("Over").value
        assertTrue("below its place, within the slide: $midway", midway > 0f && midway < 28f)

        visible.set(false)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("no jump when turned back", midway, topOf("Over").value, 10f)

        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Over").assertDoesNotExist()
        rule.onNodeWithText("Beneath").assertExists()
    }

    @Test
    fun anOverlayPageFollowsABackSwipeOffThePageBeneath() {
        val visible = setOverlay()
        rule.mainClock.autoAdvance = true
        visible.set(true)
        swipeBackTo(0.5f)
        assertTrue("held aside", leftOf("Over") > 0.5f)
        callOffTheSwipe()
        assertEquals(0f, leftOf("Over"), 0.5f)

        swipeBackTo(0.5f)
        pressBack()
        rule.waitForIdle()
        rule.onNodeWithText("Over").assertDoesNotExist()
    }

    @Test
    fun anOverlayPageTakesATapAtOnceAndNoneWhileItLeaves() {
        val visible = setOverlay()
        visible.set(true)
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Over").performClick()
        assertEquals(listOf("Over"), taps)

        rule.mainClock.advanceTimeBy(2_000)
        visible.set(false)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("Beneath").performClick()
        assertEquals("the page beneath takes it", listOf("Over", "Beneath"), taps)
    }

    @Test
    fun withAnimationsOffAnOverlayPageComesAndGoesAtOnce() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val visible = setOverlay()

        visible.set(true)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(0f, topOf("Over").value, 0f)

        visible.set(false)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("Over").assertDoesNotExist()
    }
}
