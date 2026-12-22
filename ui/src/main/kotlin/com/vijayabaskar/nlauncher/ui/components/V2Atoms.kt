package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Surface
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The 3 x 3 dot mark: plus-shaped lit dots with a red centre. [onInverse] swaps the lit and off
 * dots to the inverse-surface pair for a white/black pill.
 */
@Composable
fun V2AiMark(
    modifier: Modifier = Modifier,
    size: Dp = V2Spacing.markSize,
    onInverse: Boolean = false,
    /** The centre dot; Home, which carries no red, passes a grey. */
    centre: Color = LauncherTheme.colors.accent,
) {
    val colors = LauncherTheme.colors
    val lit = if (onInverse) colors.onInverse else colors.text
    val off = if (onInverse) colors.onInverseDot else colors.dotOff
    val accent = centre
    Canvas(modifier.size(size).clearAndSetSemantics {}) {
        val cell = this.size.minDimension / 3f
        val radius = cell * 0.35f
        val mask = intArrayOf(0, 1, 0, 1, 2, 1, 0, 1, 0)
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val dotColor = when (mask[row * 3 + col]) {
                    2 -> accent
                    1 -> lit
                    else -> off
                }
                drawCircle(
                    color = dotColor,
                    radius = radius,
                    center = Offset((col + 0.5f) * cell, (row + 0.5f) * cell),
                )
            }
        }
    }
}

/**
 * A page's title in dots: drawn in capitals, read in its own case as a heading. [compact] is every
 * page but the main Settings one.
 *
 * [scan] lights it from left to right once, as its page arrives. Pass true only for a page opened
 * going forward, never on Back. It is read when the title first appears: a later change neither
 * starts a scan nor cuts one short, and a title restored with its page does not scan again.
 */
@Composable
fun V2PageTitle(
    title: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    color: Color = LauncherTheme.colors.text,
    scan: Boolean = false,
    maxLines: Int = 1,
) {
    val typography = LauncherTheme.typography
    val style = if (compact) typography.pageTitleCompact else typography.pageTitle
    val spokenModifier = modifier.clearAndSetSemantics {
        heading()
        text = AnnotatedString(title)
    }
    if (remember { scan }) {
        V2ScanningTitle(title.uppercase(), style, color, maxLines, spokenModifier)
        return
    }
    Text(
        text = title.uppercase(),
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = spokenModifier,
    )
}

/** Whether a section label row sits on a launcher backdrop or on a page ground. */
enum class V2SectionTone { Launcher, Page }

/**
 * The label over a group, the same on every surface: sans in sentence case at the start, optional
 * mono meta in capitals at the end, on one baseline. The meta (a count, say) is never cut. [metaDetail] follows it after a dot only while the whole row fits,
 * and the title gives way last. Screen readers always hear the meta and its detail in full.
 */
@Composable
fun V2SectionLabelRow(
    title: String,
    modifier: Modifier = Modifier,
    meta: String? = null,
    metaDetail: String? = null,
    drawnTitle: String = title,
    tone: V2SectionTone = V2SectionTone.Launcher,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val isPage = tone == V2SectionTone.Page
    val color = colors.text2
    val height = if (isPage) V2Spacing.sectionRowHeightPage else V2Spacing.sectionRowHeight
    val padding = if (isPage) V2Spacing.pageRowPadding else V2Spacing.sectionPadding
    val spokenMeta = listOfNotNull(meta, metaDetail).joinToString(SectionMetaSeparator)
    Layout(
        modifier = modifier
            .heightIn(min = height)
            .padding(horizontal = padding, vertical = V2Spacing.sectionVerticalPadding),
        content = {
            Text(
                text = drawnTitle,
                style = typography.subtitle,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics {
                    heading()
                    text = AnnotatedString(title)
                },
            )
            if (meta != null) {
                Text(
                    text = meta.uppercase(),
                    style = typography.section,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag(SectionMetaTag)
                        .clearAndSetSemantics { text = AnnotatedString(spokenMeta) },
                )
                if (metaDetail != null) {
                    Text(
                        text = (SectionMetaSeparator + metaDetail).uppercase(),
                        style = typography.section,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag(SectionMetaDetailTag)
                            .clearAndSetSemantics {},
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val unbounded = Constraints()
        val gap = if (meta != null) V2Spacing.sectionLabelGap.roundToPx() else 0
        val metaPlaceable = measurables.getOrNull(1)?.measure(unbounded)
        val detailPlaceable = measurables.getOrNull(2)?.measure(unbounded)
        val metaWidth = metaPlaceable?.width ?: 0
        val titleNaturalWidth = measurables[0].maxIntrinsicWidth(loose.maxHeight)
        val showDetail = detailPlaceable != null &&
            titleNaturalWidth + gap + metaWidth + detailPlaceable.width <= loose.maxWidth
        val endWidth = metaWidth + if (showDetail) detailPlaceable?.width ?: 0 else 0
        val titleMaxWidth = (loose.maxWidth - gap - endWidth).coerceAtLeast(0)
        val titlePlaceable = measurables[0].measure(loose.copy(maxWidth = titleMaxWidth))
        val rowHeight = maxOf(
            titlePlaceable.height,
            metaPlaceable?.height ?: 0,
            constraints.minHeight,
        )
        // Like a Row: as wide as its content unless the caller asks for more, then meta at the end.
        val rowWidth = (titlePlaceable.width + gap + endWidth).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(rowWidth, rowHeight) {
            val titleTop = (rowHeight - titlePlaceable.height) / 2
            val baseline = titleTop + titlePlaceable[FirstBaseline]
            titlePlaceable.placeRelative(0, titleTop)
            var x = rowWidth - endWidth
            if (metaPlaceable != null) {
                metaPlaceable.placeRelative(x, baseline - metaPlaceable[FirstBaseline])
                x += metaPlaceable.width
            }
            if (showDetail && detailPlaceable != null) {
                detailPlaceable.placeRelative(x, baseline - detailPlaceable[FirstBaseline])
            }
        }
    }
}

private const val SectionMetaSeparator = " · "

internal const val SectionMetaTag = "section_meta"

internal const val SectionMetaDetailTag = "section_meta_detail"

/**
 * The page indicator dots: the active page is a 16 x 6 pill, the others 6 x 6 dots. The active
 * pill's width and colour spring in the measure and draw phases, so a page change never
 * recomposes per frame. Screen readers get the current page as one phrase.
 */
@Composable
fun V2PageDots(
    count: Int,
    activeIndex: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    activeColor: Color = LauncherTheme.colors.text,
    inactiveColor: Color = LauncherTheme.colors.dotOff,
) {
    val description = contentDescription ?: stringResource(R.string.v2_page_of, activeIndex + 1, count)
    Row(
        modifier = modifier.semantics {
            this.contentDescription = description
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.pageDotGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until count) {
            V2PageDot(
                active = index == activeIndex,
                inactiveColor = inactiveColor,
                activeColor = activeColor,
                modifier = Modifier.testTag("page_dot_$index"),
            )
        }
    }
}

@Composable
private fun V2PageDot(
    active: Boolean,
    inactiveColor: Color,
    activeColor: Color,
    modifier: Modifier = Modifier,
) {
    val disabled = rememberAnimationsDisabled()
    val progress = remember { Animatable(if (active) 1f else 0f) }
    LaunchedEffect(active, disabled) {
        val target = if (active) 1f else 0f
        if (disabled) {
            progress.snapTo(target)
        } else {
            progress.animateTo(
                targetValue = target,
                animationSpec = tween(V2Motion.indicatorMs, easing = V2Motion.smallStateEasing),
            )
        }
    }
    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val fraction = progress.value
                val width = (V2Spacing.pageDotSize.toPx() +
                    (V2Spacing.pageActiveDotWidth - V2Spacing.pageDotSize).toPx() * fraction).roundToInt()
                val height = V2Spacing.pageDotSize.toPx().roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) { placeable.place(0, 0) }
            }
            .clip(LauncherTheme.shapes.pill)
            .drawBehind { drawRect(color = lerp(inactiveColor, activeColor, progress.value)) },
    )
}

// ---------------------------------------------------------------------------------------------
// Shared by the atoms: a control's rare states, and its disabled look
// ---------------------------------------------------------------------------------------------

/**
 * [rememberV2StateFraction] for a state most controls never change (enabled, or an app circle's
 * selection): it costs one object until the first change, so a grid of circles or an answer card
 * drawn while typing pays for no animation. Same duration, easing and rules.
 */
@Stable
internal class V2RareFraction(private val initial: Boolean) {
    /** Set on the first change; state, so a draw lambda that read [value] before it is told. */
    private val animation = mutableStateOf<Animatable<Float, AnimationVector1D>?>(null)

    /** 0f off, 1f on; read only in draw or layout lambdas. */
    val value: Float get() = animation.value?.value ?: if (initial) 1f else 0f

    /** Whether [value] has crossed half way, for what can only flip (a slot's tint); safe in composition. */
    val isMostlyOn: Boolean get() = if (animation.value == null) initial else pastHalf.value

    private val pastHalf by lazy(LazyThreadSafetyMode.NONE) { derivedStateOf { value >= 0.5f } }

    /** A plain field: only composition asks, and it has just been told the new state. */
    private var hasChanged = false

    @Composable
    fun Follow(on: Boolean) {
        if (on != initial) hasChanged = true
        if (!hasChanged) return
        val animationsDisabled = rememberAnimationsDisabled()
        LaunchedEffect(on, animationsDisabled) {
            val target = if (on) 1f else 0f
            val fraction = animation.value ?: Animatable(if (initial) 1f else 0f).also { animation.value = it }
            if (animationsDisabled) {
                fraction.snapTo(target)
            } else {
                fraction.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
            }
        }
    }
}

@Composable
internal fun rememberV2RareFraction(on: Boolean): V2RareFraction {
    val fraction = remember { V2RareFraction(on) }
    fraction.Follow(on)
    return fraction
}

/** [color] on a control that is [enabled] of the way on: at [V2Spacing.disabledAlpha] when it is off. */
internal fun v2DisabledInk(color: Color, enabled: Float): Color =
    if (enabled >= 1f) {
        color
    } else {
        color.copy(alpha = color.alpha * (V2Spacing.disabledAlpha + (1f - V2Spacing.disabledAlpha) * enabled))
    }

/**
 * [v2PressScale] for a control with an `enabled` parameter. A button that disables itself on its
 * own tap (Save) loses its touch handling while the release is still playing, which would leave it
 * shrunk for good; this lets go of it instead.
 */
@Composable
internal fun Modifier.v2ControlPress(enabled: Boolean, state: V2PressState = rememberV2PressState()): Modifier {
    if (enabled) return v2PressScale(state)
    val animationsDisabled = rememberAnimationsDisabled()
    LaunchedEffect(state, animationsDisabled) { state.release(animationsDisabled) }
    return v2PressLayer(state)
}

/**
 * Dims a disabled control's slot, whose glyph the caller has already coloured. [tint] recolours it
 * too, for a glyph in the ink of a plate that a disabled control does not have. Nothing is added
 * while the control is enabled.
 */
private fun Modifier.v2DisabledSlot(enabled: Boolean, tint: Color? = null): Modifier = when {
    enabled -> this
    tint == null -> graphicsLayer { alpha = V2Spacing.disabledAlpha }
    else -> graphicsLayer {
        alpha = V2Spacing.disabledAlpha
        colorFilter = ColorFilter.tint(tint)
    }
}

/** A single row of dots filled from the left: a level, a battery, or a progress line. */
@Composable
fun V2DotBar(
    filled: Int,
    modifier: Modifier = Modifier,
    count: Int = 20,
    dotSize: Dp = V2Spacing.barDotSize,
    height: Dp = V2Spacing.barHeight,
    accentIndexes: Set<Int> = emptySet(),
    onInverse: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val pill = LauncherTheme.shapes.pill
    val lit = if (onInverse) colors.onInverse else colors.text
    val off = if (onInverse) colors.onInverseDot else colors.dotOff
    val countsLabel = stringResource(R.string.v2_dot_bar_counts, filled, count)
    Row(
        modifier = modifier
            .height(height)
            .padding(horizontal = V2Spacing.dotBarPadding)
            .semantics { contentDescription = countsLabel },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until count) {
            val color = when {
                index in accentIndexes -> colors.accent
                index < filled -> lit
                else -> off
            }
            Box(Modifier.size(dotSize).background(color, pill))
        }
    }
}

/** Columns of dots counted from the bottom; [accentColumn] is the red "now" column. */
@Composable
fun V2DotChart(
    levels: List<Int>,
    modifier: Modifier = Modifier,
    rows: Int = 3,
    dotSize: Dp = V2Spacing.dotChartSize,
    gap: Dp = V2Spacing.dotChartGap,
    accentColumn: Int? = null,
    onInverse: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val pill = LauncherTheme.shapes.pill
    val lit = if (onInverse) colors.onInverse else colors.text
    val off = if (onInverse) colors.onInverseDot else colors.dotOff
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        for (row in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                levels.forEachIndexed { column, level ->
                    val fromBottom = rows - row
                    val on = level >= fromBottom
                    val color = when {
                        column == accentColumn && on -> colors.accent
                        on -> lit
                        else -> off
                    }
                    Box(Modifier.size(dotSize).background(color, pill))
                }
            }
        }
    }
}

/**
 * What a [V2DotSlider] draws: how far it is lit, and how swollen the dots under a dragging finger
 * are. Everything but [isDragging] is read only in a draw lambda, so a drag never recomposes the
 * slider itself.
 */
@Stable
class V2DotSliderState(initialValue: Float) {
    private val shownValue = mutableFloatStateOf(initialValue)
    private val fingerValue = mutableFloatStateOf(initialValue)
    private val dragging = mutableStateOf(false)
    private val heldProgress = Animatable(0f)

    /** Whether a finger has claimed the slider; a tap never does. */
    val isDragging: Boolean get() = dragging.value

    /** How far the dots are lit, 0 to 1; read only in draw lambdas or tests. */
    val shown: Float get() = shownValue.floatValue

    /** How swollen the dots under the finger are, 0 to 1; read only in draw lambdas or tests. */
    val held: Float get() = heldProgress.value

    /** The size of dot [index] of [steps] while the finger is where it last was. */
    fun dotScale(index: Int, steps: Int): Float {
        // The outer halves of the end cells belong to the end dots.
        val finger = (fingerValue.floatValue * steps - 0.5f).coerceIn(0f, (steps - 1).coerceAtLeast(0).toFloat())
        return sliderDotSwell(abs(index - finger), held)
    }

    internal fun follow(fraction: Float) {
        dragging.value = true
        fingerValue.floatValue = fraction
        shownValue.floatValue = fraction
    }

    internal fun letGo() {
        dragging.value = false
    }

    /** Moves the lit dots to a value that did not come from a finger on the slider. */
    internal suspend fun settle(value: Float, animationsDisabled: Boolean) {
        if (animationsDisabled) {
            shownValue.floatValue = value
            return
        }
        animate(
            initialValue = shownValue.floatValue,
            targetValue = value,
            animationSpec = tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing),
        ) { next, _ ->
            // A finger may take over before the drag's own recomposition cancels this.
            if (!isDragging) shownValue.floatValue = next
        }
    }

    internal suspend fun swell(animationsDisabled: Boolean) {
        when {
            animationsDisabled -> heldProgress.snapTo(0f)
            isDragging -> heldProgress.animateTo(1f, tween(V2Motion.pressDurationMs, easing = V2Motion.pressEasing))
            else -> heldProgress.animateTo(0f, V2Motion.pressReleaseSpring)
        }
    }
}

@Composable
fun rememberV2DotSliderState(value: Float): V2DotSliderState =
    remember { V2DotSliderState(value.coerceIn(0f, 1f)) }

/**
 * The size of a slider dot whose centre is [distance] dots from the finger, [held] of the way
 * swollen: [V2Motion.sliderHeldScale] under it, [V2Motion.sliderNeighbourScale] one dot away.
 */
internal fun sliderDotSwell(distance: Float, held: Float): Float {
    val underFinger = V2Motion.sliderHeldScale - 1f
    val falloff = V2Motion.sliderHeldScale - V2Motion.sliderNeighbourScale
    return 1f + held * (underFinger - falloff * distance).coerceAtLeast(0f)
}

/**
 * Waits for the gesture that began with [down] to become the slider's: a move past horizontal
 * slop, or a lift that never left the spot (its change is no longer pressed). Null means it
 * belongs to the page: it went vertical, or something else took it.
 */
private suspend fun AwaitPointerEventScope.awaitV2SliderClaim(down: PointerInputChange): PointerInputChange? {
    val slop = viewConfiguration.touchSlop
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        if (change.isConsumed) return null
        val across = abs(change.position.x - down.position.x)
        val along = abs(change.position.y - down.position.y)
        val isPastSlop = across > slop || along > slop
        if (isPastSlop && along >= across) return null
        if (isPastSlop || !change.pressed) return change
    }
}

/**
 * A setting slider drawn as [steps] circles spread over its width, lit up to [value].
 *
 * A tap sets the value when the finger lifts. A drag is claimed once it passes horizontal slop and
 * then follows that finger exactly, with the dot under it swollen; a vertical drag is left to the
 * page. [onValueChangeFinished] follows every change that was reported, so save there. With
 * keyboard focus, left and right move it one step.
 *
 * Without [onValueChange] it only shows a value. [enabled] false also dims it.
 */
@Composable
fun V2DotSlider(
    value: Float,
    modifier: Modifier = Modifier,
    steps: Int = 13,
    onValueChange: ((Float) -> Unit)? = null,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    sliderDescription: String? = null,
    sliderStateDescription: String? = null,
    enabled: Boolean = true,
    state: V2DotSliderState? = null,
) {
    val colors = LauncherTheme.colors
    val clamped = value.coerceIn(0f, 1f)
    val animationsOff = rememberAnimationsDisabled()
    val haptic = LocalHapticFeedback.current
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val latestValue by rememberUpdatedState(clamped)
    val sliderState = state ?: rememberV2DotSliderState(clamped)
    val enabledFraction = rememberV2RareFraction(enabled)
    LaunchedEffect(sliderState, clamped, sliderState.isDragging, animationsOff) {
        if (!sliderState.isDragging) sliderState.settle(clamped, animationsOff)
    }
    LaunchedEffect(sliderState, sliderState.isDragging, animationsOff) { sliderState.swell(animationsOff) }
    val percent = (clamped * 100).roundToInt()
    val description = sliderDescription ?: stringResource(R.string.v2_slider_percent, percent)
    val isAdjustable = onValueChange != null && enabled
    val inputModeManager = LocalInputModeManager.current
    val focusSource = remember { MutableInteractionSource() }
    val sliderModifier = if (isAdjustable) {
        fun set(next: Float) {
            latestOnValueChange?.invoke(next)
            latestOnValueChangeFinished?.invoke(next)
        }
        modifier
            .semantics {
                setProgress { target ->
                    set(target.coerceIn(0f, 1f))
                    true
                }
            }
            .onKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionLeft -> -1
                    Key.DirectionRight -> 1
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    val step = (latestValue * steps).roundToInt() + direction
                    set((step.toFloat() / steps).coerceIn(0f, 1f))
                }
                true
            }
            // Like `clickable`: a finger never focuses it, a keyboard can.
            .focusProperties { canFocus = inputModeManager.inputMode != InputMode.Touch }
            .focusable(interactionSource = focusSource)
            .indication(focusSource, V2FocusRing)
            .pointerInput(steps, sliderState) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    fun fractionAt(change: PointerInputChange) = (change.position.x / width).coerceIn(0f, 1f)
                    var lastStep = (latestValue * steps).roundToInt()
                    fun report(fraction: Float) {
                        latestOnValueChange?.invoke(fraction)
                        val step = (fraction * steps).roundToInt()
                        if (step != lastStep) {
                            lastStep = step
                            haptic.performV2Haptic(V2HapticType.Tick)
                        }
                    }
                    var change = awaitV2SliderClaim(down) ?: return@awaitEachGesture
                    var latest = fractionAt(change)
                    report(latest)
                    change.consume()
                    try {
                        while (change.pressed) {
                            sliderState.follow(latest)
                            change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            latest = fractionAt(change)
                            report(latest)
                            change.consume()
                        }
                    } finally {
                        // Also when the gesture is cancelled: what was reported must still be saved.
                        sliderState.letGo()
                        latestOnValueChangeFinished?.invoke(latest)
                    }
                }
            }
    } else {
        modifier
    }
    Box(
        modifier = sliderModifier
            .heightIn(min = V2Spacing.touchTarget)
            .semantics {
                contentDescription = description
                // A disabled slider is still a slider, and still says where it stands.
                if (onValueChange != null) {
                    progressBarRangeInfo = ProgressBarRangeInfo(current = clamped, range = 0f..1f)
                }
                if (!isAdjustable) disabled()
                if (sliderStateDescription != null) stateDescription = sliderStateDescription
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(
            Modifier
                .matchParentSize()
                .padding(vertical = (V2Spacing.touchTarget - V2Spacing.sliderDotHeight) / 2),
        ) {
            val cell = size.width / steps.coerceAtLeast(1)
            val diameter = minOf(cell, size.height) * V2Spacing.sliderDotScale
            val radius = diameter / 2f
            val litDots = sliderState.shown * steps
            val ink = v2DisabledInk(colors.text, enabledFraction.value)
            val off = v2DisabledInk(colors.dotOff, enabledFraction.value)
            for (index in 0 until steps) {
                val local = (litDots - index).coerceIn(0f, 1f)
                drawCircle(
                    color = lerp(off, ink, local),
                    radius = radius * sliderState.dotScale(index, steps),
                    center = Offset(cell * (index + 0.5f), size.height / 2f),
                )
            }
        }
    }
}

/**
 * State for [V2Switch]: thumb and track share one spring-driven fraction read only in a draw
 * lambda, so toggling never recomposes the switch per frame and retargets mid-flight.
 */
@Stable
class V2SwitchState(initialChecked: Boolean) {
    private val progress = Animatable(if (initialChecked) 1f else 0f)

    /** 0 off, 1 on; read only in draw lambdas or tests. */
    val fraction: Float get() = progress.value

    internal suspend fun animateTo(checked: Boolean, disabled: Boolean) {
        val target = if (checked) 1f else 0f
        if (disabled) {
            progress.snapTo(target)
        } else {
            progress.animateTo(
                targetValue = target,
                animationSpec = V2Motion.smallStateSpring,
            )
        }
    }
}

@Composable
fun rememberV2SwitchState(checked: Boolean): V2SwitchState =
    remember { V2SwitchState(checked) }

/**
 * The focus ring of a pill as wide as its control but lower than its touch target: it runs a ring's
 * width clear of a plate [plateHeight] high, so it never crosses the plate's ends, and it shows
 * around a filled one, whose colour it shares. It reaches a little past the control's sides.
 */
internal data class V2PlateRingShape(private val plateHeight: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        // [size] is the line's own box, half a line in from the control on every side.
        val line = V2Spacing.focusRing.toPx()
        val control = size.height + line
        // Large text grows the plate past the target, and then the plate is the whole control.
        val plate = if (control > V2Spacing.touchTarget.toPx()) control else plateHeight.toPx()
        val ringHeight = plate + line * 3
        val top = (size.height - ringHeight) / 2f
        Outline.Rounded(RoundRect(-line * 2, top, size.width + line * 2, top + ringHeight, CornerRadius(ringHeight / 2f)))
    }
}

/** The switch's focus ring: a pill just clear of the track, not one as tall as the touch target. */
internal object SwitchRingShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val ringHeight = with(density) { (V2Spacing.switchHeight + V2Spacing.focusRing * 4).toPx() }
        val top = ((size.height - ringHeight) / 2f).coerceAtLeast(0f)
        return Outline.Rounded(RoundRect(0f, top, size.width, size.height - top, CornerRadius(ringHeight / 2f)))
    }
}

/**
 * Nothing OS pill switch: 40 x 28 with a 24 dp thumb in on-inverse. With [onCheckedChange] it is a
 * control of its own: a 48 dp target that plays [V2HapticType.ToggleOn] or [V2HapticType.ToggleOff]
 * when it is flipped, never when [checked] changes from outside. Without it, it only draws the
 * state of the row that holds it, and that row takes the tap and plays the haptic.
 */
@Composable
fun V2Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    state: V2SwitchState? = null,
    enabled: Boolean = true,
) {
    val colors = LauncherTheme.colors
    val disabled = rememberAnimationsDisabled()
    val switchState = state ?: rememberV2SwitchState(checked)
    LaunchedEffect(checked, disabled) { switchState.animateTo(checked, disabled) }
    val enabledFraction = rememberV2RareFraction(enabled)
    val haptic = LocalHapticFeedback.current
    val stateText = stringResource(if (checked) R.string.v2_on else R.string.v2_off)
    val toggleModifier = if (onCheckedChange == null) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier
            .toggleable(
                value = checked,
                interactionSource = null,
                indication = V2FocusRing(SwitchRingShape),
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { next ->
                    haptic.performV2Haptic(if (next) V2HapticType.ToggleOn else V2HapticType.ToggleOff)
                    onCheckedChange(next)
                },
            )
            .semantics { stateDescription = stateText }
    }
    val targetWidth = if (onCheckedChange == null) V2Spacing.switchWidth else V2Spacing.touchTarget
    Box(
        modifier = modifier
            .size(targetWidth, V2Spacing.touchTarget)
            .then(toggleModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.switchWidth, V2Spacing.switchHeight)
                .clearAndSetSemantics {}
                .drawBehind {
                    val fraction = switchState.fraction
                    // The thumb keeps its ink, so a disabled switch still says which way it is set.
                    drawRoundRect(
                        color = v2DisabledInk(lerp(colors.controlOff, colors.inverse, fraction), enabledFraction.value),
                        size = size,
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                    val thumb = V2Spacing.switchThumb.toPx()
                    val pad = (size.height - thumb) / 2f
                    val x = pad + (size.width - thumb - 2 * pad) * fraction
                    drawRoundRect(
                        color = colors.onInverse,
                        topLeft = Offset(x, pad),
                        size = Size(thumb, thumb),
                        cornerRadius = CornerRadius(thumb / 2f),
                    )
                },
        )
    }
}

/**
 * Gives a label the width of [label] in [widest], centred, whatever weight it is drawn in now, so
 * a chip that turns bold when it is selected never moves its neighbours. The other weight is laid
 * out once and kept, and only in the layout phase.
 */
private fun Modifier.v2ReserveLabelWidth(label: String, widest: TextStyle, layouts: TextMeasurer): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val reserved = layouts.measure(label, widest, maxLines = 1, softWrap = false, density = this).size.width
        val width = maxOf(placeable.width, reserved).coerceAtMost(constraints.maxWidth)
        layout(width, placeable.height) { placeable.placeRelative((width - placeable.width) / 2, 0) }
    }

/**
 * A filter or tag chip, 36 high in a 48 dp target: selected fills inverse, unselected is an
 * outlined pill. A selected chip that is not [enabled] keeps a quiet `tile2` fill.
 *
 * With [onRemove] it ends in an X that is a 48 dp button of its own, read as [removeDescription]
 * ("Remove" and the label, unless you say otherwise). [leading] draws in `LocalContentColor`.
 */
@Composable
fun V2Chip(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    onRemove: (() -> Unit)? = null,
    removeDescription: String? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    val density = LocalDensity.current
    val hairlinePx = with(density) { V2Spacing.hairline.toPx() }
    val stroke = remember(hairlinePx) { Stroke(width = hairlinePx) }
    val fill = rememberV2RareFraction(selected)
    val enabledFraction = rememberV2RareFraction(enabled)
    // The ink flips once, half way: a blend of the two is as grey as the half-filled plate under it.
    val reversed = fill.isMostlyOn
    val contentColor = if (reversed && enabled) colors.onInverse else colors.text2
    val contentStyle = if (reversed) typography.chipLabelSelected else typography.chipLabel
    val layouts = currentV2TextLayouts(cacheSize = 1)
    val chipModifier = Modifier
        .heightIn(min = V2Spacing.chipHeight)
        .clip(shape)
        .drawBehind {
            val progress = fill.value
            val radius = CornerRadius(size.height / 2f)
            if (progress > 0f) {
                drawRoundRect(
                    color = lerp(colors.tile2, colors.inverse, enabledFraction.value),
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    cornerRadius = radius,
                    alpha = progress,
                )
            }
            if (progress < 1f) {
                drawRoundRect(
                    color = colors.line,
                    topLeft = Offset(hairlinePx / 2f, hairlinePx / 2f),
                    size = Size(size.width - hairlinePx, size.height - hairlinePx),
                    cornerRadius = radius,
                    alpha = 1f - progress,
                    style = stroke,
                )
            }
        }
    val endPadding = if (onRemove == null) V2Spacing.chipPaddingHorizontal else ChipRemoveInset
    val content: @Composable () -> Unit = {
        Row(
            modifier = chipModifier.padding(start = V2Spacing.chipPaddingHorizontal, end = endPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.chipGap),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                if (leading != null) {
                    Box(
                        Modifier.size(V2Spacing.iconSmall).v2DisabledSlot(enabled),
                        contentAlignment = Alignment.Center,
                    ) { leading() }
                }
                BasicText(
                    text = label,
                    style = contentStyle,
                    color = { lerp(v2DisabledInk(colors.text, 0f), contentColor, enabledFraction.value) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.v2ReserveLabelWidth(label, typography.chipLabelSelected, layouts),
                )
            }
        }
    }
    val isPressable = onClick != null || onRemove != null
    var outer = modifier
    if (isPressable) outer = outer.heightIn(min = V2Spacing.touchTarget).v2ControlPress(enabled)
    if (onClick != null) {
        outer = outer.selectable(
            selected = selected,
            interactionSource = null,
            indication = V2FocusRing(ChipRingShape),
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
    } else if (selected || !enabled) {
        outer = outer.semantics {
            if (selected) this.selected = true
            if (!enabled) disabled()
        }
    }
    Box(modifier = outer, contentAlignment = Alignment.Center) {
        content()
        if (onRemove != null) {
            val removeLabel = removeDescription ?: stringResource(R.string.v2_remove_named, label)
            // It has no press of its own: the chip is the thing that stands alone, and it answers.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(V2Spacing.touchTarget)
                    .v2LabelledButton(removeLabel, enabled, V2FocusRing, onRemove),
                contentAlignment = Alignment.Center,
            ) {
                V2Icon(
                    vector = V2Glyphs.Close,
                    size = V2Spacing.iconSmall,
                    tint = if (enabled) contentColor else v2DisabledInk(colors.text, 0f),
                )
            }
        }
    }
}

/** One for every chip, so the chip line makes none as it composes. */
private val ChipRingShape = V2PlateRingShape(V2Spacing.chipHeight)

/** The X's target sits flush with the chip's end; the label stops a chip gap short of its glyph. */
private val ChipRemoveInset = (V2Spacing.touchTarget + V2Spacing.iconSmall) / 2 + V2Spacing.chipGap

/** [v2NamedButton] with an `enabled`: one node, named [label], that says when it is off. */
internal fun Modifier.v2LabelledButton(
    label: String,
    enabled: Boolean,
    indication: Indication,
    onClickAction: () -> Unit,
): Modifier = this
    .clickable(interactionSource = null, indication = indication, enabled = enabled, role = Role.Button, onClick = onClickAction)
    .clearAndSetSemantics {
        contentDescription = label
        role = Role.Button
        if (enabled) {
            onClick {
                onClickAction()
                true
            }
        } else {
            disabled()
        }
    }

/** How loud a [V2ActionButton] is: filled, or an outline. */
enum class V2ActionStyle { Primary, Secondary }

/**
 * A pill action button: 44 high in sheets and dialogs, or [compact] 36 high in rows and cards, in
 * a 48 dp target. When it is not [enabled] a filled button becomes a quiet `tile2` pill and an
 * outlined one keeps its hairline, both with their label at [V2Spacing.disabledAlpha].
 */
@Composable
fun V2ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    style: V2ActionStyle = V2ActionStyle.Primary,
    destructive: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val contentColor = when {
        destructive && style == V2ActionStyle.Primary -> colors.onAccent
        destructive -> colors.accent
        style == V2ActionStyle.Primary -> colors.onInverse
        else -> colors.text2
    }
    val shape = shapes.pill
    val height = if (compact) V2Spacing.chipHeight else V2Spacing.actionButtonHeight
    val horizontal = if (compact) {
        V2Spacing.actionButtonCompactPaddingHorizontal
    } else {
        V2Spacing.actionButtonPaddingHorizontal
    }
    val enabledFraction = rememberV2RareFraction(enabled)
    // Red stays on an outlined destructive button; a filled one gives it up with its plate.
    val disabledBase = if (destructive && style == V2ActionStyle.Secondary) colors.accent else colors.text
    var buttonModifier = Modifier.heightIn(min = height).clip(shape)
    buttonModifier = when (style) {
        V2ActionStyle.Primary -> {
            val plate = if (destructive) colors.accent else colors.inverse
            buttonModifier.drawBehind { drawRect(lerp(colors.tile2, plate, enabledFraction.value)) }
        }
        V2ActionStyle.Secondary -> buttonModifier.border(V2Spacing.hairline, colors.line, shape)
    }
    Box(
        modifier = modifier
            .heightIn(min = V2Spacing.touchTarget)
            .v2ControlPress(enabled)
            .clickable(
                interactionSource = null,
                indication = V2FocusRing(V2PlateRingShape(height)),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = buttonModifier.padding(horizontal = horizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.actionButtonGap),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                if (leading != null) {
                    Box(
                        Modifier.size(V2Spacing.iconSmall).v2DisabledSlot(enabled, tint = disabledBase),
                        contentAlignment = Alignment.Center,
                    ) { leading() }
                }
                BasicText(
                    text = label,
                    style = when {
                        compact && style == V2ActionStyle.Primary -> typography.chipLabelSelected
                        compact -> typography.chipLabel
                        else -> typography.button
                    },
                    color = { lerp(v2DisabledInk(disabledBase, 0f), contentColor, enabledFraction.value) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The 30 x 24 keycap-style hint shown on the top hit row. */
@Composable
fun V2KeycapHint(
    modifier: Modifier = Modifier,
    glyph: (@Composable () -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.hint
    Box(
        modifier = modifier
            .size(V2Spacing.hintWidth, V2Spacing.hintHeight)
            .border(V2Spacing.hairline, colors.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (glyph != null) glyph() else V2Icon(V2Glyphs.Return, V2Spacing.hintGlyph, colors.text2)
    }
}

/**
 * The head of an answer or action card: a glyph, the card's label in the type of every other label
 * ([V2SectionLabelRow]), and optional mono metadata on the label's baseline.
 */
@Composable
fun V2CardHead(
    kicker: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingColor: Color = LauncherTheme.colors.text2,
    heading: Boolean = false,
    uppercaseTrailing: Boolean = true,
    glyph: @Composable () -> Unit = { V2AiMark() },
) {
    val colors = LauncherTheme.colors
    Row(
        modifier = modifier.heightIn(min = V2Spacing.markSize),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.metaGap),
    ) {
        Box(Modifier.size(V2Spacing.markSize), contentAlignment = Alignment.Center) { glyph() }
        Text(
            text = kicker,
            style = LauncherTheme.typography.subtitle,
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .alignByBaseline()
                .clearAndSetSemantics {
                    if (heading) heading()
                    text = AnnotatedString(kicker)
                },
        )
        if (trailing != null) {
            Text(
                text = if (uppercaseTrailing) trailing.uppercase() else trailing,
                style = LauncherTheme.typography.section,
                color = trailingColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .alignByBaseline()
                    .clearAndSetSemantics { text = AnnotatedString(trailing) },
            )
        }
    }
}

/** The 412 x 36 status bar drawn by the design boards. The system draws the real one on device. */
@Composable
fun V2StatusBar(
    clock: String = "12:45",
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    Row(
        modifier = modifier
            .height(V2Spacing.statusBarHeight)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(clock, style = LauncherTheme.typography.statusClock, color = colors.text, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            V2Icon(V2Glyphs.Signal, 16.dp, colors.text)
            V2Icon(V2Glyphs.Wifi, 16.dp, colors.text)
            V2Icon(V2Glyphs.Battery, 16.dp, colors.text)
        }
    }
}

@Preview(name = "Atoms / dark", widthDp = 412, heightDp = 520)
@Composable
private fun AtomsPreview() {
    NLauncherTheme(ThemeSpec(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        Column(
            Modifier.background(LauncherTheme.colors.bg).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            V2StatusBar(modifier = Modifier.width(380.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2AiMark()
                V2AiMark(onInverse = true)
                V2PageDots(count = 3, activeIndex = 1)
            }
            V2SectionLabelRow("Results", meta = "6 matches", metaDetail = "best at the bottom", modifier = Modifier.width(380.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2Chip("Shortcuts", leading = { V2Icon(V2Glyphs.Star, 16.dp, LauncherTheme.colors.text2) })
                V2Chip("Apps", selected = true, leading = { V2Icon(V2Glyphs.Grid, 16.dp, LauncherTheme.colors.onInverse) })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                V2Switch(checked = false, onCheckedChange = {})
                V2Switch(checked = true, onCheckedChange = {})
                V2KeycapHint()
            }
            V2PageTitle("Settings")
            V2DotBar(filled = 17, modifier = Modifier.width(200.dp))
            V2DotChart(levels = listOf(2, 3, 1, 2, 3, 1), rows = 3, accentColumn = 5)
            V2DotSlider(value = 10f / 13f, modifier = Modifier.width(104.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                V2ActionButton("Done", onClick = {})
                V2ActionButton("Copy", onClick = {}, compact = true, leading = { V2Icon(V2Glyphs.Copy, 16.dp, LauncherTheme.colors.onInverse) })
                V2ActionButton("Edit", onClick = {}, compact = true, style = V2ActionStyle.Secondary)
            }
        }
    }
}
