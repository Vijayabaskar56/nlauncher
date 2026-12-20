package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

private val AccessRowHeight = 52.dp
private val AccessRowGap = 10.dp
private val AccessRowPaddingStart = 16.dp
private val AccessRowPaddingEnd = 2.dp
private val DismissWidth = 40.dp
private val DismissGlyph = 16.dp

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
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val title = accessRowTitle(result.accesses)
    val allow = stringResource(R.string.access_allow)
    val dismiss = stringResource(R.string.access_row_dismiss)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AccessRowHeight)
            .clip(LauncherTheme.shapes.row)
            .background(colors.glass)
            .padding(start = AccessRowPaddingStart, end = AccessRowPaddingEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AccessRowGap),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = AccessRowHeight)
                .v2PressScale()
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
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AccessRowGap),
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
        Box(
            modifier = Modifier
                .size(width = DismissWidth, height = V2Spacing.touchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss)
                .semantics { contentDescription = dismiss },
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(V2Glyphs.Close, DismissGlyph, colors.text2)
        }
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
