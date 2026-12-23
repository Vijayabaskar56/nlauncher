package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2MenuPill
import com.vijayabaskar.nlauncher.ui.components.V2PullDismissState
import com.vijayabaskar.nlauncher.ui.components.V2Scrim
import com.vijayabaskar.nlauncher.ui.components.menuDimColor
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2PullToDismiss
import kotlin.math.roundToInt

/**
 * The menu a long press on empty home space opens: add a widget, add a page, remove an empty
 * page, enter edit mode or open settings. Its choices are a stack of full-width pills just above
 * [anchor] (the press, in this layer's pixels), Settings last and so nearest the thumb, over a
 * Home that dims but stays sharp. Back, a tap outside, a pull down or picking an item closes it,
 * and Home answers again from then on.
 */
@Composable
internal fun HomeMenu(
    page: Int,
    pageCount: Int,
    canRemovePage: Boolean,
    onAddWidget: () -> Unit,
    onAddPage: () -> Unit,
    onRemoveEmptyPage: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditHome: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    anchor: Offset? = null,
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    motion: PopMotion? = null,
) {
    val title = stringResource(R.string.home_menu_title)
    val pop = motion ?: rememberPopMotion(initialOpen = false)
    val disabled = rememberAnimationsDisabled()
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    var menuSize by remember { mutableStateOf(IntSize.Zero) }
    val pull = remember { V2PullDismissState() }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(menuSize) { pull.extentPx = menuSize.height.toFloat() }
    LaunchedEffect(visible, disabled) {
        if (visible) {
            pull.reset()
            if (disabled) pop.snapTo(1f) else pop.open()
        } else {
            if (disabled) pop.snapTo(0f) else pop.close()
            onHidden()
        }
    }
    LaunchedEffect(visible) {
        if (visible) runCatching { focusRequester.requestFocus() }
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(if (visible) Modifier.v2PullToDismiss(pull, onDismiss = { currentOnDismiss() }) else Modifier),
    ) {
        val measured = menuSize != IntSize.Zero
        val placement = with(density) {
            homeMenuPlacement(
                press = anchor,
                menuWidth = menuSize.width.toFloat(),
                menuHeight = menuSize.height.toFloat(),
                boundsWidth = constraints.maxWidth.toFloat(),
                boundsHeight = constraints.maxHeight.toFloat(),
                gap = V2Spacing.menuPressGap.toPx(),
                margin = V2Spacing.overflowMenuMargin.toPx(),
            )
        }
        // Only the open scrim takes taps, so Home answers again while the menu leaves.
        V2Scrim(
            modifier = Modifier.bleedIntoSystemBars(),
            onDismiss = if (visible) onDismiss else null,
            alpha = { pop.fraction * (1f - pull.fraction) },
            color = menuDimColor(),
        )
        Column(
            modifier = Modifier
                .offset { IntOffset(placement.x.roundToInt(), (placement.y + pull.offsetPx).roundToInt()) }
                .onSizeChanged { size -> menuSize = size }
                .graphicsLayer {
                    val fraction = pop.fraction
                    alpha = if (measured) fraction else 0f
                    val scale = popScale(fraction)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(placement.pivotX, placement.pivotY)
                }
                .width((maxWidth - V2Spacing.overflowMenuMargin * 2).coerceAtMost(V2Spacing.menuPillMaxWidth))
                .focusRequester(focusRequester)
                .focusable()
                .semantics {
                    paneTitle = title
                    isTraversalGroup = true
                }
                .testTag("home_menu"),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.menuPillGap),
        ) {
            V2MenuPill(
                label = stringResource(R.string.widgets_add),
                glyph = V2Glyphs.Widgets,
                onClick = onAddWidget,
                enabled = visible,
            )
            if (pageCount < HomeSettings.MAX_PAGES) {
                V2MenuPill(
                    label = stringResource(R.string.home_add_page),
                    glyph = V2Glyphs.Plus,
                    onClick = onAddPage,
                    enabled = visible,
                )
            }
            if (canRemovePage && page != 0) {
                V2MenuPill(
                    label = stringResource(R.string.home_remove_empty_page),
                    glyph = V2Glyphs.Remove,
                    onClick = onRemoveEmptyPage,
                    enabled = visible,
                )
            }
            V2MenuPill(
                label = stringResource(R.string.home_edit_menu),
                glyph = V2Glyphs.Edit,
                onClick = onEditHome,
                enabled = visible,
            )
            V2MenuPill(
                label = stringResource(R.string.launcher_settings),
                glyph = V2Glyphs.Settings,
                onClick = onOpenSettings,
                enabled = visible,
            )
        }
    }
}
