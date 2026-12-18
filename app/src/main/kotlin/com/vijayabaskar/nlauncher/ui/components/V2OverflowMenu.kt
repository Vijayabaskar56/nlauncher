package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import kotlin.math.roundToInt

/** One action in the search pill's overflow menu. */
@Immutable
data class V2OverflowAction(
    val label: String,
    val glyph: ImageVector,
    val onClick: () -> Unit,
)

/**
 * The search pill's overflow menu: the same glass menu pills as Home's long-press menu, anchored
 * to the three-dot button above it (or below when there is no room above) over a scrim.
 * [anchor] is the button's bounds in window coordinates.
 */
@Composable
fun V2OverflowMenuOverlay(
    open: Boolean,
    anchor: Rect?,
    actions: List<V2OverflowAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!open || anchor == null || actions.isEmpty()) return
    val colors = LauncherTheme.colors
    val density = LocalDensity.current
    val menuTitle = stringResource(R.string.launcher_more_options)
    val gapPx = with(density) { V2Spacing.overflowMenuAnchorGap.roundToPx() }
    val pillGapPx = with(density) { V2Spacing.overflowMenuGap.roundToPx() }
    val marginPx = with(density) { V2Spacing.overflowMenuMargin.roundToPx() }
    val menuWidthPx = with(density) { V2Spacing.overflowMenuWidth.roundToPx() }
    val itemHeightPx = with(density) { V2Spacing.menuItemHeight.roundToPx() }
    val menuHeightPx = actions.size * itemHeightPx + (actions.size - 1) * pillGapPx
    val origin = remember { mutableStateOf(IntOffset.Zero) }

    BackHandler(onBack = onDismiss)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                origin.value = IntOffset(position.x.roundToInt(), position.y.roundToInt())
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrimGlass)
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        )
        val localAnchor = PixelRect(
            left = (anchor.left - origin.value.x).roundToInt(),
            top = (anchor.top - origin.value.y).roundToInt(),
            right = (anchor.right - origin.value.x).roundToInt(),
            bottom = (anchor.bottom - origin.value.y).roundToInt(),
        )
        val placement = overflowMenuPlacement(
            anchor = localAnchor,
            menuWidth = menuWidthPx,
            menuHeight = menuHeightPx,
            boundsWidth = constraints.maxWidth,
            boundsHeight = constraints.maxHeight,
            gap = gapPx,
            margin = marginPx,
        )
        Column(
            modifier = Modifier
                .offset { IntOffset(placement.x, placement.y) }
                .width(V2Spacing.overflowMenuWidth)
                .semantics { paneTitle = menuTitle },
            verticalArrangement = Arrangement.spacedBy(V2Spacing.overflowMenuGap),
        ) {
            actions.forEach { action ->
                V2MenuItemPill(
                    label = action.label,
                    leading = { V2Icon(action.glyph, V2Spacing.leadingGlyph, colors.text) },
                    onClick = {
                        onDismiss()
                        action.onClick()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
