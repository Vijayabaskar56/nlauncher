package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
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
 *
 * It opens from the button (scale [V2Motion.menuInitialScale] + fade with the button as transform
 * origin) over [V2Motion.menuEnterMs], and closes faster over [V2Motion.menuExitMs]. Dismissing
 * to pick an item starts the destination transition while the menu closes, never flashing.
 */
@Composable
fun V2OverflowMenuOverlay(
    open: Boolean,
    anchor: Rect?,
    actions: List<V2OverflowAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (anchor == null || actions.isEmpty()) return
    var everOpened by remember { mutableStateOf(open) }
    SideEffect { if (open) everOpened = true }
    if (!open && !everOpened) return
    val colors = LauncherTheme.colors
    val density = LocalDensity.current
    val disabled = rememberAnimationsDisabled()
    val scrimEnter = tween<Float>(if (disabled) 0 else V2Motion.scrimEnterMs, easing = V2Motion.menuEasing)
    val scrimExit = tween<Float>(if (disabled) 0 else V2Motion.scrimExitMs, easing = V2Motion.menuEasing)
    val menuEnter = tween<Float>(if (disabled) 0 else V2Motion.menuEnterMs, easing = V2Motion.menuEasing)
    val menuExit = tween<Float>(if (disabled) 0 else V2Motion.menuExitMs, easing = V2Motion.menuEasing)
    val menuTitle = stringResource(R.string.launcher_more_options)
    val gapPx = with(density) { V2Spacing.overflowMenuAnchorGap.roundToPx() }
    val pillGapPx = with(density) { V2Spacing.overflowMenuGap.roundToPx() }
    val marginPx = with(density) { V2Spacing.overflowMenuMargin.roundToPx() }
    val menuWidthPx = with(density) { V2Spacing.overflowMenuWidth.roundToPx() }
    val itemHeightPx = with(density) { V2Spacing.menuItemHeight.roundToPx() }
    val menuHeightPx = actions.size * itemHeightPx + (actions.size - 1) * pillGapPx
    val origin = remember { OverflowOrigin() }

    BackHandler(enabled = open, onBack = onDismiss)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                origin.value = IntOffset(position.x.roundToInt(), position.y.roundToInt())
            },
    ) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(scrimEnter),
            exit = fadeOut(scrimExit),
        ) {
            // Only the open scrim takes taps; while it fades out the Home surface stays reachable.
            val scrimColor = if (LauncherTheme.isLauncher) colors.scrimGlass else colors.scrim
            val scrimModifier = if (open) {
                Modifier
                    .fillMaxSize()
                    .background(scrimColor)
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onDismiss)
            } else {
                Modifier
                    .fillMaxSize()
                    .background(scrimColor)
            }
            Box(modifier = scrimModifier)
        }
        if (open || everOpened) {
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
            val opensAbove = placement.y + menuHeightPx <= localAnchor.top
            // Scale from the button's edge: trailing edge x, and the menu edge nearest the button y.
            val transformOrigin = TransformOrigin(1f, if (opensAbove) 1f else 0f)
            AnimatedVisibility(
                visible = open,
                modifier = Modifier.offset { IntOffset(placement.x, placement.y) },
                enter = fadeIn(menuEnter) +
                    scaleIn(
                        animationSpec = menuEnter,
                        initialScale = V2Motion.menuInitialScale,
                        transformOrigin = transformOrigin,
                    ),
                exit = fadeOut(menuExit) +
                    scaleOut(
                        animationSpec = menuExit,
                        targetScale = V2Motion.menuInitialScale,
                        transformOrigin = transformOrigin,
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .width(V2Spacing.overflowMenuWidth)
                        .semantics { paneTitle = menuTitle },
                    verticalArrangement = Arrangement.spacedBy(V2Spacing.overflowMenuGap),
                ) {
                    actions.forEach { action ->
                        OverflowMenuItem(
                            label = action.label,
                            glyph = action.glyph,
                            enabled = open,
                            onAction = {
                                onDismiss()
                                action.onClick()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/** One menu row: a single leaf button carrying [label], clickable only while the menu is open. */
@Composable
private fun OverflowMenuItem(
    label: String,
    glyph: ImageVector,
    enabled: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    var pillModifier = modifier
        .height(V2Spacing.menuItemHeight)
        .clip(shape)
    pillModifier = if (LauncherTheme.isLauncher) {
        pillModifier
            .background(colors.glass, shape)
            .border(1.dp, colors.glassLine, shape)
    } else {
        // Page surfaces keep solid tiles, without the glass stroke.
        pillModifier.background(colors.tile, shape)
    }
    Row(
        modifier = pillModifier
            .v2PressScale()
            .clickable(enabled = enabled, role = Role.Button, onClick = onAction)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                if (enabled) {
                    onClick(label = label) {
                        onAction()
                        true
                    }
                }
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(V2Spacing.leadingGlyph), contentAlignment = Alignment.Center) {
            V2Icon(glyph, V2Spacing.leadingGlyph, colors.text)
        }
        Text(
            text = label,
            style = typography.menuItem,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Window origin of the overlay root; written on layout without triggering recomposition. */
private class OverflowOrigin {
    var value: IntOffset = IntOffset.Zero
}
