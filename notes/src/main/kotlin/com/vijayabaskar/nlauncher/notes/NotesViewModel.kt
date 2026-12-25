package com.vijayabaskar.nlauncher.notes

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vijayabaskar.nlauncher.notes.pad.PadOrder
import com.vijayabaskar.nlauncher.notes.pad.Picked
import com.vijayabaskar.nlauncher.notes.pad.inPadOrder
import com.vijayabaskar.nlauncher.notes.pad.pageAfterTaking
import com.vijayabaskar.nlauncher.notes.text.EditHistory
import com.vijayabaskar.nlauncher.notes.text.EditorState
import com.vijayabaskar.nlauncher.notes.text.Fragment
import com.vijayabaskar.nlauncher.notes.text.NoteDoc
import com.vijayabaskar.nlauncher.notes.text.findMatches
import com.vijayabaskar.nlauncher.notes.text.firstMatchFrom
import com.vijayabaskar.nlauncher.notes.text.onOneLine
import com.vijayabaskar.nlauncher.notes.text.pasted
import com.vijayabaskar.nlauncher.notes.text.select
import com.vijayabaskar.nlauncher.notes.text.shortcut
import com.vijayabaskar.nlauncher.notes.text.toMarkdown
import com.vijayabaskar.nlauncher.notes.text.typed
import com.vijayabaskar.nlauncher.notes.text.withImage
import com.vijayabaskar.nlauncher.notes.text.withoutLineMark
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The note on top of the pad. [isNew] brings the keyboard up, and [isCaretPlaced] is whether someone put the
 * caret where it is. [openedBefore] is when it was last opened, for a page that was only turned to.
 */
data class OpenNote(
    val note: Note,
    val editor: EditorState,
    val history: EditHistory = EditHistory(),
    val isNew: Boolean = false,
    val isCaretPlaced: Boolean = false,
    val openedBefore: Long? = null,
) {
    val id: String get() = note.id
}

/** What the pill says. */
sealed interface NotesNotice {
    /** Notes that were torn off or deleted, as they were, so that Undo puts everything back. */
    data class Taken(val notes: List<Note>, val torn: Boolean, val order: PadOrder, val open: String?, val wereAll: Boolean) : NotesNotice

    data class TextSize(val percent: Int) : NotesNotice

    data class Exported(val worked: Boolean) : NotesNotice

    data object Missing : NotesNotice

    data object PutBack : NotesNotice

    data object Duplicated : NotesNotice

    data object PictureFailed : NotesNotice

    data object Copied : NotesNotice

    data object TooLong : NotesNotice
}

enum class NotesPage { Pad, All }

/** What is open over the page. */
sealed interface NotesSheet {
    data object Actions : NotesSheet

    data object CopyAs : NotesSheet

    data object Export : NotesSheet

    data object TornOff : NotesSheet

    data object Trash : NotesSheet

    /** A link that was tapped, which starts at [at] in the note. */
    data class Link(val words: String, val address: String, val at: Int) : NotesSheet
}

/** What asks something over the page. */
sealed interface NotesDialog {
    data object EditLink : NotesDialog

    data object DeletePicked : NotesDialog

    data class DeleteForGood(val notes: List<Note>) : NotesDialog
}

/** Find in note: what is looked for, and which match is the current one. */
data class FindState(val query: String = "", val current: Int = 0)

class NotesViewModel(
    private val store: NoteStore,
    val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    /** Every note, with what was done here already done. Null until the file has been read. */
    private var all: List<Note>? by mutableStateOf(null)

    /** Null until the file has been read. */
    val settings: StateFlow<NotesSettings?> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** In parts of the usual size. */
    var textScale by mutableFloatStateOf(1f)
        private set

    /** Whether the strip still says how a page comes off: until the first one did. */
    var teachesTearing by mutableStateOf(false)
        private set
    val saveFailed: StateFlow<Boolean> = store.saveFailed
    val images: NoteImages get() = store.images

    var page by mutableStateOf(NotesPage.Pad)
        private set

    /** Null only until the first note is read. */
    var openNote: OpenNote? by mutableStateOf(null)
        private set

    /**
     * The field that shows the open note. It is told of each change at once: a key typed before the screen is drawn
     * again must find the text it was typed into.
     */
    var onShown: ((String, EditorState) -> Unit)? = null
    private var order by mutableStateOf(PadOrder())
    var notice: NotesNotice? by mutableStateOf(null)
        private set
    var sheet: NotesSheet? by mutableStateOf(null)
    var dialog: NotesDialog? by mutableStateOf(null)
    var isFormatting by mutableStateOf(false)
    var find: FindState? by mutableStateOf(null)
        private set

    /** What All notes is searched for. */
    var query by mutableStateOf("")

    /** The notes ticked in All notes. Null while none are being picked. */
    var picked: Picked? by mutableStateOf(null)
        private set

    /** The pad, from the top page down. It holds the open note even while that is blank. */
    val pages: List<Note> by derivedStateOf { order.pages(all.orEmpty().filter(Note::isOnPad), openNote?.note) }

    /** The open note's place in [pages]. */
    val index: Int get() = pages.indexOfFirst { note -> note.id == openNote?.id }

    /** Whether the open page may be torn off. */
    val canTear: Boolean get() = find == null && openNote?.note?.isBlank == false

    /** The pad's notes that say something. */
    val written: List<Note> by derivedStateOf { pages.filterNot(Note::isBlank) }

    /** What All notes shows. */
    val cards: List<Note> by derivedStateOf { if (query.isBlank()) written else written.filter { note -> matchesWords(note.doc.text, query) } }
    val torn: List<Note> by derivedStateOf {
        all.orEmpty().filter { note -> note.tornAt != null && note.deletedAt == null }.sortedByDescending(Note::tornAt)
    }
    val trash: List<Note> by derivedStateOf { all.orEmpty().filter { note -> note.deletedAt != null }.sortedByDescending(Note::deletedAt) }
    val matches: List<IntRange> by derivedStateOf { find?.let { find -> findMatches(openNote?.editor?.doc?.text.orEmpty(), find.query) }.orEmpty() }

    private val read = CompletableDeferred<Unit>()

    /** The caret and the history of the notes shown lately, for when their page comes back. */
    private val left = LinkedHashMap<String, OpenNote>()

    /** The note being looked up to show. Whatever is asked for later wins. */
    private var opening: Job? = null

    init {
        viewModelScope.launch {
            store.all.collect {
                val before = all.orEmpty()
                all = store.latest
                if (read.isCompleted) return@collect follow(before, all.orEmpty())
                sort()
                openNote?.let { open -> order = order.withFirst(open.id) }
                read.complete(Unit)
            }
        }
        viewModelScope.launch {
            settings.filterNotNull().collect { settings ->
                textScale = settings.textScale
                teachesTearing = !settings.hasTorn
            }
        }
    }

    private fun edit(edits: Map<String, Note?>) {
        all = all.orEmpty().withEdits(edits)
        store.saveAll(edits)
    }

    /**
     * Takes in what someone else did to the store: the Home widget and the Notes screen each have a view model.
     * What is done here is in [all] before it is stored, so [before] and [now] differ only by what they did.
     */
    private fun follow(before: List<Note>, now: List<Note>) {
        val open = openNote ?: return
        val theirs = now.find { note -> note.id == open.id }
        val opened = now.filter(Note::isOnPad).maxByOrNull(Note::openedAt)
        val lastOpened = before.maxOfOrNull(Note::openedAt) ?: Long.MIN_VALUE
        when {
            theirs == before.find { note -> note.id == open.id } -> Unit
            // Torn off or deleted there: the page under it comes up, as when it is taken here.
            theirs == null || !theirs.isOnPad -> return pageAfterTaking(pages, setOf(open.id), open.id)?.let { next -> show(next, byTurning = true) } ?: begin()
            // Their words win. The caret and the history were for other text.
            theirs.text != open.note.text -> hold(OpenNote(theirs, EditorState(theirs.doc)))
            else -> openNote = open.copy(note = theirs)
        }
        // The note they opened since is the one to go on with.
        if (opened != null && opened.id != open.id && opened.openedAt > lastOpened) {
            order = order.withFirst(opened.id)
            show(opened)
        }
    }

    private fun save(notes: List<Note>) = edit(notes.associateBy(Note::id))

    private fun save(note: Note) = save(listOf(note))

    /** Writes again what could not be written. */
    fun retrySave() {
        if (saveFailed.value) store.retry()
    }

    /** Puts the pages in order. While pages are turned the order stays as it is. */
    private fun sort() {
        order = PadOrder(inPadOrder(all.orEmpty().filter(Note::isOnPad)).map(Note::id))
    }

    /** Once the notes are read. */
    private fun whenRead(then: () -> Unit) {
        opening?.cancel()
        opening = viewModelScope.launch {
            read.await()
            then()
        }
    }

    /** Shows the note that was open last, or an empty one. */
    fun openLast() = whenRead(::showLast)

    private fun showLast() {
        if (openNote == null) pages.maxByOrNull(Note::openedAt)?.let(::show) ?: begin()
    }

    fun startNote(text: String = "") {
        notice = null
        begin(text, isNew = true)
        page = NotesPage.Pad
    }

    private fun begin(text: String = "", isNew: Boolean = false, id: String = UUID.randomUUID().toString()) {
        val note = Note(id, text, now())
        // Nothing is stored until there is something to store.
        if (!note.isBlank) save(note)
        order = order.withFirst(note.id)
        show(note, isNew)
    }

    /**
     * Opens a stored note; one that was torn off comes back on the pad. When it is gone the pill says so, unless
     * [quiet], and the last note shows. [thenAll] goes on to All notes.
     */
    fun open(id: String, quiet: Boolean = false, thenAll: Boolean = false) = whenRead {
        val note = all.orEmpty().find { note -> note.id == id && note.deletedAt == null }
        when {
            note == null -> showLast()
            note.isOnPad -> show(note)
            else -> {
                save(note.onPad())
                show(note.onPad())
                sort()
            }
        }
        page = NotesPage.Pad
        notice = if (note == null) NotesNotice.Missing.takeIf { !quiet } else NotesNotice.PutBack.takeIf { !note.isOnPad }
        if (thenAll) showAll()
    }

    /** [byTurning] is a page that only comes past: it counts as opened once it is written in, or left for All notes. */
    private fun show(note: Note, isNew: Boolean = false, byTurning: Boolean = false) {
        opening?.cancel()
        find = null
        sheet = null
        dialog = null
        val leaving = openNote
        if (note.id == leaving?.id) return
        if (leaving != null) {
            left.remove(leaving.id)
            left[leaving.id] = leaving.copy(isNew = false, openedBefore = null)
            if (left.size > MAX_LEFT) left.remove(left.keys.first())
            val stored = all?.find { note -> note.id == leaving.id }
            if (leaving.openedBefore != null && stored != null) save(stored.copy(openedAt = leaving.openedBefore))
        }
        val opened = note.copy(openedAt = now())
        if (!note.isBlank) save(opened)
        val before = left[note.id]?.takeIf { before -> before.note.text == note.text }
        val next = before?.copy(note = opened)
            ?: OpenNote(opened, EditorState(note.doc).let { state -> if (isNew) state.select(note.doc.text.length, note.doc.text.length) else state }, isNew = isNew)
        hold(if (byTurning) next.copy(openedBefore = note.openedAt) else next)
    }

    private fun hold(next: OpenNote) {
        openNote = next
        onShown?.invoke(next.id, next.editor)
    }

    /** Turns [by] pages on, or back. */
    fun turn(by: Int) {
        val note = pages.getOrNull(index + by) ?: return
        notice = null
        show(note, byTurning = true)
    }

    /** Whether there is a page [by] pages on, or back. */
    fun hasPage(by: Int): Boolean = pages.getOrNull(index + by) != null

    /** All notes, the last opened first unless [sorts] is off: then every card is where it was. */
    fun showAll(sorts: Boolean = true) {
        notice = null
        query = ""
        find = null
        isFormatting = false
        picked = null
        openNote = openNote?.copy(openedBefore = null)
        if (sorts) sort()
        page = NotesPage.All
    }

    /** Opens a card of All notes. */
    fun showPage(id: String) {
        val note = pages.find { note -> note.id == id } ?: return
        notice = null
        show(note)
        page = NotesPage.Pad
    }

    /** The keyboard replaced [from] to [to] with [inserted]. Returns what the editor holds now. */
    fun type(from: Int, to: Int, inserted: String): EditorState = edit { open ->
        val before = open.editor.select(from, to).copy(typing = open.editor.typing)
        val typed = before.typed(from, to, inserted)
        if (typed.doc == before.doc) return@edit open.copy(editor = typed)
        val step = if ('\n' in inserted) open.history.edited(open.editor) else open.history.typed(open.editor, typed, now())
        // Undo right after a shortcut brings the typed signs back.
        val turned = if (inserted.isEmpty()) null else typed.shortcut()
        if (turned == null) open.copy(editor = typed, history = step) else open.copy(editor = turned, history = step.edited(typed))
    }

    fun paste(from: Int, to: Int, fragment: Fragment): EditorState = change { it.pasted(from, to, fragment) }

    /** Backspace before a line's first letter. False when the line has no mark to take. */
    fun backspaceAtLineStart(): Boolean {
        val plain = openNote?.editor?.withoutLineMark() ?: return false
        change { plain }
        return true
    }

    /** Moving the caret is not an edit. */
    fun select(start: Int, end: Int): EditorState = edit { open -> open.copy(editor = open.editor.select(start, end), isCaretPlaced = true) }

    /** An edit from a button: a step of its own in the history. */
    fun change(change: (EditorState) -> EditorState): EditorState = edit { open ->
        val next = change(open.editor)
        open.copy(editor = next, history = if (next.doc == open.editor.doc) open.history else open.history.edited(open.editor))
    }

    fun undo() = step(EditHistory::undo)

    fun redo() = step(EditHistory::redo)

    private fun step(move: (EditHistory, EditorState) -> Pair<EditorState, EditHistory>?) {
        edit { open -> move(open.history, open.editor)?.let { (editor, history) -> open.copy(editor = editor, history = history) } ?: open }
    }

    private fun edit(change: (OpenNote) -> OpenNote): EditorState {
        val open = openNote ?: return EditorState(NoteDoc.Empty)
        var next = change(open)
        if (next.editor.doc != open.editor.doc) {
            next = next.copy(note = open.note.copy(text = next.editor.doc.toMarkdown(), editedAt = now()), openedBefore = null)
            save(next.note)
        }
        hold(next)
        return next.editor
    }

    /**
     * Copies the picture at [uri] into the app and puts it in note [id]: where the caret is, or at the end when
     * another note shows by then. A blank note is not stored, so after the app was closed behind the picker
     * nobody knows it, and the picture starts it anew.
     */
    fun addImage(id: String, resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { store.images.add(resolver, uri) }
            if (path == null) {
                notice = NotesNotice.PictureFailed
                return@launch
            }
            read.await()
            opening?.join()
            val note = all.orEmpty().find { note -> note.id == id }
            when {
                openNote?.id == id -> change { it.withImage(path) }
                note == null -> begin("![]($path)", id = id)
                else -> {
                    val end = note.doc.text.length
                    save(note.copy(text = EditorState(note.doc).select(end, end).withImage(path).doc.toMarkdown(), editedAt = now()))
                }
            }
        }
    }

    /** Writes note [id] to the file at [uri], as [write] puts it. */
    fun export(id: String, resolver: ContentResolver, uri: Uri, write: (Note) -> String) {
        viewModelScope.launch {
            read.await()
            val note = all.orEmpty().find { note -> note.id == id }
            val worked = note != null && withContext(Dispatchers.IO) {
                try {
                    resolver.openOutputStream(uri, "wt")?.use { output -> output.write(write(note).encodeToByteArray()) } != null
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            }
            notice = NotesNotice.Exported(worked)
        }
    }

    fun duplicate() {
        val open = openNote ?: return
        val time = now()
        val copy = open.note.copy(id = UUID.randomUUID().toString(), editedAt = time, openedAt = time, pinned = false)
        save(copy)
        order = PadOrder(pages.map(Note::id)).withAfter(copy.id, before = open.id)
        show(copy)
        notice = NotesNotice.Duplicated
    }

    /** Pins these notes, or takes the pins off when every one has one. */
    fun togglePins(ids: Set<String>) {
        val pinned = !Picked(ids).unpins(pages)
        val changed = pages.filter { note -> note.id in ids }.map { note -> note.copy(pinned = pinned) }
        openNote?.let { open -> changed.find { note -> note.id == open.id }?.let { note -> openNote = open.copy(note = note) } }
        save(changed)
        order = PadOrder(pages.map(Note::id)).regrouped(pages)
        picked = null
    }

    /** Off the pad, but kept until it is put back or deleted. */
    fun tearOff(ids: Set<String>) {
        if (settings.value?.hasTorn == false) changeSettings { it.copy(hasTorn = true) }
        take(pages.filter { note -> note.id in ids }, torn = true)
    }

    fun delete(id: String) = delete(setOf(id))

    /** Into Recently deleted, from the pad or from Torn off. */
    fun delete(ids: Set<String>) = take((pages + torn).filter { note -> note.id in ids }, torn = false)

    /** Takes notes away. When the open one goes, the page under it shows. */
    private fun take(notes: List<Note>, torn: Boolean) {
        val taken = notes.filterNot(Note::isBlank)
        if (taken.isEmpty()) return
        val gone = taken.mapTo(mutableSetOf(), Note::id)
        val open = openNote?.id?.takeIf(gone::contains)
        val undo = NotesNotice.Taken(taken, torn, PadOrder(pages.map(Note::id)), open, wereAll = gone.containsAll(written.map(Note::id)))
        val next = pageAfterTaking(pages, gone, openNote?.id)
        val time = now()
        save(taken.map { note -> if (torn) note.copy(tornAt = time) else note.copy(deletedAt = time) })
        if (open != null) if (next == null) begin() else show(next, byTurning = true)
        picked = null
        notice = undo
    }

    fun undoTaking() {
        val taken = notice as? NotesNotice.Taken ?: return
        notice = null
        save(taken.notes)
        order = taken.order
        taken.notes.find { note -> note.id == taken.open }?.let { note -> show(note, byTurning = true) }
    }

    fun putBack(note: Note) {
        save(note.onPad())
        sort()
    }

    fun deleteForGood(notes: List<Note>) = edit(notes.associate { note -> note.id to null })

    fun startPicking(id: String? = null) {
        notice = null
        picked = Picked(setOfNotNull(id))
    }

    fun togglePicked(id: String) {
        picked = picked?.toggled(id)
    }

    /** Picks everything All notes shows, or nothing when it all is. */
    fun togglePickedAll() {
        picked = picked?.toggledAll(cards)
    }

    fun endPicking() {
        picked = null
    }

    fun deletePicked() {
        val ids = picked?.ids ?: return
        if (Picked(ids).asksBeforeDelete(written)) dialog = NotesDialog.DeletePicked else delete(ids)
    }

    fun say(said: NotesNotice) {
        notice = said
    }

    fun dismissNotice() {
        notice = null
    }

    fun startFind() {
        find = FindState()
        isFormatting = false
    }

    fun find(typed: String) {
        val query = typed.onOneLine()
        find = FindState(query)
        find = FindState(query, firstMatchFrom(matches, openNote?.editor?.start ?: 0))
    }

    /** To the next match, or the previous one, going round at the ends. */
    fun findNext(step: Int) {
        val count = matches.size
        if (count > 0) find = find?.let { find -> find.copy(current = (find.current + step).mod(count)) }
    }

    fun endFind() {
        // The caret goes to where the reader got to.
        matches.getOrNull(find?.current ?: 0)?.let { match -> select(match.last + 1, match.last + 1) }
        find = null
    }

    private fun changeSettings(change: (NotesSettings) -> NotesSettings) = store.save(change(settings.value ?: NotesSettings()))

    fun setHideContent(hide: Boolean) = changeSettings { it.copy(hideContent = hide) }

    /** Someone has read that the notes file could not be. */
    fun dismissUnreadable() = changeSettings { it.copy(wasUnreadable = false) }

    fun changeTextScale(scale: Float) {
        textScale = scale
        changeSettings { it.copy(textScale = scale) }
        notice = NotesNotice.TextSize((scale * 100).roundToInt())
    }

    private companion object {
        const val MAX_LEFT = 8
    }
}
