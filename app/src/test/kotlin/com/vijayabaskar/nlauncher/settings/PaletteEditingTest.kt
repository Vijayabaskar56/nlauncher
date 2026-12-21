package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.theme.PaletteIds
import com.vijayabaskar.nlauncher.theme.PaletteColors
import com.vijayabaskar.nlauncher.theme.FontChoice
import com.vijayabaskar.nlauncher.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteEditingTest {
    private val colors = PaletteColors(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)
    private val darkCustom = CustomPalette(id = "custom:dark", name = "Night", isDark = true, colors = colors)
    private val lightCustom = CustomPalette(id = "custom:light", name = "Day", isDark = false, colors = colors)

    @Test
    fun everyRoleReadsAndWritesItsOwnField() {
        PaletteRole.entries.forEachIndexed { index, role ->
            assertEquals(index + 1, colors.colorFor(role))

            val changed = colors.withColor(role, 0xFF123456.toInt())

            assertEquals(0xFF123456.toInt(), changed.colorFor(role))
            PaletteRole.entries.filter { other -> other != role }.forEach { other ->
                assertEquals(colors.colorFor(other), changed.colorFor(other))
            }
        }
    }

    @Test
    fun roleKeysMatchSerializedFieldNames() {
        val serialized = SettingsJson.json.encodeToString(PaletteColors.serializer(), colors)

        PaletteRole.entries.forEach { role -> assertTrue(role.key, serialized.contains("\"${role.key}\"")) }
    }

    @Test
    fun setColourMakesItOpaque() {
        val theme = ThemeSettings(customPalettes = listOf(darkCustom))

        val changed = theme.setCustomPaletteColor(darkCustom.id, PaletteRole.Accent, 0x00123456)

        assertEquals(0xFF123456.toInt(), changed.customPalettes.single().colors.accent)
    }

    @Test
    fun addingAPaletteSelectsItForItsAppearanceOnly() {
        val theme = ThemeSettings().addAndSelectCustomPalette(lightCustom)

        assertEquals(listOf(lightCustom), theme.customPalettes)
        assertEquals(lightCustom.id, theme.lightPaletteId)
        assertEquals(PaletteIds.DARK, theme.darkPaletteId)
    }

    @Test
    fun renameTrimsAndCapsTheName() {
        val theme = ThemeSettings(customPalettes = listOf(darkCustom))
        val longName = "x".repeat(MAX_PALETTE_NAME_LENGTH + 10)

        assertEquals("Ocean", theme.renameCustomPalette(darkCustom.id, "  Ocean ").customPalettes.single().name)
        assertEquals(
            MAX_PALETTE_NAME_LENGTH,
            theme.renameCustomPalette(darkCustom.id, longName).customPalettes.single().name.length,
        )
    }

    @Test
    fun deletingThePaletteInUseFallsBackToTheBuiltInOne() {
        val theme = ThemeSettings(
            darkPaletteId = darkCustom.id,
            lightPaletteId = lightCustom.id,
            customPalettes = listOf(darkCustom, lightCustom),
        )

        val withoutDark = theme.deleteCustomPalette(darkCustom.id)

        assertEquals(listOf(lightCustom), withoutDark.customPalettes)
        assertEquals(PaletteIds.DARK, withoutDark.darkPaletteId)
        assertEquals(lightCustom.id, withoutDark.lightPaletteId)
        assertEquals(PaletteIds.LIGHT, withoutDark.deleteCustomPalette(lightCustom.id).lightPaletteId)
    }

    @Test
    fun deletingAnUnusedPaletteKeepsTheSelection() {
        val theme = ThemeSettings(darkPaletteId = PaletteIds.BLACK, customPalettes = listOf(darkCustom))

        assertEquals(PaletteIds.BLACK, theme.deleteCustomPalette(darkCustom.id).darkPaletteId)
    }

    @Test
    fun resetAppearanceKeepsCustomPalettesOnly() {
        val theme = ThemeSettings(
            mode = ThemeMode.Light,
            darkPaletteId = darkCustom.id,
            customPalettes = listOf(darkCustom),
            cornerRadiusDp = 4,
            font = FontChoice.Serif,
        )

        assertEquals(ThemeSettings(customPalettes = listOf(darkCustom)), theme.resetAppearance())
    }

    @Test
    fun newIdsAreUniqueAndMarkedCustom() {
        val first = newCustomPaletteId()

        assertTrue(first.startsWith("custom:"))
        assertNotEquals(first, newCustomPaletteId())
    }
}
