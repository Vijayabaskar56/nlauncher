package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing

/**
 * One choice in a list to pick from, with a check at its end while [selected]. The check's space is
 * always there, so choosing never moves the text.
 *
 * It reads as a radio button; put the rows in a `selectableGroup()`. With [multiple] it reads as a
 * checkbox instead, for a list that takes several. The other parameters are [V2SettingsRow]'s:
 * [enabled] false dims all but [subtitle], which then says why, [leadingSize] is
 * [V2Spacing.leadingPlate] for a real icon, and [horizontalPadding] is [V2Spacing.sheetPadding] in
 * a sheet.
 */
@Composable
fun V2ChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    leadingSize: Dp = V2Spacing.pageGlyph,
    multiple: Boolean = false,
    enabled: Boolean = true,
    horizontalPadding: Dp = V2Spacing.pageRowPadding,
    interactionSource: MutableInteractionSource? = null,
) {
    val check = rememberV2StateFraction(selected)
    val choiceModifier = if (multiple) {
        Modifier.toggleable(
            value = selected,
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = Role.Checkbox,
            onValueChange = { onClick() },
        )
    } else {
        Modifier.selectable(
            selected = selected,
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = Role.RadioButton,
            onClick = onClick,
        )
    }
    V2RowBody(
        title = title,
        subtitle = subtitle,
        leading = leading,
        leadingSize = leadingSize,
        horizontalPadding = horizontalPadding,
        enabled = enabled,
        modifier = modifier.then(choiceModifier),
        end = { ChoiceCheck(check) },
    )
}

@Composable
private fun ChoiceCheck(fraction: State<Float>) {
    Box(
        Modifier.graphicsLayer {
            val shown = fraction.value
            alpha = shown
            val scale = V2Motion.glyphSwapScale + (1f - V2Motion.glyphSwapScale) * shown
            scaleX = scale
            scaleY = scale
        },
    ) {
        V2Icon(V2Glyphs.Check, V2Spacing.leadingGlyph, LauncherTheme.colors.text)
    }
}
