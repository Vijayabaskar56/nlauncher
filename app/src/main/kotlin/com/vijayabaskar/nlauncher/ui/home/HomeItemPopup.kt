package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import kotlin.math.roundToInt

/**
 * One action in an item's popup: an icon over a short caption, in red when it is [destructive]. A
 * row can draw an [icon] of its own, at the size it is given, in place of [glyph].
 */
internal class HomePopupAction(
    val label: String,
    val glyph: ImageVector,
    val destructive: Boolean = false,
    val icon: (@Composable (Dp) -> Unit)? = null,
    val onClick: () -> Unit,
)

private val ActionMinWidth = 68.dp
private val ActionMinHeight = 60.dp
private val ActionTopPadding = 10.dp
private val ActionCaptionGap = 6.dp
private val ActionSpacing = 2.dp
private val PopupMaxWidth = 320.dp

/** A caption too wide for its share of the popup, such as "Uninstall updates", takes two lines. */
private const val ActionCaptionLines = 2

/**
 * The long-press popup for a Home tile or widget: the compact solid card of the other menus, anchored
 * right above the item (below it when there is no room), kept inside the screen. [actions] are a row
 * of icon buttons; [shortcuts] are the app's own shortcuts as rows above them. Home behind it stays
 * as it is, so the item can be seen, and a tap anywhere else dismisses it. Once it starts closing it
 * takes no more touches. [itemBounds] are in this layer's pixels.
 */
@Composable
internal fun HomeItemPopup(
    title: String,
    itemBounds: Rect?,
    actions: List<HomePopupAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    shortcuts: List<HomePopupAction> = emptyList(),
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    motion: PopMotion? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.group
    val density = LocalDensity.current
    val pop = motion ?: rememberPopMotion(initialOpen = false)
    val disabled = rememberAnimationsDisabled()
    val focusRequester = remember { FocusRequester() }
    var popupSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(visible, disabled) {
        if (visible) {
            if (disabled) pop.snapTo(1f) else pop.open()
        } else {
            if (disabled) pop.snapTo(0f) else pop.close()
            onHidden()
        }
    }
    LaunchedEffect(visible) {
        if (visible) runCatching { focusRequester.requestFocus() }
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
        // Home, and the Undo a removal just offered, answer again while the popup leaves.
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = null, indication = null, onClick = onDismiss),
            )
        }
        Column(
            modifier = Modifier
                .offset { IntOffset(placement.x.roundToInt(), placement.y.roundToInt()) }
                .onSizeChanged { size -> popupSize = size }
                .graphicsLayer {
                    val fraction = pop.fraction
                    alpha = if (measured) popAlpha(fraction) else 0f
                    val scale = popScale(fraction)
                    scaleX = scale
                    scaleY = scale
                    val width = size.width.coerceAtLeast(1f)
                    transformOrigin = TransformOrigin(
                        pivotFractionX = (placement.pointerX / width).coerceIn(0f, 1f),
                        pivotFractionY = if (placement.above) 1f else 0f,
                    )
                }
                .widthIn(max = PopupMaxWidth)
                .shadow(V2Spacing.popupMenuElevation, shape, clip = false)
                .clip(shape)
                .glass(shape, solid = true)
                .padding(V2Spacing.popupMenuPadding)
                .focusRequester(focusRequester)
                .focusable()
                .semantics {
                    paneTitle = title
                    isTraversalGroup = true
                }
                .testTag("home_item_popup"),
        ) {
            shortcuts.forEach { shortcut ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = V2Spacing.popupMenuItemHeight)
                        .clip(LauncherTheme.shapes.row)
                        .clickable(enabled = visible, role = Role.Button, onClick = shortcut.onClick)
                        .padding(horizontal = V2Spacing.popupMenuItemPaddingHorizontal),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(V2Spacing.popupMenuItemGap),
                ) {
                    if (shortcut.icon != null) {
                        shortcut.icon.invoke(V2Spacing.leadingGlyph)
                    } else {
                        V2Icon(shortcut.glyph, V2Spacing.leadingGlyph, colors.text2)
                    }
                    Text(
                        text = shortcut.label,
                        style = typography.menuItem,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(ActionSpacing)) {
                actions.forEach { action ->
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(min = ActionMinWidth)
                            .heightIn(min = ActionMinHeight)
                            .clip(LauncherTheme.shapes.row)
                            .clickable(enabled = visible, role = Role.Button, onClick = action.onClick)
                            .padding(horizontal = HomeMetrics.labelGap)
                            .padding(top = ActionTopPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(ActionCaptionGap),
                    ) {
                        V2Icon(action.glyph, V2Spacing.leadingGlyph, if (action.destructive) colors.accent else colors.text)
                        Text(
                            text = action.label,
                            style = typography.caption,
                            color = if (action.destructive) colors.accent else colors.text2,
                            maxLines = ActionCaptionLines,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
