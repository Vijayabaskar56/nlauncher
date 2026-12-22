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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.vijayabaskar.nlauncher.theme.HomeInk
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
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

/** The alarm bell beside the date. */
private val AlarmGlyphSize = 12.dp

/** Space between the analog dial and its date. */
private val DialGap = 18.dp

/** How bright the face stays while Home is being arranged: a touch back, still easy to read. */
private const val EditDimAlpha = 0.9f

/** How far a lit dot's halo reaches past the dot, as a share of the dot pitch. */
private const val DotHaloSpread = 0.24f

/** The bell's halo, past the glyph's own box on each side. */
private val GlyphHaloSpread = 4.dp

/** The bell's halo at its centre, as a share of the halo colour: a glow, not a plate. */
private const val GlyphHaloStrength = 0.45f

/** The minimal face's largest time size, in dp. */
private const val MaxMinimalTime = 88f

/** Unlit minute dots on the analog plate, as a share of the plate's ink. */
private const val MinorDotAlpha = 0.3f

/**
 * The Home clock in the chosen [face], fitted into [rowHeight], the height of the header row it
 * sits in, so it never reaches the tiles below and never clips. While Home is arranged
 * ([editFraction] towards 1) the face dims slightly and keeps its date and alarm; it reads
 * [editFraction] only while drawing, so entering edit mode never recomposes the face.
 *
 * [turnedTo] is the minute whose tick brought [model], or null when it must show at once. Only the
 * dot digits turn, and only while [motionAllowed] holds; the other faces always snap.
 */
@Composable
fun HomeClockFace(
    face: ClockFace,
    model: ClockModel,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
    editFraction: () -> Float = { 0f },
    turnedTo: Long? = null,
    motionAllowed: () -> Boolean = { true },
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
        ClockFace.DotDigital -> DotDigitalFace(model, turnedTo, motionAllowed, faceModifier)
        ClockFace.DotAnalog -> DotAnalogFace(model, rowHeight, faceModifier)
        ClockFace.Minimal -> MinimalFace(model, rowHeight, faceModifier)
    }
}

/** The mono date line's style: medium weight, so its thin strokes keep the ink's contrast. */
@Composable
private fun monoDateStyle(): TextStyle = LauncherTheme.typography.section.copy(fontWeight = FontWeight.Medium)

/** The date line with the next alarm, in the wallpaper's secondary ink, haloed like the figure. */
@Composable
private fun DateLine(
    model: ClockModel,
    style: TextStyle = monoDateStyle(),
    text: String = model.shortDate,
) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val haloed = style.copy(shadow = ink.halo.toShadow(density))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = text, style = haloed, color = ink.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val alarm = model.alarm
        if (alarm != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HaloedGlyph(V2Glyphs.Bell, AlarmGlyphSize, ink.ink2)
                Text(text = alarm.uppercase(), style = haloed, color = ink.ink2, maxLines = 1)
            }
        }
    }
}

/** A line glyph over a soft disc of the halo colour, so it reads on a patch of its own tone. */
@Composable
private fun HaloedGlyph(glyph: ImageVector, size: Dp, tint: Color) {
    val halo = LauncherTheme.homeInk.halo.color
    Box(
        modifier = Modifier.drawBehind {
            val radius = size.toPx() / 2f + GlyphHaloSpread.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    0f to halo.copy(alpha = halo.alpha * GlyphHaloStrength),
                    1f to Color.Transparent,
                    center = center,
                    radius = radius,
                ),
                radius = radius,
            )
        },
    ) {
        V2Icon(glyph, size, tint)
    }
}

/**
 * The date line over the time in the clock's own dot digits. The figure takes whatever height the
 * date line leaves, at a pitch that fits the width too, so it never clips at any time of day.
 */
@Composable
private fun DotDigitalFace(model: ClockModel, turnedTo: Long?, motionAllowed: () -> Boolean, modifier: Modifier) {
    StackedFace(
        modifier = modifier,
        header = { DateLine(model) },
        figure = { DotFigure(model.time, turnedTo = turnedTo, motionAllowed = motionAllowed) },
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
 * faintly behind them, like a display panel. Each lit dot sits on a soft disc of the halo colour,
 * drawn first so it never covers a neighbouring dot. It sizes itself to the largest pitch its
 * constraints allow (at most [MaxDotPitch]) and draws only inside that size.
 *
 * When the tick of minute [turnedTo] brought [time], the dots that differ change one row after
 * another while [motionAllowed] holds; any other change snaps. Dots that stay are recorded once.
 */
@Composable
internal fun DotFigure(
    time: String,
    modifier: Modifier = Modifier,
    turnedTo: Long? = null,
    motionAllowed: () -> Boolean = { true },
) {
    val ink = LauncherTheme.homeInk
    val grid = remember(time) { dotTimeGrid(dotTimeText(time)) }
    val animationsDisabled = rememberAnimationsDisabled()
    val shown = remember { arrayOfNulls<DotTurn>(1) }
    val turn = remember(grid) {
        // Reads how far an interrupted turn got, which must not make this composition follow it.
        Snapshot.withoutReadObservation {
            nextDotTurn(shown[0], grid, turnedTo.takeUnless { animationsDisabled })
        }
    }
    SideEffect { shown[0] = turn }
    LaunchedEffect(turn) { turn.run(motionAllowed) }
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
            .drawWithCache {
                if (grid.columns == 0) return@drawWithCache onDrawBehind {}
                val brushes = DotBrushes(pitch = size.width / grid.columns, ink = ink)
                val still = grid.cells.filterIndexed { index, cell -> cell.inGlyph && index !in turn.moving }
                val halos = obtainGraphicsLayer().apply {
                    record {
                        for (cell in still) if (cell.lit) drawHalo(cell, brushes)
                    }
                }
                val dots = obtainGraphicsLayer().apply {
                    record {
                        for (cell in still) drawDot(cell, brushes, if (cell.lit) ink.ink else ink.dotOff)
                    }
                }
                onDrawBehind {
                    drawLayer(halos)
                    for (index in turn.moving) drawHalo(grid.cells[index], brushes, alpha = turn.level(index))
                    drawLayer(dots)
                    for (index in turn.moving) drawDot(grid.cells[index], brushes, ink.dotColor(turn.level(index)))
                }
            },
    )
}

/**
 * The sizes and the one halo gradient every dot of a figure shares. The gradient is centred on zero
 * and moved to each dot, since building one per dot is most of what drawing the figure costs.
 */
private class DotBrushes(val pitch: Float, ink: HomeInk) {
    val radius = pitch * DOT_FILL / 2f
    val haloRadius = radius + pitch * DotHaloSpread
    val halo = Brush.radialGradient(
        0f to ink.halo.color,
        radius / haloRadius to ink.halo.color.copy(alpha = ink.halo.color.alpha * 0.6f),
        1f to Color.Transparent,
        center = Offset.Zero,
        radius = haloRadius,
    )

    fun centerOf(cell: DotCell) = Offset((cell.column + 0.5f) * pitch, (cell.row + 0.5f) * pitch)
}

/** A dot's colour at [level], 0 unlit to 1 lit. The ends are the exact tokens, not a blend. */
private fun HomeInk.dotColor(level: Float): Color = when {
    level <= 0f -> dotOff
    level >= 1f -> ink
    else -> lerp(dotOff, ink, level)
}

private fun DrawScope.drawHalo(cell: DotCell, brushes: DotBrushes, alpha: Float = 1f) {
    if (alpha <= 0f) return
    val center = brushes.centerOf(cell)
    translate(center.x, center.y) {
        drawCircle(brush = brushes.halo, radius = brushes.haloRadius, center = Offset.Zero, alpha = alpha)
    }
}

private fun DrawScope.drawDot(cell: DotCell, brushes: DotBrushes, color: Color) =
    drawCircle(color = color, radius = brushes.radius, center = brushes.centerOf(cell))

/**
 * A round plate holding the dot dial, with the day and date beside it. The plate follows the app
 * theme like the icon circles; the date beside it sits on the wallpaper and takes its ink.
 */
@Composable
private fun DotAnalogFace(model: ClockModel, rowHeight: Dp, modifier: Modifier) {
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
                    shadow = ink.halo.toShadow(density),
                ),
                color = ink.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = model.dayMonth,
                style = typography.body.copy(fontFamily = LauncherFonts.ui, shadow = ink.halo.toShadow(density)),
                color = ink.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            DateLine(model, text = model.time)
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
private fun MinimalFace(model: ClockModel, rowHeight: Dp, modifier: Modifier) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val dateStyle = LauncherTheme.typography.body.copy(fontFamily = LauncherFonts.ui)
    val dateHeight = with(density) { dateStyle.lineHeight.toDp() }
    val room = (rowHeight - dateHeight - HeaderGap).value.coerceIn(0f, MaxMinimalTime)
    val timeSize = (room / density.fontScale).sp
    StackedFace(
        modifier = modifier,
        header = {
            DateLine(model = model, style = dateStyle, text = "${model.weekday}, ${model.dayMonth}")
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
                    shadow = ink.halo.toShadow(density),
                ),
            )
        },
    )
}
