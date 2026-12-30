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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.backdropBlur
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2AskPill
import com.vijayabaskar.nlauncher.ui.components.V2AskPillMode
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.V2OverflowMenuOverlay
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import kotlin.math.roundToInt

/** Dynamic copy on the main settings rows, computed by the host from stored settings. */
@Immutable
internal data class SettingsMainSummary(
    val widgetsSubtitle: String,
    val versionLabel: String,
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
    onOpenProfiles: () -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val scrollState = rememberScrollState()
    val badges by NotificationState.badges.collectAsStateWithLifecycle()
    val notificationCount = badges.values.sum()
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

    val backdrop = rememberV2BackdropState()
    val topInset = LocalSettingsTopInset.current
    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().backdropBlur { backdrop.fraction }.background(colors.bg)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .settingsBlurEdges(scrollState)
                .verticalScroll(scrollState)
                .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = topInset + V2Spacing.pageTopPadding),
        ) {
            SettingsPageHeader(title = stringResource(R.string.settings_title), onBack = null)
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_section_appearance),
                    about = RowAbout.Appearance,
                    subtitle = stringResource(R.string.settings_subtitle_appearance),
                    leading = { SettingsRowIcon(SettingRow.Appearance) },
                    onClick = onOpenAppearance,
                )
                SettingsDivider()
                SettingsRow(
                    title = stringResource(R.string.settings_title_home_screen),
                    about = RowAbout.HomeScreen,
                    subtitle = stringResource(R.string.settings_subtitle_home_screen),
                    leading = { SettingsRowIcon(SettingRow.HomeScreen) },
                    onClick = onOpenHomeScreen,
                )
            }
            SettingsCardGap()
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_section_search),
                    about = RowAbout.Search,
                    subtitle = stringResource(R.string.settings_subtitle_search),
                    leading = { SettingsRowIcon(SettingRow.Search) },
                    onClick = onOpenSearch,
                )
                SettingsDivider()
                SettingsRow(
                    title = stringResource(R.string.settings_section_gestures),
                    about = RowAbout.Gestures,
                    subtitle = stringResource(R.string.settings_subtitle_gestures),
                    leading = { SettingsRowIcon(SettingRow.Gestures) },
                    onClick = onOpenGestures,
                )
                SettingsDivider()
                SettingsRow(
                    title = stringResource(R.string.settings_section_widgets),
                    about = RowAbout.Widgets,
                    subtitle = summary.widgetsSubtitle,
                    leading = { SettingsRowIcon(SettingRow.Widgets) },
                    onClick = onOpenWidgets,
                )
            }
            SettingsCardGap()
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_section_notifications),
                    about = RowAbout.Notifications,
                    subtitle = stringResource(R.string.settings_subtitle_notifications),
                    trailing = if (notificationCount > 0) V2SettingsTrailing.Value else V2SettingsTrailing.Chevron,
                    value = if (notificationCount > 0) {
                        stringResource(R.string.settings_notifications_new, notificationCount)
                    } else {
                        null
                    },
                    leading = { SettingsRowIcon(SettingRow.Notifications) },
                    onClick = onOpenNotifications,
                )
            }
            SettingsSectionLabel(
                title = stringResource(R.string.hidden_apps_section),
                modifier = Modifier.onPlaced { coordinates -> hiddenAnchor = coordinates.positionInParent().y.roundToInt() },
            )
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.launcher_tags),
                    about = RowAbout.Tags,
                    subtitle = stringResource(R.string.settings_subtitle_tags),
                    leading = { SettingsRowIcon(SettingRow.Tags) },
                    onClick = onOpenTags,
                )
                SettingsDivider()
                SettingsRow(
                    title = stringResource(R.string.hidden_apps_title),
                    about = RowAbout.HiddenApps,
                    subtitle = hiddenAppsSubtitle,
                    leading = { SettingsRowIcon(SettingRow.HiddenApps) },
                    onClick = onOpenHiddenApps,
                )
                SettingsDivider()
                SettingsRow(
                    title = stringResource(R.string.profiles_title),
                    about = RowAbout.Profiles,
                    subtitle = stringResource(R.string.profiles_main_subtitle),
                    leading = { SettingsRowIcon(SettingRow.Profiles) },
                    onClick = onOpenProfiles,
                )
            }
            SettingsCardGap()
            // The plain group closes the list: one-line rows, as at the foot of the system settings.
            SettingsCard {
                SettingsRow(
                    title = stringResource(R.string.settings_section_backup),
                    about = RowAbout.Backup,
                    leading = { SettingsRowIcon(SettingRow.Backup) },
                    onClick = onOpenBackup,
                )
                SettingsDivider()
                SettingsRow(
                    title = stringResource(R.string.settings_title_about),
                    about = RowAbout.About,
                    trailing = V2SettingsTrailing.Value,
                    value = summary.versionLabel,
                    leading = { SettingsRowIcon(SettingRow.About) },
                    onClick = onOpenAbout,
                )
            }
            Spacer(Modifier.height(V2Spacing.pageTailMain))
        }
        V2AskPill(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = V2Spacing.pageMargin)
                .padding(bottom = LocalSettingsBottomInset.current),
            mode = V2AskPillMode.Resting,
            placeholder = stringResource(R.string.settings_search_placeholder),
            contentDescription = stringResource(R.string.settings_search_placeholder),
            onOverflowClick = { overflowOpen = true },
            onOverflowAnchor = { anchor -> overflowAnchor = anchor },
            onPillClick = searchSettings,
        )
    }
    CompositionLocalProvider(LocalV2Backdrop provides backdrop) {
        V2OverflowMenuOverlay(
            open = overflowOpen,
            anchor = overflowAnchor,
            actions = overflowActions,
            onDismiss = { overflowOpen = false },
        )
    }
    }
}
