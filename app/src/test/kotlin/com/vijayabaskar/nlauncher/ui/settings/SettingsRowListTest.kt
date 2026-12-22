package com.vijayabaskar.nlauncher.ui.settings

import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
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
import org.robolectric.annotation.GraphicsMode

/** One density-independent pixel is one pixel here, and every row is 52 high with a cut of 1 between. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsRowListTest {
    @get:Rule
    val rule = createComposeRule()

    private val stored = mutableStateOf(emptyList<String>())
    private val moves = mutableListOf<ListMove>()
    private var taps = 0

    /** Whether the store answers a move at once, as the tests that are not about it want. */
    private var answersAtOnce = true
    private var isEnabled = true

    private val resolver = RuntimeEnvironment.getApplication().contentResolver
    private var previousScale = 1f

    @Before
    fun enableAnimations() {
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        setAnimatorScale(1f)
    }

    @After
    fun restoreAnimations() = setAnimatorScale(previousScale)

    private fun setAnimatorScale(scale: Float) {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }

    private fun setList(vararg rows: String) {
        stored.value = rows.toList()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                SettingsScrollPage(title = "Rows", onBack = null) {
                    SettingsRowList(
                        items = stored.value,
                        key = { it },
                        emptyText = "Nothing here",
                        enabled = isEnabled,
                        footer = { V2SettingsRow(title = "Footer") },
                        onMove = { item, move ->
                            assertEquals(item, move.key)
                            moves += move
                            if (answersAtOnce) answer(move)
                        },
                    ) { label ->
                        V2SettingsRow(
                            title = label,
                            trailing = V2SettingsTrailing.None,
                            onClick = { taps++ },
                            modifier = rowModifier.testTag("row $label"),
                            action = { Handle() },
                        )
                    }
                }
            }
        }
        frames(2)
    }

    private fun answer(move: ListMove) {
        val rest = stored.value - move.key as String
        stored.value = rest.toMutableList().apply { add(rest.indexOf(move.after) + 1, move.key) }
    }

    /** Writes state from outside the list and lets it reach the composition. */
    private fun onUi(write: () -> Unit) {
        rule.runOnUiThread(write)
        rule.waitForIdle()
    }

    private fun frames(count: Int) = repeat(count) { rule.mainClock.advanceTimeByFrame() }

    private fun settle() = rule.mainClock.advanceTimeBy(2_000)

    /** The middle of the row's handle, where the lift's scale does not move it. */
    private fun handle(label: String): Offset =
        rule.onAllNodesWithTag(REORDER_HANDLE_TAG, useUnmergedTree = true)
            .filterToOne(hasAnyAncestor(hasTestTag("row $label")))
            .fetchSemanticsNode().boundsInRoot.center

    private fun y(label: String): Float = handle(label).y

    private fun press(label: String) {
        val at = handle(label)
        rule.onRoot().performTouchInput { down(at) }
    }

    private fun moveBy(dy: Float) {
        rule.onRoot().performTouchInput { moveBy(Offset(0f, dy)) }
        frames(1)
    }

    /** Presses the handle and moves just far enough for the row to be held. */
    private fun lift(label: String, towards: Float = 1f) {
        press(label)
        moveBy(towards * PAST_SLOP)
    }

    private fun release() {
        rule.onRoot().performTouchInput { up() }
        frames(1)
    }

    private fun order(): List<String> = stored.value.sortedBy(::y)

    @Test
    fun theHeldRowFollowsTheFingerExactlyAcrossOtherRows() {
        setList("A", "B", "C", "D")
        lift("A")
        val start = y("A")

        var moved = 0f
        repeat(12) {
            moveBy(10f)
            moved += 10f
            assertEquals("after $moved", start + moved, y("A"), 0.6f)
        }
        moveBy(-70f)
        assertEquals(start + moved - 70f, y("A"), 0.6f)
    }

    @Test
    fun aDragOverSeveralRowsIsStoredOnceWhenItIsLetGo() {
        setList("A", "B", "C", "D")
        lift("A")
        repeat(3) { moveBy(ROW) }
        assertEquals("nothing is stored while the finger is down", emptyList<ListMove>(), moves)
        release()
        settle()

        assertEquals(listOf(ListMove(key = "A", by = 3, after = "D")), moves)
        assertEquals(listOf("B", "C", "D", "A"), order())
        assertEquals(ROW, y("A") - y("D"), 0.6f)
    }

    @Test
    fun aRowBroughtBackWhereItWasStoresNothing() {
        setList("A", "B", "C")
        lift("A")
        moveBy(2 * ROW)
        moveBy(-2 * ROW)
        release()
        settle()

        assertEquals(emptyList<ListMove>(), moves)
        assertEquals(listOf("A", "B", "C"), order())
    }

    @Test
    fun aFingerTakenAwayPutsTheRowBackAndStoresNothing() {
        setList("A", "B", "C")
        val before = y("A")
        lift("A")
        moveBy(2 * ROW)
        rule.onRoot().performTouchInput { cancel() }
        frames(3)
        assertTrue("it slides back, not jumps: ${y("A")}", y("A") > before + 1f)
        settle()

        assertEquals(emptyList<ListMove>(), moves)
        assertEquals(before, y("A"), 0.6f)
        assertEquals(listOf("A", "B", "C"), order())
    }

    @Test
    fun aRowRemovedElsewhereDuringItsDragLeavesTheListInOrder() {
        setList("A", "B", "C")
        lift("A")
        moveBy(ROW)
        onUi { stored.value = listOf("B", "C") }
        frames(2)
        moveBy(ROW)
        release()
        settle()

        assertEquals(emptyList<ListMove>(), moves)
        rule.onAllNodesWithText("A").assertCountEquals(0)
        assertEquals(listOf("B", "C"), order())
    }

    @Test
    fun aNeighbourSlidesAsideAndTurnsBackPartWay() {
        setList("A", "B", "C")
        val home = y("B")
        lift("A")
        moveBy(ROW * 0.7f)
        frames(2)
        val before = y("B")
        frames(1)
        val partWay = y("B")
        assertTrue("part way up: $partWay from $home", partWay < home - 1f && partWay > home - ROW + 1f)

        moveBy(-ROW * 0.7f)
        // The injected move takes a frame of its own, and the new order reaches the layout in the next.
        assertEquals("it slows from its own speed, with no jump", partWay, y("B"), 3 * (before - partWay) + 1f)
        settle()
        assertEquals(home, y("B"), 0.6f)
    }

    @Test
    fun aRowCaughtOnItsWayDownCarriesOnFromThere() {
        setList("A", "B", "C")
        val place = y("B")
        lift("A")
        moveBy(ROW * 1.4f)
        release()
        frames(1)
        val falling = y("A")
        assertTrue("still on its way: $falling", falling > place + 1f)

        lift("A")
        assertEquals(falling, y("A"), 6f)
        moveBy(-30f)
        val caught = y("A")
        moveBy(-10f)
        assertEquals(caught - 10f, y("A"), 0.6f)
        release()
        settle()
        assertEquals(1, moves.size)
    }

    @Test
    fun aSlowStoreNeverPutsTheRowBack() {
        answersAtOnce = false
        setList("A", "B", "C")
        lift("A")
        moveBy(ROW)
        release()
        settle()
        assertTrue("it stays where it was dropped before the store answers", y("B") < y("A"))

        onUi { answer(moves.single()) }
        val place = y("A")
        repeat(10) {
            frames(1)
            assertEquals(place, y("A"), 0.1f)
        }
    }

    @Test
    fun withAnimationsOffTheRowStillFollowsAndTheRestSnaps() {
        setAnimatorScale(0f)
        setList("A", "B", "C")
        val home = y("B")
        lift("A")
        val start = y("A")
        moveBy(ROW * 0.7f)
        assertEquals(start + ROW * 0.7f, y("A"), 0.6f)
        frames(1)
        assertEquals("the neighbour is there at once", home - ROW, y("B"), 0.6f)

        release()
        frames(1)
        assertEquals(home, y("A"), 0.6f)
        assertEquals(1, moves.size)
    }

    @Test
    fun thePageScrollsWhileTheFingerRestsNearItsEdgeAndTheRowStaysUnderIt() {
        val rows = (1..40).map { number -> "Row $number" }
        setList(*rows.toTypedArray())
        lift("Row 3")
        val finger = PAGE_HEIGHT - 20f
        moveBy(finger - y("Row 3"))
        val held = y("Row 3")
        frames(40)
        assertEquals("the page moves, the row does not", held, y("Row 3"), 1f)

        release()
        settle()
        val move = moves.single()
        assertTrue("it went further than a screen of rows: ${move.by}", move.by > 18)
        assertEquals(rows.indexOf("Row 3") + move.by, stored.value.indexOf("Row 3"))
    }

    @Test
    fun aTapOnTheHandleDoesNotOpenTheRow() {
        setList("A", "B")
        press("A")
        release()
        settle()
        assertEquals(0, taps)

        val besideTheHandle = handle("A") - Offset(100f, 0f)
        rule.onRoot().performTouchInput { click(besideTheHandle) }
        settle()
        assertEquals(1, taps)
    }

    @Test
    fun aScreenReaderMovesARowByItsActions() {
        setList("A", "B", "C")
        fun actions(label: String) =
            rule.onNodeWithTag("row $label").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(listOf("Move down"), actions("A").map { it.label })
        assertEquals(listOf("Move up", "Move down"), actions("B").map { it.label })
        assertEquals(listOf("Move up"), actions("C").map { it.label })

        onUi { actions("C").first().action() }
        settle()
        assertEquals(listOf(ListMove(key = "C", by = -1, after = "A")), moves)
        assertEquals(listOf("A", "C", "B"), order())
    }

    @Test
    fun aRemovedRowClosesItsGapAndIsOutOfReachAtOnce() {
        setList("A", "B", "C")
        val home = y("B")
        val target = y("C")
        onUi { stored.value = listOf("A", "C") }
        frames(5)
        rule.onAllNodesWithText("B").assertCountEquals(0)
        assertTrue("the gap is closing: ${y("C")}", y("C") < target - 1f && y("C") > home + 1f)

        // Undo before it has closed.
        onUi { stored.value = listOf("A", "B", "C") }
        settle()
        assertEquals(target, y("C"), 0.6f)
        assertEquals(home, y("B"), 0.6f)
    }

    @Test
    fun aListThatIsOffCannotBeArranged() {
        isEnabled = false
        setList("A", "B")
        val home = y("A")
        lift("A")
        moveBy(ROW)
        assertEquals(home, y("A"), 0.1f)
        release()
        settle()

        assertEquals(emptyList<ListMove>(), moves)
        val actions = rule.onNodeWithTag("row A").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(emptyList<String>(), actions.map { it.label })
    }

    @Test
    fun theFooterStaysLastWhateverIsHeldOrAdded() {
        setList("A", "B")
        val footer = { rule.onNodeWithText("Footer").fetchSemanticsNode().boundsInRoot.top }
        val rest = footer()
        lift("A")
        moveBy(4 * ROW)
        assertEquals("no row goes under it", rest, footer(), 0.1f)
        release()
        settle()
        assertEquals(listOf("B", "A"), stored.value)

        onUi { stored.value = listOf("B", "A", "C") }
        settle()
        assertEquals(rest + ROW, footer(), 0.6f)
    }

    @Test
    fun theLastRowLeavesAMessage() {
        setList("A")
        onUi { stored.value = emptyList() }
        settle()
        rule.onNodeWithText("Nothing here").assertIsDisplayed()

        onUi { stored.value = listOf("A") }
        settle()
        rule.onAllNodesWithText("Nothing here").assertCountEquals(0)
    }
}

/** A row and its cut. */
private const val ROW = 53f
private const val PAGE_HEIGHT = 915f

/** Further than the touch slop, less than half a row. */
private const val PAST_SLOP = 20f
