package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import kotlin.math.roundToInt

/** One action in the search pill's overflow menu. */
@Immutable
data class V2OverflowAction(
    val label: String,
    val glyph: ImageVector,
    val onClick: () -> Unit,
)

/**
 * The overflow (three-dot) menu: one compact solid card of rows anchored to the button that
 * opened it, above it when there is room and below it otherwise, over a scrim, while the surface
 * behind blurs (see [V2BackdropCover]). [anchor] is the button's bounds in window coordinates.
 *
 * It grows out of the button: full opacity within [V2Motion.menuFadeInMs] and a scale spring from
 * [V2Motion.menuInitialScale] with the button's corner as the origin, so it never reads as a
 * translucent half-state over the list. A tap on the scrim, Back, or a pull down started on the
 * menu or the scrim closes it. Picking an item starts the destination while the menu closes.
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
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val scrimEnter = tween<Float>(if (disabled) 0 else V2Motion.scrimEnterMs, easing = V2Motion.menuEasing)
    val scrimExit = tween<Float>(if (disabled) 0 else V2Motion.scrimExitMs, easing = V2Motion.menuEasing)
    val menuTitle = stringResource(R.string.launcher_more_options)
    val gapPx = with(density) { V2Spacing.overflowMenuAnchorGap.roundToPx() }
    val marginPx = with(density) { V2Spacing.overflowMenuMargin.roundToPx() }
    val menuWidthPx = with(density) { V2Spacing.popupMenuWidth.roundToPx() }
    val menuHeightPx = with(density) { popupMenuHeight(actions.size).roundToPx() }
    val origin = remember { OverflowOrigin() }
    val pull = remember { V2PullDismissState() }
    val presence = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open, disabled) {
        if (open) pull.reset()
        val target = if (open) 1f else 0f
        if (disabled) presence.snapTo(target) else presence.animateTo(target, V2Motion.backdropSpring)
    }
    V2BackdropCover { presence.value * (1f - pull.fraction) }
    LaunchedEffect(menuHeightPx) { pull.extentPx = menuHeightPx.toFloat() }

    BackHandler(enabled = open, onBack = onDismiss)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                origin.value = IntOffset(position.x.roundToInt(), position.y.roundToInt())
            }
            .then(
                if (open) {
                    Modifier.v2PullToDismiss(state = pull, onDismiss = { currentOnDismiss() })
                } else {
                    Modifier
                },
            ),
    ) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(scrimEnter),
            exit = fadeOut(scrimExit),
        ) {
            // Only the open scrim takes taps; while it fades out the surface below stays reachable.
            V2Scrim(
                color = if (LauncherTheme.isLauncher) null else colors.scrim,
                onDismiss = if (open) onDismiss else null,
                alpha = { 1f - pull.fraction },
            )
        }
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
        // Grow from the button's corner: the trailing edge, and the menu edge nearest the button.
        val transformOrigin = TransformOrigin(1f, if (opensAbove) 1f else 0f)
        val scaleSpec: FiniteAnimationSpec<Float> = if (disabled) snap() else V2Motion.menuScaleSpring
        AnimatedVisibility(
            visible = open,
            modifier = Modifier.offset {
                IntOffset(placement.x, placement.y + pull.offsetPx.roundToInt())
            },
            enter = fadeIn(tween(if (disabled) 0 else V2Motion.menuFadeInMs, easing = V2Motion.menuEasing)) +
                scaleIn(
                    animationSpec = scaleSpec,
                    initialScale = V2Motion.menuInitialScale,
                    transformOrigin = transformOrigin,
                ),
            exit = fadeOut(tween(if (disabled) 0 else V2Motion.menuExitMs, easing = V2Motion.menuEasing)) +
                scaleOut(
                    animationSpec = tween(if (disabled) 0 else V2Motion.menuExitMs, easing = V2Motion.menuEasing),
                    targetScale = V2Motion.menuInitialScale,
                    transformOrigin = transformOrigin,
                ),
        ) {
            Column(
                modifier = Modifier
                    .v2PopupMenuCard()
                    .semantics { paneTitle = menuTitle },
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

/** The popup's height for [count] rows: the rows plus the card's padding above and below. */
internal fun popupMenuHeight(count: Int): Dp =
    V2Spacing.popupMenuItemHeight * count + V2Spacing.popupMenuPadding * 2

/**
 * The popup menu's card: one compact solid panel with rounded corners and a soft shadow, the same
 * for the three-dot menu and Home's menu. It is opaque, so nothing behind it shows through its rows.
 */
@Composable
fun Modifier.v2PopupMenuCard(): Modifier {
    val shape = LauncherTheme.shapes.group
    return this
        .width(V2Spacing.popupMenuWidth)
        .shadow(V2Spacing.popupMenuElevation, shape, clip = false)
        .clip(shape)
        .glass(shape, solid = true)
        .padding(V2Spacing.popupMenuPadding)
}

/**
 * One menu row: a single leaf button carrying [label], clickable only while the menu is open.
 * The pressed fill is clipped to the row's rounded shape, so a selection never shows a square
 * edge.
 */
@Composable
private fun OverflowMenuItem(
    label: String,
    glyph: ImageVector,
    enabled: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    V2PopupMenuItem(
        label = label,
        glyph = glyph,
        onClick = onAction,
        modifier = modifier,
        enabled = enabled,
        semanticsOverride = {
            contentDescription = label
            role = Role.Button
            if (enabled) {
                onClick(label = label) {
                    onAction()
                    true
                }
            }
        },
    )
}

/**
 * A row of a [v2PopupMenuCard]: a glyph and a one-line label, with a pressed fill clipped to the
 * row's rounded shape. Its label stays in the merged semantics unless [semanticsOverride]
 * replaces them.
 */
@Composable
fun V2PopupMenuItem(
    label: String,
    glyph: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    semanticsOverride: (SemanticsPropertyReceiver.() -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.row
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = modifier
            .height(V2Spacing.popupMenuItemHeight)
            .clip(shape)
            .background(if (pressed) colors.tile2 else Color.Transparent, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (semanticsOverride != null) Modifier.clearAndSetSemantics(semanticsOverride) else Modifier)
            .padding(horizontal = V2Spacing.popupMenuItemPaddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.popupMenuItemGap),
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
