package com.vijayabaskar.nlauncher.ui.settings

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The "nothing hidden" note scales in, which shows as its left edge moving outwards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class HiddenAppsListTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f
    private val items = mutableStateOf(emptyList<String>())

    @Before
    fun enableAnimations() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreAnimations() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
    }

    private fun setList(start: List<String>) {
        items.value = start
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                HiddenAppsList(items = items.value, key = { it }, label = { it }, icon = {}, onUnhide = {})
            }
        }
        rule.waitForIdle()
    }

    private fun noteLeft(): Float =
        rule.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.hidden_apps_empty)).getUnclippedBoundsInRoot().left.value

    @Test
    fun theNoteIsInPlaceWhenThePageOpensEmpty() {
        setList(emptyList())
        rule.mainClock.advanceTimeByFrame()
        val first = noteLeft()
        rule.mainClock.advanceTimeBy(2_000)

        assertEquals(noteLeft(), first, 0f)
    }

    @Test
    fun theNoteStillArrivesWhenTheLastAppIsUnhidden() {
        setList(listOf("Mail"))
        rule.runOnUiThread { items.value = emptyList() }
        rule.waitForIdle()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val first = noteLeft()
        rule.mainClock.advanceTimeBy(2_000)

        assertTrue("it grows into place: $first, then ${noteLeft()}", first > noteLeft())
    }
}
