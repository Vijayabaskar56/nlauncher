package com.vijayabaskar.nlauncher.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.LauncherProfile
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.apps.ProfileRules
import com.vijayabaskar.nlauncher.system.AddTileAnswer
import com.vijayabaskar.nlauncher.system.askToAddSearchTile
import com.vijayabaskar.nlauncher.system.canAskToAddSearchTile
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.ProfileGlyphs
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic

/**
 * What the Profiles page shows and does. [profiles] is null until read. [onSetLocked] pauses or
 * resumes a work profile, or locks or unlocks a private space, and calls its last argument when
 * Android refused.
 */
class ProfilesUi(
    val profiles: List<LauncherProfile>? = null,
    val onSetLocked: (profile: LauncherProfile, locked: Boolean, onRefused: () -> Unit) -> Unit = { _, _, onRefused -> onRefused() },
)

/**
 * One card per profile: its state, a pause or lock pill, and whether Search lists its apps.
 * Stateless: the activity passes the profiles, the settings decide Show in search.
 */
@Composable
internal fun ColumnScope.ProfilesSection(
    profiles: ProfilesUi,
    hiddenFromSearch: Set<String>,
    onShowInSearchChange: (ProfileKind, Boolean) -> Unit,
) {
    val messages = LocalSettingsMessages.current
    val haptic = LocalHapticFeedback.current
    val refused = stringResource(R.string.profiles_refused)
    val rows = ProfileRules.settingsRows(profiles.profiles.orEmpty())
    rows.forEachIndexed { index, profile ->
        if (index > 0) SettingsCardGap()
        SettingsCard {
            ProfileStateRow(
                profile = profile,
                onToggleLock = {
                    profiles.onSetLocked(profile, !profile.isLocked) {
                        haptic.performV2Haptic(V2HapticType.Reject)
                        messages.show(refused)
                    }
                },
            )
            if (profile.kind != ProfileKind.Personal) {
                SettingsDivider()
                SwitchRow(
                    label = stringResource(R.string.profiles_show_in_search),
                    description = stringResource(showInSearchDescription(profile.kind)),
                    checked = ProfileRules.isSearchable(profile.kind, hiddenFromSearch),
                    onCheckedChange = { shown -> onShowInSearchChange(profile.kind, shown) },
                    // A glyph keeps the switch's text in line with the profile's name above it.
                    leading = { V2Icon(V2Glyphs.Search, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
                )
            }
        }
    }
    val hasOtherProfiles = rows.any { profile -> profile.kind != ProfileKind.Personal }
    if (profiles.profiles != null && !hasOtherProfiles) {
        SettingsNote(text = stringResource(R.string.profiles_none))
    }
    if (rows.any { profile -> profile.kind == ProfileKind.Private }) {
        SettingsNote(text = stringResource(R.string.profiles_private_note))
    }
}

/** A profile's glyph, name and state, with the pill that pauses or locks it. */
@Composable
private fun ProfileStateRow(profile: LauncherProfile, onToggleLock: () -> Unit) {
    val name = stringResource(profileName(profile.kind))
    val action = lockActionLabel(profile)
    V2SettingsRow(
        title = name,
        subtitle = stringResource(stateLabel(profile)),
        trailing = V2SettingsTrailing.None,
        leading = { V2Icon(ProfileGlyphs.forKind(profile.kind), V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        action = if (action == null) {
            null
        } else {
            {
                val label = stringResource(action)
                NamedActionButton(
                    label = label,
                    spokenLabel = stringResource(R.string.profiles_action_description, label, name),
                    onClick = onToggleLock,
                    compact = true,
                    // A locked or paused profile's way back in is the row's main action.
                    style = if (profile.isLocked) V2ActionStyle.Primary else V2ActionStyle.Secondary,
                )
            }
        },
        // Read as one: the name, then its state. The button stays a node of its own.
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    )
}

/** How to add the Search tile: Android 13+ asks for it in one tap, older phones drag it in by hand. */
@Composable
internal fun SearchTileSection() {
    val context = LocalContext.current
    val messages = LocalSettingsMessages.current
    val canAsk = canAskToAddSearchTile
    val added = stringResource(R.string.search_tile_added)
    val alreadyAdded = stringResource(R.string.search_tile_already_added)
    SettingsSectionLabel(title = stringResource(R.string.search_tile_section))
    SettingsCard {
        val title = stringResource(R.string.search_tile_row_title)
        V2SettingsRow(
            title = title,
            subtitle = stringResource(if (canAsk) R.string.search_tile_row_subtitle else R.string.search_tile_row_subtitle_manual),
            trailing = V2SettingsTrailing.None,
            leading = { SettingsRowIcon(SettingRow.SearchTile) },
            action = if (canAsk) {
                {
                    val add = stringResource(R.string.search_tile_add)
                    NamedActionButton(
                        label = add,
                        spokenLabel = "$add, $title",
                        onClick = {
                            askToAddSearchTile(context) { answer ->
                                when (answer) {
                                    AddTileAnswer.Added -> messages.show(added, success = true)
                                    AddTileAnswer.AlreadyAdded -> messages.show(alreadyAdded)
                                    AddTileAnswer.NotAdded -> Unit
                                }
                            }
                        },
                        compact = true,
                        style = V2ActionStyle.Secondary,
                    )
                }
            } else {
                null
            },
        )
    }
}

@StringRes
private fun profileName(kind: ProfileKind): Int = when (kind) {
    ProfileKind.Personal -> R.string.profiles_personal
    ProfileKind.Work -> R.string.profiles_work
    ProfileKind.Private -> R.string.profiles_private
}

@StringRes
private fun stateLabel(profile: LauncherProfile): Int = when (profile.kind) {
    ProfileKind.Personal -> R.string.profiles_personal_subtitle
    ProfileKind.Work -> if (profile.isLocked) R.string.profiles_state_paused else R.string.profiles_state_on
    ProfileKind.Private -> if (profile.isLocked) R.string.profiles_state_locked else R.string.profiles_state_unlocked
}

@StringRes
private fun lockActionLabel(profile: LauncherProfile): Int? = when (profile.kind) {
    ProfileKind.Personal -> null
    ProfileKind.Work -> if (profile.isLocked) R.string.profiles_resume else R.string.profiles_pause
    ProfileKind.Private -> if (profile.isLocked) R.string.profiles_unlock else R.string.profiles_lock
}

@StringRes
private fun showInSearchDescription(kind: ProfileKind): Int = when (kind) {
    ProfileKind.Private -> R.string.profiles_show_in_search_private
    ProfileKind.Personal, ProfileKind.Work -> R.string.profiles_show_in_search_work
}
