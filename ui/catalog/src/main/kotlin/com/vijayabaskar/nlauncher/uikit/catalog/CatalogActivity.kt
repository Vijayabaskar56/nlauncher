package com.vijayabaskar.nlauncher.uikit.catalog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.SystemBarsEffect
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2BackdropLayer
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.ui.components.V2PageTitle
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.samples.V2AZRailSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2AtomStatesSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2ComponentSheet
import com.vijayabaskar.nlauncher.ui.components.samples.V2HomeTilesSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2LauncherComponentsSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2PageComponentsSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2RowStatesSample
import com.vijayabaskar.nlauncher.ui.components.samples.V2SheetPartsSample

/** The design board's size; it is laid out at fixed coordinates. */
private val ComponentSheetWidth = 1700.dp
private val ComponentSheetHeight = 937.dp

private val ScreenSampleHeight = 915.dp

private val Modes = listOf(ThemeMode.Dark, ThemeMode.Light)
private val Pages = listOf("Live", "Reference")

/** The kit's components: working ones to try, and the sample boards. Edit a kit file and `hotswan reload` shows it here. */
class CatalogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Catalog() }
    }
}

@Composable
private fun Catalog() {
    var modeIndex by rememberSaveable { mutableIntStateOf(0) }
    var pageIndex by rememberSaveable { mutableIntStateOf(0) }
    val mode = Modes[modeIndex]
    NLauncherTheme(ThemeSpec(mode = mode)) {
        SystemBarsEffect()
        val live = remember { LiveCatalogState() }
        val backdrop = rememberV2BackdropState()
        Box(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2BackdropLayer(state = backdrop, modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    V2PageTitle("UI catalog", Modifier.padding(top = 16.dp))
                    V2SegmentedControl(Pages, selectedIndex = pageIndex, onSelect = { pageIndex = it })
                    V2SegmentedControl(Modes.map { it.name }, selectedIndex = modeIndex, onSelect = { modeIndex = it })
                    // Changing page starts at its top.
                    key(pageIndex) {
                        Column(
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            if (pageIndex == 0) LiveSamples(live) else ReferenceSamples(mode)
                            Box(Modifier.height(24.dp))
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
                LiveOverlays(live, Modifier.fillMaxSize().safeDrawingPadding())
            }
        }
    }
}

/** The kit's own samples: the states and boards its screenshot tests check. */
@Composable
private fun ReferenceSamples(mode: ThemeMode) {
    Section("Page components") { V2PageComponentsSample() }
    Section("Atom states") { Screen { V2AtomStatesSample(mode) } }
    Section("Row states") { Screen { V2RowStatesSample(mode) } }
    Section("Sheet parts") { Screen { V2SheetPartsSample(mode) } }
    Section("Launcher components") { V2LauncherComponentsSample() }
    Section("Home tiles") { V2HomeTilesSample() }
    Section("A–Z rail") { V2AZRailSample() }
    Section("Components board") {
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Box(Modifier.size(ComponentSheetWidth, ComponentSheetHeight)) { V2ComponentSheet() }
        }
    }
}

/** A sample that fills a whole screen, given a phone's height inside the scrolling page. */
@Composable
private fun Screen(content: @Composable () -> Unit) {
    Box(Modifier.height(ScreenSampleHeight)) { content() }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = LauncherTheme.typography.section, color = LauncherTheme.colors.text3)
        content()
    }
}
