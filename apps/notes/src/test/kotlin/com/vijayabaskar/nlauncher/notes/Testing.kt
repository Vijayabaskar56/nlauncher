package com.vijayabaskar.nlauncher.notes

import android.view.View
import android.view.ViewGroup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** An empty app, as after an install. */
internal fun NoteStore.clear() {
    saveAll(every().associate { note -> note.id to null })
    save(NotesSettings())
}

internal fun NoteStore.every(): List<Note> = runBlocking { all.first() }

internal fun NoteStore.onPad(): List<Note> = runBlocking { notes.first() }

internal fun NoteStore.deleted(): List<Note> = every().filter { note -> note.deletedAt != null }

/** The field in this view, if it is there. */
internal fun View.noteField(): NoteField? = when (this) {
    is NoteField -> this
    is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { index -> getChildAt(index).noteField() }
    else -> null
}
