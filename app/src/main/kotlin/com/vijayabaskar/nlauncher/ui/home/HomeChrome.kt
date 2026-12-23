package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** How far a folder's rounded corner sits in from its bounding square, where its badge centres. */
private val FolderCornerInset = 6.dp

/** The share of a circle's diameter from its bounding box corner to the circle at 45 degrees. */
private const val CircleCornerFraction = 0.1464f

/** The largest touch area a remove badge gets around its 24 dp circle. */
internal val RemoveBadgeMaxHit = 36.dp

/** How far the badge's touch area always stops short of the item's centre. */
private val RemoveBadgeCentreClearance = 4.dp

/** Where a widget's remove badge centres: inside its top-start corner, on the widget. */
private val WidgetRemoveBadgeCentre = 18.dp

/** Where a [V2RemoveBadge]'s touch area starts, from the item's top-start, and how big it is. */
internal class RemoveBadgePlacement(val offset: Dp, val hitSize: Dp)

/**
 * Places a remove badge whose circle would centre at [preferredCentre] on an item whose smaller
 * side is [itemSize]. A tap on the item's centre selects it, so the touch area, centred on the
 * badge, always stops [RemoveBadgeCentreClearance] short of the centre: it shrinks on small items
 * down to the badge itself, and on the smallest the badge moves out over the corner. A fixed
 * 48 dp box from the corner once reached past the centre, so tapping an item removed it.
 */
private fun removeBadgePlacement(preferredCentre: Dp, itemSize: Dp): RemoveBadgePlacement {
    val badge = HomeMetrics.removeBadge
    val centre = min(preferredCentre, itemSize / 2 - badge / 2 - RemoveBadgeCentreClearance)
    val toItemCentre = itemSize / 2 - centre
    val hitSize = ((toItemCentre - RemoveBadgeCentreClearance) * 2).coerceIn(badge, RemoveBadgeMaxHit)
    return RemoveBadgePlacement(offset = centre - hitSize / 2, hitSize = hitSize)
}

/**
 * A tile's remove badge: its centre sits on the circle's edge at the top-start diagonal, or on a
 * rounded square's corner, so the badge looks attached to the shape.
 */
internal fun tileRemoveBadge(isCircle: Boolean, shapeSize: Dp): RemoveBadgePlacement {
    val centre = if (isCircle) shapeSize * CircleCornerFraction else FolderCornerInset
    return removeBadgePlacement(centre, shapeSize)
}

/** A widget's remove badge: inside its top-start corner, on the widget, never above it. */
internal fun widgetRemoveBadge(width: Dp, height: Dp): RemoveBadgePlacement =
    removeBadgePlacement(WidgetRemoveBadgeCentre, min(width, height))

/** A design sample's badge, centred [centre] in from its item's corner, at the full touch size. */
internal fun sampleRemoveBadgeOffset(centre: Dp): Dp = centre - RemoveBadgeMaxHit / 2

/** The faint frame each widget shows in edit mode, so its badge and bounds read as one item. */
@Composable
internal fun EditWidgetFrame(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.border(
            V2Spacing.hairline,
            LauncherTheme.homeInk.ink.copy(alpha = EditFrameAlpha),
            LauncherTheme.shapes.widget,
        ),
    )
}

private const val EditFrameAlpha = 0.28f

/**
 * A glass remove badge: a white 24 dp circle with a black minus glyph, attached to a tile's shape.
 * TalkBack names it after [itemLabel], since every item shows one. It answers touches over [hitSize], at most [RemoveBadgeMaxHit]: a larger area would reach the
 * item's own centre (see [removeBadgePlacement]).
 */
@Composable
internal fun V2RemoveBadge(
    itemLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hitSize: Dp = RemoveBadgeMaxHit,
) {
    val colors = LauncherTheme.colors
    val removeLabel = stringResource(R.string.home_remove_item, itemLabel)
    Box(
        modifier = modifier
            .size(hitSize)
            .v2PressScale()
            .clickable(
                interactionSource = null,
                indication = V2FocusRing(CircleShape),
                role = Role.Button,
                onClick = onClick,
            )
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

/**
 * Home's page dots, in the wallpaper's ink. They take [position], a page and the share of the next one
 * the finger has pulled in, so the wide dot slides over with the page; the kit's `V2PageDots` only
 * knows whole pages. [position] is read while drawing, so a frame of a swipe only redraws. A
 * dot whose page was added or removed fades and makes its room; one page alone shows none.
 */
@Composable
internal fun HomePageDots(count: Int, position: () -> Float, label: String, modifier: Modifier = Modifier) {
    val shown = animateFloatAsState(
        targetValue = count.toFloat(),
        animationSpec = if (rememberAnimationsDisabled()) snap() else tween(V2Motion.indicatorMs, easing = V2Motion.smallStateEasing),
        label = "pageDots",
    )
    val leaving by remember { derivedStateOf { shown.value > 1f } }
    if (count <= 1 && !leaving) return
    val active = LauncherTheme.homeInk.ink
    val inactive = LauncherTheme.homeInk.pageDotOff
    Spacer(
        modifier = modifier
            .testTag("home_page_dots")
            .semantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            }
            .layout { measurable, _ ->
                val dots = shown.value
                val width = V2Spacing.pageActiveDotWidth.toPx() +
                    (dots - 1f) * (V2Spacing.pageDotSize + V2Spacing.pageDotGap).toPx()
                val placeable = measurable.measure(Constraints.fixed(width.roundToInt(), V2Spacing.pageDotSize.roundToPx()))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .drawBehind {
                val dots = shown.value
                val at = position()
                val dot = V2Spacing.pageDotSize.toPx()
                var start = 0f
                for (index in 0 until ceil(dots).toInt()) {
                    val presence = (dots - index).coerceIn(0f, 1f)
                    // Whole for the current page, shared by two while the finger is between them.
                    val fraction = (1f - abs(at - index)).coerceIn(0f, 1f)
                    val width = (dot + (V2Spacing.pageActiveDotWidth.toPx() - dot) * fraction) * presence
                    val color = lerp(inactive, active, fraction)
                    drawRoundRect(
                        color = color.copy(alpha = color.alpha * presence * (dots - 1f).coerceIn(0f, 1f)),
                        topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - start - width else start, 0f),
                        size = Size(width, dot),
                        cornerRadius = CornerRadius(dot / 2f),
                    )
                    start += width + V2Spacing.pageDotGap.toPx() * presence
                }
            },
    )
}

/** The white 1.5 dp frame around the selected tile in edit mode. */
@Composable
internal fun V2SelectedTileFrame(modifier: Modifier = Modifier, shape: Shape = LauncherTheme.shapes.widget) {
    Box(
        modifier = modifier.border(HomeMetrics.selectedStroke, LauncherTheme.homeInk.ink, shape),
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
