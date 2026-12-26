package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeLimits
import com.vijayabaskar.nlauncher.theme.V2Spacing

/** The corners of the phone the miniature is drawn on, at the phone's own size. */
private val PhoneCorner = 44.dp

/** How strongly a slot with nothing in it shows, as a share of the wallpaper's ink. */
private const val EmptySlotAlpha = 0.12f

/** An empty slot's stand-in for a label, against the icon over it. */
private const val EmptyLabelWidth = 0.62f
private val EmptyLabelHeight = 6.dp

/** One thing on the miniature, by cell. [key] keeps it the same thing while it moves to another cell. */
@Immutable
data class V2PreviewItem(
    val key: Any,
    val x: Int,
    val y: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
    /** Drawn at the grid's icon size, so it grows and shrinks with it. */
    val isIcon: Boolean = false,
)

/** A grid of cells, at the sizes they have on the phone itself. */
@Immutable
data class V2PreviewGrid(
    val columns: Int,
    val rows: Int,
    val cellWidth: Dp,
    val cellHeight: Dp,
    val gapX: Dp,
    val gapY: Dp,
    val iconSize: Dp,
    /** A label's line and the space over it; 0 while icons carry no labels. */
    val labelBlock: Dp,
    val items: List<V2PreviewItem>,
) {
    /** The cells no item covers, as (x, y), row by row. */
    fun emptyCells(): List<Pair<Int, Int>> = (0 until rows).flatMap { y ->
        (0 until columns).filter { x ->
            items.none { item -> x in item.x until item.x + item.spanX && y in item.y until item.y + item.spanY }
        }.map { x -> x to y }
    }
}

/** What [V2HomePreview] shows, in the phone's own sizes. */
@Immutable
data class V2HomePreviewState(
    val screenWidth: Dp,
    val screenHeight: Dp,
    val page: V2PreviewGrid,
    val dock: V2PreviewGrid,
    val showStatusBar: Boolean,
)

/** The height Home has to lay out in on a miniature of a phone [screenHeight] tall. */
fun homePreviewContentHeight(screenHeight: Dp): Dp = screenHeight - V2Spacing.statusBarHeight - V2Spacing.gestureBarHeight

/** The card a settings page shows a live preview on. */
@Composable
fun V2PreviewStage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(LauncherTheme.shapes.group)
            .background(LauncherTheme.colors.tile)
            .padding(V2Spacing.previewStagePadding),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Home in miniature on [wallpaper], as large as [modifier] leaves room for. Everything in it is laid
 * out at the phone's own sizes under a smaller density, so [item] draws a tile or widget exactly as
 * Home does. A change of the grid or the icon size springs to its new place; cells without an item
 * show a faint slot, so the grid can be read on an empty page too. Call it inside Home's theme.
 *
 * It is a picture: it takes no touch or focus, and a screen reader hears only [description].
 */
@Composable
fun V2HomePreview(
    state: V2HomePreviewState,
    wallpaper: Color,
    searchHint: String,
    description: String,
    modifier: Modifier = Modifier,
    item: @Composable (V2PreviewItem) -> Unit,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.asPicture(description), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth / state.screenWidth, maxHeight / state.screenHeight)
        // Drawn at the page's own density, so the outline stays a hairline.
        val outline = Modifier.border(V2Spacing.hairline, LauncherTheme.homeInk.dotOff, RoundedCornerShape(PhoneCorner * scale))
        Box(Modifier.size(state.screenWidth * scale, state.screenHeight * scale).then(outline)) {
            CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
                Column(
                    Modifier
                        .requiredSize(state.screenWidth, state.screenHeight)
                        .clip(RoundedCornerShape(PhoneCorner))
                        .background(wallpaper),
                ) {
                    PreviewStatusBar(visible = state.showStatusBar)
                    Spacer(Modifier.height(HomeMetrics.topBand))
                    PreviewCells(state.page, item, Modifier.weight(1f).fillMaxWidth().padding(horizontal = HomeMetrics.padH))
                    Spacer(Modifier.height(HomeMetrics.indicatorBand))
                    PreviewCells(
                        state.dock,
                        item,
                        Modifier.fillMaxWidth().height(state.dock.cellHeight).padding(horizontal = HomeMetrics.padH),
                    )
                    Spacer(Modifier.height(HomeMetrics.bottomBand))
                    Box(Modifier.height(HomeMetrics.searchButton).padding(horizontal = HomeMetrics.padH)) {
                        V2AskPill(modifier = Modifier.fillMaxWidth(), placeholder = searchHint, markCentre = LauncherTheme.colors.text2)
                    }
                    Spacer(Modifier.height(V2Spacing.gestureBarHeight))
                }
            }
            // On top of the widgets, so that none of their buttons is ever what a finger finds.
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}

/** Nothing in it can be focused or read out on its own; a screen reader hears [description]. */
private fun Modifier.asPicture(description: String): Modifier = this
    .clearAndSetSemantics { contentDescription = description }
    .focusProperties { onEnter = { cancelFocusChange() } }
    .focusGroup()

/** The status bar's clock and icons as plain marks. The bar keeps its space while hidden, as on Home. */
@Composable
private fun PreviewStatusBar(visible: Boolean) {
    val ink = LauncherTheme.homeInk.ink2
    val shown = rememberV2StateFraction(visible)
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(V2Spacing.statusBarHeight)
            .graphicsLayer { alpha = shown.value }
            .drawBehind {
                val mark = StatusMark.toPx()
                val top = (size.height - mark) / 2 + mark / 4
                val inset = PhoneCorner.toPx() * StatusInset
                val corner = CornerRadius(mark / 2)
                drawRoundRect(ink, Offset(inset, top), Size(mark * 3.4f, mark), corner)
                drawRoundRect(ink, Offset(size.width - inset - mark * 2, top), Size(mark * 2, mark), corner)
                drawCircle(ink, mark / 2, Offset(size.width - inset - mark * 3.2f, top + mark / 2))
                drawCircle(ink, mark / 2, Offset(size.width - inset - mark * 4.8f, top + mark / 2))
            },
    )
}

private val StatusMark = 10.dp
private const val StatusInset = 0.75f

/** The sizes of a [V2PreviewGrid] on their way to its newest ones. Read while laying out and drawing. */
private class GridMotion(
    val cellWidth: State<Dp>,
    val cellHeight: State<Dp>,
    val gapX: State<Dp>,
    val gapY: State<Dp>,
    val iconSize: State<Dp>,
    val labelBlock: State<Dp>,
) {
    fun left(x: Float): Dp = (cellWidth.value + gapX.value) * x
    fun top(y: Float): Dp = (cellHeight.value + gapY.value) * y
    fun width(span: Int): Dp = left(span.toFloat()) - gapX.value
    fun height(span: Int): Dp = top(span.toFloat()) - gapY.value
}

/** [com.vijayabaskar.nlauncher.theme.V2Motion.settle] in dp, or none with animations off. */
@Composable
private fun <T> settleSpec(threshold: T): AnimationSpec<T> = if (rememberAnimationsDisabled()) {
    snap()
} else {
    spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium, visibilityThreshold = threshold)
}

@Composable
private fun rememberGridMotion(grid: V2PreviewGrid): GridMotion {
    val spec = settleSpec(0.1.dp)
    val cellWidth = animateDpAsState(grid.cellWidth, spec, label = "cellWidth")
    val cellHeight = animateDpAsState(grid.cellHeight, spec, label = "cellHeight")
    val gapX = animateDpAsState(grid.gapX, spec, label = "gapX")
    val gapY = animateDpAsState(grid.gapY, spec, label = "gapY")
    val iconSize = animateDpAsState(grid.iconSize, spec, label = "iconSize")
    val labelBlock = animateDpAsState(grid.labelBlock, spec, label = "labelBlock")
    return remember { GridMotion(cellWidth, cellHeight, gapX, gapY, iconSize, labelBlock) }
}

@Composable
private fun PreviewCells(grid: V2PreviewGrid, item: @Composable (V2PreviewItem) -> Unit, modifier: Modifier) {
    val motion = rememberGridMotion(grid)
    val slotInk = LauncherTheme.homeInk.ink.copy(alpha = EmptySlotAlpha)
    val empty = remember(grid.columns, grid.rows, grid.items) { grid.emptyCells() }
    Box(modifier.drawBehind { empty.forEach { (x, y) -> drawEmptySlot(motion, x, y, slotInk) } }) {
        grid.items.forEach { cell -> key(cell.key) { PreviewCell(cell, grid.iconSize, motion) { item(cell) } } }
    }
}

/** The icon, and the label when there is one, that would be in the cell at [x], [y]. */
private fun DrawScope.drawEmptySlot(motion: GridMotion, x: Int, y: Int, color: Color) {
    val cellCentre = (motion.left(x.toFloat()) + motion.cellWidth.value / 2).toPx()
    val centreX = if (layoutDirection == LayoutDirection.Rtl) size.width - cellCentre else cellCentre
    val icon = motion.iconSize.value.toPx()
    val block = motion.labelBlock.value.toPx()
    val iconTop = (motion.top(y.toFloat()) + motion.cellHeight.value / 2).toPx() - (icon + block) / 2
    drawCircle(color, icon / 2, Offset(centreX, iconTop + icon / 2))
    val labelHeight = EmptyLabelHeight.toPx().coerceAtMost(block)
    if (labelHeight <= 0f) return
    val labelWidth = icon * EmptyLabelWidth
    val labelTop = iconTop + icon + (block + HomeMetrics.labelGap.toPx() - labelHeight).coerceAtLeast(0f) / 2
    drawRoundRect(color, Offset(centreX - labelWidth / 2, labelTop), Size(labelWidth, labelHeight), CornerRadius(labelHeight / 2))
}

@Composable
private fun PreviewCell(cell: V2PreviewItem, iconSize: Dp, motion: GridMotion, content: @Composable () -> Unit) {
    val spec = settleSpec(0.001f)
    val x = animateFloatAsState(cell.x.toFloat(), spec, label = "cellX")
    val y = animateFloatAsState(cell.y.toFloat(), spec, label = "cellY")
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints.fixed(motion.width(cell.spanX).roundToPx(), motion.height(cell.spanY).roundToPx()),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.placeRelative(motion.left(x.value).roundToPx(), motion.top(y.value).roundToPx())
                }
            }
            .then(
                if (cell.isIcon) {
                    // Composed at its new size once and scaled there, so no icon is loaded at a size in between.
                    Modifier.graphicsLayer {
                        val scale = motion.iconSize.value / iconSize
                        scaleX = scale
                        scaleY = scale
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * The Appearance page's preview: [icons] on [wallpaper] as Home draws them, over a card with one row
 * of text in the theme's font, text size, density and corners. Its height is the one it needs at the
 * largest text size, so what is under a finger on the page never moves as it changes. Call it inside
 * the theme it previews.
 */
@Composable
fun V2AppearancePreview(
    title: String,
    subtitle: String,
    wallpaper: Color,
    description: String,
    modifier: Modifier = Modifier,
    leading: @Composable (size: Dp) -> Unit,
    icons: List<@Composable () -> Unit>,
) {
    val shapes = LauncherTheme.shapes
    Column(
        modifier = modifier
            .asPicture(description)
            .fillMaxWidth()
            .height(appearancePreviewHeight(LocalDensity.current.fontScale))
            .clip(shapes.group)
            .background(wallpaper)
            .border(V2Spacing.hairline, LauncherTheme.homeInk.dotOff, shapes.group)
            .padding(horizontal = V2Spacing.previewStagePadding),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Row(Modifier.fillMaxWidth()) {
            icons.forEach { icon -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { icon() } }
        }
        SampleRow(title, subtitle, leading)
    }
}

/** What [V2AppearancePreview] needs at the largest text size and the roomiest density. */
private fun appearancePreviewHeight(fontScale: Float): Dp {
    val textScale = fontScale * ThemeLimits.MAX_TEXT_SCALE
    val icons = HomeMetrics.baseIcon + HomeMetrics.labelGap + IconLabelLine * textScale
    return icons + maxOf(TallestSampleRow, SampleTextLines * textScale + V2Spacing.resultRowVerticalPadding * 2) + V2Spacing.previewStagePadding * 2
}

/** The line heights of an icon's label and of a row's two lines, at a text size of 100%. */
private val IconLabelLine = 15.dp
private val SampleTextLines = 43.dp
private val TallestSampleRow = 64.dp

@Composable
private fun SampleRow(title: String, subtitle: String, leading: @Composable (size: Dp) -> Unit) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val metrics = LauncherTheme.metrics
    val shape = LauncherTheme.shapes.card
    val spec = settleSpec(0.1.dp)
    val height by animateDpAsState(metrics.rowHeight, spec, label = "rowHeight")
    val inset by animateDpAsState(metrics.rowHorizontalPadding, spec, label = "rowInset")
    val gap by animateDpAsState(metrics.rowIconGap, spec, label = "rowGap")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(shape)
            .background(colors.glass)
            .border(V2Spacing.hairline, colors.glassLine, shape)
            .padding(horizontal = inset, vertical = V2Spacing.resultRowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading(metrics.rowIconSize)
        Spacer(Modifier.width(gap))
        Column(Modifier.weight(1f)) {
            Text(title, style = typography.title, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = typography.subtitle, color = colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
