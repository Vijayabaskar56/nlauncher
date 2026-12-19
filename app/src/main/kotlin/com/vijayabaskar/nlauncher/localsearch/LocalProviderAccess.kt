package com.vijayabaskar.nlauncher.localsearch

import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException

/**
 * Whether a runtime permission is granted. Local sources only check; asking is the permission
 * flow's job. A `fun interface`, so any other checker adapts with a lambda.
 */
fun interface PermissionChecker {
    fun isGranted(permission: String): Boolean
}

class ContextPermissionChecker(context: Context) : PermissionChecker {
    private val context: Context = context.applicationContext

    override fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

/**
 * Queries [uri] and reads the cursor with [read], or returns null when the provider gives no
 * cursor, refuses (a permission revoked since the check) or fails.
 *
 * Call it off the main thread. Cancelling the calling coroutine cancels the query in the provider
 * through a [CancellationSignal], and [read] should call `ensureActive()` between rows.
 */
suspend fun <T> ContentResolver.queryOrNull(
    uri: Uri,
    projection: Array<String>,
    selection: String?,
    selectionArgs: Array<String>?,
    sortOrder: String?,
    read: suspend (Cursor) -> T,
): T? = coroutineScope {
    val signal = CancellationSignal()
    // Unconfined and undispatched, so the signal fires on the cancelling thread while this one is
    // still blocked inside the provider call.
    val canceller = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            signal.cancel()
        }
    }
    try {
        query(uri, projection, selection, selectionArgs, sortOrder, signal)?.use { opened -> read(opened) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: OperationCanceledException) {
        // Our own signal fired, so the caller is being cancelled: let that win.
        ensureActive()
        null
    } catch (error: Exception) {
        // A refusal (a permission revoked since the check), a column or URI this Android version
        // lacks, or a provider fault. A search must not crash on a keystroke. Only the class is
        // logged: the message can hold the query.
        Log.w(TAG, "Provider query failed: ${error.javaClass.name}")
        null
    } finally {
        canceller.cancel()
    }
}

private const val TAG = "LocalSearch"

/** The column's value, or null when the cursor lacks the column or holds null there. */
fun Cursor.stringOrNull(column: String): String? {
    val index = getColumnIndex(column)
    return if (index < 0 || isNull(index)) null else getString(index)
}

fun Cursor.longOrNull(column: String): Long? {
    val index = getColumnIndex(column)
    return if (index < 0 || isNull(index)) null else getLong(index)
}

fun Cursor.intOrNull(column: String): Int? {
    val index = getColumnIndex(column)
    return if (index < 0 || isNull(index)) null else getInt(index)
}
