package com.vijayabaskar.nlauncher.uikit.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2AZRail
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2AnswerCard
import com.vijayabaskar.nlauncher.ui.components.V2AnswerFigureRow
import com.vijayabaskar.nlauncher.ui.components.V2AppCircle
import com.vijayabaskar.nlauncher.ui.components.V2AppCircleSurface
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2BackButton
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2ButtonRow
import com.vijayabaskar.nlauncher.ui.components.V2CardHead
import com.vijayabaskar.nlauncher.ui.components.V2Chip
import com.vijayabaskar.nlauncher.ui.components.V2ChoiceRow
import com.vijayabaskar.nlauncher.ui.components.V2Dialog
import com.vijayabaskar.nlauncher.ui.components.V2DotChart
import com.vijayabaskar.nlauncher.ui.components.V2DotSliderRow
import com.vijayabaskar.nlauncher.ui.components.V2EdgeDial
import com.vijayabaskar.nlauncher.ui.components.V2FontTile
import com.vijayabaskar.nlauncher.ui.components.V2FontTilesRow
import com.vijayabaskar.nlauncher.ui.components.V2GestureBar
import com.vijayabaskar.nlauncher.ui.components.V2GlassCard
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HomePreview
import com.vijayabaskar.nlauncher.ui.components.V2HomePreviewState
import com.vijayabaskar.nlauncher.ui.components.V2PreviewStage
import com.vijayabaskar.nlauncher.ui.components.V2PreviewItem
import com.vijayabaskar.nlauncher.ui.components.V2PreviewGrid
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2IconPlate
import com.vijayabaskar.nlauncher.ui.components.V2KeycapHint
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2PageDots
import com.vijayabaskar.nlauncher.ui.components.V2PageTitle
import com.vijayabaskar.nlauncher.ui.components.V2PopupMenuItem
import com.vijayabaskar.nlauncher.ui.components.V2ResultRow
import com.vijayabaskar.nlauncher.ui.components.V2SegmentedControl
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2RoundAction
import com.vijayabaskar.nlauncher.ui.components.V2RoundActions
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupPart
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetHeader
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.V2Stepper
import com.vijayabaskar.nlauncher.ui.components.V2Switch
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.rememberV2DialogState
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import com.vijayabaskar.nlauncher.ui.components.v2MessageWindowMs
import com.vijayabaskar.nlauncher.ui.components.v2PopupMenuCard
import kotlinx.coroutines.delay

internal enum class CatalogOverlay { ActionSheet, ListSheet, Dialog }

/** What the live samples have open. The overlays are drawn over the page, so they live outside it. */
@Stable
internal class LiveCatalogState {
    var overlay by mutableStateOf<CatalogOverlay?>(null)
    var menuOpen by mutableStateOf(false)
    var menuAnchor by mutableStateOf<Rect?>(null)
    var message by mutableStateOf<String?>(null)
}

/** Every kit control, working: tap, drag and type to feel its motion and haptics. */
@Composable
internal fun LiveSamples(state: LiveCatalogState) {
    Section("Sheets, dialog, menu, message") { OverlayButtons(state) }
    Section("Buttons") { Buttons() }
    Section("Switch, chips, segments") { Toggles() }
    Section("Rows, stepper, slider") { Rows() }
    Section("Choices") { Choices() }
    Section("Text fields") { Fields() }
    Section("Search") { SearchParts(state) }
    Section("A–Z rail") { Rail() }
    Section("Edge dial") { EdgeDial() }
    Section("App circles and page dots") { Circles() }
    Section("Cards") { Cards() }
    Section("Page parts") { PageParts() }
}

@Composable
private fun OverlayButtons(state: LiveCatalogState) {
    ButtonRow {
        V2ActionButton("Sheet", onClick = { state.overlay = CatalogOverlay.ActionSheet })
        V2ActionButton("List sheet", onClick = { state.overlay = CatalogOverlay.ListSheet })
        V2ActionButton("Dialog", onClick = { state.overlay = CatalogOverlay.Dialog })
        V2ActionButton("Message", onClick = { state.message = "Removed Chrome" }, style = V2ActionStyle.Secondary)
    }
}

@Composable
private fun Buttons() {
    var playing by remember { mutableStateOf(false) }
    ButtonRow {
        V2ActionButton("Primary", onClick = {})
        V2ActionButton("Secondary", onClick = {}, style = V2ActionStyle.Secondary)
        V2ActionButton("Delete", onClick = {}, destructive = true)
        V2ActionButton("Compact", onClick = {}, compact = true)
        V2ActionButton("Disabled", onClick = {}, enabled = false)
    }
    ButtonRow {
        V2BackButton(onClick = {})
        V2IconPlate.entries.forEach { plate ->
            V2IconButton(V2Glyphs.Star, label = plate.name, onClick = {}, plate = plate)
        }
        V2IconButton(
            glyph = if (playing) V2Glyphs.Close else V2Glyphs.Play,
            label = if (playing) "Stop" else "Play",
            onClick = { playing = !playing },
            plate = V2IconPlate.Inverse,
        )
        V2IconButton(V2Glyphs.Settings, label = "Settings, changed", onClick = {}, plate = V2IconPlate.Tile, dot = true)
    }
}

@Composable
private fun Toggles() {
    var on by remember { mutableStateOf(true) }
    var chips by remember { mutableStateOf(setOf("Apps")) }
    var tags by remember { mutableStateOf(listOf("Work", "Travel")) }
    var segment by remember { mutableIntStateOf(0) }
    var compactSegment by remember { mutableIntStateOf(0) }
    ButtonRow {
        V2Switch(checked = on, onCheckedChange = { on = it })
        V2Switch(checked = false, onCheckedChange = {}, enabled = false)
        V2SegmentedControl(
            options = listOf("Personal", "Work"),
            selectedIndex = compactSegment,
            onSelect = { compactSegment = it },
            compact = true,
        )
    }
    ButtonRow {
        listOf("Apps", "Files", "Contacts").forEach { label ->
            V2Chip(
                label = label,
                selected = label in chips,
                onClick = { chips = if (label in chips) chips - label else chips + label },
                isCheckbox = true,
            )
        }
        tags.forEach { tag -> V2Chip(tag, onRemove = { tags = tags - tag }) }
        if (tags.isEmpty()) V2Chip("Restore tags", onClick = { tags = listOf("Work", "Travel") })
    }
    V2SegmentedControl(
        options = listOf("Light", "Dark", "System"),
        selectedIndex = segment,
        onSelect = { segment = it },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Rows() {
    var on by remember { mutableStateOf(true) }
    var columns by remember { mutableIntStateOf(4) }
    var blur by remember { mutableFloatStateOf(0.5f) }
    V2SettingsGroupCard(Modifier.fillMaxWidth()) {
        V2SettingsRow("Appearance", subtitle = "Theme, type, icon shape", leading = glyph(V2Glyphs.Palette), onClick = {})
        V2SettingsDivider()
        V2SettingsRow(
            title = "Monochrome icons",
            subtitle = "One colour for every icon",
            trailing = V2SettingsTrailing.Switch,
            checked = on,
            onCheckedChange = { on = it },
            leading = glyph(V2Glyphs.Monochrome),
        )
        V2SettingsDivider()
        V2SettingsRow(
            title = "Columns",
            trailing = V2SettingsTrailing.ValueOnly,
            leading = glyph(V2Glyphs.Grid),
            action = {
                V2Stepper(
                    value = columns,
                    onValueChange = { columns = it },
                    range = 3..6,
                    decreaseLabel = "Fewer columns",
                    increaseLabel = "More columns",
                )
            },
        )
        V2SettingsDivider()
        V2DotSliderRow(
            title = "Blur",
            valueLabel = "${(blur * 24).toInt()} dp",
            value = blur,
            leading = glyph(V2Glyphs.Settings),
            onValueChange = { blur = it },
        )
    }
}

@Composable
private fun Choices() {
    var face by remember { mutableStateOf("Dot") }
    var sources by remember { mutableStateOf(setOf("Contacts")) }
    V2SettingsGroupCard(Modifier.fillMaxWidth()) {
        Column(Modifier.selectableGroup()) {
            listOf("Digital", "Analog", "Dot").forEach { option ->
                V2ChoiceRow(option, selected = option == face, onClick = { face = option }, leading = glyph(V2Glyphs.Clock))
            }
        }
    }
    V2SettingsGroupCard(Modifier.fillMaxWidth()) {
        listOf("Contacts", "Calendar").forEach { option ->
            V2ChoiceRow(
                title = option,
                selected = option in sources,
                onClick = { sources = if (option in sources) sources - option else sources + option },
                multiple = true,
            )
        }
    }
}

@Composable
private fun Fields() {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("example") }
    V2TextField(
        value = name,
        onValueChange = { name = it },
        label = "Name",
        placeholder = "Work",
        supportingText = "Shown under the icon",
        trailing = if (name.isEmpty()) {
            null
        } else {
            { V2IconButton(V2Glyphs.Close, label = "Clear", onClick = { name = "" }) }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    V2TextField(
        value = url,
        onValueChange = { url = it },
        label = "Address",
        supportingText = if ("." in url) "Looks right" else "Add a full address, such as example.com",
        isError = "." !in url,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SearchParts(state: LiveCatalogState) {
    var query by remember { mutableStateOf("") }
    LauncherGround {
        V2ResultRow("Chrome", kind = "Open", topHit = true, glyph = V2Glyphs.Chrome, onClick = {}, modifier = Modifier.fillMaxWidth())
        V2ResultRow("Camera", kind = "App", glyph = V2Glyphs.Camera, onClick = {}, modifier = Modifier.fillMaxWidth())
        V2AskPill(
            modifier = Modifier.fillMaxWidth(),
            mode = if (query.isEmpty()) V2AskPillMode.Idle else V2AskPillMode.Typing,
            query = query,
            onQueryChange = { query = it },
            showEnter = query.isNotEmpty(),
            onEnterClick = { query = "" },
            onOverflowClick = { state.menuOpen = true },
            onOverflowAnchor = { state.menuAnchor = it },
        )
    }
    Text(
        text = "Tap ⋯ for the menu. The same rows, always open:",
        style = LauncherTheme.typography.body,
        color = LauncherTheme.colors.text2,
    )
    Column(Modifier.v2PopupMenuCard()) {
        V2PopupMenuItem("App info", V2Glyphs.Info, onClick = {})
        V2PopupMenuItem("Remove", V2Glyphs.Remove, onClick = {})
        V2PopupMenuItem("A choice that is on", V2Glyphs.Grid, onClick = {}, selected = true)
        V2PopupMenuItem("Shown as it does", glyph = null, onClick = {}, labelStyle = SpanStyle(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun Rail() {
    var letter by remember { mutableStateOf('C') }
    var touching by remember { mutableStateOf(false) }
    LauncherGround {
        Row(Modifier.fillMaxWidth().height(420.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(letter.toString(), Modifier.weight(1f), style = LauncherTheme.typography.answerValue, color = LauncherTheme.colors.text)
            V2AZRail(
                activeLetter = letter,
                showBubble = touching,
                onSelect = { letter = it },
                onTouchChange = { touching = it },
            )
        }
    }
}

@Composable
private fun EdgeDial() {
    val letters = remember { ('A'..'Z').toList() }
    var letter by remember { mutableStateOf('A') }
    LauncherGround {
        V2EdgeDial(
            letters = letters,
            letterDescription = { "Jump to $it" },
            onSelect = { index -> letter = letters[index] },
            modifier = Modifier.fillMaxWidth().height(420.dp),
        ) {
            Text("Drag the right edge: $letter", style = LauncherTheme.typography.title, color = LauncherTheme.colors.text)
        }
    }
}

@Composable
private fun Circles() {
    var selected by remember { mutableIntStateOf(0) }
    val apps = listOf("Mail" to V2Glyphs.Mail, "Calendar" to V2Glyphs.Calendar, "Notes" to V2Glyphs.Note)
    LauncherGround {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            apps.forEachIndexed { index, (label, icon) ->
                V2AppCircle(
                    label = label,
                    surface = V2AppCircleSurface.Glass,
                    selected = index == selected,
                    onClick = { selected = index },
                    icon = { tint -> V2Icon(icon, 24.dp, tint) },
                )
            }
        }
        V2PageDots(count = apps.size, activeIndex = selected, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun Cards() {
    LauncherGround {
        V2AnswerCard(
            kicker = "Answer",
            trailing = "400 × 12",
            leading = { V2Icon(V2Glyphs.Calculator, 18.dp, LauncherTheme.colors.text2) },
            actions = { V2ActionButton("Copy", onClick = {}, compact = true) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            V2AnswerFigureRow("4,800")
        }
        V2GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                V2CardHead("Usage", trailing = "Today")
                V2DotChart(levels = listOf(1, 2, 3, 2, 1, 3, 2, 1, 2, 3), accentColumn = 6)
                V2KeycapHint()
            }
        }
    }
    V2Message("No tags yet. Hold an app to add one.", actionLabel = "Add a tag", onAction = {})
}

@Composable
private fun PageParts() {
    val fonts = listOf("Grotesk" to LauncherFonts.ui, "Mono" to LauncherFonts.mono)
    var font by remember { mutableIntStateOf(0) }
    V2PageTitle("Settings")
    V2PageTitle("Appearance", compact = true)
    V2FontTilesRow(
        tiles = fonts.mapIndexed { index, (name, family) ->
            { modifier ->
                V2FontTile(name, sample = "Aa 12", fontFamily = family, selected = index == font, onClick = { font = index }, modifier = modifier)
            }
        },
    )
    HomePreviewSample()
    V2GestureBar()
}

/** The live miniature of Home, with a control for the columns to see it spring to a new grid. */
@Composable
private fun HomePreviewSample() {
    val columnChoices = listOf(3, 4, 5, 6)
    var chosen by remember { mutableIntStateOf(1) }
    val columns = columnChoices[chosen]
    val cellWidth = (364.dp - 12.dp * (columns - 1)) / columns
    val iconSize = minOf(64.dp, cellWidth - 8.dp)
    val icon = V2PreviewItem(key = "icon", x = columns - 1, y = 1, isIcon = true)
    val page = V2PreviewGrid(columns, 5, cellWidth, 100.dp, 12.dp, 12.dp, iconSize, labelBlock = 0.dp, items = listOf(icon))
    val state = V2HomePreviewState(
        screenWidth = 412.dp,
        screenHeight = 832.dp,
        page = page,
        dock = page.copy(rows = 1, items = listOf(icon.copy(key = "docked", x = 0, y = 0))),
        showStatusBar = true,
    )
    val wallpaper = LauncherTheme.colors.bg
    V2PreviewStage {
        V2HomePreview(state, wallpaper, "Search", "Home in miniature", Modifier.height(V2Spacing.homePreviewHeight)) {
            V2AppCircle(size = iconSize) { tint -> V2Icon(V2Glyphs.Star, V2Spacing.appIcon, tint) }
        }
    }
    V2SegmentedControl(columnChoices.map(Int::toString), chosen, onSelect = { chosen = it }, modifier = Modifier.fillMaxWidth())
}

/** The sheets, dialog, menu and message pill the live samples open. Goes over the page, not in it. */
@Composable
internal fun LiveOverlays(state: LiveCatalogState, modifier: Modifier = Modifier) {
    val hide = { state.overlay = null }
    when (state.overlay) {
        CatalogOverlay.ActionSheet -> ActionSheet(onDismiss = hide, onMessage = { state.message = it })
        CatalogOverlay.ListSheet -> ListSheet(onDismiss = hide)
        CatalogOverlay.Dialog -> ClearDialog(onDismiss = hide, onMessage = { state.message = it })
        null -> Unit
    }
    V2OverflowMenuOverlay(
        open = state.menuOpen,
        anchor = state.menuAnchor,
        actions = listOf(
            V2OverflowAction("Settings", V2Glyphs.Settings) { state.message = "Settings" },
            V2OverflowAction("Edit Home", V2Glyphs.Edit) { state.message = "Edit Home" },
        ),
        onDismiss = { state.menuOpen = false },
    )
    val windowMs = v2MessageWindowMs(hasAction = true)
    LaunchedEffect(state.message, windowMs) {
        if (state.message == null) return@LaunchedEffect
        delay(windowMs)
        state.message = null
    }
    Box(modifier) {
        V2MessagePill(
            message = state.message,
            actionLabel = "Undo",
            onAction = { state.message = null },
            modifier = Modifier.align(Alignment.BottomCenter).padding(V2Spacing.pageMargin),
        )
    }
}

@Composable
private fun ActionSheet(onDismiss: () -> Unit, onMessage: (String) -> Unit) {
    val sheet = rememberV2SheetState()
    fun choose(label: String) = sheet.closeThen { onMessage(label) }
    V2BottomSheet(onDismiss = onDismiss, state = sheet, title = "Chrome") {
        V2SheetLayout(
            title = "Chrome",
            subtitle = "Pull down, tap outside or go back to close",
            icon = { V2AppCircle(size = V2Spacing.sheetIcon) { tint -> V2Icon(V2Glyphs.Globe, V2Spacing.appIcon, tint) } },
        ) {
            V2RoundActions(
                listOf("Open" to V2Glyphs.Globe, "Add to Home" to V2Glyphs.Plus, "App info" to V2Glyphs.Info)
                    .map { (label, icon) -> V2RoundAction(label, icon) { choose(label) } },
            )
            V2SettingsGroupCard {
                listOf("Add a tag" to V2Glyphs.Tag, "Customise" to V2Glyphs.Edit).forEachIndexed { index, (label, icon) ->
                    if (index > 0) V2SettingsDivider()
                    V2SettingsRow(title = label, leading = glyph(icon), trailing = V2SettingsTrailing.None, onClick = { choose(label) })
                }
            }
            V2SettingsGroupCard {
                V2SettingsRow(
                    title = "Uninstall",
                    leading = { V2Icon(V2Glyphs.Remove, V2Spacing.pageGlyph, LauncherTheme.colors.accent) },
                    titleColor = LauncherTheme.colors.accent,
                    trailing = V2SettingsTrailing.None,
                    onClick = { choose("Uninstall") },
                )
            }
        }
    }
}

@Composable
private fun ListSheet(onDismiss: () -> Unit) {
    var chosen by remember { mutableIntStateOf(0) }
    val sheet = rememberV2SheetState(opensPartway = true)
    val list = rememberLazyListState()
    V2BottomSheet(onDismiss = onDismiss, state = sheet, title = "Long list") {
        V2SheetLayout(
            title = "Long list",
            subtitle = "Drag up for the full height, flick down to close",
            scroll = list,
            buttons = {
                V2ActionButton("Cancel", onClick = sheet::requestClose, style = V2ActionStyle.Secondary)
                V2ActionButton("Done", onClick = { sheet.closeThen {} })
            },
        ) {
            LazyColumn(
                modifier = Modifier.selectableGroup(),
                state = list,
                contentPadding = PaddingValues(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, bottom = V2Spacing.pageMargin),
            ) {
                items(LongListSize) { index ->
                    V2SettingsGroupPart(isFirst = index == 0, isLast = index == LongListSize - 1) {
                        V2ChoiceRow(title = "Choice ${index + 1}", selected = index == chosen, onClick = { chosen = index })
                    }
                }
            }
        }
    }
}

private const val LongListSize = 30

@Composable
private fun ClearDialog(onDismiss: () -> Unit, onMessage: (String) -> Unit) {
    val dialog = rememberV2DialogState()
    V2Dialog(onDismiss = onDismiss, state = dialog, title = "Clear history?") {
        Column {
            V2SheetHeader("Clear history?", horizontalPadding = 0.dp)
            Text(
                text = "Search forgets what you open most.",
                style = LauncherTheme.typography.body,
                color = LauncherTheme.colors.text2,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        V2ButtonRow {
            V2ActionButton("Cancel", onClick = dialog::requestClose, style = V2ActionStyle.Secondary)
            V2ActionButton("Clear", onClick = { dialog.closeThen { onMessage("History cleared") } }, destructive = true)
        }
    }
}

/** Home's and Search's dark ground, for the parts that lie on the wallpaper. */
@Composable
private fun LauncherGround(content: @Composable ColumnScope.() -> Unit) {
    NLauncherTheme(surface = V2Surface.Launcher) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(LauncherTheme.shapes.card)
                .background(LauncherTheme.colors.bg)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun ButtonRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

private fun glyph(icon: ImageVector): @Composable () -> Unit = { V2Icon(icon, 22.dp, LauncherTheme.colors.text) }
