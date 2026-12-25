package com.vijayabaskar.nlauncher.notes

import android.text.style.ReplacementSpan
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the pad and its cards say and show, also to TalkBack, in large type and on a narrow phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class PadDetailsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val folder = Files.createTempDirectory("notes-details").toFile()
    private val file = File(folder, "notes.json")
    private lateinit var viewModel: NotesViewModel

    @After
    fun stop() = scope.cancel()

    private fun store(job: Job) = NoteStore(CoroutineScope(Dispatchers.IO + job), NoteImages(File(folder, "images"))) { file }

    /** [picture] names a file to put among the pictures, once the store's start has deleted those no note shows. */
    private fun open(vararg notes: Note, fontScale: Float = 1f, first: String? = null, picture: String? = null) {
        val store = store(scope.coroutineContext[Job]!!)
        if (picture != null) {
            runBlocking { store.all.first() }
            File(folder, "images").mkdirs()
            File(folder, "images/$picture").writeText("x")
        }
        if (notes.isNotEmpty()) {
            store.saveAll(notes.toList())
            store.save(NotesSettings(hasTorn = true))
        }
        viewModel = NotesViewModel(store)
        if (first == null) viewModel.openLast() else viewModel.open(first)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                NLauncherTheme { NotesScreen(viewModel) }
            }
        }
        rule.waitUntil(5_000) { rule.waitForIdle(); viewModel.openNote != null }
        rule.waitForIdle()
    }

    private fun note(id: String, text: String, openedAt: Long, pinned: Boolean = false) = Note(id, text, 1, openedAt = openedAt, pinned = pinned)

    private fun <T> field(use: NoteField.() -> T): T = rule.runOnUiThread { rule.activity.window.decorView.noteField()!!.use() }

    private fun isShown(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    // 15

    @Test
    fun theUnreadableFileIsSpokenOfUntilItIsDismissedWhateverElseHappens() {
        file.writeText("{\"broken")
        // Search in the launcher is the first to read the file, and the process dies before Notes is opened.
        val service = Job()
        runBlocking {
            assertTrue(store(service).notes.first().isEmpty())
            service.cancelAndJoin()
        }
        val says = "Couldn’t read the notes file. A copy was kept"
        // Opening a note that is gone has something of its own to say.
        open(first = "gone")
        rule.waitUntil(20_000) { isShown(says) }
        rule.onNodeWithText("OK").performClick()
        rule.waitForIdle()
        assertTrue(!isShown(says))
        // Not at the next start either.
        rule.waitUntil(5_000) { "wasUnreadable" !in file.readText() }
    }

    // 16

    @Test
    fun talkBackOpensEachLink() {
        open(note("1", "See [the list](https://example.org/a) and\n- [map](https://example.org/b)", 1))
        val links = field { createAccessibilityNodeInfo().actionList.filter { action -> "link" in action.label?.toString().orEmpty() } }
        assertEquals(listOf("Open the link the list", "Open the link map"), links.map { it.label.toString() })

        assertTrue(field { performAccessibilityAction(links[1].id, null) })
        rule.waitForIdle()
        assertEquals("https://example.org/b", (viewModel.sheet as NotesSheet.Link).address)
        assertEquals("See the list and\n".length, (viewModel.sheet as NotesSheet.Link).at)
    }

    // 17

    @Test
    @Config(qualifiers = "w360dp-h740dp-mdpi")
    fun everyFormatButtonIsWideEnoughAndReachedOnANarrowPhone() {
        open(note("1", "Milk", 1))
        rule.onNodeWithContentDescription("Format text").performClick()
        val close = rule.onNodeWithContentDescription("Close formatting").fetchSemanticsNode()
        assertTrue(close.boundsInRoot.right <= 360f)
        for (name in listOf("Heading", "Text style", "List", "Quote", "Code block", "Link", "Picture")) {
            val button = rule.onNodeWithContentDescription(name).performScrollTo().fetchSemanticsNode()
            assertEquals(name, 48f to 48f, button.boundsInRoot.width to button.boundsInRoot.height)
            assertTrue(name, button.boundsInRoot.right <= close.boundsInRoot.left)
        }
    }

    // 18

    @Test
    @Config(qualifiers = "w360dp-h740dp-mdpi")
    fun thePageCountStaysOnOneLine() {
        open(*Array(12) { note("$it", "Note $it", 100L - it) }, fontScale = 2f)
        val one = rule.onNodeWithContentDescription("Note 1 of 12").fetchSemanticsNode().boundsInRoot
        assertTrue("$one", one.width >= 66f && one.height < 2 * 20 * 2)
        repeat(9) {
            rule.onNodeWithContentDescription("Next note").performClick()
            rule.waitForIdle()
        }
        val ten = rule.onNodeWithContentDescription("Note 10 of 12").fetchSemanticsNode().boundsInRoot
        assertEquals(one.height, ten.height, 0f)
        val before = rule.onNodeWithContentDescription("Previous note").fetchSemanticsNode().boundsInRoot
        val next = rule.onNodeWithContentDescription("Next note").fetchSemanticsNode().boundsInRoot
        assertTrue("$before $ten $next", before.right <= ten.left && ten.right <= next.left && next.width == 48f)
    }

    // 20

    @Test
    fun aNotePutBackLandsWhereTheOrderSays() {
        open(note("a", "A", 50), note("b", "B", 40), note("c", "C", 30), note("t", "T", 35).copy(tornAt = 60), note("p", "P", 5, pinned = true).copy(tornAt = 61))
        rule.runOnIdle {
            viewModel.showAll()
            viewModel.putBack(viewModel.torn.first { it.id == "t" })
            viewModel.putBack(viewModel.torn.first { it.id == "p" })
        }

        assertEquals(listOf("P", "A", "B", "T", "C"), viewModel.pages.map(Note::text))
    }

    @Test
    fun aTornOffNoteThatIsOpenedIsTheLastOpened() {
        open(note("a", "A", 50, pinned = true), note("b", "B", 40), note("t", "T", 35).copy(tornAt = 60))
        rule.runOnIdle { viewModel.open("t") }
        rule.waitUntil(5_000) { rule.waitForIdle(); viewModel.openNote?.id == "t" }

        assertEquals(listOf("A", "T", "B"), viewModel.pages.map(Note::text))
    }

    // 21

    @Test
    fun searchLightsEveryWordWhateverItsAccents() {
        open(*Array(8) { note("$it", "Note $it", 20L + it) }, note("x", "Weekend\nBring bread\nTwo jars of crème brûlée at the cafe", 5))
        rule.onNodeWithContentDescription("All notes").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("CAFÉ creme")
        rule.waitForIdle()

        val line = rule.onNodeWithText("Two jars of crème brûlée at the cafe", useUnmergedTree = true).fetchSemanticsNode()
        val drawn = mutableListOf<TextLayoutResult>().also { line.config[SemanticsActions.GetTextLayoutResult].action!!(it) }.single().layoutInput.text
        assertEquals(listOf("crème", "cafe"), drawn.spanStyles.filter { it.item.fontWeight == FontWeight.Bold }.map { drawn.text.substring(it.start, it.end) })
    }

    // 23

    @Test
    fun aPageTurnIsSaidWithThePin() {
        open(note("a", "A", 50, pinned = true), note("b", "B", 40))
        val count = rule.onNodeWithContentDescription("Note 1 of 2, Pinned").fetchSemanticsNode()
        assertEquals(LiveRegionMode.Polite, count.config[SemanticsProperties.LiveRegion])

        rule.onNodeWithContentDescription("Next note").performClick()
        rule.onNodeWithContentDescription("Note 2 of 2").assertExists()
    }

    // 24

    @Test
    fun aPictureWithoutWordsIsSpokenAsOne() {
        open(note("1", "Milk\n![](images/a-10x10)\n![The plan](images/a-10x10)\n![](images/gone-10x10)", 1), picture = "a-10x10")

        val said = field { text.getSpans(0, text.length, ReplacementSpan::class.java).sortedBy(text::getSpanStart).mapNotNull { it.contentDescription?.toString() } }
        assertEquals(listOf("Picture", "The plan", "This picture is missing"), said)
    }

    // 25

    @Test
    fun theAgeLeavesRoomForATitleInVeryLargeType() {
        open(note("a", "Current", 50), note("b", "Weekend trip", 40), fontScale = 2f)
        rule.onNodeWithContentDescription("All notes").performClick()
        rule.onNode(hasContentDescription("Weekend trip", substring = true)).assertExists()
        val title = rule.onNodeWithText("Weekend trip", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        assertTrue("$title", title.width >= 150f)
    }
}
