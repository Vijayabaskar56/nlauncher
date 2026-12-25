package com.vijayabaskar.nlauncher.notes

import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.vijayabaskar.nlauncher.notes.pad.TextScales
import com.vijayabaskar.nlauncher.notes.text.EditorState
import com.vijayabaskar.nlauncher.notes.text.Fragment
import com.vijayabaskar.nlauncher.notes.text.LineKind
import com.vijayabaskar.nlauncher.notes.text.indented
import com.vijayabaskar.nlauncher.notes.text.moved
import com.vijayabaskar.nlauncher.notes.text.outdented
import com.vijayabaskar.nlauncher.notes.text.ticked
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic

/** The field on the page, for what stands around it. */
@Stable
internal class NoteFieldState {
    var scroller: NoteScroller? by mutableStateOf(null)

    /** How far the page is scrolled, in pixels. */
    var scrolled by mutableIntStateOf(0)

    /** Whether the caret is in the note, and with it the keyboard up. */
    var isWriting by mutableStateOf(false)

    /** Where the handle of the item with the caret is, while it shows. */
    var handle: LayoutCoordinates? = null

    /** How the field hears of a change before the screen is drawn again. */
    var onShown: ((String, EditorState) -> Unit)? = null

    fun write() {
        val field = scroller?.field ?: return
        field.requestFocus()
        ViewCompat.getWindowInsetsController(field)?.show(WindowInsetsCompat.Type.ime())
    }

    fun stopWriting() {
        val field = scroller?.field?.takeIf(NoteField::hasFocus) ?: return
        ViewCompat.getWindowInsetsController(field)?.hide(WindowInsetsCompat.Type.ime())
        field.clearFocus()
    }
}

/**
 * The words of the open note: the field, with what the field cannot be by itself laid over it. That is a node for
 * each checkbox in sight, so TalkBack can read and tick it, and the handle of the item the caret is in.
 */
@Composable
internal fun NoteWords(viewModel: NotesViewModel, open: OpenNote, look: NoteLook, pictures: NotePictures, state: NoteFieldState, modifier: Modifier = Modifier) {
    val hint = stringResource(R.string.note_placeholder)
    val larger = stringResource(R.string.size_larger)
    val smaller = stringResource(R.string.size_smaller)
    val haptic = LocalHapticFeedback.current
    val editing = remember(viewModel, haptic) {
        FieldEditing(viewModel) { done -> haptic.performV2Haptic(if (done) V2HapticType.ToggleOn else V2HapticType.ToggleOff) }
    }
    // Bumped whenever lines may have moved, for whoever stands beside one.
    var moves by remember { mutableIntStateOf(0) }

    Box(modifier.clipToBounds()) {
        AndroidView(
            factory = { context ->
                val field = NoteField(context, editing, pictures)
                field.onMoved = { moves++ }
                field.onFocused = { focused -> state.isWriting = focused }
                fun resize(by: Float) = viewModel.changeTextScale((viewModel.textScale + by).coerceIn(TextScales))
                ViewCompat.addAccessibilityAction(field, larger) { _, _ -> resize(SIZE_STEP); true }
                ViewCompat.addAccessibilityAction(field, smaller) { _, _ -> resize(-SIZE_STEP); true }
                NoteScroller(context, field).also { made ->
                    made.setOnScrollChangeListener { _, _, y, _, _ -> state.scrolled = y }
                    state.onShown = { id, editor ->
                        val isOther = !field.shows(id)
                        field.show(id, editor)
                        // At once, so that whoever asks for the keyboard after it gets to keep it.
                        if (isOther && viewModel.openNote?.isNew != true) state.stopWriting()
                    }
                    viewModel.onShown = state.onShown
                    state.scroller = made
                    state.scrolled = 0
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                view.field.setLook(look, hint)
                view.field.show(open.id, open.editor)
            },
            onRelease = { _ ->
                if (viewModel.onShown === state.onShown) viewModel.onShown = null
                state.scroller = null
                state.isWriting = false
            },
        )
        val scroller = state.scroller ?: return@Box
        val field = scroller.field
        val doc = open.editor.doc
        val currentDoc by rememberUpdatedState(doc)
        val tasks by remember(field) {
            derivedStateOf {
                moves
                val sight = state.scrolled..state.scrolled + scroller.height
                currentDoc.lines.indices.filter { line -> currentDoc.lines[line].kind is LineKind.Task }
                    .mapNotNull { line -> field.lineBox(line)?.takeIf { box -> box.bottom > sight.first && box.top < sight.last }?.let { line to it } }
            }
        }
        for ((line, box) in tasks) {
            val task = doc.lines.getOrNull(line) ?: continue
            val done = (task.kind as? LineKind.Task)?.done ?: continue
            CheckboxNode(task.text, done, box, onTick = { editing.tick(line) }, Modifier.offset { IntOffset(0, box.top - state.scrolled) })
        }

        val current = doc.lineAt(open.editor.start)
        if (state.isWriting && viewModel.find == null && open.editor.isCaret && doc.lines[current].isItem) {
            ItemHandle(
                doc = doc,
                line = current,
                look = look,
                boxOf = { line -> moves.let { field.lineBox(line) } },
                scrolled = { state.scrolled },
                scrollBy = { pixels -> scroller.scrollBy(0, pixels) },
                height = { scroller.height },
                onMove = { gap -> viewModel.change { it.moved(current, gap) } },
                onPlaced = { handle -> state.handle = handle },
            )
        }
    }

    LaunchedEffect(pictures, state.scroller) { snapshotFlow { pictures.ready }.collect { state.scroller?.field?.invalidate() } }
    LaunchedEffect(open.id, state.scroller) { if (open.isNew) state.write() }
    // Without the keyboard the note is only read again.
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val hasKeyboard by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    var hadKeyboard by remember { mutableStateOf(false) }
    LaunchedEffect(hasKeyboard) {
        if (hadKeyboard && !hasKeyboard) state.stopWriting()
        hadKeyboard = hasKeyboard
    }
    val find = viewModel.find
    val matches = viewModel.matches
    LaunchedEffect(state.scroller, matches, find?.current, look) { state.scroller?.field?.showMatches(matches, find?.current ?: 0) }
}

private const val SIZE_STEP = 0.1f

/** The field's words for the view model. */
private class FieldEditing(private val viewModel: NotesViewModel, private val onTicked: (Boolean) -> Unit) : NoteEditing {
    override fun type(from: Int, to: Int, inserted: String): EditorState = viewModel.type(from, to, inserted)
    override fun paste(from: Int, to: Int, fragment: Fragment) {
        viewModel.paste(from, to, fragment)
    }
    override fun select(start: Int, end: Int): EditorState = viewModel.select(start, end)
    override fun backspaceAtLineStart(): Boolean = viewModel.backspaceAtLineStart()
    override fun indent(deeper: Boolean) {
        viewModel.change { state -> if (deeper) state.indented() else state.outdented() }
    }
    override fun undo() = viewModel.undo()
    override fun redo() = viewModel.redo()
    override fun tick(line: Int) {
        val next = viewModel.change { state -> state.ticked(line) }
        onTicked((next.doc.lines.getOrNull(line)?.kind as? LineKind.Task)?.done == true)
    }
    override fun openLink(link: NotesSheet.Link) {
        viewModel.sheet = link
    }
    override fun tooLong() = viewModel.say(NotesNotice.TooLong)
}

/** How a note's own words look, wherever they show; the app's labels keep the theme's styles. */
@Composable
internal fun noteTextStyle(): TextStyle = LauncherTheme.typography.title.copy(fontFamily = LauncherFonts.reading)

@Composable
internal fun rememberNoteLook(scale: Float, pageWidth: Int): NoteLook {
    val colors = LauncherTheme.colors
    val style = noteTextStyle()
    val density = LocalDensity.current
    val fonts = LocalFontFamilyResolver.current
    val missing = stringResource(R.string.note_picture_missing)
    val picture = stringResource(R.string.note_picture_only)
    val base = remember(colors, density, style, pageWidth, missing, picture) {
        fun face(weight: FontWeight, family: FontFamily? = style.fontFamily) = fonts.resolve(family, weight).value as Typeface
        NoteLook(
            text = colors.text.toArgb(),
            quiet = colors.text2.toArgb(),
            faint = colors.text3.toArgb(),
            plate = colors.tile2.toArgb(),
            marked = colors.tile3.toArgb(),
            inverse = colors.inverse.toArgb(),
            onInverse = colors.onInverse.toArgb(),
            regular = face(FontWeight.Normal),
            medium = face(FontWeight.Medium),
            bold = face(FontWeight.Bold),
            mono = face(FontWeight.Normal, LauncherFonts.mono),
            size = with(density) { style.fontSize.toPx() },
            row = with(density) { style.fontSize.toPx() } * ROW,
            density = density.density,
            pageWidth = pageWidth,
            missingPicture = missing,
            picture = picture,
        )
    }
    return remember(base, scale) { base.copy(scale = scale) }
}

/** A row's height, in parts of the text size: 28 for 18. */
private const val ROW = 28f / 18f
