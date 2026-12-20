package com.vijayabaskar.nlauncher.online.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class OverpassPlacesTest {
    private val origin = PlaceOrigin(51.51, -0.13)
    private val fixture = javaClass.getResource("/online/overpass-cafe.json")!!.readText()

    // What the typed text becomes inside the query

    @Test
    fun termsNeedThreeCharacters() {
        assertNull(placeSearchTerms("ca"))
        assertNull(placeSearchTerms("  c a "))
        assertEquals("caf", placeSearchTerms("caf"))
    }

    @Test
    fun termsFoldSpaces() {
        assertEquals("pret a manger", placeSearchTerms("  pret   a\tmanger "))
    }

    @Test
    fun anythingButLettersDigitsAndSpacesMatchesAnyCharacter() {
        // A quote, a backslash or a regex character can never end the string or change the pattern.
        assertEquals("st. paul.s", placeSearchTerms("st. paul's"))
        assertEquals("a....b", placeSearchTerms("a\"\\[*b"))
        assertEquals("x..y", placeSearchTerms("x);y"))
    }

    @Test
    fun termsKeepLettersOfEveryScript() {
        assertEquals("café zürich", placeSearchTerms("Café Zürich"))
        assertEquals("東京駅", placeSearchTerms("東京駅"))
    }

    @Test
    fun queryLooksAroundTheRoundedOrigin() {
        val query = overpassQuery("cafe", origin)

        assertTrue(query, query.contains("""["name"~"cafe",i]"""))
        assertTrue(query, query.contains("(around:$SEARCH_RADIUS_METERS,51.51,-0.13)"))
        assertTrue(query, query.startsWith("[out:json][timeout:"))
    }

    @Test
    fun nodesKeepTheirCoordinatesAndAreasGetACentre() {
        // `out tags` prints no coordinates, so nodes need `out body`; `center` gives ways and relations a point.
        val query = overpassQuery("cafe", origin)

        assertTrue(query, query.contains("node.near;out body"))
        assertTrue(query, query.contains("node.far;out body"))
        assertTrue(query, query.contains("wr.near;out tags center"))
        assertTrue(query, query.contains("wr.far;out tags center"))
    }

    @Test
    fun theNearRingIsAskedForOnItsOwn() {
        // A count limit cuts before any order by distance, so the nearby ring gets its own share.
        val query = overpassQuery("cafe", origin)

        assertTrue(query, query.contains("(around:$NEAR_RADIUS_METERS,51.51,-0.13)->.near"))
        assertTrue(query, query.contains("(around:$SEARCH_RADIUS_METERS,51.51,-0.13)->.far"))
    }

    @Test
    fun anElementInBothRingsShowsOnce() {
        val twice = """{"elements":[
            {"type":"node","id":7,"lat":51.5101,"lon":-0.1302,"tags":{"name":"Kiosk","amenity":"cafe"}},
            {"type":"node","id":7,"lat":51.5101,"lon":-0.1302,"tags":{"name":"Kiosk","amenity":"cafe"}}
        ]}"""

        assertEquals(1, parseOverpassPlaces(twice, origin, language = "en")!!.size)
    }

    @Test
    fun queryLeavesOutRoadsAndBoundaries() {
        val query = overpassQuery("high", origin)

        assertTrue(query, query.contains("""["highway"!~"^(motorway|"""))
        assertTrue(query, query.contains("""[!"boundary"]"""))
    }

    @Test
    fun originIsRoundedToTwoDecimalsBeforeItLeaves() {
        val precise = PlaceOrigin.rounded(51.507351, -0.127758)

        assertEquals(PlaceOrigin(51.51, -0.13), precise)
        assertTrue(overpassQuery("cafe", precise).contains("(around:$SEARCH_RADIUS_METERS,51.51,-0.13)"))
    }

    @Test
    fun originPrintsPlainDecimals() {
        assertTrue(overpassQuery("cafe", PlaceOrigin.rounded(0.0001, -0.0004)).contains("(around:$SEARCH_RADIUS_METERS,0,0)"))
        assertTrue(overpassQuery("cafe", PlaceOrigin.rounded(48.5, 2.3)).contains("(around:$SEARCH_RADIUS_METERS,48.5,2.3)"))
        assertFalse(overpassQuery("cafe", PlaceOrigin.rounded(0.01, 0.01)).contains("E-"))
    }

    @Test
    fun urlCarriesTheQueryEncoded() {
        val url = overpassUrl("cafe", origin)

        assertTrue(url, url.startsWith("$OVERPASS_INTERPRETER_URL?data="))
        val data = URLDecoder.decode(url.substringAfter("data="), "UTF-8")
        assertEquals(overpassQuery("cafe", origin), data)
    }

    // Reading the answer

    @Test
    fun readsNodesAndWaysByTheirCentre() {
        val places = parseOverpassPlaces(fixture, origin, language = "en")!!

        assertEquals(
            listOf("Caffè Nero", "Café in the Crypt", "Covent Garden Cafe Market"),
            places.map(NearbyPlace::name),
        )
        val crypt = places.single { place -> place.name == "Café in the Crypt" }
        assertEquals("way/2002", crypt.id)
        assertEquals(51.5087, crypt.latitude, 1e-9)
        assertEquals(-0.1268, crypt.longitude, 1e-9)
    }

    @Test
    fun nearestComesFirst() {
        val places = parseOverpassPlaces(fixture, origin, language = "en")!!

        assertEquals(places.sortedBy(NearbyPlace::distanceMeters), places)
    }

    @Test
    fun aPlaceWithoutANameOrPositionIsSkipped() {
        val places = parseOverpassPlaces(fixture, origin, language = "en")!!

        assertTrue(places.none { place -> place.id == "node/3003" || place.id == "relation/4004" })
    }

    @Test
    fun theSamePlaceMappedTwiceShowsOnce() {
        // The fixture maps Caffè Nero as a node and as the building around it.
        val places = parseOverpassPlaces(fixture, origin, language = "en")!!

        assertEquals(1, places.count { place -> place.name == "Caffè Nero" })
    }

    @Test
    fun prefersTheNameInTheUsersLanguage() {
        val places = parseOverpassPlaces(fixture, origin, language = "fr")!!

        assertTrue(places.map(NearbyPlace::name).toString(), "Café de la Crypte" in places.map(NearbyPlace::name))
    }

    @Test
    fun aRemarkMeansTheServerGaveUp() {
        val timedOut = """{"elements":[],"remark":"runtime error: Query timed out in \"query\" at line 2 after 5 seconds."}"""

        assertNull(parseOverpassPlaces(timedOut, origin, language = "en"))
    }

    @Test
    fun aBodyThatIsNotAnAnswerIsAFailure() {
        assertNull(parseOverpassPlaces("<html>busy</html>", origin, language = "en"))
        assertNull(parseOverpassPlaces("""{"version":0.6}""", origin, language = "en"))
    }

    @Test
    fun anEmptyAnswerIsNoPlaces() {
        assertEquals(emptyList<NearbyPlace>(), parseOverpassPlaces("""{"elements":[]}""", origin, language = "en"))
    }

    // What kind of place it is

    @Test
    fun kindComesFromTheMainTag() {
        assertEquals("Cafe", placeKind(mapOf("amenity" to "cafe")))
        assertEquals("Fast food", placeKind(mapOf("amenity" to "fast_food")))
        assertEquals("Supermarket", placeKind(mapOf("shop" to "supermarket", "building" to "yes")))
        assertEquals("Museum", placeKind(mapOf("tourism" to "museum")))
    }

    @Test
    fun aBareYesNamesTheKey() {
        assertEquals("Shop", placeKind(mapOf("shop" to "yes")))
    }

    @Test
    fun amenityWinsOverABuilding() {
        assertEquals("Pharmacy", placeKind(mapOf("building" to "retail", "amenity" to "pharmacy")))
    }

    @Test
    fun stationsReadAsStations() {
        assertEquals("Station", placeKind(mapOf("railway" to "station")))
        assertEquals("Station", placeKind(mapOf("public_transport" to "station")))
        assertEquals("Bus stop", placeKind(mapOf("highway" to "bus_stop")))
    }

    @Test
    fun aPlaceOfNoKnownKindHasNone() {
        assertNull(placeKind(mapOf("name" to "Somewhere", "source" to "survey")))
    }

    // A place's key

    @Test
    fun aPlaceKeyHoldsItsOwnPosition() {
        val place = NearbyPlace("node/1001", "Caffè Nero", "Cafe", 51.5101, -0.1302, 17.0)

        assertEquals("osm:node/1001@51.5101,-0.1302", placeKeyValue(place))
        assertEquals(PlaceKey("node/1001", 51.5101, -0.1302), parsePlaceKey(placeKeyValue(place)))
    }

    @Test
    fun aKeyThatIsNotAPlaceReadsAsNothing() {
        assertNull(parsePlaceKey("osm:node/1"))
        assertNull(parsePlaceKey("osm:node/1@91,0"))
        assertNull(parsePlaceKey("https://example.com@1,2"))
    }
}
