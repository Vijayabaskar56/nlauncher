package com.vijayabaskar.nlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingRowGlyphsTest {
    @Test
    fun noTwoRowsOnAPageShareAGlyph() {
        SettingRow.entries.groupBy { row -> row.page }.forEach { (page, rows) ->
            val glyphNames = rows.map { row -> SettingRowGlyphs.forRow(row).name }
            val shared = glyphNames.groupingBy { it }.eachCount().filterValues { count -> count > 1 }.keys
            assertEquals("Rows on $page share a glyph", emptySet<String>(), shared)
        }
    }
}
