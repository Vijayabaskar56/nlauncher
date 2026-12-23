package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass

/** How long a caller keeps a message up before it clears it, long enough to reach an Undo. */
const val V2MessageWindowMs = 4_000L

/** [V2MessageWindowMs], or longer when the user has asked Android for more time to read and to act. */
@Composable
fun v2MessageWindowMs(hasAction: Boolean): Long =
    LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = V2MessageWindowMs,
        containsText = true,
        containsControls = hasAction,
    ) ?: V2MessageWindowMs

/**
 * The one way to tell the user something inside the app: "Removed Chrome" with [actionLabel]
 * "Undo", "Added to Home" with [success], or what went wrong and what to do. Opaque, so it reads
 * over anything, and spoken by a screen reader as it appears.
 *
 * It shows while [message] is set and leaves when that goes null, still showing the last message,
 * so the text does not vanish before the pill. The caller places it (margins go in [modifier]),
 * clears [message] after [v2MessageWindowMs], and plays the haptic: only it knows whether a
 * finger asked for this.
 *
 * [success] is for a result that is off screen; it puts a check before the text. The action takes a
 * tap from the pill's first frame, and lets touches through to what is behind it once the pill leaves.
 */
@Composable
fun V2MessagePill(
    message: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    success: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val animationsDisabled = rememberAnimationsDisabled()
    // A plain holder, not state: it only follows [message], whose change recomposes this anyway.
    val last = remember { LastPillMessage() }
    if (message != null) {
        last.text = message
        last.action = actionLabel
        last.success = success
    }
    val action = last.action
    AnimatedVisibility(
        visible = message != null,
        enter = if (animationsDisabled) {
            EnterTransition.None
        } else {
            fadeIn(V2Motion.enter()) + slideInVertically(V2Motion.enter()) { height -> height / 4 }
        },
        exit = if (animationsDisabled) {
            ExitTransition.None
        } else {
            fadeOut(V2Motion.fast()) + slideOutVertically(V2Motion.fast()) { height -> height / 4 }
        },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = MessageMaxWidth)
                .heightIn(min = V2Spacing.menuItemHeight)
                .clip(shape)
                .glass(shape, solid = true)
                .padding(
                    start = V2Spacing.menuItemPaddingHorizontal,
                    end = if (action != null) MessageActionInset else V2Spacing.menuItemPaddingHorizontal,
                )
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.menuItemGap),
        ) {
            if (last.success) DotCheck()
            Text(
                text = last.text.orEmpty(),
                style = LauncherTheme.typography.menuItem,
                color = colors.text,
                maxLines = MessageMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(vertical = MessageTextPadding),
            )
            if (action != null) {
                // On its way out the pill still shows Undo, but there is nothing left to undo.
                val isLeaving = message == null
                val tap = if (isLeaving) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = V2FocusRing,
                        role = Role.Button,
                        onClick = onAction,
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = V2Spacing.touchTarget)
                        .v2PressScale(enabled = !isLeaving)
                        .then(tap)
                        .padding(horizontal = V2Spacing.actionButtonCompactPaddingHorizontal),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = action, style = LauncherTheme.typography.button, color = colors.text, maxLines = 1)
                }
            }
        }
    }
}

private class LastPillMessage(var text: String? = null, var action: String? = null, var success: Boolean = false)

/** Room for a sentence that says what to do; wider than this it wraps, then ellipsizes. */
private val MessageMaxWidth = 340.dp
private const val MessageMaxLines = 2

/** Keeps a wrapped message off the pill's edge; one line fits the pill's height without it. */
private val MessageTextPadding = 8.dp

/** The end inset beside the action, which carries its own padding. */
private val MessageActionInset = 6.dp

/** A check in dots. The message beside it says the same in words. */
@Composable
private fun DotCheck() {
    val ink = LauncherTheme.colors.text
    Canvas(Modifier.size(DotCheckWidth, DotCheckWidth * DotCheckRows / DotCheckColumns).clearAndSetSemantics {}) {
        val cell = size.width / DotCheckColumns
        for ((column, row) in DotCheckCells) {
            drawCircle(
                color = ink,
                radius = cell * DotCheckRadius,
                center = Offset((column + 0.5f) * cell, (row + 0.5f) * cell),
            )
        }
    }
}

private const val DotCheckColumns = 7
private const val DotCheckRows = 5
private val DotCheckWidth = 16.dp

/** Share of a cell. The dots only ever meet on the diagonal, so they can be fuller than the mark's. */
private const val DotCheckRadius = 0.5f

/** Column and row of each dot. */
private val DotCheckCells = listOf(0 to 2, 1 to 3, 2 to 4, 3 to 3, 4 to 2, 5 to 1, 6 to 0)
