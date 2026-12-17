package com.vijayabaskar.nlauncher.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.settings.LayoutDensity
import com.vijayabaskar.nlauncher.settings.PaletteIds
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings

private const val PREVIEW_WIDTH_DP = 420
private const val PREVIEW_HEIGHT_DP = 1500

/** A mid-grey stand-in for the wallpaper, so the panel's opacity shows. */
private const val PREVIEW_WALLPAPER = 0xFF6B7280

@Preview(name = "Dark", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun DarkPalettePreview() = TokenSheet(ThemeSettings(mode = ThemeMode.Dark, darkPaletteId = PaletteIds.DARK))

@Preview(name = "Light", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun LightPalettePreview() = TokenSheet(ThemeSettings(mode = ThemeMode.Light, lightPaletteId = PaletteIds.LIGHT))

@Preview(name = "Black", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun BlackPalettePreview() = TokenSheet(ThemeSettings(mode = ThemeMode.Dark, darkPaletteId = PaletteIds.BLACK))

@Preview(name = "Wallpaper, dark", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun WallpaperDarkPalettePreview() =
    TokenSheet(ThemeSettings(mode = ThemeMode.Dark, darkPaletteId = PaletteIds.WALLPAPER))

@Preview(name = "Wallpaper, light", widthDp = PREVIEW_WIDTH_DP, heightDp = PREVIEW_HEIGHT_DP)
@Composable
private fun WallpaperLightPalettePreview() =
    TokenSheet(ThemeSettings(mode = ThemeMode.Light, lightPaletteId = PaletteIds.WALLPAPER))

@Composable
private fun TokenSheet(settings: ThemeSettings) {
    NLauncherTheme(settings) {
        val colors = LauncherTheme.colors
        Box(Modifier.background(Color(PREVIEW_WALLPAPER))) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .padding(LauncherTheme.metrics.screenEdgePadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SheetHeading("Colours")
                ColorSwatches()
                SheetHeading("Text styles")
                TextStyles()
                SheetHeading("Shapes")
                Shapes()
                SheetHeading("Material components")
                MaterialSamples()
                SheetHeading("Density")
                for (density in LayoutDensity.entries) {
                    NLauncherTheme(settings.copy(density = density)) { SampleRow(density.name) }
                }
            }
        }
    }
}

@Composable
private fun SheetHeading(label: String) {
    Text(label, style = LauncherTheme.typography.heading, color = LauncherTheme.colors.text)
}

@Composable
private fun ColorSwatches() {
    val colors = LauncherTheme.colors
    val swatches = listOf(
        "background" to colors.background,
        "backgroundSecondary" to colors.backgroundSecondary,
        "surfaceVariant" to colors.surfaceVariant,
        "inverse" to colors.inverse,
        "glass" to colors.glass,
        "text" to colors.text,
        "textSecondary" to colors.textSecondary,
        "textTertiary" to colors.textTertiary,
        "selection" to colors.selection,
        "separator" to colors.separator,
        "accent" to colors.accent,
        "onAccent" to colors.onAccent,
        "red" to colors.red,
        "orange" to colors.orange,
        "yellow" to colors.yellow,
        "green" to colors.green,
        "blue" to colors.blue,
        "purple" to colors.purple,
        "magenta" to colors.magenta,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((name, color) in swatches) Swatch(name, color)
    }
}

@Composable
private fun Swatch(name: String, color: Color) {
    Column(Modifier.width(88.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(color, LauncherTheme.shapes.chip)
                .border(1.dp, LauncherTheme.colors.separator, LauncherTheme.shapes.chip),
        )
        Text(name, style = LauncherTheme.typography.accessory, color = LauncherTheme.colors.textSecondary)
    }
}

@Composable
private fun TextStyles() {
    val typography = LauncherTheme.typography
    val styles = listOf(
        "pageTitle" to typography.pageTitle,
        "cardHeader" to typography.cardHeader,
        "widgetTitle" to typography.widgetTitle,
        "heading" to typography.heading,
        "query" to typography.query,
        "title" to typography.title,
        "body" to typography.body,
        "subtitle" to typography.subtitle,
        "accessory" to typography.accessory,
        "section" to typography.section,
        "data" to typography.data,
        "caption" to typography.caption,
        "answerValue" to typography.answerValue,
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((name, style) in styles) StyleSample(name, style)
    }
}

@Composable
private fun StyleSample(name: String, style: TextStyle) {
    Text("$name · ${style.fontSize}", style = style, color = LauncherTheme.colors.text)
}

@Composable
private fun Shapes() {
    val shapes = LauncherTheme.shapes
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ShapeSample("panel", shapes.panel)
        ShapeSample("row", shapes.row)
        ShapeSample("field", shapes.field)
        ShapeSample("chip", shapes.chip)
    }
}

@Composable
private fun ShapeSample(name: String, shape: CornerBasedShape) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).background(LauncherTheme.colors.backgroundSecondary, shape))
        Text(name, style = LauncherTheme.typography.accessory, color = LauncherTheme.colors.textSecondary)
    }
}

private const val SAMPLE_SLIDER_VALUE = 0.4f

/** Material components read the scheme [NLauncherTheme] maps from the palette. */
@Composable
private fun MaterialSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(value = "", onValueChange = {}, placeholder = { Text("Search") }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {}) { Text("Button") }
            Switch(checked = true, onCheckedChange = {})
            Switch(checked = false, onCheckedChange = {})
            Checkbox(checked = true, onCheckedChange = {})
            RadioButton(selected = true, onClick = {})
            RadioButton(selected = false, onClick = {})
        }
        Slider(value = SAMPLE_SLIDER_VALUE, onValueChange = {})
    }
}

/** A result row as the launcher draws it, with the selected fill so selection reads too. */
@Composable
private fun SampleRow(densityName: String) {
    val metrics = LauncherTheme.metrics
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(metrics.sectionHeaderHeight)
                .padding(horizontal = metrics.rowHorizontalPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(densityName.uppercase(), style = typography.section, color = colors.textTertiary)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(metrics.rowHeight)
                .background(colors.selection, LauncherTheme.shapes.row)
                .padding(horizontal = metrics.rowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(metrics.rowIconSize).background(colors.accent, LauncherTheme.shapes.chip))
            Spacer(Modifier.width(metrics.rowIconGap))
            Column(Modifier.weight(1f)) {
                Text("Calendar", style = typography.title, color = colors.text)
                Text("Opens your schedule", style = typography.subtitle, color = colors.textSecondary)
            }
            Text("Application", style = typography.accessory, color = colors.textTertiary)
        }
    }
}
