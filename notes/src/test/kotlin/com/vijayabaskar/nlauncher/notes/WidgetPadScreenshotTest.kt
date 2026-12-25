package com.vijayabaskar.nlauncher.notes

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.vijayabaskar.nlauncher.notes.BoardNotes.Few
import com.vijayabaskar.nlauncher.notes.BoardNotes.NOW
import com.vijayabaskar.nlauncher.notes.BoardNotes.Shelf
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The pad as the Home widget draws it, at the sizes of a 4-column grid, and what a finger does to it there.
 * Re-record with `scripts/gate.sh :notes:recordRoborazziRelease`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class WidgetPadScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val folder = Files.createTempDirectory("notes-widget-shots").toFile()
    private lateinit var store: NoteStore
    private lateinit var viewModel: NotesViewModel
    private var asked: List<String?> = emptyList()
    private var stopWriting: (() -> Unit)? = null

    @After
    fun stop() = scope.cancel()

    @Test fun widgetDark() = shot("widget-dark")

    @Test fun widgetLight() = shot("widget-light")

    @Test fun widgetWideDark() = shot("widget-wide-dark", heightDp = TWO_ROWS)

    @Test fun widgetSmallDark() = shot("widget-small-dark", widthDp = TWO_COLUMNS, heightDp = TWO_ROWS)

    @Test fun widgetSingleDark() = shot("widget-single-dark", listOf(Shelf))

    @Test fun widgetBlankDark() = shot("widget-blank-dark", emptyList())

    @Test fun widgetTurningDark() = shot("widget-turning-dark") { drag(OnPage, -150f, 0f) }

    @Test fun widgetPullDark() = shot("widget-pull-dark") { drag(OnStrip, 0f, 160f) }

    @Test
    fun aSidewaysDragTurnsThePage() = show {
        val first = viewModel.openNote!!.id

        drag(OnPage, -200f, 0f, lifts = true)

        assertEquals(viewModel.pages[1].id, viewModel.openNote!!.id)
        assertTrue(first != viewModel.openNote!!.id)
    }

    @Test
    fun aPullOnTheStripTearsThePageOff() = show {
        val first = viewModel.openNote!!.id

        drag(OnStrip, 0f, 170f, lifts = true)

        assertTrue(first != viewModel.openNote!!.id)
        assertEquals(first, viewModel.torn.single().id)
    }

    @Test
    fun plusStartsANoteOnThePadAndTheStripsButtonAsksForNotes() = show {
        rule.onNodeWithContentDescription("Open Notes").performClick()
        rule.onNodeWithContentDescription("New note").performClick()
        rule.waitForIdle()

        assertEquals(listOf<String?>(Few.maxBy(Note::openedAt).id), asked)
        assertTrue(viewModel.openNote!!.note.isBlank)
    }

    @Test
    fun whoeverHoldsThePadCanTakeTheCaretOutAndThePageThenTurns() = show {
        rule.onNodeWithContentDescription("New note").performClick()
        rule.waitForIdle()
        val stop = stopWriting
        assertNotNull("a new note is written on at once", stop)

        rule.runOnUiThread { stop!!() }
        rule.waitForIdle()

        assertNull(stopWriting)
        val before = viewModel.openNote!!.id
        drag(OnPage, -220f, 0f, lifts = true)
        rule.waitUntil(5_000) { rule.waitForIdle(); viewModel.openNote!!.id != before }
    }

    private fun drag(from: Offset, dx: Float, dy: Float, lifts: Boolean = false) {
        rule.onNodeWithTag(PAD).performTouchInput {
            down(from)
            repeat(10) { moveBy(Offset(dx / 10, dy / 10)) }
            if (lifts) up()
        }
        rule.waitForIdle()
    }

    private fun shot(name: String, notes: List<Note> = Few, widthDp: Int = FOUR_COLUMNS, heightDp: Int = THREE_ROWS, prepare: () -> Unit = {}) =
        show(notes, widthDp, heightDp, if (name.endsWith("light")) ThemeMode.Light else ThemeMode.Dark) {
            prepare()
            rule.onRoot().captureRoboImage(File("src/test/screenshots/$name.png").absolutePath)
        }

    private fun show(notes: List<Note> = Few, widthDp: Int = FOUR_COLUMNS, heightDp: Int = THREE_ROWS, mode: ThemeMode = ThemeMode.Dark, test: () -> Unit) {
        store = NoteStore(scope, NoteImages(File(folder, "images")), { NOW }) { File(folder, "notes.json") }
        store.saveAll(notes)
        store.save(NotesSettings(hasTorn = true))
        viewModel = NotesViewModel(store) { NOW }
        rule.setContent {
            NLauncherTheme(ThemeSpec(mode = mode)) {
                // A wallpaper's colour, so the pad's own edges show.
                Box(Modifier.background(Color(0xFF7D1420)).padding(24.dp)) {
                    Box(Modifier.size(widthDp.dp, heightDp.dp).testTag(PAD)) {
                        NotesWidgetPad(viewModel, onOpenNotes = { id -> asked = asked + id }, onWriting = { stop -> stopWriting = stop })
                    }
                }
            }
        }
        rule.waitUntil(5_000) { rule.waitForIdle(); viewModel.openNote != null }
        rule.waitForIdle()
        test()
    }

    private companion object {
        const val PAD = "pad"

        // The cells of a 4-column grid on the board's phone.
        const val FOUR_COLUMNS = 364
        const val TWO_COLUMNS = 176
        const val THREE_ROWS = 336
        const val TWO_ROWS = 220
        val OnPage = Offset(180f, 120f)
        val OnStrip = Offset(180f, 12f)
    }
}
