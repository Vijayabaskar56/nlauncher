package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.vijayabaskar.nlauncher.uikit.R

/** Doto's roundness axis: 0 draws square dots, 100 round ones. */
private const val DOT_ROUNDNESS = 0f

/** Round dots, like an LED matrix and like every dot the launcher draws itself (clock, sliders). */
private const val DOT_ROUNDNESS_ROUND = 100f

/**
 * The five bundled families, all under the SIL Open Font License 1.1 (licences in
 * `assets/licenses`). Each role keeps its family whatever the Font setting says, except [ui], which
 * that setting swaps.
 *
 * - [ui]: Space Grotesk, for everything read in a list: rows, buttons, body, the query.
 * - [reading]: Geist, for longer text a person writes and reads, such as a note.
 * - [serif]: Instrument Serif. No style draws it since the Nothing OS retune; titles use [dotRound].
 * - [dotRound]: Doto, a dot-matrix face, with round dots, at weight 900: page titles and figures (an
 *   answer's value, a date).
 * - [dot]: the same Doto file with square dots. No style draws it since every dot became round.
 * - [mono]: Geist Mono, for labels, metadata, units, expressions and captions.
 */
object LauncherFonts {
    val ui: FontFamily = variableFamily(R.font.space_grotesk, FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

    val reading: FontFamily = variableFamily(R.font.geist, FontWeight.Normal, FontWeight.Medium, FontWeight.Bold)

    val mono: FontFamily = variableFamily(R.font.geist_mono, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)

    val serif: FontFamily = FontFamily(
        Font(R.font.instrument_serif, FontWeight.Normal),
        Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
    )

    val dot: FontFamily = dotFamily(DOT_ROUNDNESS)

    val dotRound: FontFamily = dotFamily(DOT_ROUNDNESS_ROUND)

    private fun dotFamily(roundness: Float): FontFamily = FontFamily(
        listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black).map { weight ->
            Font(
                R.font.doto,
                weight,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight.weight),
                    FontVariation.Setting("ROND", roundness),
                ),
            )
        },
    )

    /** One variable file registered once per weight, so each weight draws at its own axis value. */
    private fun variableFamily(resId: Int, vararg weights: FontWeight): FontFamily = FontFamily(
        weights.map { weight ->
            Font(resId, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
        },
    )
}
