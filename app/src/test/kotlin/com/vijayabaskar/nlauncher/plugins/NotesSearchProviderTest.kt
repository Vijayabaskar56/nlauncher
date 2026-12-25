package com.vijayabaskar.nlauncher.plugins

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import android.os.DeadObjectException
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import com.vijayabaskar.nlauncher.sdk.INlPlugin
import com.vijayabaskar.nlauncher.sdk.PluginItem
import com.vijayabaskar.nlauncher.sdk.PluginSearch
import com.vijayabaskar.nlauncher.sdk.pluginItem
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.ResultCaps
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.NoteResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The provider against a sibling app that misbehaves in each way one can. Real time: binder calls block real threads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotesSearchProviderTest {
    private val notesApp = ComponentName("com.example.notes", "com.example.notes.PluginService")
    private var installed = listOf(notesApp)
    private val phone = FakePhone(RuntimeEnvironment.getApplication())
    private val provider = NotesSearchProvider({ installed }, { component -> PluginConnection(phone, component, WAIT_MS, REBIND_MS) })
    private val stuck = CountDownLatch(1)

    @After
    fun release() {
        stuck.countDown()
        provider.close()
    }

    @Test
    fun matchesBecomeNoteRowsAndTheServiceIsBoundOnce() = test {
        phone.service = FakePlugin { query, _ -> List(5) { index -> pluginItem("note", "$index", "$query $index", "line") } }

        repeat(10) { typed -> search("milk$typed") }
        val found = search("milk")

        assertEquals(listOf("milk 0", "milk 1", "milk 2"), found.items.map(LauncherResult::title))
        assertEquals("line", found.items.first().subtitle)
        assertEquals(5, found.total)
        assertEquals(1, phone.binds)
    }

    @Test
    fun aKindThisLauncherDoesNotKnowIsLeftOut() = test {
        phone.service = FakePlugin { _, _ -> listOf(pluginItem("song", "1", "Milk"), pluginItem("note", "2", "Milk")) }

        assertEquals(1, search("milk").items.size)
    }

    @Test
    fun aSlowSiblingIsWaitedForOnceAndThenSkippedUntilItAnswers() = test {
        phone.service = FakePlugin { _, _ ->
            stuck.await()
            listOf(pluginItem("note", "1", "Milk"))
        }

        assertEquals(0, search("m").items.size)
        delay(WAIT_MS / 2)
        val next = measureTimeMillis { assertEquals(0, search("mi").items.size) }
        assertTrue("$next ms", next < WAIT_MS)

        stuck.countDown()
        delay(WAIT_MS)
        assertEquals(1, search("milk").items.size)
    }

    @Test
    fun aNewKeystrokeDoesNotWaitForTheCallBeforeIt() = test {
        phone.service = FakePlugin { _, _ ->
            stuck.await()
            emptyList()
        }
        val typed = CoroutineScope(Dispatchers.Default).launch { search("m") }
        while (phone.service!!.searches.get() == 0) delay(1)

        val cancelling = measureTimeMillis { typed.cancelAndJoin() }

        assertTrue("$cancelling ms", cancelling < WAIT_MS)
    }

    @Test
    fun aThrowingSiblingFindsNothingAndIsAskedAgain() = test {
        var error: Exception? = IllegalStateException("broken")
        phone.service = FakePlugin { _, _ -> error?.let { throw it } ?: listOf(pluginItem("note", "1", "Milk")) }

        assertEquals(0, search("m").items.size)
        error = DeadObjectException()
        assertEquals(0, search("mi").items.size)
        error = null
        assertEquals(1, search("mil").items.size)
    }

    @Test
    fun anOlderSiblingIsNeverSentTheQuery() = test {
        val old = FakePlugin(version = PluginSearch.SINCE_API_VERSION - 1) { _, _ -> listOf(pluginItem("note", "1", "Milk")) }
        phone.service = old

        repeat(3) { assertEquals(0, search("milk").items.size) }

        assertEquals(0, old.searches.get())
        assertEquals(1, old.versionCalls.get())
    }

    @Test
    fun aCrashedSiblingAnswersAgainOnceAndroidReconnectsIt() = test {
        phone.service = FakePlugin { _, _ -> listOf(pluginItem("note", "1", "Milk")) }
        search("m")

        phone.connection!!.onServiceDisconnected(notesApp)
        assertEquals(0, search("mi").items.size)
        phone.connect()

        assertEquals(1, search("mil").items.size)
        assertEquals(1, phone.binds)
    }

    @Test
    fun anUpdatedSiblingIsBoundAgain() = test {
        phone.service = FakePlugin { _, _ -> listOf(pluginItem("note", "1", "Milk")) }
        search("m")

        phone.connection!!.onBindingDied(notesApp)

        assertEquals(1, search("mi").items.size)
        assertEquals(2, phone.binds)
        assertEquals(1, phone.unbinds)
    }

    @Test
    fun aSiblingThatNeverConnectsIsWaitedForOnceAndTriedAgainLater() = test {
        assertEquals(0, search("m").items.size)
        delay(WAIT_MS / 2)
        val next = measureTimeMillis { search("mi") }
        assertTrue("$next ms", next < WAIT_MS)
        assertEquals(1, phone.binds)

        phone.service = FakePlugin { _, _ -> listOf(pluginItem("note", "1", "Milk")) }
        delay(REBIND_MS)

        assertEquals(1, search("mil").items.size)
        assertEquals(2, phone.binds)
    }

    @Test
    fun aRefusedBindFindsNothing() = test {
        phone.refuses = true

        assertEquals(0, search("milk").items.size)
    }

    @Test
    fun aRemovedAppIsUnboundAndNoAppIsNotAsked() = test {
        phone.service = FakePlugin { _, _ -> listOf(pluginItem("note", "1", "Milk")) }
        search("m")

        installed = emptyList()

        assertEquals(0, search("mi").items.size)
        assertEquals(1, phone.unbinds)
        assertEquals(1, phone.binds)
    }

    @Test
    fun closingUnbinds() = test {
        phone.service = FakePlugin { _, _ -> emptyList() }
        search("m")

        provider.close()

        assertEquals(1, phone.unbinds)
    }

    @Test
    fun aPastedPageIsNotSent() = test {
        phone.service = FakePlugin { _, _ -> emptyList() }

        search("a".repeat(PluginSearch.MAX_QUERY_LENGTH + 1))

        assertEquals(0, phone.binds)
    }

    @Test
    fun theLaunchersOwnNotesComeBeforeASiblings() = test {
        phone.service = FakePlugin { _, _ -> listOf(pluginItem("note", "2", "Theirs")) }
        val both = NotesSearchProvider({ installed }, { component -> PluginConnection(phone, component, WAIT_MS, REBIND_MS) }) { query ->
            listOf(NoteResult("launcher", "1", "Ours $query", null))
        }

        val found = both.search("milk", ResultCaps.Mixed) as ProviderOutput.Ranked<LauncherResult>
        both.close()

        assertEquals(listOf("Ours milk", "Theirs"), found.items.map(LauncherResult::title))
    }

    private fun test(block: suspend () -> Unit) = runBlocking { block() }

    private suspend fun search(query: String) =
        provider.search(query, ResultCaps.Mixed) as ProviderOutput.Ranked<LauncherResult>

    private companion object {
        const val WAIT_MS = 300L
        const val REBIND_MS = 900L
    }
}

private class FakePlugin(
    private val version: Int = Ecosystem.API_VERSION,
    private val answer: (String, Int) -> List<PluginItem>,
) : INlPlugin.Stub() {
    val versionCalls = AtomicInteger()
    val searches = AtomicInteger()

    override fun apiVersion(): Int {
        versionCalls.incrementAndGet()
        return version
    }

    override fun search(query: String, limit: Int): List<PluginItem> {
        searches.incrementAndGet()
        return answer(query, limit)
    }
}

/** Binds to [service] at once; while that is null a bind is accepted and never connects. */
private class FakePhone(base: Context) : ContextWrapper(base) {
    var service: FakePlugin? = null
    var refuses = false
    var binds = 0
    var unbinds = 0
    var connection: ServiceConnection? = null
    private lateinit var component: ComponentName

    override fun bindService(intent: Intent, connection: ServiceConnection, flags: Int): Boolean {
        if (refuses) throw SecurityException("not allowed")
        binds++
        component = intent.component!!
        this.connection = connection
        connect()
        return true
    }

    fun connect() {
        service?.let { plugin -> connection!!.onServiceConnected(component, plugin) }
    }

    override fun unbindService(connection: ServiceConnection) {
        unbinds++
    }
}
