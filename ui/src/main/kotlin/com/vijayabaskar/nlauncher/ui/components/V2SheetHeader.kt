package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing

/**
 * The centred title of a sheet or dialog, read as a heading: [icon] over it when the sheet is about one
 * thing, [subtitle] under it, and [action] at the end, which never moves the title. It leaves
 * [V2Spacing.dialogSpacing] under itself.
 *
 * A dialog already pads its contents, so pass 0 for [horizontalPadding] there.
 */
@Composable
fun V2SheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    horizontalPadding: Dp = V2Spacing.sheetPadding,
    icon: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, bottom = V2Spacing.dialogSpacing),
        content = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline),
            ) {
                if (icon != null) Box(Modifier.padding(bottom = V2Spacing.stackGap)) { icon() }
                Text(
                    text = title,
                    style = typography.cardHeader,
                    color = colors.text,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (subtitle != null) {
                    Text(text = subtitle, style = typography.subtitle, color = colors.text2, textAlign = TextAlign.Center)
                }
            }
            if (action != null) Box { action() }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val end = measurables.getOrNull(1)?.measure(loose)
        // The same room on both sides, so the title stays centred on the sheet.
        val side = end?.width ?: 0
        val text = measurables[0].measure(loose.copy(maxWidth = (loose.maxWidth - side * 2).coerceAtLeast(0)))
        // The action's touch target reaches into the space around the title rather than pushing it down.
        val height = maxOf(text.height, constraints.minHeight)
        layout(constraints.maxWidth, height) {
            text.place((constraints.maxWidth - text.width) / 2, (height - text.height) / 2)
            end?.placeRelative(constraints.maxWidth - end.width, (height - end.height) / 2)
        }
    }
}
