package com.vijayabaskar.nlauncher.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PublishGateTest {
    @Test
    fun `a token is current until a newer one starts`() {
        val gate = PublishGate()
        val first = gate.next()

        assertTrue(gate.isCurrent(first))

        val second = gate.next()

        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }

    @Test
    fun `an old token stays stale after several newer starts`() {
        val gate = PublishGate()
        val first = gate.next()
        gate.next()
        val third = gate.next()

        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(third))
    }
}
