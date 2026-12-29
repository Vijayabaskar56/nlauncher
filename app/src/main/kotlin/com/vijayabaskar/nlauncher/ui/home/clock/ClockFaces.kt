package com.vijayabaskar.nlauncher.ui.home.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.ClockFace
import com.vijayabaskar.nlauncher.theme.HomeInk
import com.vijayabaskar.nlauncher.theme.LauncherFonts
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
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
 * - [battery]: the battery level, or null to show none.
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
    val battery: ClockBattery? = null,
)

/** The tallest the dot digits' cells grow, so a tall row gets a calm figure rather than a wall. */
private val MaxDotPitch = 13.dp

/** The analog dial's largest diameter on one grid row. */
private val MaxDial = 128.dp

/** The smallest dial worth its date: below this the dial takes the room alone. */
private val MinDial = 72.dp

/** What the date needs beside the dial, and under it. */
private val DateBesideDial = 104.dp
private val DateUnderDial = 48.dp

/** A face this tall covers two grid rows, and its dial or time may outgrow what suits one. */
private val TwoRowFace = 180.dp
private const val TwoRowGrowth = 1.5f

/** The height that gives the date line one more line to wrap onto. */
private val HeightPerDateLine = 48.dp
private const val MaxDateLines = 3

/** Space between the date line and the figure. */
private val HeaderGap = 8.dp

/** The alarm bell and the battery beside the date. */
private val DateGlyphSize = 12.dp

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

/** The minimal face's largest time size on one grid row. */
private val MaxMinimalTime = 88.dp

/** The share of the box the minimal time may fill inside a shaped plate, keeping a clear margin. */
private const val MinimalFitShare = 0.94f

/** Large enough that rounding to whole pixels does not show in the ratio it gives. */
private val ProbeSize = 100.sp

/** How far Minimal's round digits dip under the baseline, as a share of the time's size. */
private const val DIGIT_OVERSHOOT = 0.03f

/** Unlit minute dots on the analog plate, as a share of the plate's ink. */
private const val MinorDotAlpha = 0.3f

/**
 * The Home clock in the chosen [face], fitted into the width it is given and [rowHeight], the height
 * of the cells it covers, so it never reaches the tiles below and never clips. While Home is arranged
 * ([editFraction] towards 1) the face dims slightly and keeps its date and alarm; it reads
 * [editFraction] only while drawing, so entering edit mode never recomposes the face.
 */
/** The click action and spoken label of a clock that changes face when tapped. */
class ClockFaceTap(val label: String, val onClick: () -> Unit)

@Composable
fun HomeClockFace(
    face: ClockFace,
    model: ClockModel,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
    editFraction: () -> Float = { 0f },
    fitToPlate: Boolean = false,
    tap: ClockFaceTap? = null,
) {
    val faceModifier = modifier
        .fillMaxWidth()
        .height(rowHeight)
        .clearAndSetSemantics {
            contentDescription = model.description
            tap?.let { action ->
                role = Role.Button
                onClick(label = action.label) {
                    action.onClick()
                    true
                }
            }
        }
        .graphicsLayer {
            val f = editFraction().coerceIn(0f, 1f)
            alpha = 1f - (1f - EditDimAlpha) * f
            // Fade each draw rather than an offscreen layer, which would cut the text halos.
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
    when (face) {
        ClockFace.DotDigital -> DotDigitalFace(model, rowHeight, faceModifier)
        ClockFace.DotAnalog -> DotAnalogFace(model, rowHeight, faceModifier)
        ClockFace.Minimal -> MinimalFace(model, rowHeight, faceModifier, fitToPlate)
    }
}

/** The mono date line's style: medium weight, so its thin strokes keep the ink's contrast. */
@Composable
private fun monoDateStyle(): TextStyle = LauncherTheme.typography.section.copy(fontWeight = FontWeight.Medium)

/**
 * The date line with the next alarm and the battery, in the wallpaper's secondary ink, haloed like
 * the figure. What does not fit beside the date wraps below it, up to the lines a face [rowHeight]
 * tall has room for; past those it is left out, the date never.
 */
@Composable
private fun DateLine(
    model: ClockModel,
    rowHeight: Dp,
    style: TextStyle = monoDateStyle(),
    text: String = model.shortDate,
) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val haloed = style.copy(shadow = ink.halo.toShadow(density))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        maxLines = (rowHeight / HeightPerDateLine).toInt().coerceIn(1, MaxDateLines),
    ) {
        Text(text = text, style = haloed, color = ink.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        model.alarm?.let { alarm -> GlyphText(V2Glyphs.Bell, alarm.uppercase(), haloed) }
        model.battery?.let { battery ->
            GlyphText(
                glyph = if (battery.charging) SettingRowGlyphs.Bolt else V2Glyphs.Battery,
                text = stringResource(R.string.settings_value_percent, battery.percent),
                style = haloed,
            )
        }
    }
}

/** One part after the date: a small glyph and its text. */
@Composable
private fun GlyphText(glyph: ImageVector, text: String, style: TextStyle) {
    val ink = LauncherTheme.homeInk
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        HaloedGlyph(glyph, DateGlyphSize, ink.ink2)
        Text(text = text, style = style, color = ink.ink2, maxLines = 1)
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
private fun DotDigitalFace(model: ClockModel, rowHeight: Dp, modifier: Modifier) {
    StackedFace(
        modifier = modifier,
        header = { DateLine(model, rowHeight) },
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
 * faintly behind them, like a display panel. Each lit dot sits on a soft disc of the halo colour,
 * drawn first so it never covers a neighbouring dot. It sizes itself to the largest pitch its
 * constraints allow (at most [MaxDotPitch]) and draws only inside that size. Its dots are recorded
 * once per [time], which changes in one frame.
 */
@Composable
internal fun DotFigure(time: String, modifier: Modifier = Modifier) {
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
            .drawWithCache {
                if (grid.columns == 0) return@drawWithCache onDrawBehind {}
                val brushes = DotBrushes(pitch = size.width / grid.columns, ink = ink)
                val cells = grid.cells.filter { cell -> cell.inGlyph }
                val halos = obtainGraphicsLayer().apply {
                    record {
                        for (cell in cells) if (cell.lit) drawHalo(cell, brushes)
                    }
                }
                val dots = obtainGraphicsLayer().apply {
                    record {
                        for (cell in cells) drawDot(cell, brushes, if (cell.lit) ink.ink else ink.dotOff)
                    }
                }
                onDrawBehind {
                    drawLayer(halos)
                    drawLayer(dots)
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

private fun DrawScope.drawHalo(cell: DotCell, brushes: DotBrushes) {
    val center = brushes.centerOf(cell)
    translate(center.x, center.y) {
        drawCircle(brush = brushes.halo, radius = brushes.haloRadius, center = Offset.Zero)
    }
}

private fun DrawScope.drawDot(cell: DotCell, brushes: DotBrushes, color: Color) =
    drawCircle(color = color, radius = brushes.radius, center = brushes.centerOf(cell))

/**
 * A round plate holding the dot dial, with the day and date beside it, or the short date under it
 * where that gives a larger dial; cells too small for both hold the dial alone. The plate follows
 * the app theme like the icon circles; the date sits on the wallpaper and takes its ink.
 */
@Composable
private fun DotAnalogFace(model: ClockModel, rowHeight: Dp, modifier: Modifier) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        val alone = min(min(rowHeight, maxWidth), largestFor(MaxDial, rowHeight))
        val beside = min(alone, maxWidth - DialGap - DateBesideDial)
        val above = min(alone, rowHeight - DateUnderDial)
        when {
            max(beside, above) < min(MinDial, rowHeight) -> DotDial(model.hour, model.minute, Modifier.size(alone))
            beside >= above -> DialBesideDate(model, rowHeight, dial = beside)
            else -> Column(verticalArrangement = Arrangement.spacedBy(HeaderGap)) {
                DotDial(model.hour, model.minute, Modifier.size(above))
                DateLine(model, rowHeight = DateUnderDial)
            }
        }
    }
}

/** [oneRow], or more on a face that covers two grid rows. */
private fun largestFor(oneRow: Dp, rowHeight: Dp): Dp = if (rowHeight >= TwoRowFace) oneRow * TwoRowGrowth else oneRow

@Composable
private fun DialBesideDate(model: ClockModel, rowHeight: Dp, dial: Dp) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val typography = LauncherTheme.typography
    Row(verticalAlignment = Alignment.CenterVertically) {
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
            DateLine(model, rowHeight, text = model.time)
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
 * A large plain time in Space Grotesk under the date. The time's size comes from the room left
 * under the date in dp, divided by the font scale, so a large text setting cannot push it into the
 * tiles below, and from its own width, so it never runs past narrow cells.
 */
@Composable
private fun MinimalFace(model: ClockModel, rowHeight: Dp, modifier: Modifier, fitToPlate: Boolean) {
    val ink = LauncherTheme.homeInk
    val density = LocalDensity.current
    val dateStyle = LauncherTheme.typography.body.copy(fontFamily = LauncherFonts.ui)
    val timeStyle = TextStyle(
        fontFamily = LauncherFonts.ui,
        fontWeight = FontWeight.Light,
        letterSpacing = (-0.02).em,
        shadow = ink.halo.toShadow(density),
    )
    val measurer = rememberTextMeasurer()
    // How wide the time is, and how far its digits reach down, per dp of its size.
    val (widthRatio, heightRatio) = remember(measurer, model.time, timeStyle) {
        val probe = with(density) { ProbeSize.toPx() }
        val time = measurer.measure(model.time, timeStyle.copy(fontSize = ProbeSize, lineHeight = ProbeSize), softWrap = false)
        time.size.width / probe to time.firstBaseline / probe + DIGIT_OVERSHOOT
    }
    StackedFace(
        modifier = modifier,
        header = {
            DateLine(model, rowHeight, style = dateStyle, text = "${model.weekday}, ${model.dayMonth}")
        },
        figure = {
            BoxWithConstraints {
                val fit = if (fitToPlate) MinimalFitShare else 1f
                val room = min(min(maxHeight / heightRatio, maxWidth / widthRatio), largestFor(MaxMinimalTime, rowHeight)) * fit
                val timeSize = (room.value / density.fontScale).sp
                Text(
                    text = model.time,
                    maxLines = 1,
                    softWrap = false,
                    color = ink.ink,
                    style = timeStyle.copy(fontSize = timeSize, lineHeight = timeSize),
                )
            }
        },
    )
}
