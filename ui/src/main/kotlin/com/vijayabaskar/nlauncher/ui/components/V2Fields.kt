package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing

/** Leaves a 48 dp button at the field's end as much room above and below as beside it. */
private val TrailingButtonInset = 2.dp

/**
 * A text field: a 52 high pill, with an optional [label] above it and [supportingText] below, a
 * hint or, with [isError], what is wrong in words.
 *
 * - [onTile] in a sheet or card: `tile2` with no hairline, since the ground is already a tile.
 * - [leading] is a 20 dp glyph. [trailing] is a 48 dp button, such as one that clears the field.
 * - [spokenLabel] is what a screen reader calls the field. Set it when there is no [label] and the
 *   placeholder is an example rather than a name.
 * - [enabled] false dims all but [supportingText], which can then say why.
 */
@Composable
fun V2TextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String? = null,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    textStyle: TextStyle = LauncherTheme.typography.title,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onTile: Boolean = false,
    spokenLabel: String? = label ?: placeholder,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.pill
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    // All three are read only while drawing.
    val focus = rememberV2StateFraction(isFocused)
    val error = rememberV2StateFraction(isError)
    val enabledFraction = rememberV2StateFraction(enabled)
    Column(modifier = modifier) {
        if (label != null) {
            BasicText(
                text = label,
                style = typography.subtitle,
                color = { lerp(lerp(colors.text2, colors.text, focus.value), colors.accent, error.value) },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = V2Spacing.pageRowPadding)
                    .v2DisabledAlpha(enabledFraction)
                    .clearAndSetSemantics {},
            )
            Spacer(Modifier.height(V2Spacing.fieldLabelGap))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            interactionSource = source,
            modifier = Modifier
                .fillMaxWidth()
                .height(V2Spacing.menuItemHeight)
                .clip(shape)
                .background(if (onTile) colors.tile2 else colors.tile, shape)
                .v2DisabledAlpha(enabledFraction)
                .drawBehind {
                    val restWidth = if (onTile) 0f else V2Spacing.hairline.toPx()
                    val heldWidth = V2Spacing.fieldBorderFocused.toPx()
                    val width = restWidth + (heldWidth - restWidth) * maxOf(focus.value, error.value)
                    // A stroke of 0 still draws a hairline.
                    if (width <= 0f) return@drawBehind
                    drawRoundRect(
                        color = lerp(lerp(colors.line, colors.inverse, focus.value), colors.accent, error.value),
                        topLeft = Offset(width / 2f, width / 2f),
                        size = Size(size.width - width, size.height - width),
                        cornerRadius = CornerRadius(size.height / 2f),
                        style = Stroke(width = width),
                    )
                }
                .semantics {
                    if (spokenLabel != null) contentDescription = spokenLabel
                    if (isError) error(supportingText.orEmpty())
                },
            singleLine = singleLine,
            textStyle = textStyle.copy(color = colors.text),
            // Ink: the screen's one red is kept for the thing the user acts on.
            cursorBrush = SolidColor(colors.text),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = V2Spacing.pageRowPadding,
                            end = if (trailing != null) TrailingButtonInset else V2Spacing.pageRowPadding,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
                ) {
                    if (leading != null) {
                        Box(Modifier.size(V2Spacing.leadingGlyph), contentAlignment = Alignment.Center) { leading() }
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                text = placeholder,
                                style = textStyle,
                                color = colors.text3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                        innerTextField()
                    }
                    trailing?.invoke()
                }
            },
        )
        FieldMessage(supportingText, isError)
    }
}

/** The line under a field. It fades in and opens its space as it comes, and both again as it goes. */
@Composable
private fun FieldMessage(text: String?, isError: Boolean) {
    val colors = LauncherTheme.colors
    val error = rememberV2StateFraction(isError)
    val disabled = rememberAnimationsDisabled()
    // What it said last, still readable on its way out.
    val shown = remember { LastFieldMessage() }
    if (text != null) shown.text = text
    AnimatedVisibility(
        visible = text != null,
        enter = if (disabled) {
            EnterTransition.None
        } else {
            fadeIn(tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing)) +
                expandVertically(tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        },
        exit = if (disabled) {
            ExitTransition.None
        } else {
            fadeOut(tween(V2Motion.contentFadeOutMs, easing = V2Motion.smallStateEasing)) +
                shrinkVertically(tween(V2Motion.contentFadeOutMs, easing = V2Motion.smallStateEasing))
        },
    ) {
        BasicText(
            text = shown.text,
            style = LauncherTheme.typography.subtitle,
            color = { lerp(colors.text2, colors.accent, error.value) },
            modifier = Modifier
                .padding(start = V2Spacing.pageRowPadding, end = V2Spacing.pageRowPadding, top = V2Spacing.fieldLabelGap)
                .then(if (isError) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        )
    }
}

private class LastFieldMessage {
    var text = ""
}
