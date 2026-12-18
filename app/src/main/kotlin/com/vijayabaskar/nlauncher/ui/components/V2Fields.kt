package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing

/** A v2 page text field: a solid tile pill with a label above and optional hint or error below. */
@Composable
fun V2TextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    textStyle: TextStyle = LauncherTheme.typography.title,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.pill
    val disabled = rememberAnimationsDisabled()
    var focused by remember { mutableStateOf(false) }
    val focus = remember { Animatable(0f) }
    LaunchedEffect(focused, disabled) {
        val target = if (focused) 1f else 0f
        if (disabled) focus.snapTo(target) else focus.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
    }
    // Flip the label ink once as the focus border crosses halfway, not on every frame.
    val focusSettled by remember { derivedStateOf { focus.value >= 0.5f } }
    val labelColor = when {
        isError -> colors.accent
        focusSettled -> colors.text
        else -> colors.text2
    }
    val density = LocalDensity.current
    val hairlinePx = with(density) { V2Spacing.hairline.toPx() }
    val focusedWidthPx = with(density) { V2Spacing.fieldBorderFocused.toPx() }
    Column(modifier = modifier) {
        Text(
            text = label,
            style = typography.subtitle,
            color = labelColor,
            maxLines = 1,
            modifier = Modifier
                .padding(start = V2Spacing.pageRowPadding)
                .clearAndSetSemantics {},
        )
        Spacer(Modifier.height(V2Spacing.fieldLabelGap))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(V2Spacing.menuItemHeight)
                .onFocusChanged { focused = it.isFocused }
                .clip(shape)
                .background(colors.tile, shape)
                .drawBehind {
                    val fraction = focus.value
                    val color = if (isError) colors.accent else lerp(colors.line, colors.inverse, fraction)
                    val width = if (isError) focusedWidthPx else hairlinePx + (focusedWidthPx - hairlinePx) * fraction
                    val inset = width / 2f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - width, size.height - width),
                        cornerRadius = CornerRadius(size.height / 2f),
                        style = Stroke(width = width),
                    )
                }
                .semantics {
                    contentDescription = label
                    if (isError) error(supportingText.orEmpty())
                }
                .padding(horizontal = V2Spacing.pageRowPadding),
            singleLine = singleLine,
            textStyle = textStyle.copy(color = colors.text),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { innerTextField ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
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
            },
        )
        if (supportingText != null) {
            Spacer(Modifier.height(V2Spacing.fieldLabelGap))
            Text(
                text = supportingText,
                style = typography.subtitle,
                color = if (isError) colors.accent else colors.text2,
                modifier = Modifier
                    .padding(start = V2Spacing.pageRowPadding)
                    .then(
                        if (isError) {
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}
