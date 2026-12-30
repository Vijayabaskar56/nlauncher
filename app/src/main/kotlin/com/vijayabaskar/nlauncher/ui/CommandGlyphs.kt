package com.vijayabaskar.nlauncher.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Command
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs

/** The kit glyphs that lead command rows. */
internal object CommandGlyphs {
    val Web: ImageVector get() = V2Glyphs.Globe

    val Link: ImageVector get() = V2Glyphs.Link

    fun forCommand(command: Command): ImageVector = when (command) {
        is Calculation -> V2Glyphs.Calculator
        is Conversion -> V2Glyphs.Convert
        is CurrencyConversion -> V2Glyphs.Bank
        is WebSearch -> Web
        is OpenLink -> Link
    }
}
