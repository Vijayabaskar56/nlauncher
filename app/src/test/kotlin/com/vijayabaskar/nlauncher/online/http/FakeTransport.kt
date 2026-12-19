package com.vijayabaskar.nlauncher.online.http

import java.time.Duration
import java.time.Instant

/** A transport that answers with [respond] and records every request it was sent. */
class FakeTransport(
    var respond: suspend (TransportRequest) -> TransportResponse = { request -> ok(request, "body") },
) : HttpTransport {
    val requests = mutableListOf<TransportRequest>()

    override suspend fun execute(request: TransportRequest): TransportResponse {
        requests += request
        return respond(request)
    }

    companion object {
        fun ok(request: TransportRequest, body: String, contentType: String? = "text/plain; charset=utf-8") =
            TransportResponse(200, contentType, body.toByteArray(), request.url, truncated = false)

        fun status(request: TransportRequest, code: Int) =
            TransportResponse(code, null, ByteArray(0), request.url, truncated = false)
    }
}

/** A clock the test moves by hand. */
class TestClock(var instant: Instant = Instant.parse("2026-12-20T10:00:00Z")) {
    fun advance(by: Duration) {
        instant += by
    }
}
