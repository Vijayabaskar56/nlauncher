package com.vijayabaskar.nlauncher.weather

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeviceLocatorTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(LocationManager::class.java)
    private val shadow = shadowOf(manager)
    private val locator = DeviceLocator(app)

    private val london = WeatherCell.of(51.51, -0.13)
    private val paris = WeatherCell.of(48.86, 2.35)

    @Before
    fun onlyTheNetworkProviderIsOn() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        manager.allProviders.forEach { provider -> shadow.setProviderEnabled(provider, false) }
        shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        ShadowSystemClock.advanceBy(Duration.ofDays(1))
    }

    private fun fix(cell: WeatherCell, age: Duration = Duration.ZERO) = Location(LocationManager.NETWORK_PROVIDER).apply {
        latitude = cell.latitude + 0.001
        longitude = cell.longitude + 0.001
        accuracy = 100f
        time = System.currentTimeMillis() - age.toMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() - age.toNanos()
    }

    private fun knownFix(cell: WeatherCell, age: Duration) =
        shadow.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, fix(cell, age))

    private fun ask(): Deferred<WeatherCell?> =
        CoroutineScope(Dispatchers.Main.immediate).async { locator.currentCell() }.also { settle() }

    private fun settle(by: Duration = Duration.ZERO) = shadowOf(Looper.getMainLooper()).idleFor(by)

    private fun answer(cell: WeatherCell) {
        shadow.simulateLocation(fix(cell))
        settle()
    }

    @Test
    fun aRecentFixIsUsedRoundedWithoutAskingForAnother() {
        knownFix(london, age = Duration.ofMinutes(119))

        val asked = ask()

        assertTrue("no fresh fix is waited for", asked.isCompleted)
        assertEquals(london, asked.getCompleted())
    }

    @Test
    fun aStaleFixGivesWayToAFreshOne() {
        knownFix(london, age = Duration.ofHours(3))

        val asked = ask()
        assertFalse("it waits for a fresh fix", asked.isCompleted)
        answer(paris)

        assertEquals(paris, asked.getCompleted())
    }

    @Test
    fun theStaleFixStandsWhenNoFreshOneComesInTime() {
        knownFix(london, age = Duration.ofHours(3))

        val asked = ask()
        settle(by = Duration.ofSeconds(16))

        assertEquals(london, asked.getCompleted())
    }

    @Test
    fun anAskThatFoundNothingIsRepeatedOnlyAfterFiveMinutes() {
        val first = ask()
        settle(by = Duration.ofSeconds(16))
        assertNull(first.getCompleted())

        settle(by = Duration.ofMinutes(4))
        val tooSoon = ask()
        assertTrue("nothing is asked for yet", tooSoon.isCompleted)
        assertNull(tooSoon.getCompleted())

        settle(by = Duration.ofMinutes(1))
        val later = ask()
        assertFalse("it asks again", later.isCompleted)
        answer(paris)
        assertEquals(paris, later.getCompleted())
    }

    @Test
    fun withoutThePermissionThereIsNoPlace() {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)

        val asked = ask()
        settle(by = Duration.ofSeconds(16))

        assertNull(asked.getCompleted())
    }
}
