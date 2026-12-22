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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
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

/** Every kit sample on one scrolling page. Edit a kit file and `hotswan reload` shows it here. */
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
    NLauncherTheme(ThemeSpec(mode = Modes[modeIndex])) {
        val colors = LauncherTheme.colors
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            V2PageTitle("UI catalog")
            V2SegmentedControl(
                options = Modes.map { mode -> mode.name },
                selectedIndex = modeIndex,
                onSelect = { index -> modeIndex = index },
            )
            Section("Page components") { V2PageComponentsSample() }
            Section("Atom states") { Screen { V2AtomStatesSample(Modes[modeIndex]) } }
            Section("Row states") { Screen { V2RowStatesSample(Modes[modeIndex]) } }
            Section("Sheet parts") { Screen { V2SheetPartsSample(Modes[modeIndex]) } }
            Section("Launcher components") { V2LauncherComponentsSample() }
            Section("Home tiles") { V2HomeTilesSample() }
            Section("A–Z rail") { V2AZRailSample() }
            Section("Components board") {
                Box(Modifier.horizontalScroll(rememberScrollState())) {
                    Box(Modifier.size(ComponentSheetWidth, ComponentSheetHeight)) { V2ComponentSheet() }
                }
            }
            Box(Modifier.height(24.dp))
        }
    }
}

/** A sample that fills a whole screen, given a phone's height inside the scrolling page. */
@Composable
private fun Screen(content: @Composable () -> Unit) {
    Box(Modifier.height(ScreenSampleHeight)) { content() }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = LauncherTheme.typography.section, color = LauncherTheme.colors.text3)
        content()
    }
}
