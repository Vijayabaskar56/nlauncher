package com.vijayabaskar.nlauncher.online.rates

import com.vijayabaskar.nlauncher.commands.ExchangeRates
import com.vijayabaskar.nlauncher.online.http.HttpGet
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration

const val ECB_DAILY_RATES_URL = "https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml"

/** The ECB publishes once each working day, around 16:00 CET; twice a day catches each set. */
val RATES_REFRESH_INTERVAL: Duration = Duration.ofHours(12)

/** The feed is about 2 KB; anything far larger is not the feed. */
private const val MAX_FEED_BYTES = 64 * 1024

/**
 * The ECB's daily euro reference rates. [rates] holds the latest set for synchronous use (the
 * currency command runs on every keystroke and must not wait); [refresh] updates it.
 *
 * The feed is kept on disk. A refresh asks the network at most every [RATES_REFRESH_INTERVAL], and
 * offline or on a failure it falls back to the last feed fetched, however old.
 */
class EcbRatesSource(private val http: OnlineHttpClient) {
    private val latest = MutableStateFlow<ExchangeRates?>(null)
    private val refreshing = Mutex()

    val rates: StateFlow<ExchangeRates?> = latest.asStateFlow()

    /** Loads the cached or a fresh feed into [rates] and returns it, or the previous rates when neither reads. */
    suspend fun refresh(): ExchangeRates? = refreshing.withLock {
        val body = http.get(
            HttpGet(
                url = ECB_DAILY_RATES_URL,
                cacheTtl = RATES_REFRESH_INTERVAL,
                maxBytes = MAX_FEED_BYTES,
                accept = "application/xml, text/xml",
                useDiskCache = true,
                staleWhenUnavailable = true,
                isValid = { fetched -> !fetched.truncated && parseEcbRates(fetched.text()) != null },
            ),
        )
        val parsed = body?.let { fetched -> parseEcbRates(fetched.text()) }
        if (parsed != null) latest.value = parsed
        latest.value
    }
}
