package com.vijayabaskar.nlauncher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeDialRulesTest {
    private fun scale(height: Float, count: Int = 26) =
        dialScale(height = height, count = count, maxHeight = 640f, inset = 56f, maxSlot = 30f)

    @Test
    fun theFirstLetterIsAtTheTopAndTheLastAtTheBottomInEveryList() {
        for (height in listOf(300f, 480f, 640f, 800f)) {
            val scale = scale(height)
            val margin = (height - minOf(height, 640f) + 56f) / 2f
            assertEquals("A at $height", margin, scale.yOf(0f), 0.01f)
            assertEquals("Z at $height", height - margin, scale.yOf(25f), 0.01f)
        }
    }

    @Test
    fun aFingersHeightNamesTheLetterDrawnThere() {
        val scale = scale(640f)
        for (index in 0..25) assertEquals(index.toFloat(), scale.positionAt(scale.yOf(index.toFloat())), 0.001f)
        assertTrue("further down is always a later letter", scale.positionAt(301f) > scale.positionAt(300f))
        assertTrue("above A it runs on, for the give", scale.positionAt(0f) < 0f)
    }

    @Test
    fun aFewLettersStayWithinReachInTheMiddle() {
        val scale = scale(800f, count = 3)
        assertEquals(30f, scale.slot, 0f)
        assertEquals(listOf(370f, 400f, 430f), (0..2).map { index -> scale.yOf(index.toFloat()) })
    }

    @Test
    fun aListWithNoRoomOrOneLetterReadsTheFirst() {
        assertEquals(0f, scale(0f).positionAt(40f), 0f)
        assertEquals(0, dialIndex(scale(300f, count = 1).positionAt(290f), 1))
    }

    @Test
    fun theReadingStopsAtBothEnds() {
        assertEquals(0, dialIndex(0.4f, 26))
        assertEquals(1, dialIndex(0.6f, 26))
        assertEquals(0, dialIndex(-1f, 26))
        assertEquals(25, dialIndex(25.6f, 26))
    }

    @Test
    fun itFollowsTheFingerBetweenTheEndsAndLessAndLessPastThem() {
        assertEquals(7.3f, dialHeld(7.3f, last = 25f), 0f)
        val near = -dialHeld(-0.3f, last = 25f)
        val far = -dialHeld(-0.6f, last = 25f)
        assertTrue("it gives at first", near > 0.2f)
        assertTrue("then stiffens", far - near < near)
        assertEquals("and holds", -0.5f, dialHeld(-9f, last = 25f), 0.001f)
        assertEquals(25.5f, dialHeld(40f, last = 25f), 0.001f)
    }

    @Test
    fun theWaveCrestsAtTheFingerAndFallsAwayAlikeOnBothSides() {
        assertEquals(1f, waveSwell(0f), 0f)
        val swells = (0..10).map { lines -> waveSwell(lines.toFloat()) }
        assertEquals("only ever falling", swells.sortedDescending(), swells)
        assertEquals(waveSwell(3f), waveSwell(-3f), 0f)
        assertTrue("flat before the last line drawn", waveSwell(8f) < 0.001f)
        assertEquals("the last line fades to nothing", 0f, waveAlpha(WaveSeen), 0f)
        assertEquals(0f, waveAlpha(-14f), 0f)
    }

    @Test
    fun everyLatinLetterHasADistinctFiveBySevenGlyph() {
        val glyphs = (('A'..'Z') + '#').map { letter -> dotLetter(letter)!! }
        assertTrue(glyphs.all { glyph -> glyph.size == 7 && glyph.all { row -> row in 0..31 } })
        assertEquals(27, glyphs.map { glyph -> glyph.toList() }.toSet().size)
        assertNull("another script falls back to text", dotLetter('Ж'))
    }
}
