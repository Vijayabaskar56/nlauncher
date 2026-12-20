package com.vijayabaskar.nlauncher.ui.settings

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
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
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing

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
    val context = LocalContext.current
    val refused = stringResource(R.string.profiles_refused)
    val rows = ProfileRules.settingsRows(profiles.profiles.orEmpty())
    rows.forEachIndexed { index, profile ->
        if (index > 0) SettingsCardGap()
        SettingsCard {
            ProfileStateRow(
                profile = profile,
                onToggleLock = {
                    profiles.onSetLocked(profile, !profile.isLocked) {
                        Toast.makeText(context, refused, Toast.LENGTH_SHORT).show()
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
    val colors = LauncherTheme.colors
    val name = stringResource(profileName(profile.kind))
    val state = stringResource(stateLabel(profile))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.settingsRowHeight)
            .padding(horizontal = V2Spacing.pageRowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        V2Icon(ProfileGlyphs.forKind(profile.kind), V2Spacing.pageGlyph, colors.text)
        Column(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = "$name, $state" },
            verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline),
        ) {
            Text(
                text = name,
                style = LauncherTheme.typography.title,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state,
                style = LauncherTheme.typography.subtitle,
                color = colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        lockActionLabel(profile)?.let { action ->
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
    }
}

/** How to add the Search tile: Android 13+ asks for it in one tap, older phones drag it in by hand. */
@Composable
internal fun SearchTileSection() {
    val context = LocalContext.current
    val canAsk = canAskToAddSearchTile
    val added = stringResource(R.string.search_tile_added)
    val alreadyAdded = stringResource(R.string.search_tile_already_added)
    SettingsSectionLabel(title = stringResource(R.string.search_tile_section))
    SettingsCard {
        V2SettingsRow(
            title = stringResource(R.string.search_tile_row_title),
            subtitle = stringResource(if (canAsk) R.string.search_tile_row_subtitle else R.string.search_tile_row_subtitle_manual),
            trailing = if (canAsk) V2SettingsTrailing.Value else V2SettingsTrailing.None,
            value = if (canAsk) stringResource(R.string.search_tile_add) else null,
            leading = { SettingsRowIcon(SettingRow.SearchTile) },
            onClick = if (canAsk) {
                {
                    askToAddSearchTile(context) { answer ->
                        when (answer) {
                            AddTileAnswer.Added -> Toast.makeText(context, added, Toast.LENGTH_SHORT).show()
                            AddTileAnswer.AlreadyAdded -> Toast.makeText(context, alreadyAdded, Toast.LENGTH_SHORT).show()
                            AddTileAnswer.NotAdded -> Unit
                        }
                    }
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
