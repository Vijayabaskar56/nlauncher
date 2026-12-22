package com.vijayabaskar.nlauncher.system

import java.net.URLEncoder

// Plain Kotlin with no Android imports, so the text SystemActions hands to other apps is unit tested.

private val DIAL_CHARACTERS = Regex("[^0-9+*#,;]")

/** A `tel:` URI for the dialler. Spaces, brackets and dashes are dropped; `+`, `*` and `#` stay. */
fun telUri(number: String): String = "tel:" + dialString(number)

/** An `smsto:` URI that opens a new message to [number]. */
fun smsUri(number: String): String = "smsto:" + dialString(number)

/** Only dial characters are left, and of those only `#` means something else in a URI (a fragment). */
private fun dialString(number: String): String = number.replace(DIAL_CHARACTERS, "").replace("#", "%23")

/** A `mailto:` URI for [address]. The `@` is kept readable; everything else that needs it is encoded. */
fun mailtoUri(address: String): String = "mailto:" + encode(address.trim()).replace("%40", "@")

/**
 * A `geo:` URI any maps app reads. With a point it pins that point under [label]; without one it
 * searches for [label], since `geo:0,0` asks the app to search rather than show the ocean off Africa.
 */
fun geoUri(label: String, latitude: Double? = null, longitude: Double? = null): String {
    if (latitude == null || longitude == null) return "geo:0,0?q=" + encode(label.trim())
    val point = "${plainDecimal(latitude)},${plainDecimal(longitude)}"
    val pin = if (label.isBlank()) point else "$point(${encode(label.trim())})"
    return "geo:$point?q=$pin"
}

/** `0.0005`, never `5.0E-4`, which maps apps do not read. */
private fun plainDecimal(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()

// URLEncoder writes a space as `+`, which a URI path reads literally; `%20` reads the same everywhere.
private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
