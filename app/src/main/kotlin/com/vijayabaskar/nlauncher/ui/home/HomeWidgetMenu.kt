package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2MenuItemPill

/**
 * A widget's long-press menu over a scrim: the widget itself is drawn raised above the scrim at
 * its grid rect, and the menu sits beside it, above when there is room and below otherwise,
 * never covering the widget. The lift animation is applied to this layer later.
 */
@Composable
internal fun HomeWidgetMenuOverlay(
    label: String,
    snapshot: ImageBitmap?,
    widgetLeftDp: Float,
    widgetTopDp: Float,
    widgetWidthDp: Float,
    widgetHeightDp: Float,
    screenWidthDp: Float,
    screenHeightDp: Float,
    onResize: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val resizeLabel = stringResource(R.string.home_widget_resize)
    val removeLabel = stringResource(R.string.home_drag_remove)
    val actions = listOf(
        Pair(resizeLabel, V2Glyphs.Resize) to onResize,
        Pair(removeLabel, V2Glyphs.CircleMinus) to onRemove,
    )
    val menuWidth = HomeMetrics.menuWidth.value
    val menuGap = HomeMetrics.menuGap.value
    val itemHeight = V2Spacing.menuItemHeight.value
    val menuHeight = actions.size * itemHeight + (actions.size - 1) * menuGap
    val placement = widgetMenuPlacement(
        widgetLeft = widgetLeftDp,
        widgetTop = widgetTopDp,
        widgetWidth = widgetWidthDp,
        widgetHeight = widgetHeightDp,
        menuWidth = menuWidth,
        menuHeight = menuHeight,
        screenWidth = screenWidthDp,
        screenHeight = screenHeightDp,
        gap = menuGap,
        margin = HomeMetrics.padH.value,
    )
    val panel = LauncherTheme.shapes.panel
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .bleedIntoSystemBars()
                .background(colors.scrimGlass)
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        )
        Box(
            modifier = Modifier
                .offset(x = widgetLeftDp.dp, y = widgetTopDp.dp)
                .size(width = widgetWidthDp.dp, height = widgetHeightDp.dp)
                .clip(panel),
            contentAlignment = Alignment.Center,
        ) {
            if (snapshot != null) {
                Image(
                    bitmap = snapshot,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(colors.backgroundSecondary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = typography.subtitle,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .offset(x = placement.x.dp, y = placement.y.dp)
                .width(HomeMetrics.menuWidth)
                .semantics { paneTitle = label },
            verticalArrangement = Arrangement.spacedBy(HomeMetrics.menuGap),
        ) {
            actions.forEach { (item, action) ->
                V2MenuItemPill(
                    label = item.first,
                    leading = { V2Icon(item.second, HomeMetrics.menuGlyph, colors.text) },
                    onClick = {
                        onDismiss()
                        action()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
