package com.vijayabaskar.nlauncher.online.http

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class BodyRulesTest {
    private fun gzip(bytes: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { stream -> stream.write(bytes) }
        return output.toByteArray()
    }

    // Reading a body

    @Test
    fun readsAPlainBodyWhole() {
        val body = readCappedBody("hello".byteInputStream(), contentEncoding = null, maxBytes = 100)

        assertEquals("hello", body.bytes.decodeToString())
        assertFalse(body.truncated)
    }

    @Test
    fun unpacksGzip() {
        val packed = gzip("hello gzip".toByteArray())

        val body = readCappedBody(packed.inputStream(), contentEncoding = "gzip", maxBytes = 100)

        assertEquals("hello gzip", body.bytes.decodeToString())
    }

    @Test
    fun gzipEncodingIgnoresCaseAndSpace() {
        val packed = gzip("x".toByteArray())

        assertEquals("x", readCappedBody(packed.inputStream(), " GZIP ", 100).bytes.decodeToString())
    }

    @Test
    fun cutsAtTheCap() {
        val body = readCappedBody(ByteArray(100_000) { 'a'.code.toByte() }.inputStream(), null, maxBytes = 64 * 1024)

        assertEquals(64 * 1024, body.bytes.size)
        assertTrue(body.truncated)
    }

    @Test
    fun aBodyOfExactlyTheCapIsNotTruncated() {
        val body = readCappedBody(ByteArray(10).inputStream(), null, maxBytes = 10)

        assertEquals(10, body.bytes.size)
        assertFalse(body.truncated)
    }

    @Test
    fun theCapCountsUnpackedBytes() {
        // A megabyte of zeros packs into about a kilobyte.
        val bomb = gzip(ByteArray(1024 * 1024))

        val body = readCappedBody(bomb.inputStream(), "gzip", maxBytes = 4096)

        assertArrayEquals(ByteArray(4096), body.bytes)
        assertTrue(body.truncated)
    }

    // Redirects

    @Test
    fun followsARelativeRedirect() {
        assertEquals("https://example.com/b", redirectTarget("https://example.com/a/x", "/b"))
    }

    @Test
    fun followsAnUpgradeToHttps() {
        assertEquals("https://example.com/", redirectTarget("http://example.com/", "https://example.com/"))
    }

    @Test
    fun refusesADowngradeToHttp() {
        assertNull(redirectTarget("https://example.com/", "http://example.com/"))
    }

    @Test
    fun refusesANonWebScheme() {
        assertNull(redirectTarget("https://example.com/", "intent://scan"))
        assertNull(redirectTarget("https://example.com/", "file:///sdcard/x"))
    }

    @Test
    fun refusesAMissingLocation() {
        assertNull(redirectTarget("https://example.com/", null))
        assertNull(redirectTarget("https://example.com/", " "))
    }

    // Content type

    @Test
    fun readsTheCharsetParameter() {
        assertEquals(Charsets.ISO_8859_1, charsetOf("text/html; charset=ISO-8859-1"))
        assertEquals(Charsets.UTF_8, charsetOf("text/html;charset=\"utf-8\""))
    }

    @Test
    fun anUnknownOrMissingCharsetIsNull() {
        assertNull(charsetOf("text/html"))
        assertNull(charsetOf("text/html; charset=nonsense-9"))
        assertNull(charsetOf(null))
    }

    @Test
    fun readsTheMediaType() {
        assertEquals("text/html", mediaTypeOf("Text/HTML; charset=utf-8"))
        assertNull(mediaTypeOf(" "))
    }
}
