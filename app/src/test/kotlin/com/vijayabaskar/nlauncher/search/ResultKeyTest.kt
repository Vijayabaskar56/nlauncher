package com.vijayabaskar.nlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResultKeyTest {
    @Test
    fun everyKindRoundTrips() {
        ResultKind.entries.forEach { kind ->
            val key = ResultKey(kind, "value-of-$kind")
            assertEquals(key, ResultKey.parse(key.serialized))
        }
    }

    @Test
    fun anAppKeyCarriesTheAppIdUnchanged() {
        val appId = "com.example/com.example.Main\$Alias:1@10"
        val key = ResultKey.parse(ResultKey(ResultKind.App, appId).serialized)
        assertEquals(appId, key?.value)
    }

    @Test
    fun aValueMayHoldTheSeparator() {
        val value = "content://media/external/files:42:x"
        assertEquals(value, ResultKey.parse(ResultKey(ResultKind.File, value).serialized)?.value)
    }

    @Test
    fun theSerialisedFormIsVersionedAndReadable() {
        assertEquals("1:contact:0r1-ABC", ResultKey(ResultKind.Contact, "0r1-ABC").serialized)
    }

    @Test
    fun aKeyFromANewerFormatIsNotRead() {
        assertNull(ResultKey.parse("2:app:com.example/.Main@0"))
    }

    @Test
    fun anUnknownKindIsNotRead() {
        assertNull(ResultKey.parse("1:hologram:abc"))
    }

    @Test
    fun textThatIsNoKeyIsNotRead() {
        listOf("", "1", "1:", "1:app", "1:app:", "x:app:a", "app:a").forEach { text ->
            assertNull("\"$text\" read as a key", ResultKey.parse(text))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun anEmptyValueIsRefused() {
        ResultKey(ResultKind.App, "")
    }

    @Test
    fun kindTokensAreDistinct() {
        val tokens = ResultKind.entries.map(ResultKind::token)
        assertEquals(tokens.size, tokens.toSet().size)
    }
}
