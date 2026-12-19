package com.vijayabaskar.nlauncher.localsearch

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val AUTHORITY = "com.vijayabaskar.nlauncher.test.slow"

/** A provider whose query blocks until its cancellation signal fires, like a slow system provider. */
class BlockingProvider : ContentProvider() {
    val started = CountDownLatch(1)

    @Volatile
    var sawCancel = false

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
        cancellationSignal: CancellationSignal?,
    ): Cursor? {
        val cancelled = CountDownLatch(1)
        cancellationSignal?.setOnCancelListener { cancelled.countDown() }
        started.countDown()
        cancelled.await(5, TimeUnit.SECONDS)
        sawCancel = cancellationSignal?.isCanceled == true
        throw OperationCanceledException()
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QueryOrNullTest {
    @Test
    fun `cancelling the caller cancels the provider query`() = runBlocking {
        val provider = Robolectric.buildContentProvider(BlockingProvider::class.java).create(AUTHORITY).get()
        val resolver = RuntimeEnvironment.getApplication().contentResolver

        val search = async(Dispatchers.IO) {
            resolver.queryOrNull(Uri.parse("content://$AUTHORITY/items"), arrayOf("_id"), null, null, null) { cursor -> cursor.count }
        }
        assertTrue(provider.started.await(5, TimeUnit.SECONDS))
        withTimeout(5_000) { search.cancelAndJoin() }

        assertTrue(provider.sawCancel)
        assertTrue(search.isCancelled)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QueryOrNullFailureTest {
    private val authority = "com.vijayabaskar.nlauncher.test.failing"
    private val uri = Uri.parse("content://$authority/items")
    private val resolver = RuntimeEnvironment.getApplication().contentResolver

    @Test
    fun `a provider fault reads as no results`() = runBlocking {
        val provider = RecordingProvider.install(authority)
        provider.answer = { throw android.database.sqlite.SQLiteException("no such column") }

        assertNull(resolver.queryOrNull(uri, arrayOf("_id"), null, null, null) { cursor -> cursor.count })
    }

    @Test
    fun `a failure while reading rows reads as no results`() = runBlocking {
        val provider = RecordingProvider.install(authority)
        provider.answer = { cursorOf(listOf("_id"), listOf(mapOf("_id" to 1L))) }

        val read = resolver.queryOrNull(uri, arrayOf("_id"), null, null, null) { cursor ->
            cursor.moveToNext()
            cursor.getColumnIndexOrThrow("missing")
        }
        assertNull(read)
    }
}
