package com.vijayabaskar.nlauncher.sdk

import android.os.Parcel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PluginSearchTest {
    @Test
    fun theLargestAnswerStaysFarBelowBindersLimit() {
        val longText = "t".repeat(100_000)
        val huge = List(5_000) { index -> pluginItem("note", "$index", longText, longText) }

        val capped = PluginSearch.capped(huge, limit = Int.MAX_VALUE)

        assertEquals(PluginSearch.MAX_ITEMS, capped.size)
        val parcel = Parcel.obtain()
        parcel.writeTypedList(capped)
        val bytes = parcel.dataSize()
        parcel.recycle()
        assertTrue("$bytes bytes", bytes < 64 * 1024)
    }

    @Test
    fun anItemThatCannotBeOpenedIsLeftOut() {
        val items = listOf(
            pluginItem("note", "x".repeat(PluginSearch.MAX_ID_LENGTH + 1), "Too long an id"),
            pluginItem("note", "", "No id"),
            PluginItem(),
            pluginItem("note", "1", "Milk"),
        )

        val capped = PluginSearch.capped(items)

        assertEquals(listOf("Milk"), capped.map { it.title })
        assertNull(capped.single().snippet)
    }

    @Test
    fun theCallersLimitCounts() {
        val items = List(5) { index -> pluginItem("note", "$index", "Note $index") }

        assertEquals(listOf("0", "1", "2"), PluginSearch.capped(items, limit = 3).map { it.id })
        assertEquals(emptyList<PluginItem>(), PluginSearch.capped(items, limit = -1))
    }
}
