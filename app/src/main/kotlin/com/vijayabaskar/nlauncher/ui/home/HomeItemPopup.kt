package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.menuColors
import com.vijayabaskar.nlauncher.ui.components.menuDimColor
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2MenuPlate
import com.vijayabaskar.nlauncher.ui.components.v2ModalFocus
import kotlin.math.roundToInt

/**
 * One action in an item's popup: an icon over a short caption, in red when it is [destructive]. A
 * shortcut can draw an [icon] of its own, at the size it is given, in place of [glyph].
 */
internal class HomePopupAction(
    val label: String,
    val glyph: ImageVector,
    val destructive: Boolean = false,
    val icon: (@Composable (Dp) -> Unit)? = null,
    val onClick: () -> Unit,
)

/** How the held item stays lit while Home dims around it. */
internal sealed interface ItemSpotlight {
    /** The item leaves a hole of its [shape] in the dim: a widget, which cannot be drawn twice. */
    class Cut(val shape: Shape) : ItemSpotlight

    /** The page leaves the item out and [face] draws it above the dim, label and all, centred on its bounds. */
    class Face(val face: @Composable () -> Unit) : ItemSpotlight
}

private val ActionMinWidth = 72.dp
private val ActionMinHeight = 56.dp
private val ActionVerticalPadding = 10.dp
private val ActionCaptionGap = 6.dp
private val PlateGap = 6.dp
private val PopupMaxWidth = 320.dp

/** The pill's ends are round, so its first and last actions stand this far in. */
private val ActionBarPaddingHorizontal = 8.dp

private val ShortcutTileMinHeight = 56.dp
private val ShortcutDisc = 36.dp

/** A caption too wide for its share of the popup, such as "Uninstall updates", takes two lines. */
private const val ActionCaptionLines = 2
private const val ShortcutLabelLines = 2
private const val ShortcutColumns = 2

/**
 * The long-press popup for a Home tile or widget, anchored right above the item (below it when there
 * is no room) and kept inside the screen: [actions] in a pill, over a card of the app's own
 * [shortcuts], two to a row. With a [spotlight] Home dims around the item, which stays lit; without
 * one, as in edit mode where the item wears its own frame, Home stays as it is. A tap anywhere else
 * dismisses it. Once it starts closing it takes no more touches. [itemBounds] are in this layer's
 * pixels.
 */
@Composable
internal fun HomeItemPopup(
    title: String,
    itemBounds: Rect?,
    actions: List<HomePopupAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    shortcuts: List<HomePopupAction> = emptyList(),
    spotlight: ItemSpotlight? = null,
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    motion: PopMotion? = null,
) {
    val density = LocalDensity.current
    val pop = motion ?: rememberPopMotion(initialOpen = false)
    val disabled = rememberAnimationsDisabled()
    var popupSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(visible, disabled) {
        if (visible) {
            if (disabled) pop.snapTo(1f) else pop.open()
        } else {
            if (disabled) pop.snapTo(0f) else pop.close()
            onHidden()
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = constraints.maxWidth.toFloat()
        val screenHeight = constraints.maxHeight.toFloat()
        val placement = with(density) {
            val item = itemBounds?.let { bounds -> PxRect(bounds.left, bounds.top, bounds.right, bounds.bottom) }
                ?: PxRect(screenWidth / 2f, screenHeight / 2f, screenWidth / 2f, screenHeight / 2f)
            itemPopupPlacement(
                item = item,
                popupWidth = popupSize.width.toFloat(),
                popupHeight = popupSize.height.toFloat(),
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                gap = V2Spacing.overflowMenuAnchorGap.toPx(),
                margin = V2Spacing.overflowMenuMargin.toPx(),
            )
        }
        val measured = popupSize != IntSize.Zero
        if (spotlight != null && itemBounds != null) {
            // A widget stays lit where it is, on the page, so the page cannot blur around it.
            if (spotlight is ItemSpotlight.Face) V2BackdropCover(dims = false) { pop.fraction }
            SpotlightDim(spotlight, itemBounds, fraction = { pop.fraction })
        }
        // Home, and the Undo a removal just offered, answer again while the popup leaves.
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusProperties { canFocus = false }
                    .clickable(interactionSource = null, indication = null, onClick = onDismiss),
            )
        }
        Column(
            modifier = Modifier
                .offset { IntOffset(placement.x.roundToInt(), placement.y.roundToInt()) }
                .onSizeChanged { size -> popupSize = size }
                .graphicsLayer {
                    val fraction = pop.fraction
                    alpha = if (measured) fraction else 0f
                    val scale = popScale(fraction)
                    scaleX = scale
                    scaleY = scale
                    val width = size.width.coerceAtLeast(1f)
                    transformOrigin = TransformOrigin(
                        pivotFractionX = (placement.pointerX / width).coerceIn(0f, 1f),
                        pivotFractionY = if (placement.above) 1f else 0f,
                    )
                }
                .then(if (shortcuts.isEmpty()) Modifier.widthIn(max = PopupMaxWidth) else Modifier.width(PopupMaxWidth))
                .v2ModalFocus(open = visible)
                .semantics {
                    paneTitle = title
                    isTraversalGroup = true
                }
                .testTag("home_item_popup"),
            verticalArrangement = Arrangement.spacedBy(PlateGap),
        ) {
            ActionBar(actions = actions, enabled = visible, fill = shortcuts.isNotEmpty())
            if (shortcuts.isNotEmpty()) ShortcutCard(shortcuts = shortcuts, enabled = visible)
        }
    }
}

/** Dims Home by [fraction] everywhere but the item at [bounds]. */
@Composable
private fun SpotlightDim(spotlight: ItemSpotlight, bounds: Rect, fraction: () -> Float) {
    val dim = menuDimColor()
    val cut = (spotlight as? ItemSpotlight.Cut)?.shape
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val dimmed = Path().apply {
                    fillType = PathFillType.EvenOdd
                    // Past this layer's edges, over the system bars around it. The fade is in the
                    // paint, since a layer's own alpha would cut the overhang off.
                    addRect(Rect(Offset.Zero, size).inflate(size.maxDimension))
                    if (cut != null) {
                        val hole = Path().apply { addOutline(cut.createOutline(bounds.size, layoutDirection, this@drawWithCache)) }
                        addPath(hole, bounds.topLeft)
                    }
                }
                onDrawBehind { drawPath(dimmed, dim, alpha = fraction()) }
            },
    )
    if (spotlight is ItemSpotlight.Face) {
        val size = with(LocalDensity.current) { bounds.size.toDpSize() }
        Box(
            modifier = Modifier
                .offset { bounds.topLeft.round() }
                .size(size)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) { spotlight.face() }
    }
}

@Composable
private fun ActionBar(actions: List<HomePopupAction>, enabled: Boolean, fill: Boolean) {
    val colors = LauncherTheme.colors
    Row(
        modifier = Modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .v2MenuPlate(LauncherTheme.shapes.dialog, V2Spacing.popupMenuElevation)
            .padding(horizontal = ActionBarPaddingHorizontal),
    ) {
        actions.forEach { action ->
            val ink = if (action.destructive) colors.accent else colors.text
            Column(
                modifier = Modifier
                    .weight(1f, fill = fill)
                    .widthIn(min = ActionMinWidth)
                    .heightIn(min = ActionMinHeight)
                    .clip(LauncherTheme.shapes.widget)
                    .clickable(enabled = enabled, role = Role.Button, onClick = action.onClick)
                    .padding(horizontal = HomeMetrics.labelGap, vertical = ActionVerticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ActionCaptionGap),
            ) {
                V2Icon(action.glyph, V2Spacing.leadingGlyph, ink)
                Text(
                    text = action.label,
                    style = LauncherTheme.typography.compactOption,
                    color = ink,
                    maxLines = ActionCaptionLines,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ShortcutCard(shortcuts: List<HomePopupAction>, enabled: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .v2MenuPlate(LauncherTheme.shapes.dialog, V2Spacing.popupMenuElevation)
            .padding(V2Spacing.popupMenuPadding),
    ) {
        shortcuts.chunked(ShortcutColumns).forEach { pair ->
            // An odd one out takes the whole row, and its label the room.
            Row {
                pair.forEach { shortcut -> ShortcutTile(shortcut, enabled, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ShortcutTile(shortcut: HomePopupAction, enabled: Boolean, modifier: Modifier) {
    val colors = LauncherTheme.colors
    Row(
        modifier = modifier
            .heightIn(min = ShortcutTileMinHeight)
            .clip(LauncherTheme.shapes.widget)
            .clickable(enabled = enabled, role = Role.Button, onClick = shortcut.onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(ShortcutDisc)
                .background(menuColors().tile2, LauncherTheme.shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            if (shortcut.icon != null) {
                shortcut.icon.invoke(V2Spacing.leadingGlyph)
            } else {
                V2Icon(shortcut.glyph, V2Spacing.leadingGlyph, colors.text)
            }
        }
        Text(
            text = shortcut.label,
            style = LauncherTheme.typography.option,
            color = colors.text,
            maxLines = ShortcutLabelLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
