package com.vijayabaskar.nlauncher.weather

import com.vijayabaskar.nlauncher.settings.WeatherPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceSearchTest {
    private val springfield = javaClass.getResource("/weather/nominatim-springfield.json")!!.readText()

    @Test
    fun theSearchAsksForTownsOnlyInTheUsersLanguage() {
        assertEquals(
            "https://nominatim.openstreetmap.org/search?q=San+Jos%C3%A9&format=jsonv2&limit=5&featureType=settlement&accept-language=es",
            nominatimSearchUrl("  San José ", "es"),
        )
    }

    @Test
    fun eachMatchKeepsItsNameAndARoundedCellAndSaysWhereItIs() {
        val matches = parseNominatimPlaces(springfield)

        assertEquals(5, matches.size)
        val first = matches.first()
        assertEquals(WeatherPlace("Springfield, United States", 39.80, -89.64), first.place)
        assertEquals("Springfield", first.title)
        assertEquals("Sangamon County, Illinois, United States", first.detail)
    }

    @Test
    fun aMatchWithoutANameOrValidCoordinatesIsSkipped() {
        val json = """
            [{"name":"","display_name":"Nowhere","lat":"1","lon":"2"},
             {"name":"Atlantis","display_name":"Atlantis","lat":"95","lon":"2"},
             {"name":"Lyon","display_name":"Lyon, Rhône, France","lat":"45.7578","lon":"4.8320"}]
        """.trimIndent()

        assertEquals(listOf("Lyon, France"), parseNominatimPlaces(json).map { match -> match.place.name })
    }

    @Test
    fun anythingButAListIsNoMatches() {
        assertTrue(parseNominatimPlaces("""{"error":"rate limited"}""").isEmpty())
        assertTrue(parseNominatimPlaces("<html></html>").isEmpty())
    }

    @Test
    fun typedCoordinatesNeedNoSearchAndAreRounded() {
        assertEquals(WeatherPlace("13.08, 80.27", 13.08, 80.27), typedCoordinates("13.0827, 80.2707"))
        assertEquals(WeatherPlace("-33.87, 151.21", -33.87, 151.21), typedCoordinates("-33.8688 151.2093"))
        assertEquals(WeatherPlace("48.86, 2.35", 48.86, 2.35), typedCoordinates("geo:48.8566,2.3522"))
    }

    @Test
    fun aCityNameOrOutOfRangeNumbersAreNotCoordinates() {
        assertNull(typedCoordinates("Chennai"))
        assertNull(typedCoordinates("95, 10"))
        assertNull(typedCoordinates("13"))
        assertNull(typedCoordinates("Route 66, 2"))
    }

    @Test
    fun aStoredPlaceIsRoundedAndCheckedWhenRead() {
        assertEquals(WeatherPlace("Lyon", 45.76, 4.83), WeatherPlace("Lyon", 45.7578, 4.8320).sanitizedOrNull())
        assertNull(WeatherPlace("Nowhere", 120.0, 4.0).sanitizedOrNull())
        assertEquals(WeatherPlace("13.08, 80.27", 13.08, 80.27), WeatherPlace("  ", 13.08, 80.27).sanitizedOrNull())
    }
}
