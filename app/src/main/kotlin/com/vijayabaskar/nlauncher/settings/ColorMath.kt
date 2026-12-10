package com.vijayabaskar.nlauncher.settings

import kotlin.math.abs
import kotlin.math.roundToInt

private const val HEX_PREFIX = '#'
private const val RGB_HEX_DIGITS = 6
private const val HEX_RADIX = 16
private const val OPAQUE_ALPHA = 0xFF000000.toInt()
private const val RGB_MASK = 0x00FFFFFF
private const val CHANNEL_MAX = 255
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val CHANNEL_MASK = 0xFF

const val MAX_HUE_DEGREES = 360f
private const val HUE_SECTOR_DEGREES = 60f
private const val GREEN_SECTOR_OFFSET = 2f
private const val BLUE_SECTOR_OFFSET = 4f
private const val HUE_SECTOR_COUNT = 6

/** A colour as the picker holds it: hue in degrees `[0, 360)`, saturation and value in `[0, 1]`. */
data class Hsv(val hue: Float, val saturation: Float, val value: Float)

/** Parses `#RRGGBB` (the `#` is optional, case does not matter) into an opaque ARGB int, or null. */
fun parseHexColor(text: String): Int? {
    val digits = text.trim().removePrefix(HEX_PREFIX.toString())
    if (digits.length != RGB_HEX_DIGITS) return null
    if (!digits.all { char -> char.digitToIntOrNull(HEX_RADIX) != null }) return null
    return digits.toInt(HEX_RADIX) or OPAQUE_ALPHA
}

/** Formats the colour part of [argb] as `#RRGGBB`, upper case. Alpha is dropped. */
fun formatHexColor(argb: Int): String =
    HEX_PREFIX + (argb and RGB_MASK).toString(HEX_RADIX).uppercase().padStart(RGB_HEX_DIGITS, '0')

fun argbToHsv(argb: Int): Hsv {
    val red = channel(argb, RED_SHIFT)
    val green = channel(argb, GREEN_SHIFT)
    val blue = channel(argb, 0)
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val delta = max - min

    val hue = when {
        delta == 0f -> 0f
        max == red -> HUE_SECTOR_DEGREES * (((green - blue) / delta).mod(HUE_SECTOR_COUNT.toFloat()))
        max == green -> HUE_SECTOR_DEGREES * ((blue - red) / delta + GREEN_SECTOR_OFFSET)
        else -> HUE_SECTOR_DEGREES * ((red - green) / delta + BLUE_SECTOR_OFFSET)
    }
    val saturation = if (max == 0f) 0f else delta / max
    return Hsv(hue = hue.mod(MAX_HUE_DEGREES), saturation = saturation, value = max)
}

/** An opaque ARGB int. Out-of-range inputs are clamped or wrapped rather than rejected. */
fun hsvToArgb(hsv: Hsv): Int {
    val hue = hsv.hue.mod(MAX_HUE_DEGREES)
    val saturation = hsv.saturation.coerceIn(0f, 1f)
    val value = hsv.value.coerceIn(0f, 1f)

    val chroma = value * saturation
    val sector = hue / HUE_SECTOR_DEGREES
    val secondary = chroma * (1 - abs(sector.mod(2f) - 1))
    val (red, green, blue) = when (sector.toInt()) {
        0 -> Triple(chroma, secondary, 0f)
        1 -> Triple(secondary, chroma, 0f)
        2 -> Triple(0f, chroma, secondary)
        3 -> Triple(0f, secondary, chroma)
        4 -> Triple(secondary, 0f, chroma)
        else -> Triple(chroma, 0f, secondary)
    }
    val lift = value - chroma
    return OPAQUE_ALPHA or
        (toChannel(red + lift) shl RED_SHIFT) or
        (toChannel(green + lift) shl GREEN_SHIFT) or
        toChannel(blue + lift)
}

private fun channel(argb: Int, shift: Int): Float = ((argb shr shift) and CHANNEL_MASK) / CHANNEL_MAX.toFloat()

private fun toChannel(fraction: Float): Int = (fraction * CHANNEL_MAX).roundToInt().coerceIn(0, CHANNEL_MAX)
