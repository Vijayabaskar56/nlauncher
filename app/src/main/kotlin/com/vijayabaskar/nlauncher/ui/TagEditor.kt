package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2SheetHeader
import com.vijayabaskar.nlauncher.ui.components.V2TextField

/**
 * One edit of a result's tags, from its [savedTags] to what Save keeps. The sheet holds it, not the
 * editor, so Back out of the editor and in again finds the edit as it was. Every tag follows
 * [cleanTags].
 */
@Stable
internal class TagEditorState(savedTags: List<String>, draft: String = "") {
    var tags: List<String> by mutableStateOf(cleanTags(savedTags))
        private set

    /** The tag still being typed. */
    var draft: String by mutableStateOf(draft)
        private set

    /** What Save keeps: the tags and whatever is still in the field. */
    val tagsToSave: List<String> get() = addTypedTags(tags, draft, commitAll = true).tags

    fun type(text: String) = take(addTypedTags(tags, text, commitAll = false))

    fun commitDraft() = take(addTypedTags(tags, draft, commitAll = true))

    fun remove(tag: String) {
        tags = tags - tag
    }

    fun reset(savedTags: List<String>) = take(TagInput(cleanTags(savedTags), remainder = ""))

    private fun take(input: TagInput) {
        tags = input.tags
        draft = input.remainder
    }

    companion object {
        /** The draft and then the tags, as an `ArrayList`, which a saved state bundle always accepts. */
        val Saver: Saver<TagEditorState, ArrayList<String>> = Saver(
            save = { state -> ArrayList(listOf(state.draft) + state.tags) },
            restore = { saved -> TagEditorState(savedTags = saved.drop(1), draft = saved.first()) },
        )
    }
}

/**
 * Edits one result's tags: the current ones as removable chips and a field that adds more. A comma or
 * the keyboard's Done ends a tag; Save also keeps whatever is still in the field, so typing one tag
 * and tapping Save never loses it. Takes plain inputs, so previews can draw it.
 */
@Composable
internal fun TagEditorContent(
    itemLabel: String,
    state: TagEditorState,
    onSave: (List<String>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    focusFieldOnOpen: Boolean = true,
) {
    val focusRequester = remember { FocusRequester() }
    if (focusFieldOnOpen) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = V2Spacing.sheetPadding),
    ) {
        V2SheetHeader(title = stringResource(R.string.tags_title, itemLabel), subtitle = stringResource(R.string.tags_description))
        Column(modifier = Modifier.padding(horizontal = V2Spacing.sheetPadding)) {
            TagChipFlow(tags = state.tags, onRemove = state::remove)
            Spacer(modifier = Modifier.height(V2Spacing.stackGap))
            TagField(state = state, modifier = Modifier.fillMaxWidth().focusRequester(focusRequester))
            Spacer(modifier = Modifier.height(V2Spacing.dialogSpacing))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap, Alignment.End),
            ) {
                V2ActionButton(label = stringResource(R.string.tags_cancel), onClick = onCancel, style = V2ActionStyle.Secondary)
                V2ActionButton(label = stringResource(R.string.tags_save), onClick = { onSave(state.tagsToSave) })
            }
        }
    }
}

@Composable
private fun TagField(state: TagEditorState, modifier: Modifier = Modifier) {
    val addButton: @Composable () -> Unit = {
        V2IconButton(glyph = V2Glyphs.Plus, label = stringResource(R.string.tags_add), onClick = state::commitDraft)
    }
    V2TextField(
        value = state.draft,
        onValueChange = state::type,
        modifier = modifier,
        placeholder = stringResource(R.string.tags_field_placeholder),
        spokenLabel = stringResource(R.string.tags_field_label),
        onTile = true,
        // Done adds the tag and keeps the keyboard up, so several can be typed in a row.
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { state.commitDraft() }),
        trailing = addButton.takeIf { state.draft.isNotBlank() },
    )
}
