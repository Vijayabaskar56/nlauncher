package com.vijayabaskar.nlauncher.online.http

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.util.zip.GZIPOutputStream

/** Drives the real transport against a server on the loopback interface; nothing leaves the machine. */
class UrlConnectionTransportTest {
    private lateinit var server: HttpServer
    private lateinit var origin: String
    private val receivedHeaders = mutableListOf<Map<String, String>>()

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/plain") { exchange -> exchange.reply(200, "hello".toByteArray(), "text/plain; charset=utf-8") }
        server.createContext("/gzip") { exchange ->
            val packed = ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { stream -> stream.write("packed".toByteArray()) } }
            exchange.responseHeaders.add("Content-Encoding", "gzip")
            exchange.reply(200, packed.toByteArray())
        }
        server.createContext("/big") { exchange -> exchange.reply(200, ByteArray(200_000) { 'a'.code.toByte() }) }
        server.createContext("/redirect") { exchange ->
            exchange.responseHeaders.add("Location", "/plain")
            exchange.reply(302, ByteArray(0))
        }
        server.createContext("/loop") { exchange ->
            exchange.responseHeaders.add("Location", "/loop")
            exchange.reply(302, ByteArray(0))
        }
        server.createContext("/dated") { exchange ->
            exchange.responseHeaders.add("Expires", "Sun, 20 Dec 2026 10:30:00 GMT")
            exchange.responseHeaders.add("Last-Modified", "Sun, 20 Dec 2026 09:58:00 GMT")
            exchange.reply(200, "fresh".toByteArray())
        }
        server.createContext("/unchanged") { exchange ->
            exchange.responseHeaders.add("Expires", "Sun, 20 Dec 2026 11:00:00 GMT")
            exchange.reply(304, ByteArray(0))
        }
        server.createContext("/missing") { exchange -> exchange.reply(404, "not here".toByteArray()) }
        server.createContext("/slow") { exchange ->
            Thread.sleep(2_000)
            exchange.reply(200, "late".toByteArray())
        }
        server.start()
        origin = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun HttpExchange.reply(status: Int, body: ByteArray, contentType: String? = null) {
        receivedHeaders += requestHeaders.entries.associate { (name, values) -> name.lowercase() to values.joinToString(",") }
        contentType?.let { type -> responseHeaders.add("Content-Type", type) }
        sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) responseBody.use { output -> output.write(body) }
        close()
    }

    private fun get(path: String, maxBytes: Int = 1024 * 1024, readTimeout: Int = 5_000) = runBlocking {
        UrlConnectionTransport().execute(
            TransportRequest("$origin$path", mapOf("User-Agent" to "NLauncher/test", "Accept-Encoding" to "gzip"), 1_000, readTimeout, maxBytes),
        )
    }

    @Test
    fun readsABodyAndSendsTheHeaders() {
        val response = get("/plain")

        assertEquals(200, response.statusCode)
        assertEquals("hello", response.body.decodeToString())
        assertEquals("text/plain; charset=utf-8", response.contentType)
        assertEquals("NLauncher/test", receivedHeaders.single()["user-agent"])
    }

    @Test
    fun unpacksGzip() {
        assertEquals("packed", get("/gzip").body.decodeToString())
    }

    @Test
    fun stopsAtTheCap() {
        val response = get("/big", maxBytes = 64 * 1024)

        assertEquals(64 * 1024, response.body.size)
        assertTrue(response.truncated)
    }

    @Test
    fun followsARedirectAndReportsWhereItLanded() {
        val response = get("/redirect")

        assertEquals("hello", response.body.decodeToString())
        assertEquals("$origin/plain", response.finalUrl)
        assertFalse(response.truncated)
    }

    @Test(expected = IOException::class)
    fun givesUpOnARedirectLoop() {
        get("/loop")
    }

    @Test
    fun anErrorStatusComesBackWithNoBody() {
        val response = get("/missing")

        assertEquals(404, response.statusCode)
        assertEquals(0, response.body.size)
    }

    @Test(expected = SocketTimeoutException::class)
    fun aSlowServerTimesOut() {
        get("/slow", readTimeout = 200)
    }

    @Test
    fun reportsResponseHeadersByLowercaseName() {
        val response = get("/dated")

        assertEquals("Sun, 20 Dec 2026 10:30:00 GMT", response.headers["expires"])
        assertEquals("Sun, 20 Dec 2026 09:58:00 GMT", response.headers["last-modified"])
    }

    @Test
    fun notModifiedComesBackWithItsHeadersAndNoBody() {
        val response = get("/unchanged")

        assertEquals(304, response.statusCode)
        assertEquals(0, response.body.size)
        assertEquals("Sun, 20 Dec 2026 11:00:00 GMT", response.headers["expires"])
    }
}
