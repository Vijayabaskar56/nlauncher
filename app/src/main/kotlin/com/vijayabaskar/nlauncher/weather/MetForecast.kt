package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.settings.WeatherPlace
import com.vijayabaskar.nlauncher.settings.formatCoordinate
import com.vijayabaskar.nlauncher.settings.roundCoordinate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.time.Instant

/**
 * The project's public page, added to the User-Agent for services whose terms ask a client to say
 * who it is and how to reach its makers (MET Norway, Nominatim). It names the app, not the user.
 */
const val PROJECT_URL = "https://github.com/Vijayabaskar56/nlauncher"

private const val MET_COMPACT_URL = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
private const val YR_FORECAST_URL = "https://www.yr.no/en/forecast/daily-table/"

/**
 * A square about a kilometre across: a location rounded to two decimals. Only a cell ever leaves
 * the phone or reaches the disk, and it is the forecast's cache key, so moving inside it costs no
 * request.
 */
@Serializable
data class WeatherCell private constructor(val latitude: Double, val longitude: Double) {
    /** `51.51,-0.13` */
    val key: String get() = "${formatCoordinate(latitude)},${formatCoordinate(longitude)}"

    companion object {
        fun of(latitude: Double, longitude: Double): WeatherCell =
            requireNotNull(ofOrNull(latitude, longitude)) { "Not a place on Earth: $latitude, $longitude" }

        fun ofOrNull(latitude: Double, longitude: Double): WeatherCell? {
            val onEarth = latitude in -WeatherPlace.MAX_LATITUDE..WeatherPlace.MAX_LATITUDE &&
                longitude in -WeatherPlace.MAX_LONGITUDE..WeatherPlace.MAX_LONGITUDE
            if (!onEarth) return null
            return WeatherCell(roundCoordinate(latitude), roundCoordinate(longitude))
        }

        fun of(place: WeatherPlace): WeatherCell = of(place.latitude, place.longitude)
    }
}

/** MET Norway's compact forecast for [cell]. It needs no key, only a User-Agent that names the app. */
fun metForecastUrl(cell: WeatherCell): String =
    "$MET_COMPACT_URL?lat=${formatCoordinate(cell.latitude)}&lon=${formatCoordinate(cell.longitude)}"

/** MET's own forecast page for [cell] on yr.no, for a tap when no weather app is installed. */
fun yrForecastUrl(cell: WeatherCell): String = "$YR_FORECAST_URL${cell.key}"

/** One step of the forecast: the temperature at [time] and what the hours after it hold. */
data class ForecastPoint(
    val time: Instant,
    val temperatureC: Double,
    /** Present for about the first 60 hours, where steps are an hour apart. */
    val nextHourSymbol: String?,
    val nextSixHoursSymbol: String?,
    val nextTwelveHoursSymbol: String?,
) {
    /** The shortest outlook this step has, which best says what it is like now. */
    val nearestSymbol: String? get() = nextHourSymbol ?: nextSixHoursSymbol ?: nextTwelveHoursSymbol
}

data class Forecast(val updatedAt: Instant?, val points: List<ForecastPoint>)

private val lenientJson = Json { ignoreUnknownKeys = true }

/**
 * The steps of a Locationforecast 2.0 `compact` body in time order, or null when the text is not a
 * forecast or holds no step with a temperature. Read as a tree, so a field MET adds or drops costs
 * only that field.
 */
fun parseMetForecast(json: String): Forecast? {
    val root = try {
        lenientJson.parseToJsonElement(json)
    } catch (_: Exception) {
        return null
    }
    val properties = (root as? JsonObject)?.obj("properties") ?: return null
    val series = properties["timeseries"] as? JsonArray ?: return null
    val points = series.mapNotNull { step -> (step as? JsonObject)?.toPoint() }.sortedBy { point -> point.time }
    if (points.isEmpty()) return null
    val updatedAt = properties.obj("meta")?.string("updated_at")?.let(::instantOrNull)
    return Forecast(updatedAt, points)
}

private fun JsonObject.toPoint(): ForecastPoint? {
    val time = string("time")?.let(::instantOrNull) ?: return null
    val data = obj("data") ?: return null
    val temperature = data.obj("instant")?.obj("details")?.double("air_temperature") ?: return null
    return ForecastPoint(
        time = time,
        temperatureC = temperature,
        nextHourSymbol = data.symbol("next_1_hours"),
        nextSixHoursSymbol = data.symbol("next_6_hours"),
        nextTwelveHoursSymbol = data.symbol("next_12_hours"),
    )
}

private fun JsonObject.symbol(period: String): String? = obj(period)?.obj("summary")?.string("symbol_code")

private fun JsonObject.obj(name: String): JsonObject? = this[name] as? JsonObject

private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content

private fun JsonObject.double(name: String): Double? =
    (this[name] as? JsonPrimitive)?.doubleOrNull?.takeIf { value -> value.isFinite() }

private fun instantOrNull(text: String): Instant? = try {
    Instant.parse(text)
} catch (_: Exception) {
    null
}
