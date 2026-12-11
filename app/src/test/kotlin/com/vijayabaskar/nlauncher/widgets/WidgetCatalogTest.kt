package com.vijayabaskar.nlauncher.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCatalogTest {
    private fun option(
        provider: String,
        label: String,
        appLabel: String,
        userSerial: Long = 0,
        minWidthDp: Int = 110,
        minHeightDp: Int = 40,
    ) = WidgetOption(
        provider = provider,
        packageName = provider.substringBefore('/'),
        userSerial = userSerial,
        label = label,
        appLabel = appLabel,
        minWidthDp = minWidthDp,
        minHeightDp = minHeightDp,
    )

    @Test
    fun `widgets are grouped by app, apps sorted by name ignoring case`() {
        val zebra = option("zebra/.W", "Stripes", "zebra")
        val apple = option("apple/.W", "Core", "Apple")
        val mango = option("mango/.W", "Pulp", "mango")
        val groups = groupWidgetOptions(listOf(zebra, mango, apple))
        assertEquals(listOf("Apple", "mango", "zebra"), groups.map { group -> group.appLabel })
    }

    @Test
    fun `within an app, widgets are sorted by label`() {
        val search = option("browser/.Search", "Search", "Browser")
        val bookmarks = option("browser/.Bookmarks", "Bookmarks", "Browser")
        val groups = groupWidgetOptions(listOf(search, bookmarks))
        assertEquals(listOf(listOf(bookmarks, search)), groups.map { group -> group.options })
    }

    @Test
    fun `the same app in another profile is its own group, after the personal one`() {
        val personal = option("browser/.Search", "Search", "Browser", userSerial = 0)
        val work = option("browser/.Search", "Search", "Browser", userSerial = 10)
        val groups = groupWidgetOptions(listOf(work, personal))
        assertEquals(listOf(0L, 10L), groups.map { group -> group.userSerial })
    }

    @Test
    fun `size in cells follows the launcher grid formula`() {
        // 70 × n − 30 dp is the smallest size n cells guarantee.
        assertEquals(WidgetCells(columns = 2, rows = 1), cellsFor(minWidthDp = 110, minHeightDp = 40))
        assertEquals(WidgetCells(columns = 4, rows = 3), cellsFor(minWidthDp = 250, minHeightDp = 180))
        assertEquals(WidgetCells(columns = 1, rows = 1), cellsFor(minWidthDp = 0, minHeightDp = 0))
    }

    @Test
    fun `a size the provider names in cells wins over the computed one`() {
        assertEquals(
            WidgetCells(columns = 3, rows = 2),
            cellsFor(minWidthDp = 110, minHeightDp = 40, targetColumns = 3, targetRows = 2),
        )
    }
}
