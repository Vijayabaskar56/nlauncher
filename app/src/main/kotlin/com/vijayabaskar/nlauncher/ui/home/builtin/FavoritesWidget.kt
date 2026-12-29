package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.ResultIcon
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/** The narrowest a favourite may be: its icon and a short label, or its icon alone. */
private val MinLabelledWidth = 68.dp
private val MinBareWidth = 48.dp

/** A favourite with its label under the icon; shorter rows drop the labels. */
private val LabelledItemHeight = 74.dp
private val BareItemHeight = 52.dp
private val MaxIconSize = 48.dp
private val LabelGap = V2Spacing.suggestedGap
private val TallPadding = 10.dp

/**
 * The user's favourites, any kind of result, in the order the tag manager keeps. The span sets
 * how many show: as many as fit at a readable size, never scrolled, so the widget never takes a
 * swipe meant for Home.
 */
@Composable
internal fun FavoritesWidget(modifier: Modifier = Modifier, shape: WidgetShape = WidgetShape.Auto) {
    val source = LocalBuiltinWidgets.current?.favorites
    if (source == null) {
        FavoritesWidgetContent(rows = emptyList(), icons = null, iconStyleKey = null, onLaunch = { _, _ -> }, modifier = modifier, shape = shape)
        return
    }
    FavoritesWidgetContent(
        rows = source.rows(),
        icons = source.icons,
        iconStyleKey = source.iconStyleKey,
        onLaunch = source.onLaunch,
        modifier = modifier,
        shape = shape,
    )
}

@Composable
internal fun FavoritesWidgetContent(
    rows: List<LauncherResult>,
    icons: RowIcons?,
    iconStyleKey: Any?,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    modifier: Modifier = Modifier,
    shape: WidgetShape = WidgetShape.Auto,
) {
    val plateShape = if (shape == WidgetShape.Auto) WidgetShape.RoundedSquare else shape
    if (rows.isEmpty() || icons == null) {
        WidgetMessage(
            glyph = V2Glyphs.Star,
            title = stringResource(R.string.builtin_favorites_empty),
            hint = stringResource(R.string.builtin_favorites_empty_hint),
            modifier = modifier,
            narrowTitle = stringResource(R.string.builtin_favorites_empty_short),
            shape = plateShape,
        )
        return
    }
    BoxWithConstraints(modifier = modifier) {
        // Less than the other widgets' padding: each icon already stands clear of its own cell's edge.
        val padding = if (maxHeight < CompactHeight) V2Spacing.stackGap else TallPadding
        BuiltinPlate(shape = plateShape, padding = PaddingValues(padding)) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val innerWidth = maxWidth
                val innerHeight = maxHeight
                val labelledRows = (innerHeight / LabelledItemHeight).toInt()
                val showLabels = labelledRows >= 1
                val columns = (innerWidth / if (showLabels) MinLabelledWidth else MinBareWidth).toInt().coerceAtLeast(1)
                val gridRows = if (showLabels) labelledRows else (innerHeight / BareItemHeight).toInt().coerceAtLeast(1)
                val itemHeight = innerHeight / gridRows
                val iconSize = minOf(MaxIconSize, itemHeight - if (showLabels) 26.dp else 8.dp, innerWidth / columns - 12.dp)
                val shown = rows.take(columns * gridRows)
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                    shown.chunked(columns).forEach { line ->
                        Row(modifier = Modifier.fillMaxWidth().height(itemHeight)) {
                            line.forEach { result ->
                                key(result.id) {
                                    FavoriteItem(result, icons, iconStyleKey, iconSize, showLabels, onLaunch, Modifier.weight(1f))
                                }
                            }
                            // Keep a short last row aligned to the columns above it.
                            repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteItem(
    result: LauncherResult,
    icons: RowIcons,
    iconStyleKey: Any?,
    iconSize: Dp,
    showLabel: Boolean,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    modifier: Modifier,
) {
    val iconBounds = remember { mutableStateOf<Rect?>(null) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .v2PressScale()
            .clickable(
                interactionSource = null,
                indication = V2FocusRing(LauncherTheme.shapes.row),
                role = Role.Button,
            ) { onLaunch(result, iconBounds.value) }
            .clearAndSetSemantics {
                contentDescription = result.title
                role = Role.Button
                onClick {
                    onLaunch(result, iconBounds.value)
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.onGloballyPositioned { coordinates -> iconBounds.value = coordinates.boundsInWindow() },
        ) {
            ResultIcon(result = result, size = iconSize, icons = icons, iconStyleKey = iconStyleKey)
        }
        if (showLabel) {
            Spacer(Modifier.height(LabelGap))
            Text(
                text = result.title,
                style = LauncherTheme.typography.iconLabel,
                color = LauncherTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(iconSize + 20.dp),
            )
        }
    }
}
