package com.vijayabaskar.nlauncher.online.places

import android.content.Context
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.search.PlaceItem
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.SearchProvider
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.OnlineServices
import com.vijayabaskar.nlauncher.ui.PlaceResult
import com.vijayabaskar.nlauncher.weather.DeviceLocator
import com.vijayabaskar.nlauncher.weather.WeatherCell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Each row is a name, a kind and a distance; more would push the apps off the first screen. */
private const val PLACE_ROWS = 3

/** Longer than the other online sources: a place name is usually a word or two, typed with a pause. */
private const val PLACES_DEBOUNCE_MS = 500L

/** Overpass is slower than Wikipedia, and holds a request up to its own timeout under load. */
private const val PLACES_TIMEOUT_MS = 6_000L

/** How long a search waits for a location before it uses the last one, or shows nothing. */
private const val LOCATION_WAIT_MS = 1_500L

/** A cell this recent answers without asking the locator again. */
private const val CELL_REUSE_MS = 5 * 60_000L

/**
 * Places near the user from OpenStreetMap. Runs only with online results, its own switch and
 * coarse location on; what leaves the phone is the typed name and the user's cell, rounded to two
 * decimals.
 */
internal class PlacesProvider(context: Context, services: OnlineServices) : SearchProvider<LauncherResult>, AutoCloseable {
    private val appContext = context.applicationContext
    private val source = PlacesSource(services.http)
    private val location = PlacesLocation(DeviceLocator(appContext))

    override val id = SearchProviderId.Places
    override val debounceMs: Long get() = PLACES_DEBOUNCE_MS
    override val timeoutMs: Long get() = PLACES_TIMEOUT_MS

    override suspend fun search(query: String): ProviderOutput<LauncherResult> {
        if (placeSearchTerms(query) == null) return ProviderOutput.empty()
        val cell = location.cell() ?: return ProviderOutput.empty()
        val locale = Locale.getDefault()
        val origin = PlaceOrigin.rounded(cell.latitude, cell.longitude)
        val places = source.search(query, origin, locale.language) ?: return ProviderOutput.empty()
        val system = distanceSystemFor(locale.country)
        return ProviderOutput.Ranked(places.take(PLACE_ROWS).map { place -> placeResultOf(place, system, locale) })
    }

    override fun close() = location.close()

    private fun placeResultOf(place: NearbyPlace, system: DistanceSystem, locale: Locale): PlaceResult {
        val distance = formatDistance(place.distanceMeters, system, locale)
        val detail = place.kind?.let { kind -> appContext.getString(R.string.provider_detail_pair, kind, distance) } ?: distance
        return PlaceResult(
            PlaceItem(
                placeId = placeKeyValue(place),
                name = place.name,
                latitude = place.latitude,
                longitude = place.longitude,
                detail = detail,
            ),
        )
    }
}

/**
 * The user's cell for places. A fresh fix can take seconds, longer than a search may wait, so the
 * locator runs in this holder's own scope: a search waits [LOCATION_WAIT_MS] for it, and a later
 * search picks up what it found. Only the rounded cell is kept, in memory.
 */
private class PlacesLocation(private val locator: DeviceLocator) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastCell: WeatherCell? = null
    private var lastCellAtMs = 0L
    private var pending: Deferred<WeatherCell?>? = null

    suspend fun cell(): WeatherCell? {
        val now = System.currentTimeMillis()
        val known = synchronized(this) { lastCell?.takeIf { now - lastCellAtMs < CELL_REUSE_MS } }
        if (known != null) return known
        val lookup = synchronized(this) {
            pending?.takeIf { job -> job.isActive } ?: scope.async {
                locator.currentCell()?.also { found ->
                    synchronized(this@PlacesLocation) {
                        lastCell = found
                        lastCellAtMs = System.currentTimeMillis()
                    }
                }
            }.also { started -> pending = started }
        }
        return withTimeoutOrNull(LOCATION_WAIT_MS) { lookup.await() } ?: synchronized(this) { lastCell }
    }

    override fun close() = scope.cancel()
}
