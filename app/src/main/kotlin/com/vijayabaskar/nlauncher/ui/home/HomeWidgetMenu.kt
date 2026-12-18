package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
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
import com.vijayabaskar.nlauncher.ui.components.V2LiftState
import com.vijayabaskar.nlauncher.ui.components.V2Scrim
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2LiftState
import com.vijayabaskar.nlauncher.ui.components.v2Lift
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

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
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    motion: PopMotion? = null,
    liftState: V2LiftState? = null,
) {
    val colors = LauncherTheme.colors
    val pop = motion ?: rememberPopMotion(initialOpen = false)
    val lift = liftState ?: rememberV2LiftState()
    val disabled = rememberAnimationsDisabled()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) runCatching { focusRequester.requestFocus() }
    }
    LaunchedEffect(visible, disabled) {
        if (visible) {
            if (disabled) {
                coroutineScope {
                    launch { lift.animateLifted(true, animationsDisabled = true) }
                    launch { pop.snapTo(1f) }
                }
            } else {
                coroutineScope {
                    launch { lift.animateLifted(true) }
                    launch { pop.open() }
                }
            }
        } else {
            if (disabled) {
                coroutineScope {
                    launch { lift.animateLifted(false, animationsDisabled = true) }
                    launch { pop.snapTo(0f) }
                }
            } else {
                coroutineScope {
                    launch { lift.animateLifted(false) }
                    launch { pop.close() }
                }
            }
            onHidden()
        }
    }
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
    val menuOriginX = ((widgetLeftDp + widgetWidthDp / 2f - placement.x) / menuWidth).coerceIn(0f, 1f)
    val menuAboveWidget = placement.y < widgetTopDp
    val edgeY = if (menuAboveWidget) widgetTopDp else widgetTopDp + widgetHeightDp
    val menuOriginY = ((edgeY - placement.y) / menuHeight).coerceIn(0f, 1f)
    val panel = LauncherTheme.shapes.widget
    Box(modifier = modifier.fillMaxSize()) {
        V2Scrim(
            modifier = Modifier.bleedIntoSystemBars(),
            onDismiss = onDismiss,
            alpha = { pop.fraction },
        )
        Box(
            modifier = Modifier
                .offset(x = widgetLeftDp.dp, y = widgetTopDp.dp)
                .size(width = widgetWidthDp.dp, height = widgetHeightDp.dp)
                .then(Modifier.v2Lift(state = lift, shape = panel))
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
                    modifier = Modifier.fillMaxSize().background(colors.tile),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = typography.subtitle,
                        color = colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .graphicsLayer {
                    val fraction = pop.fraction
                    alpha = popAlpha(fraction)
                    val scale = popScale(fraction)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(menuOriginX, menuOriginY)
                }
                .offset(x = placement.x.dp, y = placement.y.dp)
                .width(HomeMetrics.menuWidth)
                .focusRequester(focusRequester)
                .focusable()
                .semantics {
                    paneTitle = label
                    isTraversalGroup = true
                },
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
