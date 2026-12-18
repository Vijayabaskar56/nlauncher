package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2PageTitle
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import kotlin.math.roundToInt

/** Dynamic copy on the main settings rows, computed by the host from stored settings. */
@Immutable
internal data class SettingsMainSummary(
    val widgetsSubtitle: String,
    val backupSubtitle: String,
    val versionLabel: String,
    val notificationsValue: String? = null,
)

/** The top level of settings: grouped navigation rows with the settings search pill below. */
@Composable
internal fun SettingsMainPage(
    summary: SettingsMainSummary,
    hiddenAppCount: Int,
    onOpenAppearance: () -> Unit,
    onOpenHomeScreen: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenGestures: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenHiddenApps: () -> Unit,
    modifier: Modifier = Modifier,
    scrollToHiddenApps: Boolean = false,
    searchSettings: () -> Unit = {},
    onOpenHome: () -> Unit = {},
    onOpenAllApps: () -> Unit = {},
    onOpenWallpaper: () -> Unit = {},
    onOpenTags: () -> Unit = {},
    fixtureAssistantGroup: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val scrollState = rememberScrollState()
    val resources = LocalResources.current
    var overflowOpen by remember { mutableStateOf(false) }
    var overflowAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val overflowActions = listOf(
        V2OverflowAction(stringResource(R.string.launcher_home), V2Glyphs.Home, onOpenHome),
        V2OverflowAction(stringResource(R.string.launcher_title_all_apps), V2Glyphs.Grid, onOpenAllApps),
        V2OverflowAction(stringResource(R.string.home_edit_wallpaper), V2Glyphs.Gallery, onOpenWallpaper),
        V2OverflowAction(stringResource(R.string.launcher_tags), V2Glyphs.Tag, onOpenTags),
    )
    var hiddenAnchor by remember { mutableStateOf<Int?>(null) }
    var didScroll by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(hiddenAnchor) {
        val target = hiddenAnchor
        if (scrollToHiddenApps && !didScroll && target != null) {
            scrollState.scrollTo(target)
            didScroll = true
        }
    }
    val hiddenAppsSubtitle = if (hiddenAppCount == 0) {
        stringResource(R.string.hidden_apps_none)
    } else {
        pluralStringResource(R.plurals.hidden_apps_count, hiddenAppCount, hiddenAppCount)
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = V2Spacing.pageTopPadding),
        ) {
            V2PageTitle(
                title = stringResource(R.string.settings_title),
                modifier = Modifier.padding(horizontal = V2Spacing.pageTitleInset),
            )
            Spacer(Modifier.height(V2Spacing.pageMainTitleGap))
            if (fixtureAssistantGroup != null) {
                fixtureAssistantGroup()
                Spacer(Modifier.height(V2Spacing.pageGroupGap))
            }
            V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                V2SettingsRow(
                    title = stringResource(R.string.settings_section_appearance),
                    subtitle = stringResource(R.string.settings_subtitle_appearance),
                    leading = { V2Icon(V2Glyphs.Palette, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenAppearance,
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = stringResource(R.string.settings_title_home_screen),
                    subtitle = stringResource(R.string.settings_subtitle_home_screen),
                    leading = { V2Icon(V2Glyphs.Home, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenHomeScreen,
                )
            }
            Spacer(Modifier.height(V2Spacing.pageGroupGap))
            V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                V2SettingsRow(
                    title = stringResource(R.string.settings_section_search),
                    subtitle = stringResource(R.string.settings_subtitle_search),
                    leading = { V2Icon(V2Glyphs.Search, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenSearch,
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = stringResource(R.string.settings_section_gestures),
                    subtitle = stringResource(R.string.settings_subtitle_gestures),
                    leading = { V2Icon(V2Glyphs.Gestures, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenGestures,
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = stringResource(R.string.settings_section_widgets),
                    subtitle = summary.widgetsSubtitle,
                    leading = { V2Icon(V2Glyphs.Widgets, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenWidgets,
                )
            }
            Spacer(Modifier.height(V2Spacing.pageGroupGap))
            V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                V2SettingsRow(
                    title = stringResource(R.string.settings_section_notifications),
                    subtitle = stringResource(R.string.settings_subtitle_notifications),
                    trailing = V2SettingsTrailing.Value,
                    value = summary.notificationsValue,
                    leading = { V2Icon(V2Glyphs.Bell, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenNotifications,
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = stringResource(R.string.settings_section_backup),
                    subtitle = summary.backupSubtitle,
                    leading = { V2Icon(V2Glyphs.Cloud, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenBackup,
                )
                V2SettingsDivider()
                V2SettingsRow(
                    title = stringResource(R.string.settings_title_about),
                    subtitle = stringResource(R.string.settings_subtitle_about),
                    trailing = V2SettingsTrailing.Value,
                    value = summary.versionLabel,
                    leading = { V2Icon(V2Glyphs.Info, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenAbout,
                )
            }
            // The design fixture ends after the assistant group, so its tail space sits before
            // the shipping app's hidden-apps group; the shipping page puts the tail after it.
            val hasFixtureAssistant = fixtureAssistantGroup != null
            if (hasFixtureAssistant) Spacer(Modifier.height(V2Spacing.pageTailMain))
            V2SectionLabelRow(
                title = stringResource(R.string.hidden_apps_section),
                tone = V2SectionTone.Page,
                modifier = Modifier
                    .fillMaxWidth()
                    .onPlaced { coordinates -> hiddenAnchor = coordinates.positionInParent().y.roundToInt() },
            )
            V2SettingsGroupCard(Modifier.fillMaxWidth()) {
                V2SettingsRow(
                    title = stringResource(R.string.hidden_apps_title),
                    subtitle = hiddenAppsSubtitle,
                    leading = { V2Icon(V2Glyphs.Labels, V2Spacing.pageGlyph, colors.text) },
                    onClick = onOpenHiddenApps,
                )
            }
            if (!hasFixtureAssistant) Spacer(Modifier.height(V2Spacing.pageTailMain))
            Spacer(Modifier.height(SectionSpacing))
        }
        V2AskPill(
            modifier = Modifier.fillMaxWidth().padding(horizontal = V2Spacing.pageMargin),
            mode = V2AskPillMode.Idle,
            placeholder = stringResource(R.string.settings_search_placeholder),
            onOverflowClick = { overflowOpen = true },
            onOverflowAnchor = { anchor -> overflowAnchor = anchor },
            onPillClick = searchSettings,
        )
    }
    V2OverflowMenuOverlay(
        open = overflowOpen,
        anchor = overflowAnchor,
        actions = overflowActions,
        onDismiss = { overflowOpen = false },
    )
    }
}
