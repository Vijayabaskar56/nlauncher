package com.vijayabaskar.nlauncher.notes

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.ViewModelProvider
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A second entry point arriving while the screen is being rebuilt. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class DataSafetyEntryTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun aNewNoteSentToARebuiltActivityIsTheOneShown() {
        NoteStore.getInstance(context).save(Note("old", "Old note", 1))
        // The process was killed with "old" on screen; the launcher's "New note" brings it back.
        val state = Bundle().apply { putString("openNote", "old") }
        val main = Intent(Intent.ACTION_MAIN).setComponent(ComponentName(context, NotesActivity::class.java))
        val newNote = Ecosystem.newNoteIntent(context.packageName, "Shared words")
            .setComponent(ComponentName(context, NotesActivity.ECOSYSTEM_ENTRY))
        val controller = Robolectric.buildActivity(NotesActivity::class.java, main)
            .create(state).start().restoreInstanceState(state).newIntent(newNote).resume()

        val viewModel = ViewModelProvider(controller.get())[NotesViewModel::class.java]
        repeat(100) {
            Thread.sleep(10)
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }

        assertEquals("Shared words", viewModel.openNote?.note?.text)
        // Left open, it would go on changing the shortcuts of the tests after it.
        controller.pause().stop().destroy()
    }
}
