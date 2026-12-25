package com.vijayabaskar.nlauncher.notes

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.vijayabaskar.nlauncher.notes.pad.TextScales
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** [hideContent] keeps the app out of screenshots and Recents. [textScale] is in parts of the usual size. [hasTorn] ends the hint on the tear strip. [wasUnreadable] is that the notes were in a file that could not be read, until someone has read that. */
@Serializable
data class NotesSettings(val hideContent: Boolean = false, val textScale: Float = 1f, val hasTorn: Boolean = false, val wasUnreadable: Boolean = false)

/** [format] 0 is from before notes were Markdown, and 1 kept the text size as a step. Reading such a file brings it up to date. */
@Serializable
internal data class NotesFile(val format: Int = 0, val notes: List<Note> = emptyList(), val settings: NotesSettings = NotesSettings()) {
    companion object {
        const val MARKDOWN_FORMAT = 1
        const val FORMAT = 2
        val Empty = NotesFile(FORMAT)
    }
}

/** What format 1 kept beside the notes. */
@Serializable
private data class SteppedFile(val settings: Stepped = Stepped()) {
    @Serializable
    data class Stepped(val textStep: Int = 0)

    /** The size of that step, or the nearest one a pinch reaches now. */
    val textScale: Float get() = Steps[(settings.textStep + Steps.indexOf(1f)).coerceIn(Steps.indices)].coerceIn(TextScales)

    companion object {
        private val Steps = listOf(0.8f, 0.9f, 1f, 1.15f, 1.3f, 1.5f, 1.75f)
    }
}

/**
 * Every note, in one JSON file on this device. An edit shows in [notes] at once and is written behind
 * it; edits made during a write go together in the next one, so fast typing never queues up.
 *
 * Get the process-wide instance with [getInstance]: DataStore refuses a second one on the same file.
 * Nothing here logs: a note's text is private, and a parser's error quotes it.
 */
class NoteStore internal constructor(
    scope: CoroutineScope,
    val images: NoteImages,
    now: () -> Long = System::currentTimeMillis,
    internal val file: () -> File,
) {
    private val dataStore: DataStore<NotesFile> = DataStoreFactory.create(
        serializer = NotesSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler {
            // The first name that is free: an earlier copy is never written over.
            val names = generateSequence(1) { it + 1 }.map { copy -> file().path + UNREADABLE + if (copy == 1) "" else "-$copy" }
            file().copyTo(names.map(::File).first { copy -> !copy.exists() })
            // Kept in the new file: whoever reads this one may be the launcher's search, with nobody to tell.
            NotesFile.Empty.copy(settings = NotesSettings(wasUnreadable = true))
        },
        scope = scope,
        produceFile = file,
    )

    /**
     * What is on disk, null until it is read, and the edits that are not there yet: notes by id, where null is one
     * gone for good. In one value, so that nobody sees an edit gone from one and not yet in the other. Edits stay
     * here when a write fails.
     */
    private data class Contents(val disk: NotesFile? = null, val notes: Map<String, Note?> = emptyMap(), val settings: NotesSettings? = null) {
        fun over(file: NotesFile) = file.copy(notes = file.notes.withEdits(notes), settings = settings ?: file.settings)
    }

    private val contents = MutableStateFlow(Contents())
    private val writeRequests = Channel<Unit>(Channel.CONFLATED)
    private val mutableSaveFailed = MutableStateFlow(false)

    /** True while the last write failed, such as on a full disk. The next edit tries again, and so does [retry]. */
    val saveFailed: StateFlow<Boolean> = mutableSaveFailed.asStateFlow()

    private val stored: Flow<NotesFile> = contents.mapNotNull { now -> now.disk?.let(now::over) }.distinctUntilChanged()

    /** Every note, wherever it is, newest edit first. */
    val all: Flow<List<Note>> = stored.map { file -> file.notes }.distinctUntilChanged()

    /** The pad's notes, newest edit first: what search may find. */
    val notes: Flow<List<Note>> = all.map { notes -> notes.filter(Note::isOnPad) }.distinctUntilChanged()

    val settings: Flow<NotesSettings> = stored.map { file -> file.settings }.distinctUntilChanged()

    init {
        scope.launch {
            readAndTidy(now())
            for (request in writeRequests) write()
        }
    }

    /** Stores [note] as it is now. A blank one is removed. */
    fun save(note: Note) = saveAll(listOf(note))

    fun saveAll(notes: List<Note>) = saveAll(notes.associateBy(Note::id))

    /**
     * Stores each note's new state, by id. One that is null goes for good; its pictures stay until the next start,
     * since an Undo may still bring one back.
     */
    fun saveAll(notes: Map<String, Note?>) = edit { edits -> edits.copy(notes = edits.notes + notes) }

    /** [all] at this moment. A collector may still be about to hear of the latest edit. */
    val latest: List<Note> get() = contents.value.let { now -> now.over(now.disk ?: NotesFile.Empty) }.notes

    fun save(settings: NotesSettings) = edit { edits -> edits.copy(settings = settings) }

    /** Writes again what could not be written. */
    fun retry() {
        writeRequests.trySend(Unit)
    }

    private fun edit(change: (Contents) -> Contents) {
        contents.update(change)
        writeRequests.trySend(Unit)
    }

    /**
     * Once per start: reads the file. Then deleted notes whose time is up go for good, and so does every picture
     * no note shows.
     */
    private suspend fun readAndTidy(now: Long) {
        val pictures = images.paths()
        val file = try {
            dataStore.data.first()
        } catch (_: IOException) {
            null
        }
        contents.update { now -> now.copy(disk = file ?: NotesFile.Empty) }
        val notes = file?.notes ?: return
        val changed = notes.filter { note -> note.atStart(now) != note }.associate { note -> note.id to note.atStart(now) }
        // What was edited since the start stays as it was edited.
        if (changed.isNotEmpty()) edit { edits -> edits.copy(notes = changed + edits.notes) }
        // The notes in an unreadable file may be mended one day, and would want their pictures.
        if (unreadableFiles().isNotEmpty()) return
        val shown = (notes + contents.value.notes.values.filterNotNull()).flatMapTo(mutableSetOf(), Note::imagePaths)
        (pictures - shown).forEach(images::delete)
    }

    private fun unreadableFiles(): List<File> =
        file().let { file -> file.parentFile?.listFiles { other -> other.name.startsWith(file.name + UNREADABLE) }.orEmpty().toList() }

    private suspend fun write() {
        val edits = contents.value
        if (edits.notes.isEmpty() && edits.settings == null) return
        try {
            val written = dataStore.updateData(edits::over)
            contents.update { now ->
                Contents(
                    disk = written,
                    notes = now.notes.filterNot { (id, note) -> id in edits.notes && edits.notes[id] == note },
                    settings = now.settings.takeIf { it != edits.settings },
                )
            }
            mutableSaveFailed.value = false
        } catch (_: IOException) {
            mutableSaveFailed.value = true
        }
    }

    companion object {
        private const val UNREADABLE = ".unreadable"

        @Volatile
        private var instance: NoteStore? = null

        fun getInstance(context: Context): NoteStore = instance ?: synchronized(this) {
            val appContext = context.applicationContext
            // Outside what Android copies to the user's cloud backup: notes stay on the phone.
            val folder = File(appContext.noBackupFilesDir, "notes")
            instance ?: NoteStore(
                scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                images = NoteImages(File(folder, "images")),
            ) { File(folder, "notes.json") }.also { created -> instance = created }
        }
    }
}

internal object NotesSerializer : Serializer<NotesFile> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = NotesFile.Empty

    override suspend fun readFrom(input: InputStream): NotesFile {
        val text = input.readBytes().decodeToString()
        val file = try {
            json.decodeFromString(NotesFile.serializer(), text)
        } catch (_: IllegalArgumentException) {
            // Without the cause: its message quotes the file, and DataStore may pass this on to a crash report.
            throw CorruptionException("The notes file is unreadable")
        }
        if (file.format >= NotesFile.FORMAT) return file
        val notes = if (file.format >= NotesFile.MARKDOWN_FORMAT) file.notes else file.notes.map { note -> note.copy(text = migratedText(note.text)) }
        val textScale = json.decodeFromString(SteppedFile.serializer(), text).textScale
        return NotesFile(NotesFile.FORMAT, notes, file.settings.copy(textScale = textScale))
    }

    override suspend fun writeTo(t: NotesFile, output: OutputStream) =
        output.write(json.encodeToString(NotesFile.serializer(), t).encodeToByteArray())
}
