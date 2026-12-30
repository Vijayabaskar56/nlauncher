package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.theme.glass

/**
 * v2 glass tile or card: v2-glass fill and a 1 px v2-glass-line edge, blurred behind on device.
 * [solid] draws the opaque tile instead, for a card that floats over other content (a folder
 * over Home), where a see-through fill would let that content show through its text.
 */
@Composable
fun V2GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = LauncherTheme.shapes.card,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    solid: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .glass(shape, solid = solid)
            .padding(contentPadding),
        content = content,
    )
}

/** A solid page card: v2-tile on v2-bg, no stroke, no shadow. */
@Composable
fun V2PageCard(
    modifier: Modifier = Modifier,
    shape: Shape = LauncherTheme.shapes.card,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(LauncherTheme.colors.tile, shape)
            .padding(contentPadding),
        content = content,
    )
}

/** An answer card: glass, corner 18, 18/20 padding, a card head, content and action buttons. */
@Composable
fun V2AnswerCard(
    modifier: Modifier = Modifier,
    kicker: String = "",
    trailing: String? = null,
    trailingColor: Color = LauncherTheme.colors.text2,
    uppercaseTrailing: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedKicker = kicker.ifEmpty { stringResource(R.string.v2_answer) }
    V2GlassCard(
        modifier = modifier,
        shape = LauncherTheme.shapes.card,
        contentPadding = PaddingValues(
            start = V2Spacing.answerCardPaddingStart,
            top = V2Spacing.answerCardPaddingTop,
            end = V2Spacing.answerCardPaddingEnd,
            bottom = V2Spacing.answerCardPaddingBottom,
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.answerCardSpacing)) {
            V2CardHead(
                kicker = resolvedKicker,
                trailing = trailing,
                trailingColor = trailingColor,
                heading = true,
                uppercaseTrailing = uppercaseTrailing,
                glyph = leading ?: { V2AiMark() },
            )
            content()
            if (actions != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(V2Spacing.answerCardActionGap),
                    content = actions,
                )
            }
        }
    }
}

/** The big figure row of an answer card: "=" in Space Grotesk beside the Doto value. */
@Composable
fun V2AnswerFigureRow(
    value: String,
    modifier: Modifier = Modifier,
    equals: String = "=",
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = equals,
            style = typography.answerEquals,
            color = colors.text2,
            maxLines = 1,
        )
        Spacer(Modifier.width(V2Spacing.answerEqualsGap))
        Text(
            text = value,
            style = typography.answerValue,
            color = colors.text,
            maxLines = 2,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

enum class V2AppCircleSurface {
    /** Solid v2-tile circle: component sheet and page surfaces. */
    Solid,

    /** Glass circle over the wallpaper: suggested apps, quick actions. */
    Glass,

    /** v2-glass-2 circle sitting on a glass card such as an open folder. */
    OnGlass,

    /** No circle: the icon is drawn on a plate of its own, and [V2AppCircle] neither fills nor clips behind it. */
    None,
}

/**
 * A 64 dp app circle with its 12 sp label below, or a circle on its own. A change of [selected]
 * fades the plate and label over; [icon]'s tint can only be told once, so it flips half way. A
 * circle whose selection never changes pays for none of it.
 */
@Composable
fun V2AppCircle(
    modifier: Modifier = Modifier,
    label: String? = null,
    surface: V2AppCircleSurface = V2AppCircleSurface.Solid,
    size: Dp = V2Spacing.appCircle,
    iconSize: Dp = V2Spacing.appIcon,
    selected: Boolean = false,
    showLabel: Boolean = label != null,
    compactLabel: Boolean = false,
    labelGap: Dp = V2Spacing.stackGap,
    onClick: (() -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    icon: @Composable (Color) -> Unit,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val plate = when (surface) {
        V2AppCircleSurface.Solid -> colors.tile
        V2AppCircleSurface.Glass -> colors.glass
        V2AppCircleSurface.OnGlass -> colors.glass2
        V2AppCircleSurface.None -> Color.Transparent
    }
    val selection = rememberV2RareFraction(selected)
    val glyphTint = if (selection.isMostlyOn) colors.onInverse else colors.text
    var columnModifier = modifier.width(if (showLabel) size + V2Spacing.stackGap else size)
    if (onClick != null) {
        columnModifier = columnModifier
            .v2PressScale()
            .selectable(
                selected = selected,
                interactionSource = null,
                // With a label the control is a column, which a pill would cut across.
                indication = if (showLabel) V2FocusRing(LabelledRingShape(LauncherTheme.shapes.row)) else V2FocusRing,
                role = Role.Button,
                onClick = onClick,
            )
    } else if (selected) {
        columnModifier = columnModifier.semantics { this.selected = true }
    }
    Column(modifier = columnModifier, horizontalAlignment = Alignment.CenterHorizontally) {
        var circleModifier = Modifier.size(size)
        if (surface != V2AppCircleSurface.None) {
            circleModifier = circleModifier
                .clip(shape)
                .drawBehind {
                    // The same outline the clip cuts to, so its edge is smoothed once more, as a background's is.
                    drawOutline(shape.createOutline(this.size, layoutDirection, this), lerp(plate, colors.inverse, selection.value))
                }
        }
        if (!selected && surface == V2AppCircleSurface.Glass) {
            circleModifier = circleModifier.border(V2Spacing.hairline, colors.glassLine, shape)
        }
        Box {
            Box(modifier = circleModifier, contentAlignment = Alignment.Center) {
                Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) { icon(glyphTint) }
            }
            if (badge != null) {
                Box(Modifier.align(Alignment.TopEnd)) { badge() }
            }
        }
        if (showLabel && label != null) {
            Spacer(Modifier.height(labelGap))
            val labelStyle = if (compactLabel) LauncherTheme.typography.smallLabel else LauncherTheme.typography.iconLabel
            BasicText(
                text = label,
                style = remember(labelStyle) { labelStyle.copy(textAlign = TextAlign.Center) },
                color = { lerp(colors.text2, colors.text, selection.value) },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * [shape] a little larger than the control on every side, for a ring around a circle and its label:
 * the two fill the control to its edges, so a ring inside it would run through the label.
 */
internal data class LabelledRingShape(private val shape: Shape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val outset = with(density) { (V2Spacing.focusRing * 2).toPx() }
        val shift = Offset(-outset, -outset)
        val larger = Size(size.width + outset * 2, size.height + outset * 2)
        return when (val outline = shape.createOutline(larger, layoutDirection, density)) {
            is Outline.Rounded -> Outline.Rounded(outline.roundRect.translate(shift))
            is Outline.Rectangle -> Outline.Rectangle(outline.rect.translate(shift))
            is Outline.Generic -> Outline.Generic(Path().apply { addPath(outline.path, shift) })
        }
    }
}

enum class V2FolderSize { OneByOne, TwoByTwo }

/**
 * Where a [V2FolderTile] puts its mini circles: [columns] each way, [cell] wide, with a glyph of
 * [iconSize] in each. An app icon brings a plate of its own and fills the [cell]. Whatever moves an
 * icon out of the tile asks here for the place it leaves.
 */
@Immutable
class V2FolderGrid internal constructor(
    val columns: Int,
    val padding: Dp,
    val gap: Dp,
    val cell: Dp,
    val iconSize: Dp,
) {
    val slots: Int get() = columns * columns

    /** The distance between neighbouring slot centres. */
    val pitch: Dp get() = cell + gap

    /**
     * Whether each slot can have its own 48 dp touch area without overlapping its neighbours or
     * leaving the tile. Dense grids cannot, so their whole tile opens as one target.
     */
    val canUseSlotTargets: Boolean
        get() = cell >= V2Spacing.touchTarget ||
            (pitch >= V2Spacing.touchTarget && padding + cell / 2 >= V2Spacing.touchTarget / 2)

    /** The square touch target centred on a slot, extended into the gaps where the grid allows. */
    val slotTouch: Dp
        get() = if (canUseSlotTargets) maxOf(cell, V2Spacing.touchTarget) else cell

    /** The middle of slot [index], from the tile's top start. */
    fun slotCentre(index: Int): DpOffset = DpOffset(along(index % columns), along(index / columns))

    private fun along(position: Int): Dp = padding + (cell + gap) * position + cell / 2
}

/**
 * The grid of a folder tile [tileSize] wide. A 2x2 one keeps its proportions at any size. A 1x1 one
 * smaller than the app circle (a small icon size, a dense grid) shrinks its mini grid with it, so the
 * slots never get smaller than the glyphs inside them.
 */
fun v2FolderGrid(size: V2FolderSize, tileSize: Dp): V2FolderGrid {
    val large = size == V2FolderSize.TwoByTwo
    val scale = if (large) tileSize / V2Spacing.twoCellTile else (tileSize / V2Spacing.appCircle).coerceAtMost(1f)
    val columns = if (large) 3 else 2
    val padding = (if (large) V2Spacing.folderGridPaddingLarge else V2Spacing.folderGridPaddingSmall) * scale
    val gap = (if (large) V2Spacing.folderGridGapLarge else V2Spacing.folderGridGapSmall) * scale
    return V2FolderGrid(
        columns = columns,
        padding = padding,
        gap = gap,
        cell = (tileSize - padding * 2 - gap * (columns - 1)) / columns,
        iconSize = (if (large) V2Spacing.folderGridIconLarge else V2Spacing.folderGridIconSmall) * scale,
    )
}

/**
 * A glass folder tile: 176 dp for 2x2 (9 mini circles), or 82 dp for 1x1 (2x2 mini circles).
 * Home passes its app circle size as [tileSize], so a folder lines up with the apps beside it.
 */
@Composable
fun V2FolderTile(
    apps: List<@Composable (Color) -> Unit>,
    modifier: Modifier = Modifier,
    size: V2FolderSize = V2FolderSize.TwoByTwo,
    showMore: Boolean = false,
    onClick: (() -> Unit)? = null,
    tileSize: Dp = if (size == V2FolderSize.TwoByTwo) V2Spacing.twoCellTile else V2Spacing.homeCell,
    shape: Shape = LauncherTheme.shapes.widget,
    /** Extra behaviour for the app in slot [index], such as a tap target that launches it directly. */
    slotModifier: (Int) -> Modifier = { Modifier },
    /** Whether [slotModifier] lays out separate touch targets over the slots. */
    slotTargets: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val grid = v2FolderGrid(size, tileSize)
    var tileModifier = modifier
        .size(tileSize)
        .v2PressScale(enabled = onClick != null)
        .clip(shape)
        .background(colors.glass, shape)
        .border(V2Spacing.hairline, colors.glassLine, shape)
    if (onClick != null) {
        tileModifier = tileModifier.clickable(
            interactionSource = null,
            indication = V2FocusRing(shape),
            role = Role.Button,
            onClick = onClick,
        )
    }
    Box(modifier = tileModifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(grid.padding),
            verticalArrangement = Arrangement.spacedBy(grid.gap),
        ) {
            for (row in 0 until grid.columns) {
                Row(horizontalArrangement = Arrangement.spacedBy(grid.gap)) {
                    for (col in 0 until grid.columns) {
                        val index = row * grid.columns + col
                        val cellModifier = Modifier.size(grid.cell)
                        if (index < apps.size) {
                            Box(
                                modifier = cellModifier.background(colors.glass2, LauncherTheme.shapes.pill),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(grid.iconSize), contentAlignment = Alignment.Center) {
                                    apps[index](colors.text)
                                }
                            }
                        } else if (index == apps.size && showMore) {
                            Box(cellModifier, contentAlignment = Alignment.Center) {
                                V2FolderMoreMark()
                            }
                        } else {
                            Spacer(cellModifier)
                        }
                    }
                }
            }
        }
        if (slotTargets) {
            Box(modifier = Modifier.matchParentSize()) {
                for (index in 0 until apps.size) {
                    val centre = grid.slotCentre(index)
                    Box(
                        modifier = Modifier
                            .offset(x = centre.x - grid.slotTouch / 2, y = centre.y - grid.slotTouch / 2)
                            .size(grid.slotTouch)
                            .then(slotModifier(index)),
                    )
                }
            }
        }
    }
}

/** The dots in a folder tile's last slot: more apps are inside than it has room to show. */
@Composable
fun V2FolderMoreMark(modifier: Modifier = Modifier) {
    V2Icon(V2Glyphs.MoreDots, V2Spacing.folderMoreMark, LauncherTheme.colors.text, modifier)
}

/** The brief card: glass, corner 16, a mark, a title with detail and a 48 dp inner action target. */
@Composable
fun V2BriefCard(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    actionDescription: String = "",
    onActionClick: () -> Unit = {},
    actionIcon: @Composable (Color) -> Unit = { tint -> V2Icon(V2Glyphs.Check, 17.dp, tint) },
) {
    val colors = LauncherTheme.colors
    val description = actionDescription.ifEmpty { stringResource(R.string.v2_mark_done) }
    V2GlassCard(
        modifier = modifier,
        shape = LauncherTheme.shapes.group,
        contentPadding = PaddingValues(
            start = V2Spacing.briefCardPaddingStart,
            top = V2Spacing.briefCardPaddingTop,
            end = V2Spacing.briefCardPaddingEnd,
            bottom = V2Spacing.briefCardPaddingBottom,
        ),
    ) {
        Row(
            modifier = Modifier.heightIn(min = V2Spacing.briefCardActionSize),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.briefCardGap),
        ) {
            V2AiMark()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
                Text(
                    text = title,
                    style = LauncherTheme.typography.titleStrong,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detail,
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(V2Spacing.touchTarget)
                    .v2PressScale()
                    .v2NamedButton(label = description, onClickAction = onActionClick),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(V2Spacing.briefCardActionSize)
                        .clip(LauncherTheme.shapes.pill)
                        .background(colors.glass2),
                    contentAlignment = Alignment.Center,
                ) { actionIcon(colors.text) }
            }
        }
    }
}

/** The Focus tile: glass, corner 18, title with play circle, dot figure and caption. */
@Composable
fun V2FocusTile(
    title: String,
    time: String,
    caption: String,
    modifier: Modifier = Modifier,
    playDescription: String = "",
    onPlayClick: () -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val description = playDescription.ifEmpty { stringResource(R.string.v2_play) }
    V2GlassCard(
        modifier = modifier.size(V2Spacing.twoCellTile),
        shape = LauncherTheme.shapes.widget,
        contentPadding = PaddingValues(
            start = V2Spacing.focusTilePaddingStart,
            top = V2Spacing.focusTilePaddingTop,
            end = V2Spacing.focusTilePaddingEnd,
            bottom = V2Spacing.focusTilePaddingBottom,
        ),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.focusTitleGap),
            ) {
                Text(
                    title,
                    style = typography.cardHeader,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                V2IconButton(
                    glyph = V2Glyphs.Play,
                    label = description,
                    onClick = onPlayClick,
                    plate = V2IconPlate.OnGlass,
                    plateSize = V2Spacing.focusPlaySize,
                    glyphSize = V2Spacing.focusPlayGlyph,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.stackGap)) {
                Text(time, style = typography.widgetFigure, color = colors.text, maxLines = 1)
                Text(caption.uppercase(), style = typography.section, color = colors.text2, maxLines = 1)
            }
        }
    }
}

/** The home battery pill: glass, fully round, 20-dot bar. */
@Composable
fun V2BatteryPill(
    percent: Int = 85,
    modifier: Modifier = Modifier,
    filled: Int = 17,
    count: Int = 20,
    label: String = "",
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val resolvedLabel = label.ifEmpty { stringResource(R.string.v2_battery) }
    V2GlassCard(
        modifier = modifier.size(width = V2Spacing.batteryPillWidth, height = V2Spacing.batteryPillHeight),
        shape = LauncherTheme.shapes.pill,
        contentPadding = PaddingValues(horizontal = V2Spacing.batteryPillPaddingHorizontal),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(V2Spacing.batteryPillGap),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(resolvedLabel.uppercase(), style = typography.section, color = colors.text2, maxLines = 1)
                Text("$percent%", style = typography.section, color = colors.text, maxLines = 1)
            }
            V2DotBar(
                filled = filled,
                count = count,
                modifier = Modifier.fillMaxWidth(),
                dotSize = V2Spacing.batteryDotSize,
                height = V2Spacing.batteryBarHeight,
            )
        }
    }
}

/** One action in the home edit bar. */
data class V2EditBarAction(val label: String, val icon: ImageVector)

/** The home edit bar: glass pill 64 high with actions and a Done button. */
@Composable
fun V2EditBar(
    actions: List<V2EditBarAction>,
    onAction: (Int) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    doneLabel: String = "",
) {
    val colors = LauncherTheme.colors
    val resolvedDone = doneLabel.ifEmpty { stringResource(R.string.v2_done) }
    V2GlassCard(
        modifier = modifier,
        shape = LauncherTheme.shapes.pill,
        contentPadding = PaddingValues(start = V2Spacing.editBarPaddingStart, end = V2Spacing.editBarPaddingEnd),
    ) {
        Row(
            modifier = Modifier.heightIn(min = V2Spacing.editBarHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.editBarActionGap),
        ) {
            // The actions share what Done leaves, evenly, so a long label never pushes the rest.
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                actions.forEachIndexed { index, action ->
                    EditBarAction(
                        action = action,
                        onClick = { onAction(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            V2ActionButton(label = resolvedDone, onClick = onDone)
        }
    }
}

/** The smallest an edit bar label shrinks to before it would rather ellipsize. */
private val EditBarLabelMinSize = 8.sp

/**
 * One edit bar action: its glyph over its capitalised label. Its focus ring is a rounded row with
 * padding inside it, so the label never runs into curved ends; a label wider
 * than its share steps down in size, to [EditBarLabelMinSize], instead of clipping.
 */
@Composable
private fun EditBarAction(action: V2EditBarAction, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val caption = LauncherTheme.typography.caption
    Column(
        modifier = modifier
            .heightIn(min = V2Spacing.touchTarget)
            .v2PressScale()
            .v2NamedButton(label = action.label, onClickAction = onClick, indication = V2FocusRing(LauncherTheme.shapes.row))
            .padding(horizontal = V2Spacing.editBarIconGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(V2Spacing.editBarIconGap, Alignment.CenterVertically),
    ) {
        V2Icon(action.icon, V2Spacing.editBarIcon, colors.text)
        BasicText(
            text = action.label.uppercase(),
            style = caption.copy(color = colors.text2, textAlign = TextAlign.Center),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(
                minFontSize = EditBarLabelMinSize,
                maxFontSize = caption.fontSize,
                stepSize = EditBarLabelStep,
            ),
        )
    }
}

private val EditBarLabelStep = 0.5.sp

@Preview(name = "Surfaces / launcher", widthDp = 412, heightDp = 760)
@Composable
private fun SurfacesPreview() {
    NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Column(Modifier.background(LauncherTheme.colors.bg).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            V2BriefCard(
                title = "Design review in 15 min",
                detail = "Leave by 12:52 · 8 min walk to Studio",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2FolderTile(
                    apps = listOf(
                        { c -> V2Icon(V2Glyphs.Mail, 17.dp, c) },
                        { c -> V2Icon(V2Glyphs.Calendar, 17.dp, c) },
                        { c -> V2Icon(V2Glyphs.Note, 17.dp, c) },
                        { c -> V2Icon(V2Glyphs.Timer, 17.dp, c) },
                        { c -> V2Icon(V2Glyphs.Globe, 17.dp, c) },
                        { c -> V2Icon(V2Glyphs.Folder, 17.dp, c) },
                    ),
                    showMore = true,
                )
                V2FocusTile(title = "Focus", time = "25:00", caption = "Session 2 of 4")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2BatteryPill()
                V2AppCircle(label = "Mail", surface = V2AppCircleSurface.Glass, icon = { c -> V2Icon(V2Glyphs.Mail, 24.dp, c) })
                V2AppCircle(label = "Calendar", surface = V2AppCircleSurface.Glass, selected = true, icon = { c -> V2Icon(V2Glyphs.Calendar, 24.dp, c) })
            }
            V2EditBar(
                actions = listOf(
                    V2EditBarAction("Widgets", V2Glyphs.Grid),
                    V2EditBarAction("Wallpaper", V2Glyphs.Gallery),
                    V2EditBarAction("Settings", V2Glyphs.Settings),
                ),
                onAction = {},
                onDone = {},
                modifier = Modifier.fillMaxWidth(),
            )
            V2AnswerCard(
                kicker = "Answer",
                trailing = "400 × 12",
                leading = { V2Icon(V2Glyphs.Calculator, 18.dp, LauncherTheme.colors.text2) },
                actions = {
                    V2ActionButton(
                        label = "Copy",
                        onClick = {},
                        compact = true,
                        leading = { V2Icon(V2Glyphs.Copy, 16.dp, LauncherTheme.colors.onInverse) },
                    )
                    V2ActionButton(label = "Edit", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("= 4,800", style = LauncherTheme.typography.answerValue, color = LauncherTheme.colors.text)
            }
        }
    }
}

@Preview(name = "Rail / launcher", widthDp = 200, heightDp = 430, backgroundColor = 0xFF000000, showBackground = true)
@Composable
private fun RailPreview() {
    NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        V2AZRail(activeLetter = 'C', showBubble = true, modifier = Modifier.padding(40.dp))
    }
}

/** How much an overlay darkens a light page behind it. */
private const val LightPageScrimAlpha = 0.32f

/**
 * The shared v2 overlay scrim, optionally dismissing on tap. Unless [color] says otherwise it is
 * the glass scrim, except on a light page, where that faint white would not show and a light black
 * takes its place. Neither is the full page scrim: the backdrop behind already dims itself with
 * that, and both together leave it nearly black. [alpha] is read only inside a graphics layer so
 * fading a scrim never recomposes.
 */
@Composable
fun V2Scrim(
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
    alpha: () -> Float = { 1f },
    dismissLabel: String? = null,
    color: Color? = null,
) {
    val colors = LauncherTheme.colors
    val label = dismissLabel ?: stringResource(R.string.v2_dismiss)
    val onLightPage = !LauncherTheme.isLauncher && !colors.isDark
    val scrimColor = color ?: if (onLightPage) colors.scrim.copy(alpha = LightPageScrimAlpha) else colors.scrimGlass
    var scrimModifier = modifier
        .fillMaxSize()
        .graphicsLayer { this.alpha = alpha() }
        .background(scrimColor)
    if (onDismiss != null) {
        // A key has Back to dismiss with; focus on something this large and unmarked would look lost.
        scrimModifier = scrimModifier.focusProperties { canFocus = false }.clickable(
            interactionSource = null,
            indication = null,
            onClickLabel = label,
            onClick = onDismiss,
        )
    }
    Box(scrimModifier)
}
