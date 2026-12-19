package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.v2PressScale

/** How far a folder's rounded corner sits in from its bounding square, where its badge centres. */
private val FolderCornerInset = 6.dp

/** The share of a circle's diameter from its bounding box corner to the circle at 45 degrees. */
private const val CircleCornerFraction = 0.1464f

/**
 * How far the remove badge's touch area reaches around its visible circle. It stays well short of
 * the 48 dp touch target: a 48 dp box from the corner of a 64 dp app circle or an 82 dp folder
 * reached past its centre, so a plain tap on the item in edit mode removed it.
 */
internal val RemoveBadgeHitSize = 36.dp

/** The offset that puts a [V2RemoveBadge]'s visible circle at [centre] from the item's top-start. */
internal fun removeBadgeHitOffset(centre: Dp): Dp = centre - RemoveBadgeHitSize / 2

/**
 * Where a remove badge goes, from the top-start of the item's shape: its centre sits on the
 * circle's edge at the top-start diagonal, or on a rounded square's corner, so the badge looks
 * attached to the shape instead of straddling its bounding box.
 */
internal fun removeBadgeOffset(isCircle: Boolean, shapeSize: Dp): Dp {
    val centre = if (isCircle) shapeSize * CircleCornerFraction else FolderCornerInset
    return removeBadgeHitOffset(centre)
}

/** Where a widget's remove badge sits: inside its top-start corner, on the widget, never above it. */
private val WidgetRemoveBadgeInset = 6.dp

/** The offset that puts a widget's remove badge [WidgetRemoveBadgeInset] in from its corner. */
internal val WidgetRemoveBadgeOffset = removeBadgeHitOffset(WidgetRemoveBadgeInset + HomeMetrics.removeBadge / 2)

/** The faint frame each widget shows in edit mode, so its badge and bounds read as one item. */
@Composable
internal fun EditWidgetFrame(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.border(
            V2Spacing.hairline,
            LauncherTheme.colors.text.copy(alpha = EditFrameAlpha),
            LauncherTheme.shapes.widget,
        ),
    )
}

private const val EditFrameAlpha = 0.28f

/**
 * A glass remove badge: a white 24 dp circle with a black minus glyph, attached to a tile's shape.
 * Its touch target is a full 48 dp while the drawn circle keeps its 24 dp corner position.
 */
@Composable
internal fun V2RemoveBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val removeLabel = stringResource(R.string.home_remove_tile)
    Box(
        modifier = modifier
            .size(RemoveBadgeHitSize)
            .v2PressScale()
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = removeLabel
                role = Role.Button
                this.onClick {
                    onClick.invoke()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(HomeMetrics.removeBadge)
                .clip(CircleShape)
                .background(colors.inverse)
                // A page-colour ring keeps the badge's edge on a wallpaper as light as its fill.
                .border(HomeMetrics.selectedStroke, colors.bg, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(V2Glyphs.Remove, V2Spacing.iconSmall, colors.onInverse)
        }
    }
}

/** The white 1.5 dp frame around the selected tile in edit mode. */
@Composable
internal fun V2SelectedTileFrame(modifier: Modifier = Modifier, shape: Shape = LauncherTheme.shapes.widget) {
    Box(
        modifier = modifier.border(HomeMetrics.selectedStroke, LauncherTheme.colors.text, shape),
    )
}

/**
 * A 1x1 folder's corner on Home. It is drawn at the app circle's size, where the widget corner
 * would round it into a circle, so it takes the smaller group corner and stays a rounded square.
 */
@Composable
internal fun homeFolderShape(): Shape = LauncherTheme.shapes.group

/** Which way a resize handle drags: a bar on the right edge, a bar on the bottom edge, or a dot. */
internal enum class ResizeHandleAxis { Horizontal, Vertical, Free }

private val HandleBarLength = 28.dp
private val HandleBarThickness = 6.dp

/**
 * A resize handle: a 16 dp dot, or for one axis a short rounded bar along the edge it moves,
 * drawn in the text colour inside a ring of the page colour so it reads on any widget or wallpaper. When the drag
 * callbacks are given, it sits inside a 48 dp touch target that reports drag deltas.
 */
@Composable
internal fun V2ResizeHandle(
    modifier: Modifier = Modifier,
    axis: ResizeHandleAxis = ResizeHandleAxis.Free,
    onDragStart: (() -> Unit)? = null,
    onDrag: ((Float, Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
    onDragCancel: (() -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val shape = if (axis == ResizeHandleAxis.Free) CircleShape else LauncherTheme.shapes.pill
    val visualSize = when (axis) {
        ResizeHandleAxis.Free -> Modifier.size(HomeMetrics.resizeHandle)
        ResizeHandleAxis.Horizontal -> Modifier.size(width = HandleBarThickness, height = HandleBarLength)
        ResizeHandleAxis.Vertical -> Modifier.size(width = HandleBarLength, height = HandleBarThickness)
    }
    // The page-colour ring sits outside the text-colour fill, so the handle is two-toned and
    // one tone always stands out from the wallpaper behind it.
    val ring = HomeMetrics.resizeHandleStroke
    val visual = Modifier
        .background(colors.bg, shape)
        .padding(ring)
        .then(visualSize)
        .background(colors.text, shape)
    if (onDrag == null) {
        Box(modifier = modifier.then(visual))
        return
    }
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    Box(
        modifier = modifier
            .size(V2Spacing.touchTarget)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { currentOnDragStart?.invoke() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount.x, dragAmount.y)
                    },
                    onDragEnd = { currentOnDragEnd?.invoke() },
                    onDragCancel = { currentOnDragCancel?.invoke() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(visual)
    }
}

/**
 * The lifted tile shown under a long-press menu: a 72 dp column with a white selected circle and
 * a white label. [icon] draws inside the circle at 24 dp.
 */
@Composable
internal fun HomeLiftedTile(
    label: String,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Column(
        modifier = modifier.size(width = HomeMetrics.liftedTileWidth, height = HomeMetrics.liftedTileHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.appCircle)
                .clip(CircleShape)
                .background(colors.inverse),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(HomeMetrics.liftedIcon), contentAlignment = Alignment.Center) { icon(colors.onInverse) }
        }
        Spacer(Modifier.size(HomeMetrics.labelGap))
        Text(
            text = label,
            style = typography.iconLabel,
            color = colors.text,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}
