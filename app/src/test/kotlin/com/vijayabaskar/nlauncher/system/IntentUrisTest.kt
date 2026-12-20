package com.vijayabaskar.nlauncher.system

import org.junit.Assert.assertEquals
import org.junit.Test

class IntentUrisTest {
    @Test
    fun aNumberKeepsItsDigitsAndPlusAndDropsTheRest() {
        assertEquals("tel:+4412345678", telUri("+44 (1234) 56-78"))
        assertEquals("smsto:5551234", smsUri("555 1234"))
    }

    @Test
    fun aDialPadCodeKeepsItsStarAndHash() {
        assertEquals("tel:*%2306%23", telUri("*#06#"))
    }

    @Test
    fun anAddressIsEncodedInAMailtoUri() {
        assertEquals("mailto:maya%2Bwork@example.com", mailtoUri("maya+work@example.com"))
    }

    @Test
    fun aPlaceNameIsSearchedFromNowhereInParticular() {
        assertEquals("geo:0,0?q=Caf%C3%A9%20Nero%2C%20London", geoUri("Café Nero, London"))
    }

    @Test
    fun aPointIsPinnedWithItsLabel() {
        assertEquals("geo:51.5,-0.12?q=51.5,-0.12(Big%20Ben)", geoUri("Big Ben", latitude = 51.5, longitude = -0.12))
    }

    @Test
    fun aPointWithoutALabelIsPinnedBare() {
        assertEquals("geo:1,2?q=1,2", geoUri("", latitude = 1.0, longitude = 2.0))
    }

    @Test
    fun aPointNearZeroIsWrittenInPlainDecimals() {
        assertEquals("geo:51.4779,-0.0005?q=51.4779,-0.0005", geoUri("", latitude = 51.4779, longitude = -0.0005))
    }

    @Test
    fun directionsGoToThePoint() {
        assertEquals("google.navigation:q=51.4779,-0.0005", navigationUri(latitude = 51.4779, longitude = -0.0005))
    }

    @Test
    fun aSharedPlaceIsItsNameAndAMapLink() {
        assertEquals(
            "Café in the Crypt\nhttps://www.openstreetmap.org/?mlat=51.5087&mlon=-0.1268#map=18/51.5087/-0.1268",
            placeShareText("Café in the Crypt", latitude = 51.5087, longitude = -0.1268),
        )
    }
}
