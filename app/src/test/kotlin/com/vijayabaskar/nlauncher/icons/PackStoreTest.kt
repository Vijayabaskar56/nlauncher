package com.vijayabaskar.nlauncher.icons

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.CountDownLatch

class PackStoreTest {
    @Test
    fun loadsEachPackOnceForEveryCaller() = runTest {
        var loads = 0
        val store = PackStore(backgroundScope) { name -> loads++; "parsed $name" }

        assertEquals("parsed pack", store.get("pack"))
        assertEquals("parsed pack", store.get("pack"))
        assertEquals(1, loads)
    }

    @Test
    fun invalidatingAPackLoadsItAgain() = runTest {
        var loads = 0
        val store = PackStore(backgroundScope) { _ -> ++loads }

        assertEquals(1, store.get("pack"))
        store.invalidate("pack")

        assertEquals(2, store.get("pack"))
    }

    @Test
    fun aFailingLoadReadsAsNoPack() = runTest {
        val store = PackStore<String>(backgroundScope) { _ -> error("broken pack") }

        assertNull(store.get("pack"))
    }

    @Test
    fun aCallerWaitingOnAnInvalidatedLoadFallsBackToNoPack() = runBlocking {
        val loadStarted = CountDownLatch(1)
        val releaseLoad = CountDownLatch(1)
        val loadScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = PackStore(loadScope) { _ ->
            loadStarted.countDown()
            releaseLoad.await()
            "stale"
        }
        val waiting = async(Dispatchers.Default) { store.get("pack") }

        loadStarted.await()
        store.invalidate("pack")
        releaseLoad.countDown()

        assertNull(waiting.await())
        loadScope.cancel()
    }
}
