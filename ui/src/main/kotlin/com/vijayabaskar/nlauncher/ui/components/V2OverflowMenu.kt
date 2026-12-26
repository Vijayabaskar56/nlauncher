package com.vijayabaskar.nlauncher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2BackdropCover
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
 * The overflow (three-dot) menu: one compact solid card of rows anchored to the button that
 * opened it, above it when there is room and below it otherwise. The page behind dims, and blurs
 * where a [com.vijayabaskar.nlauncher.theme.LocalV2Backdrop] is provided (Android 12 and later; before
 * it the dim is stronger). [anchor] is the button's bounds in window coordinates.
 *
 * It fades in from [V2Motion.startScale] with the button's corner as the origin. A tap outside,
 * Back, or a pull down closes it. Picking an item starts the destination while the menu closes.
 *
 * With [fromStart] it lines up with the anchor's start edge instead, for a held row. [title] names it
 * to a screen reader; null calls it "More options".
 */
@Composable
fun V2OverflowMenuOverlay(
    open: Boolean,
    anchor: Rect?,
    actions: List<V2OverflowAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    fromStart: Boolean = false,
    title: String? = null,
) {
    if (anchor == null || actions.isEmpty()) return
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = open
    // Before the first open, and after the exit animation finishes, leave composition entirely.
    if (!visibility.currentState && !visibility.targetState) return
    val density = LocalDensity.current
    val disabled = rememberAnimationsDisabled()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val transition = rememberTransition(visibility, label = "overflow menu")
    val enterSpec: FiniteAnimationSpec<Float> = if (disabled) snap() else V2Motion.enter()
    val exitSpec: FiniteAnimationSpec<Float> = if (disabled) snap() else V2Motion.fast()
    val menuTitle = title ?: stringResource(R.string.launcher_more_options)
    val alignLeft = fromStart && LocalLayoutDirection.current == LayoutDirection.Ltr
    val gapPx = with(density) { V2Spacing.overflowMenuAnchorGap.roundToPx() }
    val marginPx = with(density) { V2Spacing.overflowMenuMargin.roundToPx() }
    val menuHeightPx = with(density) { popupMenuHeight(actions.size).roundToPx() }
    // State, so the first placement is redone once this layer knows where it is in the window.
    var origin by remember { mutableStateOf(IntOffset.Zero) }
    val pull = remember { V2PullDismissState() }
    LaunchedEffect(open) { if (open) pull.reset() }
    LaunchedEffect(menuHeightPx) { pull.extentPx = menuHeightPx.toFloat() }

    BackHandler(enabled = open, onBack = onDismiss)
    val shown = transition.animateFloat(
        transitionSpec = { if (targetState) enterSpec else exitSpec },
        label = "overflow menu backdrop",
    ) { isShown -> if (isShown) 1f else 0f }
    val backdropFraction = { shown.value * (1f - pull.fraction) }
    V2BackdropCover(dims = false, presence = backdropFraction)
    val dim = menuBackdropDimColor()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                origin = IntOffset(position.x.roundToInt(), position.y.roundToInt())
            }
            .then(
                if (open) {
                    Modifier.v2PullToDismiss(state = pull, onDismiss = { currentOnDismiss() })
                } else {
                    Modifier
                },
            ),
    ) {
        // Past this layer's edges, over the system bars around it.
        Box(
            Modifier.fillMaxSize().drawBehind {
                val past = size.maxDimension
                drawRect(
                    color = dim,
                    topLeft = Offset(-past, -past),
                    size = Size(size.width + past * 2f, size.height + past * 2f),
                    alpha = backdropFraction(),
                )
            },
        )
        // Clear: it only catches the tap outside, and the page below answers again as soon as it closes.
        if (open) V2Scrim(onDismiss = onDismiss, color = Color.Transparent)
        val localAnchor = PixelRect(
            left = (anchor.left - origin.x).roundToInt(),
            top = (anchor.top - origin.y).roundToInt(),
            right = (anchor.right - origin.x).roundToInt(),
            bottom = (anchor.bottom - origin.y).roundToInt(),
        )
        val bounds = constraints
        fun place(menuWidth: Int) = overflowMenuPlacement(
            anchor = localAnchor,
            menuWidth = menuWidth,
            menuHeight = menuHeightPx,
            boundsWidth = bounds.maxWidth,
            boundsHeight = bounds.maxHeight,
            gap = gapPx,
            margin = marginPx,
            alignLeft = alignLeft,
        )
        val opensAbove = place(menuWidth = 0).y + menuHeightPx <= localAnchor.top
        // Grow from the button's corner: the edge it lines up with, and the menu edge nearest the button.
        val transformOrigin = TransformOrigin(if (alignLeft) 0f else 1f, if (opensAbove) 1f else 0f)
        transition.AnimatedVisibility(
            visible = { isShown -> isShown },
            // The card is as wide as its longest label, so it is placed once it is measured.
            modifier = Modifier.layout { measurable, constraints ->
                val card = measurable.measure(constraints)
                layout(card.width, card.height) {
                    val placement = place(card.width)
                    card.place(placement.x, placement.y + pull.offsetPx.roundToInt())
                }
            },
            enter = fadeIn(enterSpec) + scaleIn(enterSpec, V2Motion.startScale, transformOrigin),
            exit = fadeOut(exitSpec) + scaleOut(exitSpec, V2Motion.startScale, transformOrigin),
        ) {
            Column(
                modifier = Modifier
                    .v2PopupMenuCard()
                    .v2ModalFocus(open = open, onlyFromKeys = true)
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
 * The three-dot menu's card: one compact plate with a sheet's round corners and a soft shadow, as
 * wide as its longest label. It is opaque, so nothing behind it shows through its rows.
 */
@Composable
fun Modifier.v2PopupMenuCard(): Modifier = this
    .widthIn(min = V2Spacing.popupMenuWidth, max = V2Spacing.popupMenuMaxWidth)
    .width(IntrinsicSize.Max)
    .v2MenuPlate(LauncherTheme.shapes.dialog, V2Spacing.popupMenuElevation)
    .padding(V2Spacing.popupMenuPadding)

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
 * replaces them. In a menu of choices, [selected] says which ones are on: a check at the end, and spoken.
 * Without a [glyph] the words start at the edge, and [labelStyle] can show what they do, such as bold.
 */
@Composable
fun V2PopupMenuItem(
    label: String,
    glyph: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean? = null,
    labelStyle: SpanStyle? = null,
    semanticsOverride: (SemanticsPropertyReceiver.() -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Row(
        modifier = modifier
            .height(V2Spacing.popupMenuItemHeight)
            // About the card's corner less its padding, so the pressed fill follows the card.
            .clip(LauncherTheme.shapes.widget)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (selected != null) Modifier.semantics { this.selected = selected } else Modifier)
            .then(if (semanticsOverride != null) Modifier.clearAndSetSemantics(semanticsOverride) else Modifier)
            .padding(horizontal = V2Spacing.popupMenuItemPaddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.popupMenuItemGap),
    ) {
        if (glyph != null) {
            Box(Modifier.size(V2Spacing.leadingGlyph), contentAlignment = Alignment.Center) {
                V2Icon(glyph, V2Spacing.leadingGlyph, colors.text)
            }
        }
        Text(
            text = if (labelStyle == null) AnnotatedString(label) else AnnotatedString(label, labelStyle),
            style = typography.title,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected == true) V2Icon(V2Glyphs.Check, V2Spacing.iconSmall, colors.text)
    }
}
