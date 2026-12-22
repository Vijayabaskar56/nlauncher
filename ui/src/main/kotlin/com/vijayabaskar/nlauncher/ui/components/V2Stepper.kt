package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing

/**
 * A number between two round buttons that take one off and add one, within [range]. Put it in
 * [V2SettingsRow]'s `action`, beside the title that says what it counts.
 *
 * Each step is a tick. The button at its end dims, and pressing it answers with a refusal instead of
 * silence. The number changes at once: it moves under the finger and must be readable straight away.
 *
 * [decreaseLabel] and [increaseLabel] name the buttons for a screen reader. [valueLabel] is what is
 * drawn when the bare number is not enough, and [spokenValue] what is read out, which a change is.
 */
@Composable
fun V2Stepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    decreaseLabel: String,
    increaseLabel: String,
    modifier: Modifier = Modifier,
    valueLabel: String = value.toString(),
    spokenValue: String = valueLabel,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val enabledFraction = rememberV2StateFraction(enabled)

    fun step(next: Int) {
        val isAllowed = next in range
        haptic.performV2Haptic(if (isAllowed) V2HapticType.Tick else V2HapticType.Reject)
        if (isAllowed) onValueChange(next)
    }

    Row(modifier = modifier.v2DisabledAlpha(enabledFraction), verticalAlignment = Alignment.CenterVertically) {
        StepButton(V2Glyphs.Remove, decreaseLabel, enabled, isAtEnd = value <= range.first, onClick = { step(value - 1) })
        Text(
            text = valueLabel,
            style = LauncherTheme.typography.data,
            color = LauncherTheme.colors.text,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = V2Spacing.touchTarget)
                .clearAndSetSemantics {
                    contentDescription = spokenValue
                    liveRegion = LiveRegionMode.Polite
                },
        )
        StepButton(V2Glyphs.Plus, increaseLabel, enabled, isAtEnd = value >= range.last, onClick = { step(value + 1) })
    }
}

/** One of the stepper's buttons: a 36 dp outlined plate in a 48 dp target. */
@Composable
private fun StepButton(glyph: ImageVector, label: String, enabled: Boolean, isAtEnd: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val withinRange = rememberV2StateFraction(!isAtEnd)
    Box(
        modifier = Modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale(enabled = enabled && !isAtEnd)
            // Still answers a finger at its end, to refuse; a screen reader is told it is disabled.
            .clickable(interactionSource = null, indication = V2FocusRing, enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                if (!enabled || isAtEnd) {
                    disabled()
                } else {
                    onClick {
                        onClick()
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .v2DisabledAlpha(withinRange)
                .size(V2Spacing.smallIcon)
                .border(V2Spacing.hairline, colors.line, LauncherTheme.shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(glyph, V2Spacing.iconSmall, colors.text)
        }
    }
}
