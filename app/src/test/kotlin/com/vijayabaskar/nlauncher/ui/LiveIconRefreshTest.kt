package com.vijayabaskar.nlauncher.ui

import android.graphics.Bitmap
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vijayabaskar.nlauncher.icons.LiveIconExpiry
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A live icon (the clock's) is asked for again once it goes stale, and only while the launcher is resumed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveIconRefreshTest {
    @get:Rule
    val rule = createComposeRule()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private fun icon(): ImageBitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImageBitmap()

    private var loads = 0

    private fun show(owner: Owner) {
        val stale = icon().also { LiveIconExpiry.mark(it, System.currentTimeMillis() + MINUTE_MS) }
        val fresh = icon()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                AsyncIcon(key = "clock", size = 24.dp, load = { _ -> loads++.let { count -> if (count == 0) stale else fresh } })
            }
        }
        rule.mainClock.advanceTimeBy(FRAME_MS)
    }

    @Test
    fun aStaleLiveIconIsLoadedAgain() {
        val owner = Owner()
        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        show(owner)
        assertEquals(1, loads)

        rule.mainClock.advanceTimeBy(MINUTE_MS + FRAME_MS)

        assertEquals(2, loads)
    }

    @Test
    fun aPausedLauncherDoesNotTick() {
        val owner = Owner()
        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        show(owner)

        rule.mainClock.advanceTimeBy(2 * MINUTE_MS)
        assertEquals(1, loads)

        rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        rule.mainClock.advanceTimeBy(MINUTE_MS + FRAME_MS)
        assertEquals(2, loads)
    }

    @Test
    fun aStyleChangeKeepsTheIconUntilTheNewOneLoads() {
        val inMemory = icon()
        var style by mutableStateOf("plain")
        rule.setContent {
            AsyncIcon(
                key = style,
                size = 24.dp,
                load = { awaitCancellation() },
                cached = { if (style == "plain") inMemory else null },
                placeholder = { Text("blank") },
            )
        }
        rule.onNodeWithText("blank").assertDoesNotExist()

        style = "themed"
        rule.waitForIdle()

        rule.onNodeWithText("blank").assertDoesNotExist()
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val FRAME_MS = 100L
    }
}
