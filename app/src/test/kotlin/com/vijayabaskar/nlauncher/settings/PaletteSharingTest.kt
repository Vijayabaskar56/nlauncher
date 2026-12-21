package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.theme.PaletteColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteSharingTest {
    private val palette = CustomPalette(
        id = "custom:original",
        name = "Ocean",
        isDark = true,
        colors = PaletteColors(
            background = 0xFF0B1320.toInt(),
            backgroundSecondary = 0xFF13203A.toInt(),
            text = 0xFFE6EEF8.toInt(),
            selection = 0xFF1C2C4A.toInt(),
            accent = 0xFF3FB6FF.toInt(),
            red = 0xFFFF5A5F.toInt(),
            orange = 0xFFFF9F43.toInt(),
            yellow = 0xFFFFD166.toInt(),
            green = 0xFF2ED573.toInt(),
            blue = 0xFF1E90FF.toInt(),
            purple = 0xFFA55EEA.toInt(),
            magenta = 0xFFFF4D9D.toInt(),
        ),
    )

    @Test
    fun exportThenImportGivesTheSamePaletteUnderTheNewId() {
        val imported = PaletteSharing.import(PaletteSharing.export(palette), newId = "custom:new")

        assertEquals(palette.copy(id = "custom:new"), imported)
    }

    @Test
    fun exportIsReadableHexAndCarriesNoId() {
        val text = PaletteSharing.export(palette)

        assertTrue(text.contains("\"accent\": \"#3FB6FF\""))
        assertTrue(!text.contains(palette.id))
    }

    @Test
    fun importIgnoresAnIdInTheText() {
        val text = PaletteSharing.export(palette).replaceFirst("{", "{\"id\": \"builtin:dark\",")

        assertEquals("custom:new", PaletteSharing.import(text, newId = "custom:new")?.id)
    }

    @Test
    fun importAcceptsTextWithoutTheTypeMarker() {
        val text = PaletteSharing.export(palette).replace("\"type\": \"nlauncher-palette\",", "")

        assertEquals(palette.copy(id = "x"), PaletteSharing.import(text, newId = "x"))
    }

    @Test
    fun importRejectsTextThatIsNotAPalette() {
        val valid = PaletteSharing.export(palette)
        val invalid = listOf(
            "",
            "hello",
            "[1,2]",
            "{}",
            valid.replace("\"type\": \"nlauncher-palette\"", "\"type\": \"something-else\""),
            valid.replace("\"magenta\": \"#FF4D9D\"", "\"magenta\": \"pink\""),
            valid.replace(",\n        \"magenta\": \"#FF4D9D\"", ""),
            valid.replace("\"isDark\": true", "\"isDark\": \"yes\""),
            valid.replace("\"name\": \"Ocean\"", "\"name\": \"   \""),
        )

        invalid.forEach { text -> assertNull(text, PaletteSharing.import(text, newId = "x")) }
    }
}
