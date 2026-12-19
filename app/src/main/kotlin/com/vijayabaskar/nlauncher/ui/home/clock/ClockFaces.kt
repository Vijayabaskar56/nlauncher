package com.vijayabaskar.nlauncher.ui.home.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import kotlin.math.roundToInt

/**
 * What a clock face shows. Home builds it from the live time; fixtures pass fixed strings, so a
 * face is a pure function of it.
 *
 * - [time]: the figure, without a day period ("12:58", "7:05").
 * - [hour] and [minute]: for the analog hands, on a 24-hour clock.
 * - [shortDate]: the mono date line, already in capitals ("SUN 20 DEC").
 * - [weekday] and [dayMonth]: the analog and minimal faces' two-part date ("Sunday", "20 December").
 * - [alarm]: the next alarm as [nextAlarmText] gives it, or null to show none.
 * - [description]: what a screen reader says, "<time>, <full date>".
 */
@Immutable
data class ClockModel(
    val time: String,
    val hour: Int,
    val minute: Int,
    val shortDate: String,
    val weekday: String,
    val dayMonth: String,
    val alarm: String?,
    val description: String,
)

/** The tallest the dot digits' cells grow, so a tall row gets a calm figure rather than a wall. */
private val MaxDotPitch = 13.dp

/** The analog dial's largest diameter. */
private val MaxDial = 128.dp

/** Space between the date line and the figure. */
private val HeaderGap = 8.dp

/** Space between the analog dial and its date. */
private val DialGap = 18.dp

/** How bright the face stays while Home is being arranged. */
private const val EditDimAlpha = 0.4f

/** The minimal face's largest time size, in dp. */
private const val MaxMinimalTime = 88f

/** Unlit minute dots on the analog plate, as a share of the plate's ink. */
private const val MinorDotAlpha = 0.3f

/**
 * The Home clock in the chosen [face], fitted into [rowHeight], the height of the header row it
 * sits in, so it never reaches the tiles below and never clips. While Home is arranged
 * ([editFraction] towards 1) the face dims and the date gives way to [editingHeading]; both read
 * [editFraction] only while drawing, so entering edit mode never recomposes the face.
 */
@Composable
fun HomeClockFace(
    face: ClockFace,
    model: ClockModel,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
    editingHeading: String? = null,
    editFraction: () -> Float = { 0f },
) {
    val faceModifier = modifier
        .fillMaxWidth()
        .height(rowHeight)
        .clearAndSetSemantics { contentDescription = model.description }
        .graphicsLayer {
            val f = editFraction().coerceIn(0f, 1f)
            alpha = 1f - (1f - EditDimAlpha) * f
            // Fade each draw rather than an offscreen layer, which would cut the text halos.
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
    when (face) {
        ClockFace.DotDigital -> DotDigitalFace(model, editingHeading, editFraction, faceModifier)
        ClockFace.DotAnalog -> DotAnalogFace(model, rowHeight, editingHeading, editFraction, faceModifier)
        ClockFace.Minimal -> MinimalFace(model, rowHeight, editingHeading, editFraction, faceModifier)
    }
}

/** The mono date line with the next alarm, giving way to the editing heading. */
@Composable
private fun DateLine(
    model: ClockModel,
    editingHeading: String?,
    editFraction: () -> Float,
    style: TextStyle = LauncherTheme.typography.section,
    text: String = model.shortDate,
) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val shadowed = style.copy(shadow = ink.shadow.toShadow(density))
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.graphicsLayer {
                val f = editFraction().coerceIn(0f, 1f)
                alpha = 1f - f
                translationY = -f * 4.dp.toPx()
            },
        ) {
            Text(text = text, style = shadowed, color = ink.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val alarm = model.alarm
            if (alarm != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    V2Icon(V2Glyphs.Bell, 12.dp, ink.ink2)
                    Text(text = alarm.uppercase(), style = shadowed, color = ink.ink2, maxLines = 1)
                }
            }
        }
        if (editingHeading != null) {
            Text(
                text = editingHeading,
                style = LauncherTheme.typography.section.copy(shadow = ink.shadow.toShadow(density)),
                color = ink.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    val f = editFraction().coerceIn(0f, 1f)
                    alpha = f
                    translationY = (1f - f) * 4.dp.toPx()
                },
            )
        }
    }
}

/**
 * The date line over the time in the clock's own dot digits. The figure takes whatever height the
 * date line leaves, at a pitch that fits the width too, so it never clips at any time of day.
 */
@Composable
private fun DotDigitalFace(
    model: ClockModel,
    editingHeading: String?,
    editFraction: () -> Float,
    modifier: Modifier,
) {
    StackedFace(
        modifier = modifier,
        header = { DateLine(model, editingHeading, editFraction) },
        figure = { DotFigure(model.time) },
    )
}

/**
 * Lays [header] over [figure], giving the figure the height the header leaves (less [HeaderGap])
 * as its maximum. Both start at the left edge, lined up with the grid.
 */
@Composable
private fun StackedFace(
    modifier: Modifier,
    header: @Composable () -> Unit,
    figure: @Composable () -> Unit,
) {
    Layout(contents = listOf(header, figure), modifier = modifier) { (headerMeasurables, figureMeasurables), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val headerPlaceables = headerMeasurables.map { it.measure(loose) }
        val headerHeight = headerPlaceables.maxOfOrNull { it.height } ?: 0
        val gap = HeaderGap.roundToPx()
        val figureMax = (constraints.maxHeight - headerHeight - gap).coerceAtLeast(0)
        val figurePlaceables = figureMeasurables.map {
            it.measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = figureMax))
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            headerPlaceables.forEach { it.place(0, 0) }
            figurePlaceables.forEach { it.place(0, headerHeight + gap) }
        }
    }
}

/**
 * [time] as round dots: lit dots in the wallpaper ink and, inside each glyph's cells, unlit dots
 * faintly behind them, like a display panel. It sizes itself to the largest pitch its constraints
 * allow (at most [MaxDotPitch]) and draws only inside that size.
 */
@Composable
private fun DotFigure(time: String, modifier: Modifier = Modifier) {
    val ink = LauncherTheme.homeInk
    val grid = remember(time) { dotTimeGrid(dotTimeText(time)) }
    Spacer(
        modifier = modifier
            .layout { measurable, constraints ->
                val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.MAX_VALUE
                val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else Float.MAX_VALUE
                val pitch = dotPitch(grid, maxWidth, maxHeight, MaxDotPitch.toPx())
                val width = (grid.columns * pitch).roundToInt()
                val height = (grid.rows * pitch).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) { placeable.place(0, 0) }
            }
            .drawBehind {
                if (grid.columns == 0) return@drawBehind
                val pitch = size.width / grid.columns
                val radius = pitch * DOT_FILL / 2f
                for (cell in grid.cells) {
                    if (!cell.lit && !cell.inGlyph) continue
                    drawCircle(
                        color = if (cell.lit) ink.ink else ink.dotOff,
                        radius = radius,
                        center = Offset((cell.column + 0.5f) * pitch, (cell.row + 0.5f) * pitch),
                    )
                }
            },
    )
}

/**
 * A round plate holding the dot dial, with the day and date beside it. The plate follows the app
 * theme like the icon circles; the date beside it sits on the wallpaper and takes its ink.
 */
@Composable
private fun DotAnalogFace(
    model: ClockModel,
    rowHeight: Dp,
    editingHeading: String?,
    editFraction: () -> Float,
    modifier: Modifier,
) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val typography = LauncherTheme.typography
    val dial = min(rowHeight, MaxDial)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        DotDial(hour = model.hour, minute = model.minute, modifier = Modifier.size(dial))
        Spacer(Modifier.width(DialGap))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = model.weekday,
                style = typography.cardHeader.copy(
                    fontFamily = LauncherFonts.ui,
                    fontWeight = FontWeight.Medium,
                    shadow = ink.shadow.toShadow(density),
                ),
                color = ink.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = model.dayMonth,
                style = typography.body.copy(fontFamily = LauncherFonts.ui, shadow = ink.shadow.toShadow(density)),
                color = ink.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            DateLine(model, editingHeading, editFraction, text = model.time)
        }
    }
}

/** The dial itself: sixty minute dots, the twelve hours larger, and both hands as rows of dots. */
@Composable
private fun DotDial(hour: Int, minute: Int, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val minor = colors.text.copy(alpha = MinorDotAlpha)
    Canvas(
        modifier = modifier
            .background(colors.glass, CircleShape)
            .border(1.dp, colors.glassLine, CircleShape),
    ) {
        // The dots sit a little inside the plate's edge, so the ring reads as a ring, not a rim.
        val inset = size.minDimension * 0.08f
        val side = size.minDimension - inset * 2f
        val dial = analogDial(hour, minute, side)
        fun draw(dot: DialDot, color: Color) =
            drawCircle(color, radius = dot.radius, center = Offset(inset + dot.x, inset + dot.y))
        for (dot in dial.ring) draw(dot, if (dot.major) colors.text else minor)
        for (dot in dial.hourHand) draw(dot, colors.text)
        for (dot in dial.minuteHand) draw(dot, colors.text)
        draw(dial.centre, colors.text)
    }
}

/**
 * A large plain time in Space Grotesk under a one-line date. The time's size comes from the room
 * the row leaves in dp, divided by the font scale, so a large text setting cannot push it into
 * the tiles below.
 */
@Composable
private fun MinimalFace(
    model: ClockModel,
    rowHeight: Dp,
    editingHeading: String?,
    editFraction: () -> Float,
    modifier: Modifier,
) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val dateStyle = LauncherTheme.typography.body.copy(fontFamily = LauncherFonts.ui)
    val dateHeight = with(density) { dateStyle.lineHeight.toDp() }
    val room = (rowHeight - dateHeight - HeaderGap).value.coerceIn(0f, MaxMinimalTime)
    val timeSize = (room / density.fontScale).sp
    StackedFace(
        modifier = modifier,
        header = {
            DateLine(
                model = model,
                editingHeading = editingHeading,
                editFraction = editFraction,
                style = dateStyle,
                text = "${model.weekday}, ${model.dayMonth}",
            )
        },
        figure = {
            Text(
                text = model.time,
                maxLines = 1,
                softWrap = false,
                color = ink.ink,
                style = TextStyle(
                    fontFamily = LauncherFonts.ui,
                    fontWeight = FontWeight.Light,
                    fontSize = timeSize,
                    lineHeight = timeSize,
                    letterSpacing = (-0.02).em,
                    shadow = ink.shadow.toShadow(density),
                ),
            )
        },
    )
}
