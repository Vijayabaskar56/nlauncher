package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.settings.Hsv
import com.vijayabaskar.nlauncher.settings.MAX_HUE_DEGREES
import com.vijayabaskar.nlauncher.settings.formatHexColor
import com.vijayabaskar.nlauncher.settings.hsvToArgb
import com.vijayabaskar.nlauncher.settings.parseHexColor
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.rememberV2StateFraction
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlin.math.roundToInt

private const val PERCENT = 100
private const val ACCESSIBILITY_STEP = 0.05f
private const val HEX_PREFIX = "#"
private const val HEX_DIGITS = 6
private const val HEX_RADIX = 16
private const val HEX_FIELD_MAX_LENGTH = HEX_PREFIX.length + HEX_DIGITS

/** Wider than tall: the square takes every drag, so the page needs room beside it to be scrolled by. */
private const val SQUARE_ASPECT_RATIO = 1.4f

/** WCAG adds this to both luminances of a contrast ratio. */
private const val CONTRAST_FLARE = 0.05f

/** Whichever of the theme's two inks reads better on [fill], which can be any colour. */
@Composable
private fun inkOn(fill: Color): Color {
    val colors = LauncherTheme.colors
    fun contrast(ink: Color): Float {
        val lighter = maxOf(ink.luminance(), fill.luminance())
        val darker = minOf(ink.luminance(), fill.luminance())
        return (lighter + CONTRAST_FLARE) / (darker + CONTRAST_FLARE)
    }
    return if (contrast(colors.text) >= contrast(colors.bg)) colors.text else colors.bg
}

/** The colour the page opened with beside the one being picked. Tapping the first goes back to it. */
@Composable
internal fun BeforeAndNowSwatch(before: Int, now: Int, onGoBack: () -> Unit, modifier: Modifier = Modifier) {
    val goBack = stringResource(R.string.settings_color_go_back, formatHexColor(before))
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap)) {
        LabelledSwatch(
            label = stringResource(R.string.settings_color_before),
            fill = Color(before),
            // A press shrinks it: a fill would hide the colour it is there to show.
            modifier = Modifier
                .weight(1f)
                .v2PressScale()
                .settingsNamedClickable(goBack, onClick = onGoBack)
                .clickable(interactionSource = null, indication = V2FocusRing(LauncherTheme.shapes.row), onClick = onGoBack),
        )
        LabelledSwatch(
            label = stringResource(R.string.settings_color_now),
            fill = Color(now),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LabelledSwatch(label: String, fill: Color, modifier: Modifier) {
    val shape = LauncherTheme.shapes.row
    Box(
        modifier = modifier
            .height(V2Spacing.touchTarget)
            .clip(shape)
            .background(fill)
            .border(V2Spacing.hairline, LauncherTheme.colors.line, shape)
            .padding(horizontal = V2Spacing.pageRowPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text = label, style = LauncherTheme.typography.subtitle, color = inkOn(fill), maxLines = 1)
    }
}

/**
 * The square where x is saturation and y is brightness, at the current hue. A drag reports each
 * move through [onChange] for the live preview and calls [onChangeFinished] once on release.
 */
@Composable
internal fun SaturationValueSquare(
    hsv: Hsv,
    onChange: (Hsv) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestHsv by rememberUpdatedState(hsv)
    val latestOnChange by rememberUpdatedState(onChange)
    val latestOnChangeFinished by rememberUpdatedState(onChangeFinished)
    val hueColor = Color(hsvToArgb(Hsv(hsv.hue, 1f, 1f)))
    val label = stringResource(R.string.settings_color_square)
    val state = stringResource(
        R.string.settings_color_square_state,
        (hsv.saturation * PERCENT).roundToInt(),
        (hsv.value * PERCENT).roundToInt(),
    )
    // Dragging a point is not possible with a screen reader, so it gets steps in each direction instead.
    val actions = listOf(
        stringResource(R.string.settings_color_more_saturation) to Hsv(hsv.hue, hsv.saturation + ACCESSIBILITY_STEP, hsv.value),
        stringResource(R.string.settings_color_less_saturation) to Hsv(hsv.hue, hsv.saturation - ACCESSIBILITY_STEP, hsv.value),
        stringResource(R.string.settings_color_brighter) to Hsv(hsv.hue, hsv.saturation, hsv.value + ACCESSIBILITY_STEP),
        stringResource(R.string.settings_color_darker) to Hsv(hsv.hue, hsv.saturation, hsv.value - ACCESSIBILITY_STEP),
    ).map { (actionLabel, target) ->
        CustomAccessibilityAction(actionLabel) {
            latestOnChange(target.clamped())
            latestOnChangeFinished()
            true
        }
    }
    val thumbColor = LauncherTheme.colors.text
    val thumbOutline = LauncherTheme.colors.bg
    var touching by remember { mutableStateOf(false) }
    val ring = rememberV2StateFraction(touching)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(SQUARE_ASPECT_RATIO)
            .clip(LauncherTheme.shapes.group)
            .semantics {
                contentDescription = label
                stateDescription = state
                customActions = actions
            }
            .pointerInput(Unit) {
                fun hsvAt(position: Offset) = Hsv(
                    hue = latestHsv.hue,
                    saturation = (position.x / size.width).coerceIn(0f, 1f),
                    value = 1f - (position.y / size.height).coerceIn(0f, 1f),
                )
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    touching = true
                    latestOnChange(hsvAt(down.position))
                    drag(down.id) { change ->
                        change.consume()
                        latestOnChange(hsvAt(change.position))
                    }
                    touching = false
                    latestOnChangeFinished()
                }
            },
    ) {
        // Functional HSV gradient endpoints, not palette colours.
        drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))

        val center = Offset(hsv.saturation * size.width, (1f - hsv.value) * size.height)
        val lift = ring.value * V2Spacing.colorHueTrackHeight.toPx() / 2f
        val radius = V2Spacing.colorSquareThumb.toPx() / 2 + lift
        drawCircle(
            color = thumbOutline,
            radius = radius + V2Spacing.colorThumbStroke.toPx(),
            center = center,
            style = Stroke(V2Spacing.colorThumbStroke.toPx()),
        )
        drawCircle(
            color = thumbColor,
            radius = radius,
            center = center,
            style = Stroke(V2Spacing.colorThumbStroke.toPx()),
        )
    }
}

private fun Hsv.clamped() = Hsv(hue, saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))

/**
 * A hue slider over a rainbow track. Drawn by hand because Material's slider track is a fixed
 * two-colour bar. Same reporting rule as [SaturationValueSquare].
 */
@Composable
internal fun HueSlider(
    hue: Float,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onChange)
    val latestOnChangeFinished by rememberUpdatedState(onChangeFinished)
    val label = stringResource(R.string.settings_color_hue)
    val state = stringResource(R.string.settings_color_hue_state, hue.roundToInt())
    val rainbow = List(V2Spacing.colorHueStops) { index ->
        Color(hsvToArgb(Hsv(MAX_HUE_DEGREES * index / (V2Spacing.colorHueStops - 1), 1f, 1f)))
    }
    val thumbFill = Color(hsvToArgb(Hsv(hue, 1f, 1f)))
    val thumbBorder = LauncherTheme.colors.text
    val hueRange = 0f..MAX_HUE_DEGREES
    var touching by remember { mutableStateOf(false) }
    val ring = rememberV2StateFraction(touching)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(V2Spacing.touchTarget)
            .semantics {
                contentDescription = label
                stateDescription = state
                progressBarRangeInfo = ProgressBarRangeInfo(current = hue, range = hueRange)
                setProgress { target ->
                    latestOnChange(target.coerceIn(hueRange))
                    latestOnChangeFinished()
                    true
                }
            }
            .pointerInput(Unit) {
                val inset = V2Spacing.colorHueThumb.toPx() / 2
                fun hueAt(position: Offset): Float {
                    val fraction = (position.x - inset) / (size.width - 2 * inset)
                    return fraction.coerceIn(0f, 1f) * MAX_HUE_DEGREES
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    touching = true
                    latestOnChange(hueAt(down.position))
                    drag(down.id) { change ->
                        change.consume()
                        latestOnChange(hueAt(change.position))
                    }
                    touching = false
                    latestOnChangeFinished()
                }
            },
    ) {
        val thumbRadius = V2Spacing.colorHueThumb.toPx() / 2 + ring.value * V2Spacing.hueThumbLift.toPx() / 2
        val trackHeight = V2Spacing.colorHueTrackHeight.toPx()
        val trackWidth = size.width - 2 * thumbRadius
        drawRoundRect(
            brush = Brush.horizontalGradient(rainbow, startX = thumbRadius, endX = thumbRadius + trackWidth),
            topLeft = Offset(thumbRadius, (size.height - trackHeight) / 2),
            size = Size(trackWidth, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2),
        )
        val center = Offset(thumbRadius + trackWidth * hue / MAX_HUE_DEGREES, size.height / 2)
        drawCircle(color = thumbFill, radius = thumbRadius, center = center)
        drawCircle(color = thumbBorder, radius = thumbRadius, center = center, style = Stroke(V2Spacing.colorThumbStroke.toPx()))
    }
}

/**
 * A field for `#RRGGBB`. The caller owns the text, so a drag elsewhere can rewrite it while the
 * field is not being typed in.
 */
@Composable
internal fun HexColorField(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    // Half-typed text is not an error yet; only flag text that is long enough or has a wrong character.
    val digits = text.removePrefix(HEX_PREFIX)
    val showError = parseHexColor(text) == null &&
        (digits.length >= HEX_DIGITS || digits.any { char -> char.digitToIntOrNull(HEX_RADIX) == null })
    V2TextField(
        value = text,
        onValueChange = { newText -> onTextChange(newText.take(HEX_FIELD_MAX_LENGTH)) },
        label = stringResource(R.string.settings_color_hex),
        modifier = modifier.fillMaxWidth(),
        placeholder = stringResource(R.string.settings_color_hex_hint),
        supportingText = if (showError) stringResource(R.string.settings_color_hex_invalid) else null,
        isError = showError,
        singleLine = true,
        textStyle = LauncherTheme.typography.title,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
    )
}

/** The hex field comes first so it sits high on the page, clear of the keyboard it opens. */
@Composable
internal fun ColorPickerControls(
    hsv: Hsv,
    hexText: String,
    onHsvChange: (Hsv) -> Unit,
    onHexTextChange: (String) -> Unit,
    onGestureFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(V2Spacing.pageGroupGap)) {
        HexColorField(text = hexText, onTextChange = onHexTextChange)
        SaturationValueSquare(hsv = hsv, onChange = onHsvChange, onChangeFinished = onGestureFinished)
        HueSlider(
            hue = hsv.hue,
            onChange = { hue -> onHsvChange(hsv.copy(hue = hue)) },
            onChangeFinished = onGestureFinished,
        )
    }
}
