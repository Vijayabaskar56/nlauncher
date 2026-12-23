package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMenuRulesTest {
    private fun place(press: Offset?, width: Float = 368f, height: Float = 260f) = homeMenuPlacement(
        press = press,
        menuWidth = width,
        menuHeight = height,
        boundsWidth = 400f,
        boundsHeight = 800f,
        gap = 24f,
        margin = 16f,
    )

    @Test
    fun theMenuSitsAboveThePressSoTheFingerHidesNoneOfIt() {
        val placement = place(Offset(100f, 500f))

        assertEquals(500f - 24f - 260f, placement.y)
        assertEquals(1f, placement.pivotY)
    }

    @Test
    fun nearTheTopItGoesBelowThePress() {
        val placement = place(Offset(100f, 200f))

        assertEquals(224f, placement.y)
        assertEquals(0f, placement.pivotY)
    }

    @Test
    fun itIsCentredAcrossAndGrowsFromUnderThePress() {
        val placement = place(Offset(100f, 500f))

        assertEquals(16f, placement.x)
        assertEquals((100f - 16f) / 368f, placement.pivotX, 0.0001f)
    }

    @Test
    fun aNarrowMenuOnAWideScreenStaysCentred() {
        assertEquals(100f, place(Offset(390f, 500f), width = 200f).x)
    }

    @Test
    fun withRoomOnNeitherSideItStaysInsideTheMargins() {
        val placement = place(Offset(200f, 400f), height = 700f)

        assertEquals(16f, placement.y)
        assertEquals((400f - 16f) / 700f, placement.pivotY, 0.0001f)
    }

    @Test
    fun withNoPressPointItIsCentredAndGrowsFromItsCentre() {
        val placement = place(press = null)

        assertEquals(16f, placement.x)
        assertEquals((800f - 260f) / 2f, placement.y)
        assertEquals(0.5f, placement.pivotX)
        assertEquals(0.5f, placement.pivotY)
    }
}
