package com.vijayabaskar.nlauncher.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme

/** Counts above this read as "99+". Home's badge stops at 9: it has a pill to fit. */
const val MAX_ROW_COUNT = 99

/** The number for [count] notifications in Search and All apps, or null for none. */
fun rowCountLabel(count: Int): String? = when {
    count <= 0 -> null
    count > MAX_ROW_COUNT -> "$MAX_ROW_COUNT+"
    else -> count.toString()
}

/** How many notifications a row's app has: a plain number at the end of the row. Draws nothing for none. */
@Composable
internal fun RowCount(count: Int, modifier: Modifier = Modifier) {
    val data = LauncherTheme.typography.data
    CountText(count, remember(data) { data.copy(fontWeight = FontWeight.Medium) }, modifier)
}

/** How far a tile's number reaches back over its icon's box, whose corner a round icon leaves empty. */
private val TileCountOverlap = 3.dp
private val TileCountRise = 5.dp

/** [RowCount] for an icon tile: up beside the icon's top end corner, where it is aligned and takes no room. */
@Composable
internal fun TileCount(count: Int, modifier: Modifier = Modifier) {
    val data = LauncherTheme.typography.data
    val label = LauncherTheme.typography.iconLabel
    val style = remember(data, label) {
        data.copy(fontWeight = FontWeight.Medium, fontSize = label.fontSize, lineHeight = label.lineHeight)
    }
    CountText(
        count = count,
        style = style,
        modifier = modifier.layout { measurable, constraints ->
            val number = measurable.measure(constraints)
            layout(0, 0) { number.placeRelative(-TileCountOverlap.roundToPx(), -TileCountRise.roundToPx()) }
        },
    )
}

/** Fades as the edge dial comes out, whose wave needs that side of the list. */
@Composable
private fun CountText(count: Int, style: TextStyle, modifier: Modifier) {
    val label = rowCountLabel(count) ?: return
    val spoken = if (count > MAX_ROW_COUNT) {
        stringResource(R.string.badge_notification_count_many, MAX_ROW_COUNT)
    } else {
        pluralStringResource(R.plurals.badge_notification_count, count, count)
    }
    val dialFraction = LocalDialFraction.current
    Text(
        text = label,
        style = style,
        color = LauncherTheme.colors.text,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .graphicsLayer { alpha = 1f - dialFraction() }
            // Joins the row's spoken text; the title text that finds the row stays untouched.
            .clearAndSetSemantics { contentDescription = spoken },
    )
}
