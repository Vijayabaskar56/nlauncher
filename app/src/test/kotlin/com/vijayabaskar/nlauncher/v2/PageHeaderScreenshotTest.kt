package com.vijayabaskar.nlauncher.v2

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.SettingsCard
import com.vijayabaskar.nlauncher.ui.settings.SettingsDivider
import com.vijayabaskar.nlauncher.ui.settings.SettingsScrollPage
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionLabel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The header every settings page shares, as the page scrolls: the title is one element that shrinks
 * into the bar: whole at the top, half way, settled beside the arrow, and with content scrolling
 * under the progressive blur band.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class PageHeaderScreenshotTest(private val theme: ThemeMode, private val stage: Stage) {
    enum class Stage(val scrolled: Int) {
        Top(0),
        Mid(TRAVEL / 2),
        Collapsed(COLLAPSED),
        UnderBlur(COLLAPSED + 64),
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun header() {
        val scrollState = ScrollState(0)
        V2Screenshot.capture(
            rule = composeRule,
            screen = "settings-header-${stage.name.lowercase()}-${theme.name.lowercase()}",
            heightDp = 300,
            interact = { runOnIdle { runBlocking { scrollState.scrollTo(stage.scrolled) } } },
        ) {
            NLauncherTheme(ThemeSettings(mode = theme), surface = V2Surface.Page) {
                Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
                    V2StatusBar()
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        SettingsScrollPage(title = "Appearance", onBack = {}, scrollState = scrollState) {
                            SettingsSectionLabel(title = "Theme", isFirst = true)
                            SettingsCard {
                                repeat(8) { index ->
                                    if (index > 0) SettingsDivider()
                                    V2SettingsRow(title = "Row ${index + 1}", trailing = V2SettingsTrailing.None)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        /** The big title's text height at density 1, then its gap above and the bar's half height. */
        private const val TITLE_HEIGHT = 36
        private const val BACK_GAP = 2
        private const val BAR_HALF = 24
        private const val HANDOVER = 12

        /** The scroll at which the title reaches the bar, and where the header's content rests. */
        private const val TRAVEL = BACK_GAP + BAR_HALF + TITLE_HEIGHT / 2
        private const val COLLAPSED = BACK_GAP + TITLE_HEIGHT + HANDOVER

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}")
        fun cases(): List<Array<Any>> =
            listOf(ThemeMode.Light, ThemeMode.Dark).flatMap { theme -> Stage.entries.map { stage -> arrayOf(theme, stage) } }
    }
}
