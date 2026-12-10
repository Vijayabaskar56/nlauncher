package com.vijayabaskar.nlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorMathTest {
    @Test
    fun parsesHexWithOrWithoutHashInAnyCase() {
        assertEquals(0xFFFF6363.toInt(), parseHexColor("#FF6363"))
        assertEquals(0xFFFF6363.toInt(), parseHexColor("ff6363"))
        assertEquals(0xFF0A84FF.toInt(), parseHexColor("  #0a84Ff "))
    }

    @Test
    fun rejectsTextThatIsNotSixHexDigits() {
        listOf("", "#", "#FFF", "#FF63631", "#GG6363", "#FF 363", "#+F6363", "red").forEach { text ->
            assertNull(text, parseHexColor(text))
        }
    }

    @Test
    fun formatsAsUpperCaseRgbWithoutAlpha() {
        assertEquals("#00000A", formatHexColor(0x0000000A))
        assertEquals("#FF6363", formatHexColor(0x80FF6363.toInt()))
    }

    @Test
    fun hexRoundTrips() {
        listOf("#000000", "#FFFFFF", "#18181B", "#0A84FF", "#30D158").forEach { hex ->
            assertEquals(hex, formatHexColor(parseHexColor(hex)!!))
        }
    }

    @Test
    fun primaryColoursConvertToTheirHues() {
        assertEquals(Hsv(0f, 1f, 1f), argbToHsv(0xFFFF0000.toInt()))
        assertEquals(Hsv(120f, 1f, 1f), argbToHsv(0xFF00FF00.toInt()))
        assertEquals(Hsv(240f, 1f, 1f), argbToHsv(0xFF0000FF.toInt()))
    }

    @Test
    fun greysHaveNoSaturation() {
        val grey = argbToHsv(0xFF808080.toInt())

        assertEquals(0f, grey.saturation)
        assertEquals(128 / 255f, grey.value, TOLERANCE)
    }

    @Test
    fun hsvToArgbMatchesKnownColours() {
        assertEquals(0xFFFF0000.toInt(), hsvToArgb(Hsv(0f, 1f, 1f)))
        assertEquals(0xFFFFFF00.toInt(), hsvToArgb(Hsv(60f, 1f, 1f)))
        assertEquals(0xFF00FFFF.toInt(), hsvToArgb(Hsv(180f, 1f, 1f)))
        assertEquals(0xFFFF00FF.toInt(), hsvToArgb(Hsv(300f, 1f, 1f)))
        assertEquals(0xFF000000.toInt(), hsvToArgb(Hsv(200f, 0.5f, 0f)))
        assertEquals(0xFFFFFFFF.toInt(), hsvToArgb(Hsv(200f, 0f, 1f)))
    }

    @Test
    fun everyByteChannelRoundTripsThroughHsv() {
        val samples = listOf(0xFF18181B, 0xFFF4F4F5, 0xFFFF6363, 0xFF0A84FF, 0xFFBF5AF2, 0xFF946200, 0xFF010203)
        samples.map(Long::toInt).forEach { argb ->
            assertEquals(formatHexColor(argb), formatHexColor(hsvToArgb(argbToHsv(argb))))
        }
    }

    @Test
    fun outOfRangeHsvIsClampedAndWrapped() {
        assertEquals(hsvToArgb(Hsv(10f, 1f, 1f)), hsvToArgb(Hsv(370f, 2f, 5f)))
        assertEquals(hsvToArgb(Hsv(350f, 0f, 0f)), hsvToArgb(Hsv(-10f, -1f, -1f)))
    }

    private companion object {
        const val TOLERANCE = 0.0001f
    }
}
