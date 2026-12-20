package com.vijayabaskar.nlauncher

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import java.util.Collections
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/**
 * Starts the real [LauncherActivity], with every CompositionLocal it provides in its real order,
 * and checks that Home composed. The unit tests render screens with hand-built providers, so a
 * provider moved outside the theme passed them all while every real launch crashed (merge 552abd9:
 * "LauncherTheme was read outside NLauncherTheme"). Only starting the activity catches that.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class LauncherLaunchTest {
    @get:Rule
    val compose = createAndroidComposeRule<LauncherActivity>()

    /** A crash outside composition reaches the thread's handler, not the test: collect it. */
    private val uncaught = Collections.synchronizedList(mutableListOf<Throwable>())
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    @Before
    fun catchCrashes() {
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error -> uncaught += error }
    }

    @After
    fun restoreHandler() {
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
    }

    @Test
    fun launchComposesHome() {
        // Settings load from DataStore off the main thread; until then the activity draws nothing.
        // The wait is generous: inside the full gate, on a loaded machine, the launch takes far
        // longer than alone, and a passing run returns as soon as Home shows.
        val waited = runCatching {
            compose.waitUntil(timeoutMillis = 60_000) { crashes().isNotEmpty() || homeShown() }
        }
        crashes().firstOrNull()?.let { throw AssertionError("The launcher crashed while starting: $it", it) }
        waited.getOrThrow()
        check(homeShown()) { "Home did not compose: no \"Open search\" node" }
    }

    /**
     * Uncaught errors, plus composition errors. The debug build runs HotSwan, which turns on
     * Compose live edit: the recomposer then logs a composition error under ComposeInternal and
     * keeps going instead of throwing it, so the test would otherwise only see a blank screen.
     */
    private fun crashes(): List<Throwable> =
        uncaught.toList() + ShadowLog.getLogsForTag("ComposeInternal").mapNotNull { it.throwable }

    private fun homeShown(): Boolean =
        compose.onAllNodesWithContentDescription("Open search").fetchSemanticsNodes().isNotEmpty()
}
