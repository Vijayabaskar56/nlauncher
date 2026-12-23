package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/**
 * The one row Search shows while sources still wait for access: "Find contacts, events and
 * files", an Allow pill, and a button that hides the row until Settings → Search brings it back.
 * No leading glyph: the words need the whole width to stay on one line beside the two buttons.
 * The row is the Allow button, so a tap anywhere but the hide button asks for all of it at once.
 */
@Composable
internal fun ProductionAccessRow(
    result: AccessResult,
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dismiss = stringResource(R.string.access_row_dismiss)
    AccessPlate(title = accessRowTitle(result.accesses), onAllow = onAllow, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(V2Spacing.touchTarget)
                .v2PressScale()
                .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = onDismiss)
                .semantics { contentDescription = dismiss },
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(V2Glyphs.Close, V2Spacing.iconSmall, LauncherTheme.colors.text2)
        }
    }
}

/** One line that asks: [title] and an Allow pill, both one button, then [end]. */
@Composable
internal fun AccessPlate(
    title: String,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val allow = stringResource(R.string.access_allow)
    val shape = LauncherTheme.shapes.row
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.glass)
            .border(V2Spacing.hairline, colors.glassLine, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = V2Spacing.resultRowHeight)
                // A row, so its press is the default fill, which reaches the row's own edge.
                .clickable(role = Role.Button, onClickLabel = allow, onClick = onAllow)
                // Set on the clickable node itself: a name added beside `clickable` lands on a
                // second node, leaving the button unnamed in the accessibility tree.
                .clearAndSetSemantics {
                    contentDescription = title
                    role = Role.Button
                    onClick(label = allow) {
                        onAllow()
                        true
                    }
                }
                .padding(start = V2Spacing.sectionPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.searchGap),
        ) {
            Text(
                text = title,
                style = typography.body,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Drawn for the eye; the row is the button and clears its children, so the pill adds no second TalkBack stop.
            V2ActionButton(label = allow, onClick = onAllow, compact = true)
        }
        end()
    }
}

/** "Find contacts, events and files", naming only the sources still waiting, in their order. */
@Composable
private fun accessRowTitle(accesses: List<RequiredAccess>): String {
    val nouns = accesses.map { access -> stringResource(accessNoun(access)) }
    return when (nouns.size) {
        0, 1 -> stringResource(R.string.access_row_find_one, nouns.firstOrNull().orEmpty())
        2 -> stringResource(R.string.access_row_find_two, nouns[0], nouns[1])
        3 -> stringResource(R.string.access_row_find_three, nouns[0], nouns[1], nouns[2])
        else -> stringResource(R.string.access_row_find_four, nouns[0], nouns[1], nouns[2], nouns[3])
    }
}

private fun accessNoun(access: RequiredAccess): Int = when (access) {
    RequiredAccess.Contacts -> R.string.access_noun_contacts
    RequiredAccess.Calendar -> R.string.access_noun_calendar
    RequiredAccess.Media -> R.string.access_noun_media
    RequiredAccess.Location -> R.string.access_noun_location
}
