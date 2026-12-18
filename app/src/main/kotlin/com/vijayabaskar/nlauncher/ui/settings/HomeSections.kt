package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.settings.HomeLayout
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HomePreviewCard
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PageHeader
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Changes the home settings through a transform, like every other settings section. */
internal typealias HomeChange = (transform: (HomeSettings) -> HomeSettings) -> Unit

private val ColumnChoices = (HomeLayout.MIN_COLUMNS..HomeLayout.MAX_COLUMNS).toList()
private val RowChoices = (HomeLayout.MIN_ROWS..HomeLayout.MAX_ROWS).toList()

/**
 * The Home screen page: the mini Home preview, layout rows and the home settings below the fold.
 * [fixtureAssistantSection], [fixtureSearchSection] and [fixtureFolderSizeRow] exist for the
 * screenshot fixture's layout parity only; the shipping screen never passes them.
 */
@Composable
internal fun SettingsHomeScreenPage(
    home: HomeSettings,
    onHomeChange: HomeChange,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialScrollToClock: Boolean = false,
    fixturePreviewDescription: String? = null,
    fixtureAssistantSection: (@Composable () -> Unit)? = null,
    fixtureSearchSection: (@Composable () -> Unit)? = null,
    fixtureFolderSizeRow: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val layout = home.layout
    var clockAnchor by remember { mutableStateOf<Int?>(null) }
    var layoutAnchor by remember { mutableStateOf<Int?>(null) }
    var didScroll by rememberSaveable { mutableStateOf(false) }
    var showNoRoom by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(clockAnchor) {
        val target = clockAnchor
        if (initialScrollToClock && !didScroll && target != null) {
            scrollState.scrollTo(target)
            didScroll = true
        }
    }

    fun changeGrid(columns: Int, rows: Int) {
        if (columns == home.layout.columns && rows == home.layout.rows) return
        onHomeChange { current ->
            when (val result = HomeGrid.withGrid(current, columns, rows)) {
                is HomeResult.Placed -> {
                    showNoRoom = false
                    result.home
                }
                HomeResult.NoRoom -> {
                    showNoRoom = true
                    current
                }
                is HomeResult.AlreadyThere -> current
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = V2Spacing.pageTopPadding),
    ) {
        V2PageHeader(
            title = stringResource(R.string.settings_title_home_screen),
            onBack = onBack,
            backDescription = stringResource(R.string.settings_back),
        )
        Spacer(Modifier.height(V2Spacing.pageMainTitleGap))
        V2HomePreviewCard(
            kicker = stringResource(R.string.settings_home_preview_page, 1, home.pageCount.coerceAtLeast(1)),
            description = fixturePreviewDescription ?: stringResource(R.string.settings_home_preview_description),
            modifier = Modifier.fillMaxWidth(),
        )
        V2SectionLabelRow(
            title = stringResource(R.string.settings_page_layout),
            tone = V2SectionTone.Page,
            modifier = Modifier.fillMaxWidth(),
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            V2SettingsRow(
                title = stringResource(R.string.settings_home_grid),
                subtitle = stringResource(R.string.settings_subtitle_placeholder),
                trailing = V2SettingsTrailing.Value,
                value = stringResource(R.string.settings_home_grid_value, layout.columns, layout.rows),
                leading = { V2Icon(V2Glyphs.Grid, V2Spacing.pageGlyph, colors.text) },
                onClick = { scope.launch { layoutAnchor?.let { scrollState.animateScrollTo(it) } } },
            )
            V2SettingsDivider()
            V2SettingsRow(
                title = stringResource(R.string.settings_home_app_labels),
                subtitle = stringResource(R.string.settings_subtitle_placeholder),
                trailing = V2SettingsTrailing.Switch,
                checked = layout.showLabels,
                onCheckedChange = { isOn ->
                    onHomeChange { current -> current.copy(layout = current.layout.copy(showLabels = isOn)) }
                },
                leading = { V2Icon(V2Glyphs.Labels, V2Spacing.pageGlyph, colors.text) },
            )
            if (fixtureFolderSizeRow != null) {
                V2SettingsDivider()
                fixtureFolderSizeRow()
            }
        }
        val hasFixtureExtras = fixtureAssistantSection != null || fixtureSearchSection != null
        if (fixtureAssistantSection != null) {
            V2SectionLabelRow(
                title = "Assistant on Home",
                tone = V2SectionTone.Page,
                modifier = Modifier.fillMaxWidth(),
            )
            fixtureAssistantSection()
        }
        if (fixtureSearchSection != null) {
            V2SectionLabelRow(
                title = stringResource(R.string.settings_section_search),
                tone = V2SectionTone.Page,
                modifier = Modifier.fillMaxWidth(),
            )
            fixtureSearchSection()
        }
        // The design fixture ends after the fixture-only sections, so its tail space sits here;
        // the shipping page flows through its own sections and ends with the tail space.
        if (hasFixtureExtras) Spacer(Modifier.height(V2Spacing.pageTailHome))

        V2SectionLabelRow(
            title = stringResource(R.string.settings_section_home),
            tone = V2SectionTone.Page,
            modifier = Modifier
                .fillMaxWidth()
                .onPlaced { coordinates -> clockAnchor = coordinates.positionInParent().y.roundToInt() },
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            V2SettingsRow(
                title = stringResource(R.string.settings_home_clock),
                subtitle = stringResource(R.string.settings_home_clock_description),
                trailing = V2SettingsTrailing.Switch,
                checked = home.showClock,
                onCheckedChange = { isOn -> onHomeChange { current -> current.copy(showClock = isOn) } },
                leading = { V2Icon(V2Glyphs.Timer, V2Spacing.pageGlyph, colors.text) },
            )
        }
        V2SectionLabelRow(
            title = stringResource(R.string.settings_section_home_layout),
            tone = V2SectionTone.Page,
            modifier = Modifier
                .fillMaxWidth()
                .onPlaced { coordinates -> layoutAnchor = coordinates.positionInParent().y.roundToInt() },
        )
        V2SettingsGroupCard(Modifier.fillMaxWidth()) {
            ChoiceRow(
                label = stringResource(R.string.settings_home_columns),
                options = ColumnChoices,
                selected = layout.columns,
                optionLabel = { columns -> columns.toString() },
                onSelect = { columns -> changeGrid(columns = columns, rows = layout.rows) },
            )
            V2SettingsDivider()
            ChoiceRow(
                label = stringResource(R.string.settings_home_rows),
                options = RowChoices,
                selected = layout.rows,
                optionLabel = { rows -> rows.toString() },
                onSelect = { rows -> changeGrid(columns = layout.columns, rows = rows) },
            )
            V2SettingsDivider()
            SliderRow(
                label = stringResource(R.string.settings_home_icon_size),
                value = layout.iconScalePercent.toFloat(),
                valueRange = HomeLayout.MIN_ICON_SCALE.toFloat()..HomeLayout.MAX_ICON_SCALE.toFloat(),
                steps = (HomeLayout.MAX_ICON_SCALE - HomeLayout.MIN_ICON_SCALE) / HomeLayout.ICON_SCALE_STEP - 1,
                valueText = { value -> resources.getString(R.string.settings_value_percent, value.roundToInt()) },
                spokenValue = { value -> resources.getString(R.string.settings_value_percent_spoken, value.roundToInt()) },
                onValueChangeFinished = { value ->
                    val percent = ((value / HomeLayout.ICON_SCALE_STEP).roundToInt() * HomeLayout.ICON_SCALE_STEP)
                        .coerceIn(HomeLayout.MIN_ICON_SCALE, HomeLayout.MAX_ICON_SCALE)
                    if (percent != home.layout.iconScalePercent) {
                        onHomeChange { current ->
                            current.copy(layout = current.layout.copy(iconScalePercent = percent))
                        }
                    }
                },
                leading = { V2Icon(V2Glyphs.Grid, V2Spacing.pageGlyph, colors.text) },
            )
        }
        if (!hasFixtureExtras) Spacer(Modifier.height(V2Spacing.pageTailHome))
        Spacer(Modifier.height(SectionSpacing))
    }

    if (showNoRoom) {
        SettingsDialog(
            onDismissRequest = { showNoRoom = false },
            title = stringResource(R.string.settings_home_grid_no_room_title),
            confirmButton = {
                V2ActionButton(
                    label = stringResource(R.string.settings_ok),
                    onClick = { showNoRoom = false },
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_home_grid_no_room_message, HomeSettings.MAX_PAGES),
                    style = LauncherTheme.typography.body,
                )
            },
        )
    }
}
