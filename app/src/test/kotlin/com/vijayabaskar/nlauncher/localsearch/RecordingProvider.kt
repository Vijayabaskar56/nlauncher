package com.vijayabaskar.nlauncher.localsearch

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import org.robolectric.Robolectric

/** One query a [RecordingProvider] received. */
class RecordedQuery(
    val uri: Uri,
    val projection: List<String>,
    val selection: String?,
    val selectionArgs: List<String>,
)

/**
 * A stand-in for a system content provider in Robolectric, which ships none for contacts,
 * calendars or media. It records each query and answers with [answer].
 */
class RecordingProvider : ContentProvider() {
    val queries = mutableListOf<RecordedQuery>()
    var answer: (RecordedQuery) -> Cursor? = { null }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val recorded = RecordedQuery(uri, projection.orEmpty().toList(), selection, selectionArgs.orEmpty().toList())
        queries += recorded
        return answer(recorded)
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        fun install(authority: String): RecordingProvider =
            Robolectric.buildContentProvider(RecordingProvider::class.java).create(authority).get()
    }
}

/** A cursor over [rows], each a map from column to value; a column a row lacks reads as null. */
fun cursorOf(columns: List<String>, rows: List<Map<String, Any?>>): MatrixCursor {
    val cursor = MatrixCursor(columns.toTypedArray())
    for (row in rows) cursor.addRow(columns.map { column -> row[column] })
    return cursor
}
