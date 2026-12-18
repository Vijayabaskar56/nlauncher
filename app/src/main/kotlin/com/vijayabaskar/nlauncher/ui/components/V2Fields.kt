package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.theme.LauncherTheme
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
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        isError -> colors.red
        focused -> colors.inverse
        else -> colors.line
    }
    val borderWidth = if (focused || isError) V2Spacing.fieldBorderFocused else V2Spacing.hairline
    val labelColor = when {
        isError -> colors.red
        focused -> colors.text
        else -> colors.text2
    }
    Column(modifier = modifier) {
        Text(
            text = label,
            style = typography.subtitle,
            color = labelColor,
            maxLines = 1,
            modifier = Modifier.padding(start = V2Spacing.pageRowPadding),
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
                .border(borderWidth, borderColor, shape)
                .padding(horizontal = V2Spacing.pageRowPadding),
            singleLine = singleLine,
            textStyle = textStyle.copy(color = colors.text),
            cursorBrush = SolidColor(if (isError) colors.red else colors.accent),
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
                color = if (isError) colors.red else colors.text2,
                modifier = Modifier.padding(start = V2Spacing.pageRowPadding),
            )
        }
    }
}
