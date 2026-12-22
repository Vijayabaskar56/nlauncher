package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing

/**
 * The title of a sheet or dialog, read as a heading, over an optional [subtitle] and with an
 * optional [action] at its end. It leaves [V2Spacing.pageRowGap] under itself.
 *
 * A dialog already pads its contents, so pass 0 for [horizontalPadding] there.
 */
@Composable
fun V2SheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    horizontalPadding: Dp = V2Spacing.sheetPadding,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, bottom = V2Spacing.pageRowGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
            Text(
                text = title,
                style = typography.cardHeader,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(text = subtitle, style = typography.subtitle, color = colors.text2)
            }
        }
        action?.invoke()
    }
}
