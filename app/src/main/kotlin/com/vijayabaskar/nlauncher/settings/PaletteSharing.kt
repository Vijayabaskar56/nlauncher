package com.vijayabaskar.nlauncher.settings

import com.vijayabaskar.nlauncher.theme.PaletteColors
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val TYPE_KEY = "type"
private const val TYPE_VALUE = "nlauncher-palette"
private const val VERSION_KEY = "version"
private const val FORMAT_VERSION = 1
private const val NAME_KEY = "name"
private const val IS_DARK_KEY = "isDark"
private const val COLORS_KEY = "colors"

/**
 * Turns custom palettes into text a person can paste anywhere and back. Colours are `#RRGGBB`
 * strings so the text stays readable and can be edited by hand.
 */
object PaletteSharing {
    private val prettyJson = Json { prettyPrint = true }

    fun export(palette: CustomPalette): String {
        val document = buildJsonObject {
            put(TYPE_KEY, TYPE_VALUE)
            put(VERSION_KEY, FORMAT_VERSION)
            put(NAME_KEY, palette.name)
            put(IS_DARK_KEY, palette.isDark)
            put(
                COLORS_KEY,
                buildJsonObject {
                    PaletteRole.entries.forEach { role -> put(role.key, formatHexColor(palette.colors.colorFor(role))) }
                },
            )
        }
        return prettyJson.encodeToString(JsonObject.serializer(), document)
    }

    /**
     * Reads a palette shared by [export]. The id in the text is never trusted: the palette gets
     * [newId], so an import can never overwrite or shadow a palette the user already has. Returns
     * null unless the text has a name, an appearance and all twelve colours.
     */
    fun import(text: String, newId: String): CustomPalette? {
        val document = try {
            Json.parseToJsonElement(text.trim())
        } catch (_: SerializationException) {
            return null
        } as? JsonObject ?: return null

        val type = (document[TYPE_KEY] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (type != null && type != TYPE_VALUE) return null

        val name = (document[NAME_KEY] as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?.let(::cleanPaletteName)
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val isDark = (document[IS_DARK_KEY] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
            ?: return null
        val colorsObject = document[COLORS_KEY] as? JsonObject ?: return null

        val colorsByRole = PaletteRole.entries.associateWith { role ->
            val hex = (colorsObject[role.key] as? JsonPrimitive)?.takeIf { it.isString }?.content
            hex?.let(::parseHexColor) ?: return null
        }
        return CustomPalette(id = newId, name = name, isDark = isDark, colors = paletteColorsOf(colorsByRole))
    }
}

private fun paletteColorsOf(colorsByRole: Map<PaletteRole, Int>): PaletteColors {
    fun of(role: PaletteRole): Int = colorsByRole.getValue(role)
    return PaletteColors(
        background = of(PaletteRole.Background),
        backgroundSecondary = of(PaletteRole.BackgroundSecondary),
        text = of(PaletteRole.Text),
        selection = of(PaletteRole.Selection),
        accent = of(PaletteRole.Accent),
        red = of(PaletteRole.Red),
        orange = of(PaletteRole.Orange),
        yellow = of(PaletteRole.Yellow),
        green = of(PaletteRole.Green),
        blue = of(PaletteRole.Blue),
        purple = of(PaletteRole.Purple),
        magenta = of(PaletteRole.Magenta),
    )
}
