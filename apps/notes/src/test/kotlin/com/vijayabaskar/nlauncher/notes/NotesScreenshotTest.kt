package com.vijayabaskar.nlauncher.notes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.vijayabaskar.nlauncher.notes.BoardNotes.Books
import com.vijayabaskar.nlauncher.notes.BoardNotes.Bread
import com.vijayabaskar.nlauncher.notes.BoardNotes.Few
import com.vijayabaskar.nlauncher.notes.BoardNotes.Keys
import com.vijayabaskar.nlauncher.notes.BoardNotes.Long
import com.vijayabaskar.nlauncher.notes.BoardNotes.Many
import com.vijayabaskar.nlauncher.notes.BoardNotes.Mix
import com.vijayabaskar.nlauncher.notes.BoardNotes.NOW
import com.vijayabaskar.nlauncher.notes.BoardNotes.Party
import com.vijayabaskar.nlauncher.notes.BoardNotes.Plumber
import com.vijayabaskar.nlauncher.notes.BoardNotes.Shelf
import com.vijayabaskar.nlauncher.notes.BoardNotes.Wordy
import com.vijayabaskar.nlauncher.notes.BoardNotes.ago
import com.vijayabaskar.nlauncher.notes.BoardNotes.front
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The states of the board the pad was picked from, under their names there. Each one is reached as a user would,
 * with a finger or a button. Re-record with `scripts/gate.sh :apps:notes:recordRoborazziDebug`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class NotesScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val folder = Files.createTempDirectory("notes-shots").toFile()
    private lateinit var viewModel: NotesViewModel

    @After
    fun stop() = scope.cancel()

    // The pad

    @Test fun restDark() = shot("rest-dark")

    @Test fun restLight() = shot("rest-light")

    @Test fun firstDark() = shot("first-dark", emptyList(), taught = false)

    @Test fun hintDark() = shot("hint-dark", listOf(Plumber, Shelf), taught = false)

    @Test fun singleDark() = shot("single-dark", listOf(Shelf))

    @Test fun mixDark() = shot("mix-dark", front(Mix))

    @Test fun mixLight() = shot("mix-light", front(Mix))

    @Test fun scrolledDark() = shot("scrolled-dark", front(Long)) { scroll(420) }

    @Test fun wordyDark() = shot("wordy-dark", front(Wordy))

    // Writing

    @Test fun blankDark() = shot("blank-dark") {
        viewModel.startNote()
        write(at = 0)
    }

    @Test fun typingDark() = shot("typing-dark") { write("Charge the camera", after = true) }

    @Test fun formatDark() = shot("format-dark") { format("Charge the camera") }

    @Test fun headsDark() = shot("heads-dark") { format("Weekend trip", "Heading") }

    @Test fun listsDark() = shot("lists-dark") { format("Charge the camera", "List") }

    @Test fun selectDark() = shot("select-dark", front(Mix)) {
        format("Friday", "Text style") { setSelection(selectionStart, selectionStart + "Friday".length) }
    }

    @Test fun linkDark() = shot("link-dark", front(Mix)) { viewModel.sheet = NotesSheet.Link("checklist", "https://example.org/moving", 0) }

    @Test fun moveDark() = shot("move-dark") {
        write("Pack")
        rule.onNodeWithContentDescription("Move item").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 5.8f)) }
        }
    }

    @Test fun findDark() = shot("find-dark", front(Long)) { find("fern") }

    @Test fun findnoneDark() = shot("findnone-dark", front(Long)) { find("fernn") }

    // Tearing

    @Test fun pullDark() = shot("pull-dark") { drag(OnStrip, 0f, 70f) }

    @Test fun pullLight() = shot("pull-light") { drag(OnStrip, 0f, 70f) }

    @Test fun readyDark() = shot("ready-dark") { drag(OnStrip, 0f, 230f) }

    @Test fun readyLight() = shot("ready-light") { drag(OnStrip, 0f, 230f) }

    @Test fun tornDark() = shot("torn-dark", settles = false) { viewModel.tearOff(setOf("trip")) }

    @Test fun tornlastDark() = shot("tornlast-dark", listOf(Shelf), settles = false) { viewModel.tearOff(setOf("shelf")) }

    @Test fun longpullDark() = shot("longpull-dark", front(Long)) {
        scroll(420)
        drag(OnStrip, 0f, 110f)
    }

    // Turning

    @Test fun cornerDark() = shot("corner-dark") { dragCornerTo(250f, 600f) }

    @Test fun cornerLight() = shot("corner-light") { dragCornerTo(250f, 600f) }

    @Test fun overDark() = shot("over-dark") { dragCornerTo(230f, 120f) }

    @Test fun overLight() = shot("over-light") { dragCornerTo(230f, 120f) }

    @Test fun backturnDark() = shot("backturn-dark") {
        repeat(2) { turnOn() }
        drag(Offset(120f, 500f), 250f, 0f)
    }

    @Test fun endDark() = shot("end-dark") {
        repeat(4) { turnOn() }
        drag(Offset(300f, 500f), -200f, 0f)
    }

    @Test fun zoomDark() = shot("zoom-dark") {
        rule.onRoot().performTouchInput {
            down(1, Offset(150f, 400f))
            down(2, Offset(250f, 400f))
            repeat(10) {
                updatePointerBy(1, Offset(-1.25f, 0f))
                updatePointerBy(2, Offset(1.25f, 0f))
                move()
            }
        }
    }

    // All notes

    @Test fun browseDark() = shot("browse-dark", Few + Party + Keys) { viewModel.showAll() }

    @Test fun browseLight() = shot("browse-light", Few + Party + Keys) { viewModel.showAll() }

    @Test fun browsemanyDark() = shot("browsemany-dark", Many + Party) { showAllAt(6f) }

    @Test fun browsemanyLight() = shot("browsemany-light", Many + Party) { showAllAt(6f) }

    @Test fun browsingDark() = shot("browsing-dark", Many) { showAllAt(3.5f) }

    @Test fun allNotesEndDark() = shot("browse-end-dark", Many + Party + Keys + Shelf.copy(id = "gone", deletedAt = NOW)) { showAllAt(100f) }

    @Test fun browseoneDark() = shot("browseone-dark", listOf(Shelf)) { viewModel.showAll() }

    @Test fun browsenoneDark() = shot("browsenone-dark", emptyList()) { viewModel.showAll() }

    @Test fun pickingDark() = shot("picking-dark") { pick("bread", "shelf") }

    @Test fun pickingLight() = shot("picking-light") { pick("bread", "shelf") }

    @Test fun picknoneDark() = shot("picknone-dark") { pick() }

    @Test fun deletedDark() = shot("deleted-dark", settles = false) {
        viewModel.showAll()
        viewModel.delete(setOf("bread", "shelf"))
    }

    @Test fun searchDark() = shot("search-dark", Many) { search("light") }

    @Test fun searchnoneDark() = shot("searchnone-dark", Many) { search("passport") }

    // Actions

    @Test fun actionsDark() = shot("actions-dark") { viewModel.sheet = NotesSheet.Actions }

    @Test fun actionsLight() = shot("actions-light") { viewModel.sheet = NotesSheet.Actions }

    @Test fun lineactionsDark() = shot("lineactions-dark") {
        viewModel.select(InTheSecondItem, InTheSecondItem)
        viewModel.sheet = NotesSheet.Actions
    }

    @Test fun copyDark() = shot("copy-dark") { viewModel.sheet = NotesSheet.CopyAs }

    @Test fun bigDark() = shot("big-dark", front(Wordy), scale = 1.45f)

    @Test fun trashDark() = shot("trash-dark", Few + listOf(Shelf.copy(id = "a", deletedAt = NOW), Bread.copy(id = "b", deletedAt = ago(9)), Books.copy(id = "c", deletedAt = ago(28)))) {
        viewModel.showAll()
        viewModel.sheet = NotesSheet.Trash
    }

    @Test fun awayDark() = shot("away-dark", Few + Party + Keys) { showAway() }

    @Test fun awayLight() = shot("away-light", Few + Party + Keys) { showAway() }

    @Test fun trashemptyDark() = shot("trashempty-dark") {
        viewModel.showAll()
        viewModel.sheet = NotesSheet.Trash
    }

    @Test fun allDark() = shot("all-dark") {
        pick(*Few.map(Note::id).toTypedArray())
        viewModel.deletePicked()
    }

    // Trouble

    @Test fun savefailDark() = shot("savefail-dark", settles = false, savesFail = true)

    @Test fun missingDark() = shot("missing-dark", settles = false) { viewModel.open("nobody") }

    // Narrow, large and from right to left. The board has none of these.

    @Test
    @Config(qualifiers = "w360dp-h740dp-mdpi")
    fun formatNarrowDark() = shot("format-narrow-dark") { format("Charge the camera") }

    @Test
    @Config(qualifiers = "w360dp-h740dp-mdpi")
    fun manyNarrowDark() = shot("many-narrow-dark", Many, fontScale = 2f) { repeat(9) { turnOn() } }

    @Test fun browseHugeDark() = shot("browse-huge-dark", Few + Party, fontScale = 2f) { viewModel.showAll() }

    @Test fun searchWordsDark() = shot("search-words-dark", Many) { search("fuse light") }

    @Test
    @Config(qualifiers = "ar-ldrtl-w412dp-h915dp-mdpi")
    fun rightToLeftDark() = shot("right-to-left-dark")

    @Test fun noimageDark() = shot("noimage-dark", front(Mix), hasPicture = false)

    private fun turnOn() {
        rule.onNodeWithContentDescription("Next note").performClick()
        rule.waitForIdle()
    }

    private fun showAway() {
        viewModel.showAll()
        viewModel.sheet = NotesSheet.TornOff
    }

    private fun showAllAt(card: Float) {
        viewModel.showAll()
        rule.waitForIdle()
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, card * 58f) }
    }

    private fun pick(vararg ids: String) {
        viewModel.showAll()
        viewModel.startPicking()
        ids.forEach(viewModel::togglePicked)
    }

    private fun search(query: String) {
        viewModel.showAll()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performClick()
        rule.onNode(hasSetTextAction()).performTextInput(query)
        keyboard = true
    }

    private fun find(query: String) {
        viewModel.startFind()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput(query)
        keyboard = true
    }

    private fun format(at: String, menu: String? = null, then: NoteField.() -> Unit = {}) {
        write(at, after = menu != "Text style")
        rule.runOnIdle { field().then() }
        rule.onNodeWithContentDescription("Format text").performClick()
        if (menu != null) rule.onNodeWithContentDescription(menu).performClick()
    }

    private fun write(text: String, after: Boolean = false) {
        rule.waitForIdle()
        write(at = field().text.indexOf(text) + if (after) text.length else 0)
    }

    private fun write(at: Int) {
        rule.runOnIdle {
            field().run {
                requestFocus()
                // A blinking caret would come and go between runs.
                isCursorVisible = false
                setSelection(at)
            }
        }
        keyboard = true
        showInsets()
        rule.waitForIdle()
    }

    private fun scroll(by: Int) = rule.runOnIdle { (field().parent as NoteScroller).scrollTo(0, by) }

    /** Drags the folded corner until it is at this place on the page, and holds it there. */
    private fun dragCornerTo(x: Float, y: Float) {
        val foot = rule.onNodeWithContentDescription("Next note").fetchSemanticsNode().boundsInRoot
        val start = Offset(400f - 30f, foot.center.y)
        val end = Offset(PageLeft + x, PageTop + y)
        // The corner starts where the fold lies, not under the finger.
        drag(start, end.x - start.x, end.y - start.y)
    }

    private fun drag(from: Offset, x: Float, y: Float) = rule.onRoot().performTouchInput { hold(from, x, y) }

    private fun TouchInjectionScope.hold(from: Offset, x: Float, y: Float) {
        down(from)
        repeat(20) { moveBy(Offset(x / 20, y / 20)) }
    }

    private fun field(): NoteField = rule.activity.window.decorView.noteField()!!

    private var keyboard = false

    /** The bars of the board's phone, and its keyboard. */
    private fun showInsets() = rule.runOnUiThread {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 36, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 24))
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, if (keyboard) 292 else 0))
            .build()
        ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, insets)
    }

    /** [name] ends in the theme. [settles] is off for a pill, which leaves when time runs on. */
    private fun shot(
        name: String,
        notes: List<Note> = Few,
        taught: Boolean = true,
        scale: Float = 1f,
        settles: Boolean = true,
        savesFail: Boolean = false,
        hasPicture: Boolean = true,
        fontScale: Float = 1f,
        prepare: () -> Unit = {},
    ) {
        val store = NoteStore(scope, NoteImages(File(folder, "images")), { NOW }) {
            if (savesFail) throw IOException("full") else File(folder, "notes.json")
        }
        if (hasPicture) {
            // The store's start deletes the pictures no note shows yet, so this one comes after it.
            runBlocking { store.all.first() }
            picture()
        }
        store.saveAll(notes)
        store.save(NotesSettings(hasTorn = taught, textScale = scale))
        viewModel = NotesViewModel(store) { NOW }
        viewModel.openLast()
        val mode = if (name.endsWith("light")) ThemeMode.Light else ThemeMode.Dark
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                NLauncherTheme(ThemeSpec(mode = mode)) { NotesScreen(viewModel) }
            }
        }
        rule.waitUntil(5_000) { rule.waitForIdle(); viewModel.openNote != null }
        showInsets()
        rule.waitForIdle()
        if (!settles) rule.mainClock.autoAdvance = false
        prepare()
        showInsets()
        if (settles) {
            rule.waitForIdle()
        } else {
            rule.waitUntil(5_000) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                viewModel.notice != null || viewModel.saveFailed.value
            }
            rule.mainClock.advanceTimeBy(700)
        }
        if (notes.any { "images/" in it.text } && hasPicture) readPictures()
        val dialogs = rule.onAllNodes(isDialog()).fetchSemanticsNodes()
        if (dialogs.isEmpty()) {
            rule.onRoot().captureRoboImage(file(name))
        } else {
            captureScreenRoboImage(file(name))
        }
    }

    private fun file(name: String) = File("src/test/screenshots/$name.png").absolutePath

    /** Drawing asks for the pictures, which are read on a thread of their own. */
    private fun readPictures() = repeat(10) {
        rule.runOnIdle { field().let { it.draw(Canvas(Bitmap.createBitmap(it.width, it.height, Bitmap.Config.ARGB_8888))) } }
        Thread.sleep(30)
        rule.waitForIdle()
    }

    private fun picture() {
        val bitmap = Bitmap.createBitmap(600, 280, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.GRAY)
            drawCircle(300f, 140f, 90f, Paint().apply { color = Color.LTGRAY })
        }
        File(folder, "images").mkdirs()
        File(folder, "images/plan-600x280").outputStream().use { file -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, file) }
    }

    private companion object {
        val OnStrip = Offset(206f, 110f)
        const val PageLeft = 12f
        const val PageTop = 127f

        val InTheSecondItem = BoardNotes.Trip.doc.text.indexOf("Tell")
    }
}
