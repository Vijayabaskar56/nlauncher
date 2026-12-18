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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface

/** v2 glass tile or card: v2-glass fill and a 1 px v2-glass-line edge, blurred behind on device. */
@Composable
fun V2GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = LauncherTheme.shapes.card,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LauncherTheme.colors
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.glass, shape)
            .border(1.dp, colors.glassLine, shape)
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

/** An answer card: glass, corner 28, 18/20 padding, a card head, content and action chips. */
@Composable
fun V2AnswerCard(
    modifier: Modifier = Modifier,
    kicker: String = "Answer",
    trailing: String? = null,
    trailingColor: Color = LauncherTheme.colors.text2,
    uppercaseTrailing: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    V2GlassCard(
        modifier = modifier,
        shape = LauncherTheme.shapes.card,
        contentPadding = PaddingValues(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            V2CardHead(
                kicker = kicker,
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        Spacer(Modifier.width(14.dp))
        Text(
            text = value,
            style = typography.answerValue,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.v2AnswerSettle(),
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
}

/** A 64 dp app circle with its 12 sp label below, or a circle-only icon button. */
@Composable
fun V2AppCircle(
    modifier: Modifier = Modifier,
    label: String? = null,
    surface: V2AppCircleSurface = V2AppCircleSurface.Solid,
    size: Dp = V2Spacing.appCircle,
    iconSize: Dp = 24.dp,
    selected: Boolean = false,
    showLabel: Boolean = label != null,
    compactLabel: Boolean = false,
    labelGap: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    icon: @Composable (Color) -> Unit,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    val fill = when {
        selected -> colors.inverse
        surface == V2AppCircleSurface.Solid -> colors.tile
        surface == V2AppCircleSurface.Glass -> colors.glass
        else -> colors.glass2
    }
    val glyphTint = if (selected) colors.onInverse else colors.text
    var columnModifier = modifier.width(if (showLabel) size + 8.dp else size)
    if (onClick != null) {
        columnModifier = columnModifier
            .v2PressScale()
            .clickable(role = Role.Button, onClick = onClick)
    }
    Column(modifier = columnModifier, horizontalAlignment = Alignment.CenterHorizontally) {
        var circleModifier = Modifier.size(size).clip(shape).background(fill, shape)
        if (!selected && surface == V2AppCircleSurface.Glass) {
            circleModifier = circleModifier.border(1.dp, colors.glassLine, shape)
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
            Text(
                text = label,
                style = if (compactLabel) LauncherTheme.typography.smallLabel else LauncherTheme.typography.iconLabel,
                color = if (selected) colors.text else colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

enum class V2FolderSize { OneByOne, TwoByTwo }

/** A glass folder tile: 176 dp for 2x2 (9 mini circles), or 82 dp for 1x1 (2x2 mini circles). */
@Composable
fun V2FolderTile(
    apps: List<@Composable (Color) -> Unit>,
    modifier: Modifier = Modifier,
    size: V2FolderSize = V2FolderSize.TwoByTwo,
    showMore: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val shape = shapes.widget
    val tileSize = if (size == V2FolderSize.TwoByTwo) V2Spacing.twoCellTile else V2Spacing.homeCell
    val padding = if (size == V2FolderSize.TwoByTwo) 16.dp else 10.dp
    val gap = if (size == V2FolderSize.TwoByTwo) 12.dp else 8.dp
    val columns = if (size == V2FolderSize.TwoByTwo) 3 else 2
    val cell = (tileSize - padding * 2 - gap * (columns - 1)) / columns
    val iconSize = if (size == V2FolderSize.TwoByTwo) 17.dp else 13.dp
    var tileModifier = modifier
        .size(tileSize)
        .clip(shape)
        .background(colors.glass, shape)
        .border(1.dp, colors.glassLine, shape)
    if (onClick != null) tileModifier = tileModifier.clickable(role = Role.Button, onClick = onClick)
    Column(
        modifier = tileModifier.padding(padding),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (row in 0 until columns) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (col in 0 until columns) {
                    val index = row * columns + col
                    val cellModifier = Modifier.size(cell)
                    if (index < apps.size) {
                        Box(
                            modifier = cellModifier.background(colors.glass2, LauncherTheme.shapes.pill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
                                apps[index](colors.text)
                            }
                        }
                    } else if (index == apps.size && showMore) {
                        Box(cellModifier, contentAlignment = Alignment.Center) {
                            V2Icon(V2Glyphs.MoreDots, 18.dp, colors.text)
                        }
                    } else {
                        Spacer(cellModifier)
                    }
                }
            }
        }
    }
}

/** The brief card: glass, corner 24, a mark, a title with detail and a 40 dp inner action circle. */
@Composable
fun V2BriefCard(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    onActionClick: () -> Unit = {},
    actionIcon: @Composable (Color) -> Unit = { tint -> V2Icon(V2Glyphs.Check, 17.dp, tint) },
) {
    val colors = LauncherTheme.colors
    V2GlassCard(
        modifier = modifier,
        shape = LauncherTheme.shapes.group,
        contentPadding = PaddingValues(start = 18.dp, top = 14.dp, end = 14.dp, bottom = 14.dp),
    ) {
        Row(
            modifier = Modifier.height(40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            V2AiMark()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                    .size(40.dp)
                    .clip(LauncherTheme.shapes.pill)
                    .background(colors.glass2)
                    .clickable(role = Role.Button, onClick = onActionClick),
                contentAlignment = Alignment.Center,
            ) { actionIcon(colors.text) }
        }
    }
}

/** The Focus tile: glass, corner 32, title with play circle, dot figure and caption. */
@Composable
fun V2FocusTile(
    title: String,
    time: String,
    caption: String,
    modifier: Modifier = Modifier,
    onPlayClick: () -> Unit = {},
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    V2GlassCard(
        modifier = modifier.size(V2Spacing.twoCellTile),
        shape = LauncherTheme.shapes.widget,
        contentPadding = PaddingValues(start = 18.dp, top = 16.dp, end = 16.dp, bottom = 18.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(title, style = typography.cardHeader, color = colors.text, maxLines = 1)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(LauncherTheme.shapes.pill)
                        .background(colors.glass2)
                        .clickable(role = Role.Button, onClick = onPlayClick),
                    contentAlignment = Alignment.Center,
                ) { V2Icon(V2Glyphs.Play, 15.dp, colors.text) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
    label: String = "Battery",
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    V2GlassCard(
        modifier = modifier.size(width = 176.dp, height = 82.dp),
        shape = LauncherTheme.shapes.pill,
        contentPadding = PaddingValues(horizontal = 22.dp),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label.uppercase(), style = typography.section, color = colors.text2, maxLines = 1)
                Text("$percent%", style = typography.section, color = colors.text, maxLines = 1)
            }
            V2DotBar(
                filled = filled,
                count = count,
                modifier = Modifier.fillMaxWidth(),
                dotSize = 5.dp,
                height = 7.dp,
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
    doneLabel: String = "Done",
) {
    val colors = LauncherTheme.colors
    V2GlassCard(
        modifier = modifier,
        shape = LauncherTheme.shapes.pill,
        contentPadding = PaddingValues(start = 24.dp, end = 10.dp),
    ) {
        Row(
            modifier = Modifier.height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The actions share what Done leaves, so a long label can never squeeze Done.
            actions.forEachIndexed { index, action ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button, onClick = { onAction(index) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    V2Icon(action.icon, 20.dp, colors.text)
                    Text(action.label.uppercase(), style = LauncherTheme.typography.caption, color = colors.text2, maxLines = 1)
                }
            }
            V2ActionButton(label = doneLabel, onClick = onDone)
        }
    }
}

/**
 * The A-Z index rail with an optional 56 dp letter bubble beside the active letter. Touching the
 * rail reports the letter under the finger and, when [letterDescription] is given, every letter is
 * its own accessibility button.
 */
@Composable
fun V2AZRail(
    activeLetter: Char?,
    modifier: Modifier = Modifier,
    showBubble: Boolean = false,
    letters: List<Char> = ('A'..'Z').toList(),
    letterDescription: ((Char) -> String)? = null,
    onSelect: (Char) -> Unit = {},
    onTouchChange: ((Boolean) -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val itemHeight = 13.dp
    val gap = 1.dp
    val bubbleSize = 56.dp
    val active = activeLetter?.uppercaseChar()
    val activeIndex = letters.indexOfFirst { letter -> letter.uppercaseChar() == active }
    val railHeight = itemHeight * letters.size + gap * (letters.size - 1).coerceAtLeast(0)
    val bubbleOffset = if (activeIndex >= 0) {
        itemHeight * activeIndex + gap * activeIndex - (bubbleSize - itemHeight) / 2
    } else {
        0.dp
    }
    Box(modifier = modifier.width(90.dp).height(railHeight)) {
        if (showBubble && active != null) {
            Box(
                modifier = Modifier
                    .offset(y = bubbleOffset)
                    .size(bubbleSize)
                    .background(colors.glass2, LauncherTheme.shapes.pill)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = active.toString(),
                    style = typography.compactFigure,
                    color = colors.text,
                    maxLines = 1,
                )
            }
        }
        var railHeightPx by remember { mutableIntStateOf(0) }
        val currentOnSelect by rememberUpdatedState(onSelect)
        val currentOnTouchChange by rememberUpdatedState(onTouchChange)
        var columnModifier = Modifier
            .align(Alignment.TopEnd)
            .width(20.dp)
            .height(railHeight)
        if (onTouchChange != null) {
            columnModifier = columnModifier
                .onSizeChanged { size -> railHeightPx = size.height }
                .pointerInput(letters) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastPicked = -1
                        fun pickAt(y: Float) {
                            if (railHeightPx <= 0 || letters.isEmpty()) return
                            val index = ((y / railHeightPx) * letters.size).toInt().coerceIn(0, letters.size - 1)
                            if (index == lastPicked) return
                            lastPicked = index
                            currentOnSelect(letters[index])
                        }
                        currentOnTouchChange?.invoke(true)
                        pickAt(down.position.y)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { pointer -> pointer.id == down.id } ?: break
                                if (!change.pressed) break
                                pickAt(change.position.y)
                                change.consume()
                            }
                        } finally {
                            currentOnTouchChange?.invoke(false)
                        }
                    }
                }
        }
        Column(
            modifier = columnModifier,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            letters.forEach { letter ->
                val isActive = active != null && letter.uppercaseChar() == active
                val description = letterDescription?.invoke(letter)
                var itemModifier = Modifier.size(width = 20.dp, height = itemHeight)
                itemModifier = if (description != null) {
                    itemModifier.clearAndSetSemantics {
                        contentDescription = description
                        role = Role.Button
                        onClick(label = description) {
                            currentOnSelect(letter)
                            true
                        }
                    }
                } else {
                    itemModifier.clickable(role = Role.Button, onClick = { currentOnSelect(letter) })
                }
                Box(modifier = itemModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = letter.uppercase(),
                        style = typography.railLetter,
                        color = if (isActive) colors.accent else colors.text2,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Preview(name = "Surfaces / launcher", widthDp = 412, heightDp = 760)
@Composable
private fun SurfacesPreview() {
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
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
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        V2AZRail(activeLetter = 'C', showBubble = true, modifier = Modifier.padding(40.dp))
    }
}
