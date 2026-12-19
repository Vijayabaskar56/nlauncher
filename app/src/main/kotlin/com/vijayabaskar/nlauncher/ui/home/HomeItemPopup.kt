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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.glass
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.selectionIndication
import kotlin.math.roundToInt

/** One action in an item's popup: an icon over a short caption. */
internal class HomePopupAction(val label: String, val glyph: ImageVector, val onClick: () -> Unit)

private val PopupGap = 8.dp
private val PopupMargin = 12.dp
private val PopupPadding = 6.dp
private val ActionMinWidth = 68.dp
private val ActionHeight = 60.dp
private val ActionGlyph = 20.dp
private val ShortcutRowHeight = 44.dp
private val PopupMaxWidth = 320.dp

/**
 * The long-press popup for a Home tile or widget: a compact rounded solid card anchored right
 * above the item (below it when there is no room), kept inside the screen. [actions] are a row of
 * icon buttons; [shortcuts] are the app's own shortcuts as rows above them. Home behind it stays
 * as it is, and a tap anywhere else dismisses it. [itemBounds] are in this layer's pixels.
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
    val shape = LauncherTheme.shapes.widget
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
                gap = PopupGap.toPx(),
                margin = PopupMargin.toPx(),
            )
        }
        val measured = popupSize != IntSize.Zero
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null, onClick = onDismiss),
        )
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
                .padding(PopupPadding)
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
                        .heightIn(min = ShortcutRowHeight)
                        .clip(LauncherTheme.shapes.chip)
                        .clickable(
                            interactionSource = null,
                            indication = selectionIndication(),
                            role = Role.Button,
                            onClick = shortcut.onClick,
                        )
                        .padding(horizontal = HomeMetrics.labelGap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HomeMetrics.labelGap + 4.dp),
                ) {
                    V2Icon(shortcut.glyph, ActionGlyph, colors.text2)
                    Text(
                        text = shortcut.label,
                        style = typography.menuItem,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                actions.forEach { action ->
                    Column(
                        modifier = Modifier
                            .widthIn(min = ActionMinWidth)
                            .height(ActionHeight)
                            .clip(LauncherTheme.shapes.chip)
                            .clickable(
                                interactionSource = null,
                                indication = selectionIndication(),
                                role = Role.Button,
                                onClick = action.onClick,
                            )
                            .padding(horizontal = HomeMetrics.labelGap),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                    ) {
                        V2Icon(action.glyph, ActionGlyph, colors.text)
                        Text(
                            text = action.label,
                            style = typography.caption,
                            color = colors.text2,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
