package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.mediaPlayerPackages
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2BottomSheet
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2SheetLayout
import com.vijayabaskar.nlauncher.ui.components.rememberV2SheetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the "Music players" row says under its name: every app, or all but the ones turned off. */
@Composable
internal fun musicPlayersSummary(ignored: Set<String>, apps: SearchAppChoices): String {
    val names = playerApps(ignored, apps).map(InstalledApp::label)
    return if (names.isEmpty()) {
        stringResource(R.string.settings_music_players_all)
    } else {
        stringResource(R.string.settings_music_players_all_but, names.joinToString())
    }
}

/** [packageNames] as installed apps in name order; one that is gone, or has no launcher icon, is left out. */
private fun playerApps(packageNames: Set<String>, apps: SearchAppChoices): List<InstalledApp> =
    packageNames.mapNotNull(apps::appFor).sortedBy { app -> app.label.lowercase() }

/**
 * A switch per player, on while the media card and the Music widget follow it. It lists the apps
 * that say they play media, the ones seen playing ([NotificationState.players]), and the ones off.
 */
@Composable
internal fun MusicPlayersSheet(
    ignored: Set<String>,
    apps: SearchAppChoices,
    onFollowedChange: (packageName: String, isFollowed: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val declared by produceState<Set<String>?>(initialValue = null, context) {
        value = withContext(Dispatchers.Default) { mediaPlayerPackages(context) }
    }
    val seen by NotificationState.players.collectAsStateWithLifecycle()
    // As it was when the sheet opened, so a player turned back on keeps its row.
    val offAtOpen = remember { ignored }
    val players = declared?.let { packages -> playerApps(packages + seen + offAtOpen, apps) }
    val title = stringResource(R.string.settings_music_players)

    SettingsSheet(onDismiss = onDismiss) {
        V2BottomSheet(onDismiss = onDismiss, state = rememberV2SheetState(), title = title) {
            V2SheetLayout(title = title) {
                when {
                    players == null -> V2Message(text = stringResource(R.string.app_picker_loading))
                    players.isEmpty() -> V2Message(text = stringResource(R.string.settings_music_players_none))
                    else -> Column {
                        SettingsCard {
                            players.forEachIndexed { index, app ->
                                if (index > 0) SettingsDivider()
                                val packageName = app.component.packageName
                                V2SettingsRow(
                                    title = app.label,
                                    trailing = V2SettingsTrailing.Switch,
                                    checked = packageName !in ignored,
                                    onCheckedChange = { isOn -> onFollowedChange(packageName, isOn) },
                                    leading = { AppIcon(app, apps) },
                                    leadingSize = V2Spacing.leadingPlate,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        SettingsNote(text = stringResource(R.string.settings_music_players_note))
                    }
                }
            }
        }
    }
}
