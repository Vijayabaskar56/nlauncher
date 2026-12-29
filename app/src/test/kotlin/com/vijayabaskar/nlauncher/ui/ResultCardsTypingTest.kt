package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A keystroke that only moves the matched letters redraws the titles and composes no row again. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ResultCardsTypingTest {
    @get:Rule
    val rule = createComposeRule()

    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })
    private var query by mutableStateOf("m")
    private var shown by mutableStateOf(QuerySections("m", matches(1)))

    private fun person(name: String, letters: Int) =
        ContactResult(ContactItem(name, "content://contacts/$name", name), titleHighlights = listOf(0 until letters))

    /** The people a query of [letters] letters finds, with that many letters of each name matched. */
    private fun matches(letters: Int, vararg names: String = arrayOf("Mamma Mia", "Mammoth Cave")) =
        listOf(ResultSection(ResultSectionKind.Contacts, names.map { name -> person(name, letters) }))

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
                LauncherScreen(
                    query = query,
                    sections = shown.sections,
                    sectionsQuery = shown.query,
                    onQueryChange = {},
                    onLaunch = { _, _ -> },
                    icons = icons,
                    iconStyleKey = 0,
                    onOpenSettings = {},
                    onShowActions = {},
                    onClose = {},
                    opensKeyboard = false,
                    appsLayout = AllAppsLayout.List,
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
    }

    private fun type(next: String, sections: List<ResultSection>) {
        rule.runOnUiThread {
            query = next
            shown = QuerySections(next, sections)
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }

    /** The parts of a result row that ran, not skipped, during [block]. */
    @OptIn(InternalComposeTracingApi::class)
    private fun rowsComposedDuring(block: () -> Unit): List<String> {
        val ran = mutableListOf<String>()
        Composer.setTracer(
            object : CompositionTracer {
                override fun isTraceInProgress(): Boolean = true
                override fun traceEventEnd() = Unit
                override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                    ran += info.substringBefore(" (").substringAfterLast('.')
                }
            },
        )
        try {
            block()
        } finally {
            Composer.setTracer(null)
        }
        return ran.filter { name -> name in setOf("ProductionResultRow", "CardRowBody", "SearchResultRowBody", "RowText") }
    }

    /** How much light the title of [name] puts on the screen: heavier letters give more. */
    private fun ink(name: String): Float {
        val bounds = rule.onNodeWithText(name).fetchSemanticsNode().boundsInRoot
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        var sum = 0f
        for (y in bounds.top.toInt() until bounds.bottom.toInt()) {
            for (x in bounds.left.toInt() until bounds.right.toInt()) sum += pixels[x, y].luminance()
        }
        return sum
    }

    @Test
    fun aLongerMatchDrawsHeavierLettersWithoutComposingARow() {
        show()
        val before = ink("Mammoth Cave")

        val typed = rowsComposedDuring { type("mamm", matches(4)) }

        assertEquals("rows composed by a keystroke that keeps them", emptyList<String>(), typed)
        val after = ink("Mammoth Cave")
        assertTrue("four letters are heavier than one: $before, then $after", after > before)

        val joined = rowsComposedDuring { type("mam", matches(3, "Mamma Mia", "Mammoth Cave", "Mamba Street")) }
        assertTrue("a row that joins is counted: $joined", "RowText" in joined && "ProductionResultRow" in joined)
    }
}
