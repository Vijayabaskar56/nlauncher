package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/**
 * The row a provider's section shows until the user grants what it needs: what it asks for, why,
 * and an Allow pill. The whole row is one button, so a tap anywhere asks, and TalkBack reads it as
 * one item. Laid out like a result row so it sits in the list without a jump.
 */
@Composable
internal fun ProductionAccessRow(
    result: AccessResult,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val title = stringResource(accessTitle(result.access))
    val reason = stringResource(accessReason(result.access))
    val allow = stringResource(R.string.access_allow)
    val spoken = stringResource(R.string.access_allow_description, title, reason)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.resultRowHeight)
            .v2PressScale()
            .clip(LauncherTheme.shapes.row)
            .clickable(role = Role.Button, onClickLabel = allow, onClick = onAllow)
            .semantics { contentDescription = spoken }
            .padding(
                start = V2Spacing.resultRowPaddingStart,
                end = V2Spacing.resultRowPaddingEnd,
                top = V2Spacing.resultRowVerticalPadding,
                bottom = V2Spacing.resultRowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.resultRowGap),
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.leadingPlate)
                .background(colors.glass2, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(V2Glyphs.ShieldCheck, V2Spacing.leadingGlyph, colors.text)
        }
        Column(
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
            verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline),
        ) {
            Text(text = title, style = typography.title, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = reason, style = typography.subtitle, color = colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Drawn for the eye; the row is the button, so the pill adds no second TalkBack stop.
        Box(modifier = Modifier.clearAndSetSemantics {}) {
            V2ActionButton(label = allow, onClick = onAllow, compact = true)
        }
    }
}
