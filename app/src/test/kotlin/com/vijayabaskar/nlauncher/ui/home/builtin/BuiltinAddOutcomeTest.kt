package com.vijayabaskar.nlauncher.ui.home.builtin

import com.vijayabaskar.nlauncher.homegrid.CellRect
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class BuiltinAddOutcomeTest {
    @Test
    fun `a placed widget reports Placed`() {
        val placed = HomeResult.Placed(HomeSettings(), page = 0, rect = CellRect(0, 0))
        assertEquals(BuiltinAddOutcome.Placed, builtinAddOutcome(placed))
    }

    @Test
    fun `an already placed kind reports AlreadyThere, not NoRoom`() {
        assertEquals(BuiltinAddOutcome.AlreadyThere, builtinAddOutcome(HomeResult.AlreadyThere(1)))
    }

    @Test
    fun `a full grid reports NoRoom`() {
        assertEquals(BuiltinAddOutcome.NoRoom, builtinAddOutcome(HomeResult.NoRoom))
    }
}
