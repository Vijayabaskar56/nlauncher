package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class RowCountTest {
    @get:Rule
    val rule = createComposeRule()

    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    private fun app(label: String) = AppResult(
        InstalledApp(
            component = ComponentName("com.example.${label.lowercase()}", ".Main"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = label,
        ),
    )

    private fun showRows(vararg rows: Triple<String, Int, Boolean>, dial: () -> Float = { 0f }) {
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                CompositionLocalProvider(LocalDialFraction provides dial) {
                    Column {
                        rows.forEach { (label, count, isTop) ->
                            ProductionResultRow(
                                result = app(label),
                                isHighlighted = isTop,
                                topHit = isTop,
                                icons = icons,
                                iconStyleKey = 0,
                                badgeCount = count,
                                onLaunch = { _, _ -> },
                                onShowActions = {},
                            )
                        }
                    }
                }
            }
        }
    }

    private fun boundsOfCount(spoken: String) =
        rule.onNodeWithContentDescription(spoken, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun boundsOfTitle(title: String) = rule.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test
    fun theLabelIsTheCountUpTo99() {
        assertNull(rowCountLabel(0))
        assertNull(rowCountLabel(-1))
        assertEquals("1", rowCountLabel(1))
        assertEquals("10", rowCountLabel(10))
        assertEquals("99", rowCountLabel(99))
        assertEquals("99+", rowCountLabel(100))
        assertEquals("99+", rowCountLabel(1_280))
    }

    @Test
    fun countsLineUpAtTheEndAndNamesKeepTheirPlace() {
        showRows(Triple("Beeper", 1, false), Triple("Clock", 0, false), Triple("Messages", 128, false))
        val one = boundsOfCount("1 notification")
        val many = boundsOfCount("More than 99 notifications")
        assertEquals(one.right, many.right, 0.6f)
        assertTrue(one.left > many.left)
        assertEquals(boundsOfTitle("Clock").left, boundsOfTitle("Beeper").left, 0f)
        assertEquals(boundsOfTitle("Clock").left, boundsOfTitle("Messages").left, 0f)
    }

    @Test
    fun theLitRowsCountStandsAtTheEndLikeAnyOther() {
        showRows(Triple("Messages", 12, true), Triple("Mail", 4, false))
        // The search field's button is the one place that shows what Enter does.
        assertEquals(boundsOfCount("4 notifications").right, boundsOfCount("12 notifications").right, 0.6f)
    }

    @Test
    fun theRowSpeaksItsCount() {
        showRows(Triple("Mail", 3, false))
        val row = rule.onNodeWithText("Mail").fetchSemanticsNode()
        assertEquals(listOf("3 notifications"), row.config.getOrNull(SemanticsProperties.ContentDescription))
    }

    @Test
    fun aTurningDialMovesNoCount() {
        val dial = mutableFloatStateOf(0f)
        showRows(Triple("Mail", 3, false), dial = { dial.floatValue })
        val before = boundsOfCount("3 notifications")
        dial.floatValue = 1f
        rule.waitForIdle()
        assertEquals(before, boundsOfCount("3 notifications"))
    }
}
