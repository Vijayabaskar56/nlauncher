package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/** The visible pill, inside its taller touch box. */
private val PillHeight = 34.dp
private val PillPaddingStart = 12.dp
private val PillPaddingEnd = 14.dp
private val PillGlyph = 16.dp
private val PillAppIcon = 20.dp
private val PillGlyphGap = 6.dp
private val PillGap = 8.dp

/**
 * What the typed query can do, as a row of pills right above the search field: Call and Message
 * for a number, Set alarm for a time, and so on. It scrolls sideways when the actions overflow.
 * The action Enter runs, if any, is drawn filled, the way the top result is marked in the list.
 */
@Composable
internal fun QuickActionPills(
    actions: List<QuickActionResult>,
    enterTarget: LauncherResult?,
    onLaunch: (LauncherResult) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: Dp = V2Spacing.searchMargin,
    icons: RowIcons? = null,
) {
    val spokenRow = stringResource(R.string.quick_actions_row_description)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                isTraversalGroup = true
                contentDescription = spokenRow
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = contentPadding),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            QuickActionPill(action = action, isEnterTarget = action == enterTarget, icons = icons, onClick = { onLaunch(action) })
        }
    }
}

/**
 * One action. TalkBack reads only its name, such as "Call": the Enter button already reads the
 * action with what it acts on, and the row says the actions are for what was typed.
 */
@Composable
private fun QuickActionPill(action: QuickActionResult, isEnterTarget: Boolean, icons: RowIcons?, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.pill
    val label = quickActionTitle(action.action)
    val content = if (isEnterTarget) colors.onInverse else colors.text
    val plate = if (isEnterTarget) {
        Modifier.background(colors.inverse, shape)
    } else {
        Modifier.background(colors.glass, shape).border(V2Spacing.hairline, colors.glassLine, shape)
    }
    Box(
        modifier = Modifier
            .heightIn(min = V2Spacing.touchTarget)
            .v2PressScale()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            // Set on the clickable node itself: a name added beside `clickable` lands on a second,
            // unnamed-button node in the accessibility tree.
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(PillHeight)
                .then(plate)
                .padding(start = PillPaddingStart, end = PillPaddingEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillIcon(action, icons, content)
            Spacer(Modifier.width(PillGlyphGap))
            Text(
                text = label,
                style = if (isEnterTarget) typography.chipLabelSelected else typography.chipLabel,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The kind's glyph, or for a search inside an app, that app's icon once it loads. */
@Composable
private fun PillIcon(action: QuickActionResult, icons: RowIcons?, tint: Color) {
    val glyph = quickActionGlyph(action.action.kind)
    if (icons == null || !action.hasImage) {
        V2Icon(glyph, PillGlyph, tint)
        return
    }
    AsyncIcon(
        key = action.id,
        size = PillAppIcon,
        load = { sizePx -> icons.load(action, sizePx) },
        cached = { sizePx -> icons.cached(action, sizePx) },
        placeholder = { V2Icon(glyph, PillGlyph, tint) },
    )
}
