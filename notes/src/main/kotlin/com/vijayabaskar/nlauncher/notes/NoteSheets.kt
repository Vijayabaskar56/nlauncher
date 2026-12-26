package com.vijayabaskar.nlauncher.notes

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2ButtonRow
import com.vijayabaskar.nlauncher.ui.components.V2Dialog
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2RoundAction
import com.vijayabaskar.nlauncher.ui.components.V2RoundActions
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupPart
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetHeader
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.rememberV2DialogState
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import java.time.format.TextStyle
import java.util.Locale

/** What Actions does. The two moves are null where there is nowhere to go, or no caret says which item. */
internal class NoteActions(
    val onPin: () -> Unit,
    val onShare: () -> Unit,
    val onFind: () -> Unit,
    val onCopy: () -> Unit,
    val onDuplicate: () -> Unit,
    val onExport: () -> Unit,
    val onAddToHome: (() -> Unit)?,
    val onAddImage: () -> Unit,
    val onMoveUp: (() -> Unit)?,
    val onMoveDown: (() -> Unit)?,
    val onHide: (Boolean) -> Unit,
    val onTearOff: () -> Unit,
    val onDelete: () -> Unit,
)

/** What can be done with the open note. */
@Composable
internal fun ActionsSheet(note: Note, hidesContent: Boolean, actions: NoteActions, onDismiss: () -> Unit) {
    val state = rememberV2SheetState()
    V2BottomSheet(onDismiss = onDismiss, state = state) {
        V2SheetLayout(
            title = note.title.ifEmpty { stringResource(if (note.isBlank) R.string.note_new else R.string.note_picture_only) },
            subtitle = characters(note.doc.characterCount),
        ) {
            if (!note.isBlank) {
                V2RoundActions(
                    listOf(
                        V2RoundAction(stringResource(if (note.pinned) R.string.action_unpin else R.string.action_pin), if (note.pinned) NoteGlyphs.Unpin else NoteGlyphs.Pin) { state.closeThen(actions.onPin) },
                        V2RoundAction(stringResource(R.string.note_action_share), V2Glyphs.Share) { state.closeThen(actions.onShare) },
                        V2RoundAction(stringResource(R.string.action_find), V2Glyphs.Search) { state.closeThen(actions.onFind) },
                        V2RoundAction(stringResource(R.string.note_action_copy), V2Glyphs.Copy) { state.closeThen(actions.onCopy) },
                    ),
                )
            }
            ActionCard(
                ActionRow(R.string.action_duplicate, NoteGlyphs.Duplicate, actions.onDuplicate).takeIf { !note.isBlank },
                ActionRow(R.string.action_export, NoteGlyphs.Export, actions.onExport).takeIf { !note.isBlank },
                actions.onAddToHome?.let { add -> ActionRow(R.string.action_add_to_home, V2Glyphs.Home, add) }.takeIf { !note.isBlank },
                ActionRow(R.string.action_add_image, V2Glyphs.Gallery, actions.onAddImage),
                onRun = state::closeThen,
            )
            ActionCard(
                actions.onMoveUp?.let { move -> ActionRow(R.string.action_move_up, NoteGlyphs.Up, move) },
                actions.onMoveDown?.let { move -> ActionRow(R.string.action_move_down, NoteGlyphs.Down, move) },
                onRun = state::closeThen,
            )
            V2SettingsGroupCard {
                V2SettingsRow(
                    title = stringResource(R.string.note_action_hide),
                    leading = { V2Icon(NoteGlyphs.Hide, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                    trailing = V2SettingsTrailing.Switch,
                    checked = hidesContent,
                    onCheckedChange = actions.onHide,
                )
            }
            if (!note.isBlank) {
                ActionCard(
                    ActionRow(R.string.action_tear_off, NoteGlyphs.Pile, actions.onTearOff),
                    ActionRow(R.string.action_delete, V2Glyphs.Trash, actions.onDelete, isDestructive = true),
                    onRun = state::closeThen,
                )
            }
        }
    }
}

private class ActionRow(@StringRes val label: Int, val glyph: ImageVector, val onClick: () -> Unit, val isDestructive: Boolean = false)

@Composable
private fun ActionCard(vararg rows: ActionRow?, onRun: (() -> Unit) -> Unit) {
    val there = rows.filterNotNull()
    if (there.isEmpty()) return
    V2SettingsGroupCard {
        there.forEachIndexed { index, row ->
            if (index > 0) V2SettingsDivider()
            val color = if (row.isDestructive) LauncherTheme.colors.accent else LauncherTheme.colors.text
            V2SettingsRow(
                title = stringResource(row.label),
                titleColor = color,
                leading = { V2Icon(row.glyph, V2Spacing.pageGlyph, color) },
                trailing = V2SettingsTrailing.None,
                onClick = { onRun(row.onClick) },
            )
        }
    }
}

/** The notes that were torn off, to put back or delete. */
@Composable
internal fun TornOffSheet(notes: List<Note>, now: Long, onPutBack: (Note) -> Unit, onDelete: (Note) -> Unit, onDismiss: () -> Unit) {
    val state = rememberV2SheetState(opensPartway = notes.size > MANY)
    V2BottomSheet(onDismiss = onDismiss, state = state) {
        Pile(stringResource(R.string.torn_title), stringResource(R.string.torn_empty), notes, about = { note -> tornWords(ageOf(note.tornAt ?: now, now)) }, onPutBack) { note ->
            // The pill with Undo is under this sheet.
            V2IconButton(V2Glyphs.Trash, stringResource(R.string.pile_delete_note, nameOf(note)), onClick = { state.closeThen { onDelete(note) } }, tint = LauncherTheme.colors.text2)
        }
    }
}

/** Deleted notes, to put back or to delete for good. */
@Composable
internal fun RecentlyDeletedSheet(notes: List<Note>, now: Long, onPutBack: (Note) -> Unit, onDeleteAll: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberV2SheetState(opensPartway = notes.size > MANY)
    V2BottomSheet(onDismiss = onDismiss, state = state) {
        Pile(
            stringResource(R.string.trash_title), stringResource(R.string.trash_empty), notes,
            about = { note -> daysLeft(note.deletedAt ?: now, now).let { days -> pluralStringResource(R.plurals.trash_days_left, days, days) } },
            onPutBack,
            last = {
                V2SettingsGroupCard(Modifier.padding(top = V2Spacing.cardGap)) {
                    V2SettingsRow(
                        title = stringResource(R.string.trash_delete_all),
                        titleColor = LauncherTheme.colors.accent,
                        leading = { V2Icon(V2Glyphs.Trash, V2Spacing.pageGlyph, LauncherTheme.colors.accent) },
                        trailing = V2SettingsTrailing.None,
                        onClick = onDeleteAll,
                    )
                }
            },
        )
    }
}

@Composable
private fun nameOf(note: Note): String = note.title.ifEmpty { stringResource(R.string.note_picture_only) }

/** With more rows than this a sheet opens part of the way. */
private const val MANY = 6

@Composable
private fun Pile(
    title: String,
    empty: String,
    notes: List<Note>,
    about: @Composable (Note) -> String,
    onPutBack: (Note) -> Unit,
    last: (@Composable LazyItemScope.() -> Unit)? = null,
    action: @Composable (Note) -> Unit = {},
) {
    val list = rememberLazyListState()
    V2SheetLayout(title = title, scroll = list) {
        LazyColumn(state = list, contentPadding = PaddingValues(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, bottom = V2Spacing.pageMargin)) {
            if (notes.isEmpty()) item(key = "empty") { Box(Modifier.padding(vertical = 40.dp)) { V2Message(empty) } }
            itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
                V2SettingsGroupPart(isFirst = index == 0, isLast = index == notes.lastIndex) {
                    val name = nameOf(note)
                    val putBack = stringResource(R.string.pile_put_back_note, name)
                    V2SettingsRow(
                        title = name,
                        subtitle = about(note),
                        trailing = V2SettingsTrailing.None,
                        action = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                V2ActionButton(stringResource(R.string.pile_put_back), onClick = { onPutBack(note) }, modifier = Modifier.semantics { contentDescription = putBack }, style = V2ActionStyle.Secondary)
                                action(note)
                            }
                        },
                    )
                }
            }
            if (last != null && notes.isNotEmpty()) item(key = "last", content = last)
        }
    }
}

private class AgeWords(@StringRes val today: Int, @StringRes val yesterday: Int, @StringRes val weekday: Int, @PluralsRes val weeks: Int, @PluralsRes val months: Int, @PluralsRes val years: Int)

private val OpenedAges = AgeWords(R.string.opened_today, R.string.opened_yesterday, R.string.opened_weekday, R.plurals.opened_weeks, R.plurals.opened_months, R.plurals.opened_years)
private val TornAges = AgeWords(R.string.torn_today, R.string.torn_yesterday, R.string.torn_weekday, R.plurals.torn_weeks, R.plurals.torn_months, R.plurals.torn_years)

@Composable
internal fun openedWords(age: Age): String = spoken(age, OpenedAges)

@Composable
private fun tornWords(age: Age): String = spoken(age, TornAges)

@Composable
private fun spoken(age: Age, words: AgeWords): String = when (age.unit) {
    AgeUnit.Today -> stringResource(words.today)
    AgeUnit.Yesterday -> stringResource(words.yesterday)
    AgeUnit.Weekday -> stringResource(words.weekday, age.day.getDisplayName(TextStyle.FULL, Locale.getDefault()))
    AgeUnit.Weeks -> pluralStringResource(words.weeks, age.count, age.count)
    AgeUnit.Months -> pluralStringResource(words.months, age.count, age.count)
    AgeUnit.Years -> pluralStringResource(words.years, age.count, age.count)
}

@Composable
internal fun characters(count: Int): String = pluralStringResource(R.plurals.note_characters, count, count)

/** A few ways to do one thing, each on its own row. */
@Composable
internal fun ChoiceSheet(title: String, choices: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    val state = rememberV2SheetState()
    V2BottomSheet(onDismiss = onDismiss, state = state) {
        V2SheetLayout(title = title) {
            V2SettingsGroupCard {
                choices.forEachIndexed { index, (label, onPick) ->
                    if (index > 0) V2SettingsDivider()
                    V2SettingsRow(title = label, trailing = V2SettingsTrailing.None, onClick = { state.closeThen(onPick) })
                }
            }
        }
    }
}

/** A link that was tapped: the words it is on, and where it leads. */
@Composable
internal fun LinkSheet(words: String, address: String, onEdit: () -> Unit, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberV2SheetState()
    V2BottomSheet(onDismiss = onDismiss, state = state) {
        V2SheetLayout(title = words, subtitle = address.removePrefix("https://").removePrefix("http://").removePrefix("mailto:").removePrefix("tel:")) {
            V2ButtonRow {
                V2ActionButton(stringResource(R.string.link_edit), onClick = { state.closeThen(onEdit) }, style = V2ActionStyle.Secondary)
                V2ActionButton(stringResource(R.string.link_follow), onClick = { state.closeThen(onOpen) })
            }
        }
    }
}

/** Asks before something that takes notes away. */
@Composable
internal fun ConfirmDelete(title: String, about: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberV2DialogState()
    V2Dialog(onDismiss = onDismiss, state = state) {
        Column {
            V2SheetHeader(title = title, subtitle = about, horizontalPadding = 0.dp)
            V2ButtonRow {
                V2ActionButton(stringResource(R.string.dialog_cancel), onClick = state::requestClose, style = V2ActionStyle.Secondary)
                V2ActionButton(confirm, onClick = { state.closeThen(onConfirm) }, destructive = true)
            }
        }
    }
}

/** Where a link leads. [address] is null when there is none yet. */
@Composable
internal fun LinkDialog(address: String?, onSave: (String) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberV2DialogState()
    var typed by rememberSaveable { mutableStateOf(address.orEmpty()) }
    V2Dialog(onDismiss = onDismiss, state = state) {
        Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin)) {
            V2SheetHeader(title = stringResource(R.string.link_title), horizontalPadding = 0.dp)
            V2TextField(
                value = typed,
                onValueChange = { typed = it },
                placeholder = stringResource(R.string.link_address),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            )
            V2ButtonRow {
                if (address == null) {
                    V2ActionButton(stringResource(R.string.dialog_cancel), onClick = state::requestClose, style = V2ActionStyle.Secondary)
                } else {
                    V2ActionButton(stringResource(R.string.link_remove), onClick = { state.closeThen(onRemove) }, style = V2ActionStyle.Secondary)
                }
                V2ActionButton(stringResource(R.string.link_save), onClick = { state.closeThen { onSave(typed) } }, enabled = typed.isNotBlank())
            }
        }
    }
}
