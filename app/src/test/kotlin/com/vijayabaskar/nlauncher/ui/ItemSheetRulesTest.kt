package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vijayabaskar.nlauncher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The item sheets' rules that need no screen: chip lines, a tag edit and the notices. */
class ItemSheetRulesTest {
    private fun chip(width: Int) = IntSize(width, 48)

    @Test
    fun chipFlowOffsets_fillALineAndThenStartTheNext() {
        assertEquals(
            listOf(IntOffset(0, 0), IntOffset(108, 0), IntOffset(0, 48)),
            chipFlowOffsets(listOf(chip(100), chip(92), chip(60)), maxWidth = 200, gap = 8),
        )
    }

    @Test
    fun chipFlowOffsets_giveAChipWiderThanALineOneOfItsOwn() {
        assertEquals(
            listOf(IntOffset(0, 0), IntOffset(0, 48), IntOffset(0, 96)),
            chipFlowOffsets(listOf(chip(50), chip(300), chip(50)), maxWidth = 200, gap = 8),
        )
        assertEquals(emptyList<IntOffset>(), chipFlowOffsets(emptyList(), maxWidth = 200, gap = 8))
    }

    @Test
    fun tagEditorState_savesWhatIsStillBeingTyped() {
        val state = TagEditorState(listOf("work"))
        state.type("home, gar")
        assertEquals(listOf("work", "home"), state.tags)
        assertEquals(" gar", state.draft)
        assertEquals(listOf("work", "home", "gar"), state.tagsToSave)
    }

    @Test
    fun tagEditorState_commitsRemovesAndGoesBackToTheSavedTags() {
        val state = TagEditorState(listOf("work"))
        state.type("home")
        state.commitDraft()
        state.remove("work")
        assertEquals(listOf("home"), state.tags)
        assertEquals("", state.draft)

        state.type("gar")
        state.reset(listOf("work"))
        assertEquals(listOf("work"), state.tags)
        assertEquals("", state.draft)
    }

    @Test
    fun tagEditorState_comesBackFromASavedState_evenWithEveryTagRemoved() {
        val edited = TagEditorState(listOf("work"), draft = "gar")
        edited.remove("work")
        val saved = with(TagEditorState.Saver) { SaverScope { true }.save(edited) }
        val restored = TagEditorState.Saver.restore(requireNotNull(saved))
        assertEquals(emptyList<String>(), restored?.tags)
        assertEquals("gar", restored?.draft)
    }

    @Test
    fun searchNotices_answerEveryOutcomeOfAddToHome() {
        val notices = SearchNotices()
        val expected = mapOf(
            AddToHomeOutcome.Added to R.string.pin_added,
            AddToHomeOutcome.AlreadyThere to R.string.action_add_to_home_already,
            AddToHomeOutcome.NoRoom to R.string.action_add_to_home_no_room,
        )
        AddToHomeOutcome.entries.forEach { outcome ->
            notices.addedToHome(outcome, query = "")
            assertEquals(expected[outcome], notices.current?.text)
            assertEquals(outcome == AddToHomeOutcome.Added, notices.current?.isSuccess)
        }
    }

    @Test
    fun searchNotices_anOldMessagesTimeDoesNotEndANewerOne() {
        val notices = SearchNotices()
        notices.failed(R.string.action_uninstall_failed, query = "")
        val first = requireNotNull(notices.current)
        notices.failed(R.string.action_uninstall_failed, query = "")
        val second = requireNotNull(notices.current)
        notices.expire(first)
        assertSame(second, notices.current)
        notices.expire(second)
        assertNull(notices.current)
    }
}
