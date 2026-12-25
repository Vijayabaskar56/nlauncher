package com.vijayabaskar.nlauncher.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import com.vijayabaskar.nlauncher.notes.pad.PadState
import com.vijayabaskar.nlauncher.notes.pad.Turn
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled

/**
 * The pad at the size of a Home widget. It is the app's own pad: the open note is typed into where it lies, its
 * corner or a sideways drag turns the page, and a pull on the strip tears it off. What needs a screen (All notes,
 * a note's actions, a link) is left to [onOpenNotes], with the open note's id, or null while that note is blank.
 * [onWriting] is told when the caret goes into the note, with the way to take it out again, and null when it leaves.
 *
 * One pad shows a view model at a time: the model hands every edit to a single field.
 */
@Composable
fun NotesWidgetPad(viewModel: NotesViewModel, onOpenNotes: (id: String?) -> Unit, onWriting: (stop: (() -> Unit)?) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isStill by rememberUpdatedState(rememberAnimationsDisabled())
    val field = remember { NoteFieldState() }
    val pictures = remember(viewModel) { NotePictures(viewModel.images) }
    // The note that came up by the pad's own last move.
    var landed by remember { mutableStateOf<String?>(null) }
    val pad = remember(viewModel) {
        PadState(
            scope = scope,
            animates = { !isStill },
            has = { turn -> viewModel.hasPage(if (turn == Turn.Previous) -1 else 1) },
            turned = { by ->
                viewModel.turn(by)
                landed = viewModel.openNote?.id
            },
            torn = {
                haptic.performV2Haptic(V2HapticType.Drop)
                viewModel.openNote?.let { open -> viewModel.tearOff(setOf(open.id)) }
                landed = viewModel.openNote?.id
            },
        )
    }
    val open = viewModel.openNote
    fun openNotes() = onOpenNotes(viewModel.openNote?.note?.takeIf { note -> !note.isBlank }?.id)

    LaunchedEffect(viewModel) { viewModel.openLast() }
    // A note that came up from outside leaves nothing half turned, as on the app's own page.
    LaunchedEffect(open?.id) {
        if (open?.id != landed) {
            pad.reset()
            landed = null
        }
    }
    val currentOnWriting by rememberUpdatedState(onWriting)
    LaunchedEffect(field.isWriting) { currentOnWriting(if (field.isWriting) field::stopWriting else null) }
    DisposableEffect(Unit) { onDispose { currentOnWriting(null) } }
    // Back puts the pen down, with or without a keyboard on screen; the page then turns and shows its count again.
    BackHandler(enabled = field.isWriting, onBack = field::stopWriting)
    // Until the caret is in the note a long press is Home's, for the widget's menu, and selects no word.
    LaunchedEffect(field.scroller, field.isWriting) { field.scroller?.field?.isLongClickable = field.isWriting }
    // A link's sheet and the like have no room here.
    LaunchedEffect(viewModel.sheet, viewModel.dialog) {
        if (viewModel.sheet == null && viewModel.dialog == null) return@LaunchedEffect
        viewModel.sheet = null
        viewModel.dialog = null
        openNotes()
    }

    // The pages under the open one show as edges below it, and a torn page falls no further than the widget.
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds().padding(bottom = PadSizes.edge * PadSizes.EDGES)) {
        val look = rememberNoteLook(viewModel.textScale, constraints.maxWidth)
        val newNote = FootButton(V2Glyphs.Plus, stringResource(R.string.note_new)) {
            pad.finish()
            viewModel.startNote()
        }
        Box(Modifier.fillMaxSize()) { Pad(viewModel, open, pad, field, look, pictures, lead = newNote, onOpen = ::openNotes, pinches = false) }
    }
}
