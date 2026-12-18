package com.vijayabaskar.nlauncher.system

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SystemCallTest {
    @Test
    fun `a call that succeeds returns its value`() {
        assertEquals("ok", systemCallOr(fallback = "fallback") { "ok" })
    }

    @Test
    fun `a call that throws returns the fallback and reports the failure`() {
        val failures = mutableListOf<Exception>()
        val value = systemCallOr(fallback = emptyList<String>(), onFailure = { error -> failures += error }) {
            throw SecurityException("profile locked")
        }

        assertEquals(emptyList<String>(), value)
        assertEquals(1, failures.size)
        assertTrue(failures.single() is SecurityException)
    }

    @Test
    fun `a binder failure does not escape`() {
        val value = systemCallOr(fallback = null) {
            throw IllegalStateException("binder died")
        }
        assertEquals(null, value)
    }

    @Test
    fun `cancellation is rethrown rather than treated as a failure`() {
        val failures = mutableListOf<Exception>()
        try {
            systemCallOr(fallback = Unit, onFailure = { failures += it }) {
                throw CancellationException("cancelled")
            }
            fail("Expected cancellation to be rethrown")
        } catch (_: CancellationException) {
            assertTrue(failures.isEmpty())
        }
    }

    @Test
    fun `attempt reports whether a system call was accepted`() {
        assertTrue(attemptSystemCall { })
        assertFalse(
            attemptSystemCall {
                throw RuntimeException("refused")
            },
        )
    }
}
