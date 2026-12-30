package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import android.provider.Settings
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2PullDismissState
import com.vijayabaskar.nlauncher.ui.components.v2PullToDismiss
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Swiping a result row: what claims the finger, where the row goes, and what letting go does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class RowSwipeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val mobile = ContactNumber("+44 20 7946 0958", "Mobile")
    private val work = ContactNumber("+44 20 7946 0142", "Work")
    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    /** Everything the rows asked for, in order. */
    private val events = mutableListOf<String>()
    private val haptics = mutableListOf<HapticFeedbackType>()
    private val actions = ResultRowActions { result, action, number -> events += listOfNotNull(action.name, result.title, number).joinToString(" ") }

    private fun person(name: String, vararg numbers: ContactNumber, hasDefault: Boolean = false) = ContactResult(
        ContactItem(
            lookupKey = name,
            lookupUri = "content://contacts/$name",
            name = name,
            phones = numbers.map(ContactNumber::number),
            numbers = numbers.toList(),
            hasDefaultNumber = hasDefault,
        ),
    )

    private val anna = person("Anna", mobile)
    private val sam = person("Sam", mobile, work)

    @After
    fun turnAnimationsBackOn() {
        Settings.Global.putFloat(rule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    private fun show(content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                CompositionLocalProvider(LocalResultRowActions provides actions, LocalHapticFeedback provides recorder) { content() }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    @Composable
    private fun Row(result: LauncherResult) = ProductionResultRow(
        result = result,
        isHighlighted = false,
        topHit = false,
        icons = icons,
        iconStyleKey = 0,
        badgeCount = 0,
        onLaunch = { result, _ -> events += "open ${result.title}" },
        onShowActions = { events += "menu ${it.title}" },
    )

    private fun showSearch(
        vararg results: LauncherResult,
        query: () -> String = { "s" },
        onQueryChange: (String) -> Unit = {},
        focusReady: () -> Boolean = { false },
    ) = show {
        LauncherScreen(
            query = query(),
            sections = listOf(ResultSection(ResultSectionKind.Results, results.toList())),
            sectionsQuery = query(),
            onQueryChange = onQueryChange,
            onLaunch = { result, _ -> events += "open ${result.title}" },
            icons = icons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = { events += "menu ${it.title}" },
            onClose = {},
            focusReady = focusReady(),
            statusBarInset = 0.dp,
            navigationBarInset = 0.dp,
            imeInset = 0.dp,
        )
    }

    /** Where the row's title starts, also when that is off the screen. */
    private fun left(title: String): Float = rule.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x

    /** The next frame, with what the finger just changed: a paused clock does not hand that to the composition by itself. */
    private fun advance() {
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }

    /** The row gave its place to the question. Laid out but not placed, it is still in the test's tree. */
    private fun assertAsking(title: String) = rule.onNodeWithText(title).assertIsNotDisplayed()

    private fun assertShown(title: String) = rule.onNodeWithText(title).assertIsDisplayed()

    /** Drags the row titled [title] sideways by [dx] in small steps, past slop first; the row then follows by what is left. */
    private fun swipe(title: String, dx: Float, lift: Boolean = true) {
        rule.onNodeWithText(title).performTouchInput {
            down(center)
            glide(dx)
            if (lift) {
                // Held still for a moment, so the release has no speed of its own.
                repeat(4) { move(delayMillis = 32) }
                up()
            }
        }
        advance()
    }

    private fun TouchInjectionScope.glide(dx: Float, dy: Float = 0f, steps: Int = 10) =
        repeat(steps) { moveBy(Offset(dx / steps, dy / steps)) }

    private fun rest() {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_500)
    }

    private val slop get() = ViewConfiguration.get(rule.activity).scaledTouchSlop.toFloat()

    @Test
    fun rightCallsAndLeftTexts() {
        show { Row(anna) }
        swipe("Anna", 120f)
        rest()
        swipe("Anna", -120f)
        assertEquals(listOf("Call Anna", "Message Anna"), events)
    }

    @Test
    fun theDirectionsStayPhysicalWhereTextRunsRightToLeft() {
        show { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Row(anna) } }
        val start = left("Anna")
        swipe("Anna", 120f, lift = false)
        assertEquals(start + 120f - slop, left("Anna"), 1f)
        rule.onNodeWithText("Anna").performTouchInput { up() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(listOf("Call Anna"), events)
    }

    @Test
    fun theRowFollowsTheFingerAndResistsPastTheEnd() {
        show { Row(anna) }
        val start = left("Anna")
        swipe("Anna", 60f, lift = false)
        assertEquals("one to one, measured from slop", start + 60f - slop, left("Anna"), 1f)
        rule.onNodeWithText("Anna").performTouchInput { glide(180f) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(start + 132f + (240f - slop - 132f) * 0.25f, left("Anna"), 1f)
    }

    @Test
    fun aShortSwipeSpringsBackAndDoesNothing() {
        show { Row(anna) }
        val start = left("Anna")
        swipe("Anna", 80f)
        assertTrue("on its way back, not there at once", left("Anna") > start)
        rest()
        assertEquals(start, left("Anna"), 0f)
        assertEquals("nor does it count as a tap", emptyList<String>(), events)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
    }

    @Test
    fun armingTicksOnceAndComingBackTicksLighter() {
        show { Row(anna) }
        swipe("Anna", 110f, lift = false)
        assertEquals(listOf(V2HapticType.Threshold.platformType), haptics)
        rule.onNodeWithText("Call").assertDoesNotExist()
        rule.onNodeWithText("Anna").performTouchInput {
            glide(-60f)
            repeat(4) { move(delayMillis = 32) }
            up()
        }
        rest()
        assertEquals(listOf(V2HapticType.Threshold.platformType, V2HapticType.Tick.platformType), haptics)
        assertEquals("back under the line", emptyList<String>(), events)
    }

    @Test
    fun aSideWithNothingOnItGivesALittleAndDoesNothing() {
        show { Row(EventResult(EventItem(eventId = 1, title = "Market day", beginMs = 0, endMs = 1))) }
        val start = left("Market day")
        swipe("Market day", 300f, lift = false)
        assertEquals(start + 24f, left("Market day"), 1f)
        rule.onNodeWithText("Market day").performTouchInput { up() }
        rest()
        assertEquals(emptyList<String>(), events)
        assertEquals(emptyList<HapticFeedbackType>(), haptics)
    }

    @Test
    fun aTapStillOpensAndAHoldStillShowsTheMenu() {
        show { Row(anna) }
        rule.onNodeWithText("Anna").performTouchInput { down(center); up() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(listOf("open Anna"), events)
        rule.onNodeWithText("Anna").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(700)
        assertEquals(listOf("open Anna", "menu Anna"), events)
    }

    @Test
    fun aMenuThatOpenedKeepsTheRowInPlace() {
        show { Row(anna) }
        val start = left("Anna")
        rule.onNodeWithText("Anna").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(700)
        rule.onNodeWithText("Anna").performTouchInput { glide(150f) }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(start, left("Anna"), 0f)
        rule.onNodeWithText("Anna").performTouchInput { up() }
        rest()
        assertEquals(listOf("menu Anna"), events)
    }

    @Test
    fun aSlowSwipeOpensNoMenu() {
        show { Row(anna) }
        rule.onNodeWithText("Anna").performTouchInput {
            down(center)
            moveBy(Offset(slop + 2f, 0f), delayMillis = 100)
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Anna").performTouchInput {
            repeat(10) { moveBy(Offset(11f, 0f), delayMillis = 100) }
            up()
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(listOf("Call Anna"), events)
    }

    @Test
    fun aSwipeTheSystemTakesDoesNothing() {
        show { Row(anna) }
        val start = left("Anna")
        swipe("Anna", 120f, lift = false)
        rule.onNodeWithText("Anna").performTouchInput { cancel() }
        rest()
        assertEquals(emptyList<String>(), events)
        assertEquals(start, left("Anna"), 0f)
    }

    @Test
    fun aRowSpringingBackIsCaughtWhereItIs() {
        show { Row(anna) }
        val start = left("Anna")
        swipe("Anna", 80f)
        rule.mainClock.advanceTimeBy(48)
        val caught = left("Anna")
        assertTrue("still on its way, was ${caught - start}", caught - start > 5f)
        rule.onNodeWithText("Anna").performTouchInput {
            down(center)
            moveBy(Offset(slop, 0f), delayMillis = 0)
        }
        assertTrue("carries on from there", left("Anna") > start + 5f)
        rule.onNodeWithText("Anna").performTouchInput { glide(100f) }
        rule.mainClock.advanceTimeByFrame()
        assertTrue("and goes further than the finger did", left("Anna") > start + 100f)
        rule.onNodeWithText("Anna").performTouchInput { up() }
        rest()
        assertEquals(start, left("Anna"), 0f)
    }

    @Test
    fun withAnimationsOffTheRowIsBackAtOnce() {
        Settings.Global.putFloat(rule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        show { Row(anna) }
        val start = left("Anna")
        swipe("Anna", 60f)
        rule.mainClock.advanceTimeByFrame()
        assertEquals(start, left("Anna"), 0f)
    }

    @Test
    fun scrollingIsNeverStolen() {
        val list = LazyListState()
        show {
            LazyColumn(state = list, modifier = Modifier.fillMaxWidth().height(400.dp)) {
                items(30) { index -> Row(person("Person $index", mobile)) }
            }
        }
        // A tie, and a drag that turns sideways only once the list has it.
        rule.onNodeWithText("Person 3").performTouchInput {
            down(center)
            glide(dx = 60f, dy = -60f)
            glide(dx = 200f)
            up()
        }
        rest()
        assertTrue(list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun aSwipeMovesNeitherTheListNorTheDrawer() {
        val list = LazyListState()
        val pull = V2PullDismissState()
        show {
            Box(Modifier.fillMaxSize().v2PullToDismiss(state = pull, onDismiss = { events += "closed" })) {
                LazyColumn(state = list, modifier = Modifier.fillMaxWidth().height(400.dp)) {
                    items(30) { index -> Row(person("Person $index", mobile)) }
                }
            }
        }
        rule.onNodeWithText("Person 3").performTouchInput {
            down(center)
            glide(dx = 60f)
            glide(dx = 60f, dy = 120f)
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals(0f, pull.offsetPx, 0f)
        rule.onNodeWithText("Person 3").performTouchInput { up() }
        rest()
        assertEquals(0, list.firstVisibleItemScrollOffset)
        assertEquals(listOf("Call Person 3"), events)
    }

    @Test
    fun movingTheRowNeverRecomposesWhatIsInIt() {
        var compositions = 0
        show {
            RowSwipe(result = anna, ground = Color.Black, shape = RoundedCornerShape(16.dp)) {
                compositions++
                Box(Modifier.testTag("row").fillMaxWidth().height(56.dp))
            }
        }
        rule.onNodeWithTag("row").performTouchInput { down(center) }
        repeat(12) {
            rule.onNodeWithTag("row").performTouchInput { moveBy(Offset(12f, 0f)) }
            rule.mainClock.advanceTimeByFrame()
        }
        rule.onNodeWithTag("row").performTouchInput { up() }
        rest()
        assertEquals(listOf("Call Anna"), events)
        assertEquals(1, compositions)
    }

    // Which rows.

    private val phone = InstalledApp(ComponentName("com.example.phone", ".Main"), UserHandle.getUserHandleForUid(0), userSerial = 0L, label = "Phone")

    private fun shortcut(name: String) = ShortcutResult(AppShortcut("com.example.phone", name, phone.user, 0L, name, phone.component), phone)

    private fun isLit(title: String) = rule.onNodeWithText(title).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    @Test
    fun theLitRowSwipesLikeTheRowsAroundIt() {
        showSearch(shortcut("Mum"), shortcut("Office"))
        assertTrue(isLit("Mum"))
        assertFalse(isLit("Office"))
        for (name in listOf("Mum", "Office")) {
            swipe(name, 120f)
            rest()
            swipe(name, -120f)
            rest()
        }
        assertEquals(listOf("AddToFavourites Mum", "AppInfo Mum", "AddToFavourites Office", "AppInfo Office"), events)
    }

    @Test
    fun theOnlyAppsShortcutsSwipeSideBySide() {
        showSearch(AppResult(phone), shortcut("Mum"), shortcut("Office"))
        swipe("Mum", 120f)
        rest()
        swipe("Office", -120f)
        rest()
        assertEquals(listOf("AddToFavourites Mum", "AppInfo Office"), events)
        assertTrue("Add to favourites" in spokenActions("Mum"))
    }

    // Several numbers.

    private fun chip(description: String) = rule.onNodeWithContentDescription(description)

    private fun rowHeight(title: String) = rule.onNodeWithText(title).fetchSemanticsNode().size.height

    @Test
    fun aContactWithTwoNumbersAsksWhichInTheRowItself() {
        showSearch(sam, anna)
        val height = rowHeight("Sam")
        swipe("Sam", 120f)
        assertEquals("nothing runs yet", emptyList<String>(), events)
        assertAsking("Sam")
        val question = rule.onNode(
            SemanticsMatcher("the question") { node -> node.config.getOrNull(SemanticsProperties.PaneTitle)?.startsWith("Call Sam") == true },
        )
        assertEquals(height, question.fetchSemanticsNode().size.height)
        chip("Call Work, +44 20 7946 0142").performClick()
        rest()
        assertEquals(listOf("Call Sam +44 20 7946 0142"), events)
        assertShown("Sam")
    }

    @Test
    fun aDefaultOrASingleNumberRunsAtOnce() {
        showSearch(person("Sam", mobile, work, hasDefault = true), anna)
        swipe("Sam", 120f)
        swipe("Anna", -120f)
        assertEquals(listOf("Call Sam", "Message Anna"), events)
    }

    @Test
    fun aTapElsewhereTakesTheQuestionBackAndOpensNothing() {
        showSearch(sam, anna)
        swipe("Sam", -120f)
        chip("Message Mobile, +44 20 7946 0958").assertExists()
        rule.onNodeWithText("Anna").performTouchInput { down(center); up() }
        advance()
        assertShown("Sam")
        assertEquals(emptyList<String>(), events)
        rule.onNodeWithText("Anna").performTouchInput { down(center); up() }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("the next tap is an ordinary one", listOf("open Anna"), events)
    }

    @Test
    fun backTheCloseButtonAndTypingTakeTheQuestionBack() {
        var query by mutableStateOf("s")
        showSearch(sam, anna, query = { query }, onQueryChange = { query = it })
        swipe("Sam", 120f)
        assertAsking("Sam")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        advance()
        assertShown("Sam")

        swipe("Sam", 120f)
        assertAsking("Sam")
        rule.onNodeWithContentDescription("Don’t choose a number").performTouchInput { down(center); up() }
        advance()
        assertShown("Sam")

        swipe("Sam", 120f)
        assertAsking("Sam")
        rule.onNode(hasSetTextAction()).performTextInput("a")
        advance()
        assertShown("Sam")
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun leavingSearchTakesTheQuestionBack() {
        var isOpen by mutableStateOf(true)
        showSearch(sam, anna, focusReady = { isOpen })
        swipe("Sam", 120f)
        assertAsking("Sam")
        isOpen = false
        rest()
        assertShown("Sam")

        swipe("Sam", 120f)
        assertAsking("Sam")
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rest()
        assertShown("Sam")
    }

    @Test
    fun aScrollTakesTheQuestionBack() {
        val people = Array(30) { index -> person("Person $index", mobile, work) }
        showSearch(*people)
        swipe("Person 2", 120f)
        assertAsking("Person 2")
        rule.onRoot().performTouchInput {
            down(Offset(center.x, 200f))
            glide(dx = 0f, dy = 40f)
            up()
        }
        rest()
        rule.onNodeWithContentDescription("Don’t choose a number").assertDoesNotExist()
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun askingOnAnotherRowMovesTheQuestionThere() {
        val lee = person("Lee", mobile, work)
        showSearch(sam, lee)
        swipe("Sam", 120f)
        // The first touch outside only takes the question back; the next swipe asks on the other row.
        rule.onNodeWithText("Lee").performTouchInput { down(center); up() }
        advance()
        swipe("Lee", 120f)
        rest()
        assertShown("Sam")
        assertAsking("Lee")
        chip("Call Mobile, +44 20 7946 0958").performClick()
        assertEquals(listOf("Call Lee +44 20 7946 0958"), events)
    }

    // TalkBack.

    private fun spokenActions(title: String) =
        rule.onNodeWithText(title).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    @Test
    fun theMenuForTalkBackFollowsAStarSetWhileTheRowIsShown() {
        var isStarred by mutableStateOf(false)
        val favorites = RowFavorites { isStarred }
        val app = InstalledApp(ComponentName("com.example.maps", ".Main"), UserHandle.getUserHandleForUid(0), userSerial = 0L, label = "Maps")
        show { CompositionLocalProvider(LocalRowFavorites provides favorites) { Row(AppResult(app)) } }
        assertTrue("Add to favourites" in spokenActions("Maps"))
        isStarred = true
        advance()
        assertTrue("Remove from favourites" in spokenActions("Maps"))
    }

    @Test
    fun theRowsMenuForTalkBackHasTheSwipes_oneForEachNumber() {
        show { Row(sam) }
        val labels = rule.onNodeWithText("Sam").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(
            listOf(
                "Call mobile, +44 20 7946 0958",
                "Call work, +44 20 7946 0142",
                "Message mobile, +44 20 7946 0958",
                "Message work, +44 20 7946 0142",
            ),
            labels.drop(1).map { it.label },
        )
        labels[2].action()
        assertEquals(listOf("Call Sam +44 20 7946 0142"), events)
    }
}
