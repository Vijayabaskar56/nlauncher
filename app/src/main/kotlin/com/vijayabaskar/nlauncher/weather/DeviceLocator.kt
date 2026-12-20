package com.vijayabaskar.nlauncher.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import kotlin.coroutines.resume

/** A last-known fix older than this is not trusted to say where the phone is; a fresh one is asked for. */
private val STALE_FIX: Duration = Duration.ofHours(2)

/** After a fresh fix, the next is asked for at most this long later, however often Home shows. */
private val FRESH_FIX_INTERVAL: Duration = Duration.ofMinutes(30)

/** After an ask that found nothing, the next may come this much sooner, so a phone that just found its place shows it. */
private val NO_FIX_RETRY: Duration = Duration.ofMinutes(5)

private const val FRESH_FIX_TIMEOUT_MS = 15_000L
private const val TAG = "NLauncherWeather"

/**
 * The phone's coarse location from the platform's [LocationManager], with no Play Services. Asks
 * for `ACCESS_COARSE_LOCATION` only; the caller checks it is granted. Every fix is rounded to a
 * [WeatherCell] before it leaves this class, and nothing is stored.
 */
class DeviceLocator(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager = ContextCompat.getSystemService(appContext, LocationManager::class.java)
    private var nextFreshAsk = 0L

    /**
     * The newest last-known fix across every enabled provider, or one fresh fix when none is recent
     * (at most every [FRESH_FIX_INTERVAL]). Null without a location or the permission.
     */
    suspend fun currentCell(): WeatherCell? {
        val manager = locationManager ?: return null
        val known = newestKnownFix(manager)
        val knownIsRecent = known != null && ageOf(known) < STALE_FIX
        val mayAskAgain = SystemClock.elapsedRealtime() >= nextFreshAsk
        val fix = if (!knownIsRecent && mayAskAgain) {
            val fresh = freshFix(manager)
            val wait = if (fresh != null) FRESH_FIX_INTERVAL else NO_FIX_RETRY
            nextFreshAsk = SystemClock.elapsedRealtime() + wait.toMillis()
            fresh ?: known
        } else {
            known
        }
        return fix?.let { location -> WeatherCell.ofOrNull(location.latitude, location.longitude) }
    }

    @SuppressLint("MissingPermission") // Each provider is tried under a SecurityException guard.
    private fun newestKnownFix(manager: LocationManager): Location? = providers(manager)
        .mapNotNull { provider ->
            try {
                manager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                // Below Android 12 a coarse-only app may not read the GPS provider.
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        .maxByOrNull { location -> location.elapsedRealtimeNanos }

    private fun providers(manager: LocationManager): List<String> = try {
        manager.getProviders(true)
    } catch (_: SecurityException) {
        emptyList()
    }

    /**
     * One fix from the enabled providers a coarse app may use, best first: one that answers
     * nothing passes to the next, all within [FRESH_FIX_TIMEOUT_MS].
     */
    @SuppressLint("MissingPermission")
    private suspend fun freshFix(manager: LocationManager): Location? {
        val enabled = providers(manager)
        val candidates = FIX_PROVIDERS.filter { name -> name in enabled }
        return withTimeoutOrNull(FRESH_FIX_TIMEOUT_MS) {
            candidates.firstNotNullOfOrNull { provider -> fixFrom(manager, provider) }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fixFrom(manager: LocationManager, provider: String): Location? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) currentLocation(manager, provider) else singleUpdate(manager, provider)
    } catch (error: SecurityException) {
        Log.w(TAG, "Location refused: ${error.javaClass.name}")
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    @SuppressLint("MissingPermission")
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private suspend fun currentLocation(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { continuation ->
            val cancel = CancellationSignal()
            continuation.invokeOnCancellation { cancel.cancel() }
            manager.getCurrentLocation(provider, cancel, ContextCompat.getMainExecutor(appContext)) { location ->
                if (continuation.isActive) continuation.resume(location)
            }
        }

    @Suppress("DEPRECATION") // requestSingleUpdate is the only one-shot request before Android 11.
    @SuppressLint("MissingPermission")
    private suspend fun singleUpdate(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { continuation ->
            val listener = LocationListener { location -> if (continuation.isActive) continuation.resume(location) }
            continuation.invokeOnCancellation { manager.removeUpdates(listener) }
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
        }

    private fun ageOf(location: Location): Duration =
        Duration.ofNanos(SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos)

    private companion object {
        /**
         * `fused` exists from Android 12; network suits a coarse fix; GPS is what the emulator's
         * `geo fix` feeds. The passive provider cannot be asked for a fix, only read.
         */
        val FIX_PROVIDERS = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
    }
}
