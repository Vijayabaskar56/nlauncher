package com.vijayabaskar.nlauncher.ui.home.builtin

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetFaces
import com.vijayabaskar.nlauncher.homegrid.BuiltinWidgetShapes
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.WidgetFace
import com.vijayabaskar.nlauncher.settings.WidgetShape
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.WallpaperPlate
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2ActionStyle
import com.vijayabaskar.nlauncher.ui.rememberAccessRequester
import com.vijayabaskar.nlauncher.ui.settings.WeatherCityDialog
import com.vijayabaskar.nlauncher.weather.DayForecast
import com.vijayabaskar.nlauncher.weather.HourForecast
import com.vijayabaskar.nlauncher.weather.TemperatureUnit
import com.vijayabaskar.nlauncher.weather.WeatherCell
import com.vijayabaskar.nlauncher.weather.WeatherCondition
import com.vijayabaskar.nlauncher.weather.WeatherGlyph
import com.vijayabaskar.nlauncher.weather.WeatherWidgetState
import com.vijayabaskar.nlauncher.weather.displayDegrees
import com.vijayabaskar.nlauncher.weather.resolve
import com.vijayabaskar.nlauncher.weather.temperatureText
import com.vijayabaskar.nlauncher.weather.temperatureUnitFor
import com.vijayabaskar.nlauncher.weather.weatherWidgetState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The built-in weather widget at [spanW] x [spanH] cells. It draws its own plate (a circle up to
 * two cells wide, else the widget's rounded square), so the frame around it adds none.
 */
@Composable
fun WeatherWidget(
    modifier: Modifier,
    spanW: Int,
    spanH: Int,
    shape: WidgetShape = WidgetShape.Auto,
    face: WidgetFace = WidgetFace.WeatherNow,
    onCycleFace: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val service = remember(context) { WeatherService.get(context) }
    val snapshot by service.snapshot.collectAsStateWithLifecycle(initialValue = null)
    val requestAccess = rememberAccessRequester()
    val scope = rememberCoroutineScope()
    var resumed by remember { mutableStateOf(false) }
    var choosingCity by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(service) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    LaunchedEffect(resumed) {
        if (resumed) service.keepFresh()
    }
    val now by produceState(Instant.now(), resumed) {
        if (!resumed) return@produceState
        while (true) {
            value = Instant.now()
            delay(CLOCK_TICK_MS)
        }
    }
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val zone = ZoneId.systemDefault()
    val current = snapshot
    val state = remember(current, now, zone) {
        current?.let { shown -> weatherWidgetState(shown.inputs, now, zone) } ?: WeatherWidgetState.Loading
    }
    val unit = current?.units?.resolve(locale) ?: temperatureUnitFor(locale)
    val format = remember(locale, zone, context) { WeatherFormat(locale, zone, DateFormat.is24HourFormat(context)) }

    WeatherWidgetContent(
        state = state,
        unit = unit,
        spanW = spanW,
        spanH = spanH,
        format = format,
        actions = WeatherActions(
            onOpen = { cell -> openForecast(context, cell) },
            onAllow = { requestAccess(RequiredAccess.Location) },
            onSetCity = { choosingCity = true },
            onRetry = { scope.launch { service.refresh(force = true) } },
        ),
        face = face,
        shape = shape,
        onCycleFace = onCycleFace,
        modifier = modifier,
    )
    if (choosingCity) {
        val searchReady by service.weatherSearchReady.collectAsStateWithLifecycle(initialValue = false)
        WeatherCityDialog(
            searchReady = searchReady,
            search = { query -> service.places.search(query, locale.language) },
            onUse = { place ->
                choosingCity = false
                scope.launch { service.useCity(place) }
            },
            onDismiss = { choosingCity = false },
        )
    }
}

/** What the widget's buttons and tap do. */
internal class WeatherActions(
    val onOpen: (WeatherCell) -> Unit = {},
    val onAllow: () -> Unit = {},
    val onSetCity: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/** How times and days are written: the user's language, zone and 12- or 24-hour clock. */
internal class WeatherFormat(val locale: Locale, val zone: ZoneId, is24Hour: Boolean) {
    private val hourFormat = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h a", locale)
    private val dayFormat = DateTimeFormatter.ofPattern("EEE", locale)

    fun hour(time: Instant): String = hourFormat.format(time.atZone(zone))

    fun day(date: LocalDate): String = dayFormat.format(date)
}

/** The widget as drawn for [state]; no data of its own, so previews and screenshots draw it directly. */
@Composable
internal fun WeatherWidgetContent(
    state: WeatherWidgetState,
    unit: TemperatureUnit,
    spanW: Int,
    spanH: Int,
    format: WeatherFormat,
    actions: WeatherActions,
    face: WidgetFace = WidgetFace.WeatherNow,
    shape: WidgetShape = WidgetShape.Auto,
    onCycleFace: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val layout = weatherLayoutFor(spanW, spanH)
    val resolvedShape = BuiltinWidgetShapes.resolved(BuiltinWidgetKind.Weather, shape, spanW, spanH)
    val shownFace = BuiltinWidgetFaces.effective(BuiltinWidgetKind.Weather, face) ?: WidgetFace.WeatherNow
    val ready = state as? WeatherWidgetState.Ready
    val spoken = ready?.let { spokenWeather(it, unit) }
    val openLabel = stringResource(R.string.weather_open)
    val nextFaceLabel = stringResource(R.string.builtin_widget_next_face)
    val plateSemantics = if (ready != null && spoken != null) {
        Modifier
            .clickable(onClickLabel = openLabel, role = Role.Button) { actions.onOpen(ready.cell) }
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick(label = openLabel) {
                    actions.onOpen(ready.cell)
                    true
                }
            }
            .cycleFaceOnSwipeUp(enabled = onCycleFace != null) { onCycleFace?.invoke() }
    } else {
        Modifier
    }
    Plate(layout, resolvedShape, modifier, plateSemantics) { plateSize ->
        when {
            ready == null -> MessageContent(state, layout, plateSize, actions)
            else -> WidgetFaceMorph(face = shownFace, modifier = Modifier.fillMaxSize()) { shown ->
                if (shown == WidgetFace.WeatherHours && ready.report.hours.isNotEmpty()) {
                    HoursContent(ready, unit, format, spanW)
                } else {
                    NowContent(ready, unit, format, layout, spanW, plateSize)
                }
            }
        }
    }
}

@Composable
private fun NowContent(
    ready: WeatherWidgetState.Ready,
    unit: TemperatureUnit,
    format: WeatherFormat,
    layout: WeatherLayout,
    spanW: Int,
    plateSize: Dp,
) {
    when (layout) {
        WeatherLayout.Blob -> BlobContent(ready, unit, plateSize)
        WeatherLayout.Strip -> StripContent(ready, unit)
        WeatherLayout.Hours, WeatherLayout.Days -> FullContent(ready, unit, format, spanW, daysWanted = layout == WeatherLayout.Days)
    }
}

/**
 * The gesture that reaches a widget's other face where a tap already belongs to the app: a short
 * upward swipe on the plate, consumed once it crosses [SwipeCycleThreshold] so a tap still opens.
 */
private val SwipeCycleThreshold = 28.dp

@Composable
private fun Modifier.cycleFaceOnSwipeUp(enabled: Boolean, onCycle: () -> Unit): Modifier {
    if (!enabled) return this
    val currentOnCycle by rememberUpdatedState(onCycle)
    return pointerInput(Unit) {
        val threshold = SwipeCycleThreshold.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var totalDy = 0f
            var fired = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                totalDy += change.position.y - change.previousPosition.y
                if (!fired && totalDy < -threshold) {
                    fired = true
                    change.consume()
                    currentOnCycle()
                } else if (fired) {
                    change.consume()
                }
            }
        }
    }
}

/** The plate in the chosen [shape], in the app theme or glass. */
@Composable
private fun Plate(
    layout: WeatherLayout,
    shape: WidgetShape,
    modifier: Modifier,
    plateModifier: Modifier,
    content: @Composable (plateSize: Dp) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val shortSide = min(maxWidth, maxHeight)
        val isCircle = shape == WidgetShape.Circle
        val centered = isCircle || layout == WeatherLayout.Blob
        WallpaperPlate(
            shape = shape.plateShape(),
            modifier = if (isCircle) Modifier.size(shortSide) else Modifier.fillMaxSize(),
            plain = Modifier.background(LauncherTheme.colors.tile),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(plateModifier)
                    .padding(if (isCircle) 0.dp else PlatePadding),
                contentAlignment = if (centered) Alignment.Center else Alignment.TopStart,
            ) {
                WidgetShapeContent(shape) { content(shortSide) }
            }
        }
    }
}

/** The next hours on their own face: a row on one-row and wide widgets, a short list in a narrow one. */
@Composable
private fun HoursContent(
    ready: WeatherWidgetState.Ready,
    unit: TemperatureUnit,
    format: WeatherFormat,
    spanW: Int,
) {
    val colors = LauncherTheme.colors
    val hours = ready.report.hours
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val width = maxWidth
        val height = maxHeight
        when {
            width < NarrowWidth -> Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                val rows = (height / HourRowHeight).toInt().coerceIn(2, 5)
                hours.take(rows).forEach { hour -> HourRow(hour, unit, format) }
            }
            height < CompactHeight -> Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                hours.take(hourCountFor(spanW)).forEach { hour ->
                    HourColumn(hour, unit, format, glyphHeight = 24.dp, compact = true)
                }
            }
            else -> Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.builtin_weather_next_hours).uppercase(format.locale),
                    style = dotLabelStyle(),
                    color = colors.text2,
                    maxLines = 1,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    hours.take(hourCountFor(spanW)).forEach { hour ->
                        HourColumn(hour, unit, format, glyphHeight = 40.dp, compact = false)
                    }
                }
            }
        }
    }
}

private val HourRowHeight = 34.dp

@Composable
private fun HourColumn(hour: HourForecast, unit: TemperatureUnit, format: WeatherFormat, glyphHeight: Dp, compact: Boolean) {
    val colors = LauncherTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(SmallGap)) {
        Text(
            text = format.hour(hour.time),
            style = if (compact) LauncherTheme.typography.caption else LauncherTheme.typography.section,
            color = colors.text3,
            maxLines = 1,
        )
        DotMatrix(art = WeatherDots.glyph(hour.symbol.glyph), lit = colors.text2, modifier = Modifier.height(glyphHeight))
        Text(
            text = temperatureText(displayDegrees(hour.temperatureC, unit)),
            style = if (compact) LauncherTheme.typography.data else LauncherTheme.typography.subtitle,
            color = colors.text,
            maxLines = 1,
        )
    }
}

@Composable
private fun HourRow(hour: HourForecast, unit: TemperatureUnit, format: WeatherFormat) {
    val colors = LauncherTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = format.hour(hour.time),
            style = LauncherTheme.typography.section,
            color = colors.text3,
            maxLines = 1,
        )
        DotMatrix(art = WeatherDots.glyph(hour.symbol.glyph), lit = colors.text2, modifier = Modifier.height(24.dp))
        Text(
            text = temperatureText(displayDegrees(hour.temperatureC, unit)),
            style = LauncherTheme.typography.subtitle,
            color = colors.text,
            maxLines = 1,
        )
    }
}

/** The blob: the glyph, the temperature in dot digits, then the condition, all inside the circle. */
@Composable
private fun BlobContent(ready: WeatherWidgetState.Ready, unit: TemperatureUnit, diameter: Dp) {
    val colors = LauncherTheme.colors
    val now = ready.report.now
    val roomy = diameter >= BlobWordMinDiameter
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        val gap = side * BlobGapShare
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            DotMatrix(
                art = WeatherDots.glyph(now.symbol.glyph),
                lit = colors.text,
                modifier = Modifier.width(side * BlobGlyphShare),
            )
            Spacer(Modifier.height(gap))
            DotMatrix(
                art = WeatherDots.text(temperatureText(displayDegrees(now.temperatureC, unit))),
                lit = colors.text,
                modifier = Modifier.height(side * BlobGlyphShare * 7f / 15f),
            )
            if (roomy) {
                Spacer(Modifier.height(gap))
                Text(
                    text = conditionWord(now.symbol.condition),
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                AgeLine(ready.age)
            }
        }
    }
}

/** One row: glyph, temperature, condition and today's range. */
@Composable
private fun StripContent(ready: WeatherWidgetState.Ready, unit: TemperatureUnit) {
    val colors = LauncherTheme.colors
    val report = ready.report
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StripGap),
        modifier = Modifier.fillMaxSize(),
    ) {
        DotMatrix(art = WeatherDots.glyph(report.now.symbol.glyph), lit = colors.text, modifier = Modifier.height(StripGlyphHeight))
        DotMatrix(
            art = WeatherDots.text(temperatureText(displayDegrees(report.now.temperatureC, unit))),
            lit = colors.text,
            modifier = Modifier.height(StripDigitHeight),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = conditionWord(report.now.symbol.condition),
                style = LauncherTheme.typography.title,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = highLow(report.todayHighC, report.todayLowC, unit),
                style = LauncherTheme.typography.accessory,
                color = colors.text2,
                maxLines = 1,
            )
        }
    }
}

/**
 * The glyph and temperature beside the condition, range and place, then the next hours, then the
 * days. Sized from the plate by [weatherFullSizes], so the parts grow into a tall cell.
 */
@Composable
private fun FullContent(
    ready: WeatherWidgetState.Ready,
    unit: TemperatureUnit,
    format: WeatherFormat,
    spanW: Int,
    daysWanted: Boolean,
) {
    val colors = LauncherTheme.colors
    val report = ready.report
    val temperature = WeatherDots.text(temperatureText(displayDegrees(report.now.temperatureC, unit)))
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sizes = weatherFullSizes(maxWidth.value, maxHeight.value, temperature.columns, daysWanted)
        val glyphHeight = sizes.headerGlyph.dp
        val showDays = sizes.showDays && report.days.isNotEmpty()
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                DotMatrix(art = WeatherDots.glyph(report.now.symbol.glyph), lit = colors.text, modifier = Modifier.height(glyphHeight))
                Spacer(Modifier.width(HeaderGap))
                DotMatrix(art = temperature, lit = colors.text, modifier = Modifier.height(glyphHeight * DigitToGlyph))
                Spacer(Modifier.width(HeaderGap))
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = conditionWord(report.now.symbol.condition),
                        style = LauncherTheme.typography.titleStrong,
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                    )
                    Text(
                        text = highLow(report.todayHighC, report.todayLowC, unit),
                        style = LauncherTheme.typography.accessory,
                        color = colors.text2,
                        maxLines = 1,
                    )
                    val place = ready.placeName
                    if (place != null) {
                        Text(
                            text = place.uppercase(format.locale),
                            style = LauncherTheme.typography.section,
                            color = colors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                    AgeLine(ready.age, alignEnd = true)
                }
            }
            HoursRow(report.hours.take(hourCountFor(spanW)), unit, format, sizes.hourGlyph.dp)
            if (showDays) DaysList(report.days, unit, format)
        }
    }
}

@Composable
private fun HoursRow(hours: List<HourForecast>, unit: TemperatureUnit, format: WeatherFormat, glyphHeight: Dp) {
    val colors = LauncherTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        hours.forEach { hour ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(SmallGap)) {
                Text(
                    text = format.hour(hour.time),
                    style = LauncherTheme.typography.section,
                    color = colors.text3,
                    maxLines = 1,
                )
                DotMatrix(art = WeatherDots.glyph(hour.symbol.glyph), lit = colors.text2, modifier = Modifier.height(glyphHeight))
                Text(
                    text = temperatureText(displayDegrees(hour.temperatureC, unit)),
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DaysList(days: List<DayForecast>, unit: TemperatureUnit, format: WeatherFormat) {
    val colors = LauncherTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(DayRowGap)) {
        days.forEach { day ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(DayRowHeight)) {
                Text(
                    text = format.day(day.date),
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text,
                    maxLines = 1,
                    modifier = Modifier.width(DayNameWidth),
                )
                DotMatrix(art = WeatherDots.glyph(day.symbol.glyph), lit = colors.text2, modifier = Modifier.height(DayGlyphHeight))
                Spacer(Modifier.width(HeaderGap))
                Text(
                    text = conditionWord(day.symbol.condition),
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(
                        R.string.weather_day_range,
                        temperatureText(displayDegrees(day.highC, unit)),
                        temperatureText(displayDegrees(day.lowC, unit)),
                    ),
                    style = LauncherTheme.typography.accessory,
                    color = colors.text,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Every state but Ready: a muted cloud, what is missing, and the button that fixes it. */
@Composable
private fun MessageContent(state: WeatherWidgetState, layout: WeatherLayout, plateSize: Dp, actions: WeatherActions) {
    val colors = LauncherTheme.colors
    val message = messageFor(state)
    val blob = layout == WeatherLayout.Blob
    val content: @Composable ColumnScope.() -> Unit = {
        if (layout != WeatherLayout.Strip) {
            DotMatrix(
                art = WeatherDots.glyph(WeatherGlyph.Cloud),
                lit = colors.text3.copy(alpha = MutedGlyphAlpha),
                modifier = if (blob) Modifier.width(plateSize * BlobMessageGlyphShare) else Modifier.height(HeaderGlyphHeight),
            )
        }
        Text(
            text = stringResource(message.text),
            style = LauncherTheme.typography.subtitle,
            color = colors.text2,
            textAlign = if (blob) TextAlign.Center else TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        message.detail?.let { detail ->
            if (!blob) {
                Text(text = stringResource(detail), style = LauncherTheme.typography.smallLabel, color = colors.text3, maxLines = 2)
            }
        }
        MessageButtons(state, actions, compactLabels = blob)
    }
    if (blob) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SmallGap, Alignment.CenterVertically),
            modifier = Modifier.size(plateSize * BlobInnerShare),
            content = content,
        )
    } else {
        Column(
            verticalArrangement = Arrangement.spacedBy(SmallGap, Alignment.CenterVertically),
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

@Composable
private fun MessageButtons(state: WeatherWidgetState, actions: WeatherActions, compactLabels: Boolean) {
    when (state) {
        WeatherWidgetState.NeedsPermission -> Row(horizontalArrangement = Arrangement.spacedBy(SmallGap)) {
            V2ActionButton(label = stringResource(R.string.weather_allow), onClick = actions.onAllow, compact = true)
            if (!compactLabels) {
                V2ActionButton(
                    label = stringResource(R.string.weather_set_city),
                    onClick = actions.onSetCity,
                    compact = true,
                    style = V2ActionStyle.Secondary,
                )
            }
        }
        WeatherWidgetState.NeedsCity ->
            V2ActionButton(label = stringResource(R.string.weather_set_city), onClick = actions.onSetCity, compact = true)
        WeatherWidgetState.NoLocation -> Row(horizontalArrangement = Arrangement.spacedBy(SmallGap)) {
            V2ActionButton(label = stringResource(R.string.weather_retry), onClick = actions.onRetry, compact = true)
            if (!compactLabels) {
                V2ActionButton(
                    label = stringResource(R.string.weather_set_city),
                    onClick = actions.onSetCity,
                    compact = true,
                    style = V2ActionStyle.Secondary,
                )
            }
        }
        WeatherWidgetState.Failed ->
            V2ActionButton(label = stringResource(R.string.weather_retry), onClick = actions.onRetry, compact = true)
        else -> Unit
    }
}

private class WeatherMessage(val text: Int, val detail: Int? = null)

private fun messageFor(state: WeatherWidgetState): WeatherMessage = when (state) {
    WeatherWidgetState.Off -> WeatherMessage(R.string.weather_off, R.string.weather_off_detail)
    WeatherWidgetState.NeedsPermission -> WeatherMessage(R.string.weather_needs_location)
    WeatherWidgetState.NeedsCity -> WeatherMessage(R.string.weather_needs_city)
    WeatherWidgetState.Locating -> WeatherMessage(R.string.weather_locating)
    WeatherWidgetState.NoLocation -> WeatherMessage(R.string.weather_no_location)
    WeatherWidgetState.Failed -> WeatherMessage(R.string.weather_failed)
    WeatherWidgetState.Loading, is WeatherWidgetState.Ready -> WeatherMessage(R.string.weather_loading)
}

/** "3 h ago" under the condition while the forecast is old; nothing while it is current. */
@Composable
private fun AgeLine(age: Duration?, alignEnd: Boolean = false) {
    if (age == null) return
    val text = when {
        age < Duration.ofHours(1) -> stringResource(R.string.weather_age_minutes, age.toMinutes())
        age < Duration.ofDays(1) -> stringResource(R.string.weather_age_hours, age.toHours())
        else -> stringResource(R.string.weather_age_days, age.toDays())
    }
    Text(
        text = text.uppercase(),
        style = LauncherTheme.typography.section,
        color = LauncherTheme.colors.text3,
        maxLines = 1,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Center,
    )
}

/**
 * [art] as round dots: lit in [lit], and unlit in [unlit] where given. It keeps the art's aspect,
 * so give it a width or a height.
 */
@Composable
private fun DotMatrix(art: DotArt, lit: Color, modifier: Modifier = Modifier, unlit: Color? = null) {
    Spacer(
        modifier = modifier
            .aspectRatio(art.columns.toFloat() / art.rows)
            .drawBehind {
                val pitch = minOf(size.width / art.columns, size.height / art.rows)
                val radius = pitch * WeatherDotFill / 2f
                val left = (size.width - pitch * art.columns) / 2f
                val top = (size.height - pitch * art.rows) / 2f
                for (row in 0 until art.rows) {
                    for (column in 0 until art.columns) {
                        val color = if (art.isLit(column, row)) lit else unlit ?: continue
                        drawCircle(color, radius, Offset(left + (column + 0.5f) * pitch, top + (row + 0.5f) * pitch))
                    }
                }
            },
    )
}

@Composable
private fun conditionWord(condition: WeatherCondition): String = stringResource(
    when (condition) {
        WeatherCondition.Clear -> R.string.weather_condition_clear
        WeatherCondition.Fair -> R.string.weather_condition_fair
        WeatherCondition.PartlyCloudy -> R.string.weather_condition_partly_cloudy
        WeatherCondition.Cloudy -> R.string.weather_condition_cloudy
        WeatherCondition.Fog -> R.string.weather_condition_fog
        WeatherCondition.LightRain -> R.string.weather_condition_light_rain
        WeatherCondition.Rain -> R.string.weather_condition_rain
        WeatherCondition.HeavyRain -> R.string.weather_condition_heavy_rain
        WeatherCondition.Sleet -> R.string.weather_condition_sleet
        WeatherCondition.LightSnow -> R.string.weather_condition_light_snow
        WeatherCondition.Snow -> R.string.weather_condition_snow
        WeatherCondition.HeavySnow -> R.string.weather_condition_heavy_snow
        WeatherCondition.Thunder -> R.string.weather_condition_thunder
    },
)

@Composable
private fun highLow(highC: Double, lowC: Double, unit: TemperatureUnit): String = stringResource(
    R.string.weather_high_low,
    temperatureText(displayDegrees(highC, unit)),
    temperatureText(displayDegrees(lowC, unit)),
)

@Composable
private fun spokenWeather(ready: WeatherWidgetState.Ready, unit: TemperatureUnit): String {
    val report = ready.report
    val range = stringResource(
        R.string.weather_high_low_spoken,
        temperatureText(displayDegrees(report.todayHighC, unit)),
        temperatureText(displayDegrees(report.todayLowC, unit)),
    )
    val now = "${conditionWord(report.now.symbol.condition)}, ${temperatureText(displayDegrees(report.now.temperatureC, unit))}"
    return listOfNotNull(ready.placeName, now, range).joinToString(", ")
}

private const val CLOCK_TICK_MS = 60_000L

/**
 * The share of a cell a dot fills: fuller than the clock's, so a weather glyph reads as one solid
 * dotted shape, like a display panel's big pictograms, while neighbouring dots still never touch.
 */
private const val WeatherDotFill = 0.86f

private val PlatePadding = 16.dp
private val SmallGap = 4.dp
private val HeaderGap = 12.dp
private val HeaderGlyphHeight = 44.dp

/** The temperature's 7 dot rows against the glyph's 11, so both share one dot pitch. */
private const val DigitToGlyph = 7f / 11f
private const val MutedGlyphAlpha = 0.6f
private val DayRowGap = 6.dp
private val DayRowHeight = 28.dp
private val DayGlyphHeight = 20.dp
private val DayNameWidth = 44.dp
private val StripGap = 12.dp
private val StripGlyphHeight = 40.dp
private val StripDigitHeight = StripGlyphHeight * DigitToGlyph

/** Below this the blob drops its condition word and shows the glyph and temperature only. */
private val BlobWordMinDiameter = 120.dp

/** The blob sizes its content from the safe square its plate gives it. */
private const val BlobGlyphShare = 0.5f

private const val BlobGapShare = 0.04f
private const val BlobMessageGlyphShare = 0.26f

/** The part of a message the circle content may use, with a margin. */
private const val BlobInnerShare = 0.72f
