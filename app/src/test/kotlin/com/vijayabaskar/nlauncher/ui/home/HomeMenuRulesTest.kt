package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMenuRulesTest {
    private fun place(press: Offset?, width: Float = 220f, height: Float = 260f) = homeMenuPlacement(
        press = press,
        menuWidth = width,
        menuHeight = height,
        boundsWidth = 400f,
        boundsHeight = 800f,
        margin = 16f,
    )

    @Test
    fun theMenuOpensDownAndRightFromThePressPoint() {
        val placement = place(Offset(100f, 200f))

        assertEquals(100f, placement.x)
        assertEquals(200f, placement.y)
        assertEquals(0f, placement.pivotX)
        assertEquals(0f, placement.pivotY)
    }

    @Test
    fun nearTheRightEdgeItOpensToTheLeftOfThePress() {
        val placement = place(Offset(350f, 200f))

        assertEquals(350f - 220f, placement.x)
        assertEquals(1f, placement.pivotX)
    }

    @Test
    fun nearTheBottomItOpensUpwardFromThePress() {
        val placement = place(Offset(100f, 700f))

        assertEquals(700f - 260f, placement.y)
        assertEquals(1f, placement.pivotY)
    }

    @Test
    fun withRoomOnNeitherSideItStaysInsideTheMarginsAndGrowsFromThePress() {
        val placement = place(Offset(200f, 400f), width = 380f, height = 780f)

        assertEquals(16f, placement.x)
        assertEquals(16f, placement.y)
        assertEquals((200f - 16f) / 380f, placement.pivotX, 0.0001f)
        assertEquals((400f - 16f) / 780f, placement.pivotY, 0.0001f)
    }

    @Test
    fun withNoPressPointItIsCentredAndGrowsFromItsCentre() {
        val placement = place(press = null)

        assertEquals((400f - 220f) / 2f, placement.x)
        assertEquals((800f - 260f) / 2f, placement.y)
        assertEquals(0.5f, placement.pivotX)
        assertEquals(0.5f, placement.pivotY)
    }

    @Test
    fun aMenuNotYetMeasuredSitsAtThePress() {
        val placement = place(Offset(120f, 300f), width = 0f, height = 0f)

        assertEquals(120f, placement.x)
        assertEquals(300f, placement.y)
    }
}
