package com.vijayabaskar.nlauncher.notes

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import com.vijayabaskar.nlauncher.notes.text.typed
import java.io.File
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class DataSafetyScreenTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val store = NoteStore.getInstance(context)
    private lateinit var scenario: ActivityScenario<NotesActivity>

    private fun stored() = store.onPad()

    @Before
    fun emptyStore() = store.clear()

    private fun open(note: Note, test: () -> Unit) {
        store.save(note)
        val intent = Intent(Intent.ACTION_MAIN).setComponent(ComponentName(context, NotesActivity::class.java))
        ActivityScenario.launch<NotesActivity>(intent).use { started ->
            scenario = started
            rule.waitUntil { runCatching { field { true } }.getOrDefault(false) }
            test()
        }
    }

    private fun <T> field(use: NoteField.() -> T): T {
        rule.waitForIdle()
        var result: Result<T>? = null
        scenario.onActivity { activity -> result = runCatching { activity.window.decorView.noteField()!!.use() } }
        rule.waitForIdle()
        return result!!.getOrThrow()
    }

    @Test
    fun aPictureCutAndPastedIsStillInTheNote() {
        val pictures = File(context.noBackupFilesDir, "notes/images")
        pictures.mkdirs()
        File(pictures, "p-1x1").writeText("picture")
        open(Note("1", "Milk\n![](images/p-1x1)\nEggs", 1)) {
            // The picture alone, cut and pasted back where it was.
            field { setSelection(5, 6) }
            field { onTextContextMenuItem(android.R.id.cut) }
            field { onTextContextMenuItem(android.R.id.paste) }

            assertEquals(setOf("images/p-1x1"), stored().single().doc.images)
        }
    }

    @Test
    fun aPinnedShortcutDoesNotKeepADeletedNotesTitle() = open(Note("1", "Secret plan", 1)) {
        rule.onNodeWithContentDescription("Actions").performClick()
        rule.onNodeWithText("Add to Home screen").performScrollTo().performClick()
        rule.waitForIdle()
        val shortcuts = context.getSystemService(ShortcutManager::class.java)
        assertEquals(listOf("Secret plan"), shortcuts.pinnedShortcuts.map { it.shortLabel.toString() })
        scenario.onActivity { activity ->
            val viewModel = ViewModelProvider(activity)[NotesViewModel::class.java]
            viewModel.delete("1")
        }
        // The shortcut follows the note on a thread of its own.
        rule.waitUntil(5_000) { labels()?.none { it == "Secret plan" } == true }

        assertTrue(shortcuts.pinnedShortcuts.none { it.shortLabel.toString() == "Secret plan" })
    }

    /**
     * What the pinned shortcuts say; Robolectric does not tell which are switched off. Its list is not made for two
     * threads and may throw while the app changes it. Null is to be asked again.
     */
    private fun labels() = runCatching { context.getSystemService(ShortcutManager::class.java).pinnedShortcuts.map { it.shortLabel.toString() } }.getOrNull()

    @Test
    fun aPinnedShortcutFollowsItsNote() = open(Note("1", "Plan", 1)) {
        rule.onNodeWithContentDescription("Actions").performClick()
        rule.onNodeWithText("Add to Home screen").performScrollTo().performClick()
        rule.waitForIdle()
        fun on(act: NotesViewModel.() -> Unit) = scenario.onActivity { activity -> ViewModelProvider(activity)[NotesViewModel::class.java].act() }
        fun waitFor(label: String) = rule.waitUntil(5_000) { labels() == listOf(label) }

        on { delete("1") }
        waitFor("Deleted note")
        // The pill with Undo may be gone by now, and this does the same.
        on { putBack(trash.single()) }
        waitFor("Plan")
        on { showPage("1") }
        rule.waitForIdle()
        on { change { state -> state.typed(4, 4, " B") } }
        waitFor("Plan B")
        // A torn off page is kept, and its shortcut opens it. The other shortcut says when the change has come through.
        store.save(Note("2", "Other", 2))
        scenario.onActivity { activity -> HomeShortcuts(activity).add(store.every().first { it.id == "2" }) }
        rule.waitUntil(5_000) { labels()?.toSet() == setOf("Plan B", "Other") }
        on { tearOff(setOf("1")) }
        assertTrue(store.every().first { it.id == "1" }.tornAt != null)
        on { delete("2") }
        rule.waitUntil(5_000) { labels()?.toSet() == setOf("Plan B", "Deleted note") }
    }

    @Test
    fun aShortcutToANoteThatWasEmptiedDoesNotKeepItsTitle() = open(Note("1", "Secret plan", 1)) {
        scenario.onActivity { activity -> HomeShortcuts(activity).add(store.every().single()) }
        rule.waitUntil(5_000) { labels() == listOf("Secret plan") }
        fun on(act: NotesViewModel.() -> Unit) = scenario.onActivity { activity -> ViewModelProvider(activity)[NotesViewModel::class.java].act() }

        on { type(0, "Secret plan".length, "") }
        assertTrue(store.every().isEmpty())
        rule.waitUntil(5_000) { labels() == listOf("Deleted note") }

        on { undo() }
        rule.waitUntil(5_000) { labels() == listOf("Secret plan") }
    }

    @Test
    fun aNoteEmptiedBeforeTheShortcutsWereLookedAtDoesNotKeepItsTitle() {
        HomeShortcuts(context).add(Note("fresh", "Secret plan", 1))
        assertEquals(listOf("Secret plan"), labels())

        HomeShortcuts(context).update(emptyMap())

        assertEquals(listOf("Deleted note"), labels())
    }

    /** A folder where the file is written first: every write fails until it goes. */
    private fun blockSaves(isBlocked: Boolean) {
        val written = File(store.file().path + ".tmp")
        if (isBlocked) File(written, "in the way").mkdirs() else written.deleteRecursively()
    }

    private fun onDisk() = store.file().readText()

    @Test
    fun whatCouldNotBeSavedIsSavedOnTheWayOutAndOnTheWayBack() = open(Note("1", "Milk", 1)) {
        rule.waitUntil(5_000) { "Milk" in onDisk() }
        try {
            blockSaves(true)
            field { setText("Milk and eggs") }
            rule.waitUntil(5_000) { store.saveFailed.value }
            blockSaves(false)
            assertTrue("eggs" !in onDisk())
            scenario.moveToState(Lifecycle.State.CREATED)
            rule.waitUntil(5_000) { !store.saveFailed.value }
            assertTrue("eggs" in onDisk())

            // This one fails while the app is away.
            blockSaves(true)
            store.save(Note("2", "Tea", 2))
            rule.waitUntil(5_000) { store.saveFailed.value }
            blockSaves(false)
            scenario.moveToState(Lifecycle.State.RESUMED)
            rule.waitUntil(5_000) { !store.saveFailed.value }
            assertTrue("Tea" in onDisk())
        } finally {
            blockSaves(false)
        }
    }
}
