package com.vijayabaskar.nlauncher.online.places

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.util.Locale

// OpenStreetMap places near the user, through the public Overpass API. Overpass and not Nominatim:
// Nominatim's usage policy forbids search-as-you-type outright, and Search asks on a typing pause.

const val OVERPASS_INTERPRETER_URL = "https://overpass-api.de/api/interpreter"

/** How far around the user's cell a name is looked for. */
const val SEARCH_RADIUS_METERS = 5_000

/**
 * The inner ring, asked for on its own: Overpass cuts its answer at a count before any order by
 * distance (none exists), so in a city a single 5 km ask could return 30 far places and miss the
 * one round the corner.
 */
const val NEAR_RADIUS_METERS = 1_000

/** Under Search's own timeout, so the server stops work nobody will read. */
private const val SERVER_TIMEOUT_SECONDS = 5

/** Elements each ring may return, nodes and areas apart; the nearest few are shown. A name in a city can match hundreds. */
private const val MAX_ELEMENTS_PER_PART = 25

/** Fewer letters than this name too many places to be worth a request. */
private const val MIN_TERM_LENGTH = 3

private const val COORDINATE_DECIMALS = 2

/** Two elements with one name and kind this close are one place mapped twice, such as a shop and its building. */
private const val SAME_PLACE_METERS = 50.0

/**
 * The user's position as it leaves the phone: a cell two decimals across, about a kilometre.
 * Build it with [rounded], so a precise fix can never reach an address.
 */
data class PlaceOrigin(val latitude: Double, val longitude: Double) {
    companion object {
        fun rounded(latitude: Double, longitude: Double): PlaceOrigin =
            PlaceOrigin(roundCoordinate(latitude), roundCoordinate(longitude))
    }
}

/** A place an answer named, with its distance from the origin's centre. */
data class NearbyPlace(
    /** `node/123`, `way/45`: the element's type and id, stable at OpenStreetMap. */
    val id: String,
    val name: String,
    /** What it is, such as `Cafe` or `Station`, from its main tag; null when no tag says. */
    val kind: String?,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
)

/**
 * The typed text as it goes into the query: trimmed, lower case, spaces folded, or null under
 * [MIN_TERM_LENGTH] letters. Anything but a letter, a digit or a space becomes `.`, which the
 * pattern reads as any one character: "st. paul's" still finds "St Paul’s", and no quote,
 * backslash or bracket can reach the query.
 */
fun placeSearchTerms(query: String): String? {
    val folded = query.trim().lowercase(Locale.ROOT).split(WHITESPACE).filter(String::isNotEmpty).joinToString(" ")
    val terms = buildString {
        folded.forEach { character -> append(if (character.isLetterOrDigit() || character == ' ') character else '.') }
    }
    return terms.takeIf { text -> text.count { character -> character != ' ' } >= MIN_TERM_LENGTH }
}

private val WHITESPACE = Regex("""\s+""")

/**
 * An Overpass QL query for named things around [origin] whose name holds [terms], ignoring case,
 * in two rings ([NEAR_RADIUS_METERS], then [SEARCH_RADIUS_METERS]), each capped on its own.
 * Nodes are printed with `out body`, since `out tags` drops their coordinates; ways and relations
 * with `out tags center`, which adds a centre without their member lists.
 * Roads, routes and boundaries are left out: a street name matches every one of its segments.
 * A `!~` filter also passes elements without the key, and keeps a bus stop (`highway=bus_stop`).
 */
fun overpassQuery(terms: String, origin: PlaceOrigin): String {
    val point = "${plain(origin.latitude)},${plain(origin.longitude)}"
    val filters = "[\"name\"~\"$terms\",i][\"highway\"!~\"$ROAD_VALUES\"][!\"boundary\"][!\"route\"]"
    return "[out:json][timeout:$SERVER_TIMEOUT_SECONDS];" +
        "nwr$filters(around:$NEAR_RADIUS_METERS,$point)->.near;" +
        "nwr$filters(around:$SEARCH_RADIUS_METERS,$point)->.far;" +
        "node.near;out body qt $MAX_ELEMENTS_PER_PART;" +
        "wr.near;out tags center qt $MAX_ELEMENTS_PER_PART;" +
        "node.far;out body qt $MAX_ELEMENTS_PER_PART;" +
        "wr.far;out tags center qt $MAX_ELEMENTS_PER_PART;"
}

/** Where a place is, as its key holds it, so a starred or tagged place opens without asking again. */
data class PlaceKey(val elementId: String, val latitude: Double, val longitude: Double)

/** `osm:node/123@51.5101,-0.1302`: the element and the place's own position (never the user's). */
fun placeKeyValue(place: NearbyPlace): String = "osm:${place.id}@${plain(place.latitude)},${plain(place.longitude)}"

/** A key written by [placeKeyValue], or null for any other text. */
fun parsePlaceKey(value: String): PlaceKey? {
    val match = PLACE_KEY.matchEntire(value) ?: return null
    val latitude = match.groupValues[2].toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
    val longitude = match.groupValues[3].toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
    return PlaceKey(match.groupValues[1], latitude, longitude)
}

private val PLACE_KEY = Regex("""osm:((?:node|way|relation)/\d+)@(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")

fun overpassUrl(terms: String, origin: PlaceOrigin): String =
    "$OVERPASS_INTERPRETER_URL?data=" + URLEncoder.encode(overpassQuery(terms, origin), Charsets.UTF_8.name())

/** `highway` values that are a way to travel along rather than a place to go to. */
private const val ROAD_VALUES =
    "^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|service|living_street|pedestrian|" +
        "footway|cycleway|bridleway|path|track|steps|road|corridor|busway)(_link)?$"

private val lenientJson = Json { ignoreUnknownKeys = true }

/**
 * The places in an Overpass JSON answer, nearest first, each once. Null for a body that is not an
 * answer, or one with a `remark`: the server stopped early (a timeout, out of memory) and what it
 * sent may be partial, so it must not be cached as the whole answer.
 */
fun parseOverpassPlaces(json: String, origin: PlaceOrigin, language: String): List<NearbyPlace>? {
    val root = try {
        lenientJson.parseToJsonElement(json)
    } catch (_: Exception) {
        return null
    } as? JsonObject ?: return null
    if (root["remark"] != null) return null
    val elements = root["elements"] as? JsonArray ?: return null
    // The two rings overlap, so the same element can come twice.
    val places = elements.mapNotNull { element -> (element as? JsonObject)?.toPlace(origin, language) }.distinctBy { place -> place.id }
    return places.sortedWith(compareBy<NearbyPlace> { place -> place.distanceMeters }.thenBy { place -> place.name })
        .fold(mutableListOf<NearbyPlace>()) { kept, place ->
            if (kept.none { other -> other.isSamePlaceAs(place) }) kept += place
            kept
        }
}

private fun NearbyPlace.isSamePlaceAs(other: NearbyPlace): Boolean =
    name.equals(other.name, ignoreCase = true) &&
        kind == other.kind &&
        distanceMeters(latitude, longitude, other.latitude, other.longitude) < SAME_PLACE_METERS

private fun JsonObject.toPlace(origin: PlaceOrigin, language: String): NearbyPlace? {
    val type = text("type") ?: return null
    val id = text("id") ?: return null
    val tags = (this["tags"] as? JsonObject)
        ?.mapNotNull { (key, value) -> (value as? JsonPrimitive)?.content?.let { key to it } }
        ?.toMap()
        .orEmpty()
    val name = (tags["name:$language"] ?: tags["name"])?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val position = (this["center"] as? JsonObject) ?: this
    val latitude = position.text("lat")?.toDoubleOrNull() ?: return null
    val longitude = position.text("lon")?.toDoubleOrNull() ?: return null
    return NearbyPlace(
        id = "$type/$id",
        name = name,
        kind = placeKind(tags),
        latitude = latitude,
        longitude = longitude,
        distanceMeters = distanceMeters(origin.latitude, origin.longitude, latitude, longitude),
    )
}

private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.content

/** The tags that say what a place is, most telling first: a pharmacy in a shop building is a pharmacy. */
private val KIND_KEYS = listOf(
    "amenity", "shop", "tourism", "leisure", "railway", "public_transport", "aeroway", "healthcare",
    "historic", "office", "craft", "sport", "highway", "natural", "place", "building",
)

/**
 * What a place is, from its most telling tag: `amenity=fast_food` reads "Fast food". A bare
 * `yes` names the key ("Shop"). The words are OpenStreetMap's own, in English.
 */
fun placeKind(tags: Map<String, String>): String? {
    val key = KIND_KEYS.firstOrNull { candidate -> !tags[candidate].isNullOrBlank() && tags[candidate] != "no" } ?: return null
    val value = tags.getValue(key)
    val word = if (value == "yes") key else value.substringBefore(';')
    return word.replace('_', ' ').trim().replaceFirstChar { character -> character.titlecase(Locale.ROOT) }
}

private fun roundCoordinate(value: Double): Double =
    BigDecimal.valueOf(value).setScale(COORDINATE_DECIMALS, RoundingMode.HALF_UP).toDouble().let { rounded ->
        if (rounded == 0.0) 0.0 else rounded
    }

/** `51.51`, `0`, never `5.0E-4`, which Overpass does not read. */
private fun plain(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().let { text ->
    if (text == "0.0" || text == "-0") "0" else text
}
