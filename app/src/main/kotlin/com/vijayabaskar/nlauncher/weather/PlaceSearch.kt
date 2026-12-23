package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.online.http.HttpConditionalGet
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.settings.WeatherPlace
import com.vijayabaskar.nlauncher.settings.coordinatesName
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URLEncoder

private const val NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search"
private const val MAX_MATCHES = 5
private const val MAX_RESULTS_BYTES = 64 * 1024

/**
 * One town a search found: the place to store, the town's own name for the list, and where it
 * is, which tells same-named towns apart.
 */
data class PlaceMatch(val place: WeatherPlace, val title: String, val detail: String)

/**
 * OpenStreetMap's Nominatim search for towns and cities named [query], in [language]. Its usage
 * policy allows light use with an identifying User-Agent; the city dialog sends one request per
 * tap on Search, never per keystroke.
 */
fun nominatimSearchUrl(query: String, language: String): String {
    val terms = URLEncoder.encode(query.trim(), Charsets.UTF_8.name())
    return "$NOMINATIM_SEARCH_URL?q=$terms&format=jsonv2&limit=$MAX_MATCHES&featureType=settlement&accept-language=$language"
}

private val lenientJson = Json { ignoreUnknownKeys = true }

/**
 * The places in a Nominatim `jsonv2` answer. Each is named by its own name and its country
 * ("Springfield, United States") and rounded to a cell; one without a name or on no map is skipped.
 */
fun parseNominatimPlaces(json: String): List<PlaceMatch> {
    val root = try {
        lenientJson.parseToJsonElement(json)
    } catch (_: Exception) {
        return emptyList()
    }
    val results = root as? JsonArray ?: return emptyList()
    return results.mapNotNull { element -> (element as? JsonObject)?.toMatch() }
}

private fun JsonObject.toMatch(): PlaceMatch? {
    val name = text("name")?.trim().orEmpty()
    if (name.isEmpty()) return null
    val latitude = text("lat")?.toDoubleOrNull() ?: return null
    val longitude = text("lon")?.toDoubleOrNull() ?: return null
    val parts = text("display_name").orEmpty().split(',').map(String::trim).filter(String::isNotEmpty)
    val country = parts.lastOrNull()?.takeIf { last -> last != name && parts.size > 1 }
    val shownName = if (country != null) "$name, $country" else name
    val place = WeatherPlace(shownName, latitude, longitude).sanitizedOrNull() ?: return null
    return PlaceMatch(place, name, parts.drop(1).joinToString(", "))
}

private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.content

/** ASCII digits only: Android's `\d` also matches other scripts' digits, which toDouble refuses. */
private val COORDINATES = Regex("""^(?:geo:)?\s*(-?[0-9]{1,2}(?:\.[0-9]+)?)\s*[,\s]\s*(-?[0-9]{1,3}(?:\.[0-9]+)?)\s*$""")

/** "13.0827, 80.2707" or "geo:48.85,2.35" as a place named by its rounded coordinates, or null for anything else. */
fun typedCoordinates(text: String): WeatherPlace? {
    val match = COORDINATES.matchEntire(text.trim()) ?: return null
    val latitude = match.groupValues[1].toDouble()
    val longitude = match.groupValues[2].toDouble()
    val place = WeatherPlace("", latitude, longitude).sanitizedOrNull() ?: return null
    return place.copy(name = coordinatesName(place.latitude, place.longitude))
}

/** Looks towns up on Nominatim. Nothing is cached: the typed name stays off the disk. */
class PlaceSearchSource(private val http: OnlineHttpClient) {
    /** The towns named [query], an empty list when none match, or null when the search could not be made. */
    suspend fun search(query: String, language: String): List<PlaceMatch>? {
        if (query.isBlank()) return emptyList()
        val response = http.getConditional(
            HttpConditionalGet(
                url = nominatimSearchUrl(query, language),
                userAgentContact = PROJECT_URL,
                maxBytes = MAX_RESULTS_BYTES,
                accept = "application/json",
                isValid = { body -> body.text().trimStart().startsWith("[") },
            ),
        ) ?: return null
        return parseNominatimPlaces(response.body.text())
    }
}
