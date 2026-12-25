package com.vijayabaskar.nlauncher.ui.tags

import android.content.ContentResolver
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.settings.REORDER_HANDLE_TAG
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
class TagManagerScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f

    private val chat = ResultKey(ResultKind.Contact, "chat").serialized
    private val mail = ResultKey(ResultKind.Contact, "mail").serialized
    private val workAndHome = LauncherSettings(
        tagList = listOf(TagEntry("Work"), TagEntry("Home")),
        resultTags = mapOf(chat to listOf("Work"), mail to listOf("Home")),
    )
    private val settings = mutableStateOf(workAndHome)
    private var leftManager = 0
    private var edits = 0
    private val unreadable = "1:gone:x"

    /** While set, edits wait in [heldEdits] for [answerEdits], as the real store answers a few frames late. */
    private var holdEdits = false
    private val heldEdits = mutableListOf<(LauncherSettings) -> LauncherSettings>()

    private fun answerEdits() {
        rule.runOnUiThread { heldEdits.forEach { transform -> settings.value = transform(settings.value) } }
        rule.waitForIdle()
    }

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

    private fun setManager(start: LauncherSettings = workAndHome, initialTag: String? = null) {
        settings.value = start
        rule.setContent {
            val current = settings.value
            val content = remember(current) {
                val tags = current.effectiveTags()
                fun entryOf(key: String): MarkedEntry {
                    val parsed = ResultKey.parse(key)!!
                    return MarkedEntry(parsed, "Item ${parsed.value}", result = null)
                }
                TagManagerContent(
                    tags = tags,
                    itemsByTag = tags.associate { tag -> tag.name to current.taggedKeys(tag.name).map(::entryOf) },
                    // As the real lookup does, it leaves out a favourite it cannot read.
                    favorites = (current.favoriteResults - unreadable).map(::entryOf),
                    pickable = emptyList(),
                )
            }
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                TagManagerScreen(
                    content = content,
                    icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                    iconStyleKey = 0,
                    onEdit = { transform ->
                        edits++
                        if (holdEdits) heldEdits += transform else settings.value = transform(settings.value)
                    },
                    onBack = { leftManager++ },
                    initialTag = initialTag,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun renameTo(name: String) {
        rule.onNodeWithText("Rename").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement(name)
        rule.onNodeWithText("Save").performClick()
        rule.waitForIdle()
    }

    private fun topOf(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    // Renaming

    @Test
    fun renamingToAnotherTagsNameAsksBeforeMerging() {
        setManager(initialTag = "Work")

        renameTo("home")

        assertEquals("nothing merges before the question is answered", workAndHome, settings.value)
        rule.onNodeWithText("Merge with Home?").assertExists()
        rule.onNodeWithText("Merge").performClick()
        rule.waitForIdle()

        assertEquals(listOf(TagEntry("Home")), settings.value.tagList)
        assertEquals(mapOf(chat to listOf("Home"), mail to listOf("Home")), settings.value.resultTags)
        rule.onNodeWithText("Item mail").assertExists()
    }

    @Test
    fun cancellingTheMergeKeepsBothTags() {
        setManager(initialTag = "Work")

        renameTo("Home")
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()

        assertEquals(workAndHome, settings.value)
        rule.onNodeWithText("Item chat").assertExists()
    }

    @Test
    fun changingOnlyTheCaseOfATagRenamesItWithoutAQuestion() {
        setManager(initialTag = "Work")

        renameTo("WORK")

        assertEquals(listOf(TagEntry("WORK"), TagEntry("Home")), settings.value.tagList)
    }

    @Test
    fun renamingToNothingAsksForAName() {
        setManager(initialTag = "Work")

        renameTo("  ")

        rule.onNodeWithText("Enter a name").assertExists()
        assertEquals(workAndHome, settings.value)
    }

    // New tag

    @Test
    fun aBlankNewTagAsksForANameUntilSomethingIsTyped() {
        setManager()
        rule.onNodeWithText("New tag").performClick()
        rule.onNodeWithText("Enter a name").assertDoesNotExist()

        rule.onNodeWithText("Create").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Enter a name").assertExists()
        rule.onNode(hasSetTextAction()).performTextInput("T")
        rule.waitForIdle()
        rule.onNodeWithText("Enter a name").assertDoesNotExist()
    }

    @Test
    fun aNewTagWithATakenNameSaysSo() {
        setManager()
        rule.onNodeWithText("New tag").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("work")

        rule.onNodeWithText("Create").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("You already have this tag").assertExists()
        assertEquals(workAndHome, settings.value)
    }

    // Arranging and removing

    /** Drags the handle at [index] down the page by [rows] rows in small steps, and lets go. */
    private fun dragHandle(index: Int, rows: Int) {
        val handles = rule.onAllNodesWithTag(REORDER_HANDLE_TAG, useUnmergedTree = true)
        val tops = handles.fetchSemanticsNodes().map { node -> node.boundsInRoot.top }
        val rowHeight = tops[index + 1] - tops[index]
        handles[index].performTouchInput {
            down(center)
            // The first step is spent on the touch slop.
            moveBy(Offset(0f, 20f))
            repeat(rows * 4) { moveBy(Offset(0f, rowHeight / 4)) }
            up()
        }
        rule.waitForIdle()
    }

    private val threeFavourites = LauncherSettings(
        favoriteResults = listOf(chat, unreadable, mail, ResultKey(ResultKind.Contact, "maps").serialized),
    )

    private fun openFavourites() {
        rule.onNodeWithText("Favourites").performClick()
        rule.waitForIdle()
    }

    @Test
    fun draggingATagStoresItsNewPlaceOnce() {
        setManager(LauncherSettings(tagList = listOf(TagEntry("A"), TagEntry("B"), TagEntry("C"))))

        dragHandle(index = 0, rows = 2)

        assertEquals(listOf("B", "C", "A"), settings.value.tagList.map(TagEntry::name))
        assertEquals(1, edits)
    }

    @Test
    fun draggingAFavouriteKeepsTheOnesThatCannotBeShown() {
        setManager(threeFavourites)
        openFavourites()

        dragHandle(index = 0, rows = 1)

        val maps = ResultKey(ResultKind.Contact, "maps").serialized
        assertEquals(listOf(unreadable, mail, chat, maps), settings.value.favoriteResults)
        assertEquals(1, edits)
    }

    @Test
    fun aRemovedFavouriteComesBackInPlaceWithUndo() {
        setManager(threeFavourites)
        openFavourites()

        rule.onNodeWithContentDescription("Remove Item mail").performClick()
        rule.waitForIdle()
        assertEquals(threeFavourites.favoriteResults - mail, settings.value.favoriteResults)
        rule.onNodeWithText("Removed Item mail").assertIsDisplayed()

        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()
        assertEquals(listOf(chat, mail, unreadable), settings.value.favoriteResults.take(3))
        rule.onNodeWithText("Removed Item mail").assertDoesNotExist()
    }

    @Test
    fun anItemRemovedFromATagComesBackWithUndo() {
        val both = workAndHome.copy(resultTags = mapOf(chat to listOf("Work"), mail to listOf("Work")))
        setManager(both, initialTag = "Work")
        rule.onNodeWithText("2 items").assertExists()

        rule.onNodeWithContentDescription("Remove Item chat").performClick()
        rule.waitForIdle()
        assertEquals(listOf(mail), settings.value.taggedKeys("Work"))

        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()
        assertEquals(both, settings.value)
    }

    @Test
    fun aSecondTapOnRemoveIsNotASecondRemoval() {
        setManager(threeFavourites)
        openFavourites()
        holdEdits = true
        rule.onNodeWithContentDescription("Remove Item mail").performClick()
        rule.onNodeWithContentDescription("Remove Item mail").performClick()
        assertEquals("its Undo would have nothing left to put back", 1, heldEdits.size)
        answerEdits()
        assertEquals(threeFavourites.favoriteResults - mail, settings.value.favoriteResults)
    }

    @Test
    fun theMessageLeavesByItself() {
        setManager(initialTag = "Work")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Remove Item chat").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Undo").assertExists()

        rule.mainClock.advanceTimeBy(4_000)
        rule.onNodeWithText("Undo").assertDoesNotExist()
    }

    @Test
    fun aRenamedOrDeletedTagTakesItsUndoWithIt() {
        setManager(initialTag = "Work")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Remove Item chat").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Undo").assertExists()

        rule.onNodeWithText("Delete tag").performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Delete").performClick()
        rule.mainClock.advanceTimeBy(1_000)

        rule.onNodeWithText("Undo").assertDoesNotExist()
        assertEquals(listOf(TagEntry("Home")), settings.value.tagList)
    }

    // Moving between pages

    private val longList = LauncherSettings(tagList = (1..30).map { number -> TagEntry("Tag $number") })

    @Test
    fun backReturnsToTheSamePlaceInTheList() {
        setManager(longList)
        rule.onNodeWithText("Tag 29").performScrollTo()
        val before = topOf("Tag 29")

        rule.onNodeWithText("Tag 29").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Tag 29").assertIsDisplayed()
        assertEquals(before.value, topOf("Tag 29").value, 0.5f)
    }

    @Test
    fun aTagOpenedAgainStartsAtItsTop() {
        val keys = (1..30).map { number -> ResultKey(ResultKind.Contact, "c$number").serialized }
        setManager(LauncherSettings(tagList = listOf(TagEntry("Work")), resultTags = keys.associateWith { listOf("Work") }))
        rule.onNodeWithText("Work").performClick()
        rule.waitForIdle()
        val top = topOf("Rename")
        rule.onNodeWithText("Delete tag").performScrollTo()

        // The system Back: the page's own arrow has scrolled away.
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithText("Work").performClick()
        rule.waitForIdle()

        assertEquals(top.value, topOf("Rename").value, 0.5f)
    }

    @Test
    fun aPageSlidesInFromBelowAndTurnsBackFromWhereItIs() {
        setManager()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Work").performClick()
        rule.mainClock.advanceTimeBy(64)

        val midway = topOf("Rename")
        rule.mainClock.advanceTimeBy(2_000)
        val rest = topOf("Rename")
        assertTrue("the page is below its place midway: $midway against $rest", midway > rest)
        assertTrue("and never further than 28 dp", midway - rest <= 28.dp)

        // Back part way through opening again: the page leaves from where it had got to.
        rule.onNodeWithContentDescription("Back").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Work").performClick()
        rule.mainClock.advanceTimeBy(64)
        val interruptedAt = topOf("Rename")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertTrue(
            "no jump when turned back",
            kotlin.math.abs((topOf("Rename") - interruptedAt).value) < 14f,
        )
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Rename").assertDoesNotExist()
        rule.onNodeWithText("New tag").assertExists()
        assertEquals(0, leftManager)
    }

    @Test
    fun withAnimationsOffAPageIsThereAtOnce() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        setManager()
        rule.mainClock.autoAdvance = false

        rule.onNodeWithText("Work").performClick()
        // Delivers the click with the clock stopped: with no motion, nothing else schedules a frame here.
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val first = topOf("Rename")
        rule.onNodeWithText("New tag").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(1_000)

        assertEquals(topOf("Rename").value, first.value, 0f)
    }

    @Test
    fun aDeletedTagKeepsItsRowsWhileItsPageLeaves() {
        setManager(initialTag = "Work")
        rule.onNodeWithText("Delete tag").performScrollTo().performClick()
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Delete").performClick()
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithText("Item chat").assertExists()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Item chat").assertDoesNotExist()
        assertEquals(listOf(TagEntry("Home")), settings.value.tagList)
    }

    /**
     * How far [leaving] is from its place [afterMs] after [move] is made and again two frames on, with
     * [midway] run between.
     */
    private fun leavingOffsets(leaving: String, move: () -> Unit, midway: () -> Unit = {}, afterMs: Long = 48): List<Float> {
        val rest = topOf(leaving).value
        rule.mainClock.autoAdvance = false
        move()
        rule.mainClock.advanceTimeBy(afterMs)
        val before = topOf(leaving).value - rest
        midway()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val after = topOf(leaving).value - rest
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText(leaving).assertDoesNotExist()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        return listOf(before, after)
    }

    private fun assertSameMotion(expected: List<Float>, actual: List<Float>) =
        expected.zip(actual).forEach { (plain, stored) -> assertEquals("plain $expected, stored midway $actual", plain, stored, 1f) }

    @Test
    fun aNewTagStoredMidwayLeavesTheMoveAsItWas() {
        setManager()
        val plain = leavingOffsets("Tags", move = { rule.onNodeWithText("Work").performClick() })
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("New tag").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Trip")
        rule.waitForIdle()
        holdEdits = true

        val stored = leavingOffsets(
            "Tags",
            move = {
                rule.onNodeWithText("Create").performClick()
                // As for a delete: the dialog leaves first, and the move starts in the frame it is gone.
                rule.mainClock.advanceTimeUntil { rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
            },
            midway = ::answerEdits,
            afterMs = 32,
        )

        assertSameMotion(plain, stored)
        assertEquals(listOf(TagEntry("Work"), TagEntry("Home"), TagEntry("Trip", pinned = false)), settings.value.tagList)
    }

    @Test
    fun aDeleteStoredMidwayLeavesTheMoveAsItWas() {
        setManager(initialTag = "Work")
        val plain = leavingOffsets("Item chat", move = { rule.onNodeWithContentDescription("Back").performClick() })
        rule.onNodeWithText("Work").performClick()
        rule.onNodeWithText("Delete tag").performScrollTo().performClick()
        rule.waitForIdle()
        holdEdits = true

        val stored = leavingOffsets(
            "Item chat",
            move = {
                rule.onNodeWithText("Delete").performClick()
                // The dialog leaves first; the delete, and the move with it, starts in the frame it is gone.
                rule.mainClock.advanceTimeUntil { rule.onAllNodesWithText("Delete Work?").fetchSemanticsNodes().isEmpty() }
            },
            midway = ::answerEdits,
            afterMs = 32,
        )

        assertSameMotion(plain, stored)
        assertEquals(listOf(TagEntry("Home")), settings.value.tagList)
    }

    @Test
    fun renamingATagStaysOnItsPageWithoutATransition() {
        setManager(initialTag = "Work")
        rule.onNodeWithText("Rename").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Office")
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Save").performClick()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }

        rule.onNodeWithText("Office").assertExists()
        rule.onAllNodesWithText("Show on Search").assertCountEquals(1)
    }
}
