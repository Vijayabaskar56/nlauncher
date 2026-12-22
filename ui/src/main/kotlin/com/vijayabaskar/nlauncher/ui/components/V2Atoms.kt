package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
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
 * A section label row: tracked uppercase mono at the start, optional meta at the end. The meta
 * (a count, say) is never cut. [metaDetail] follows it after a dot only while the whole row fits,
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
    val color = if (isPage) colors.text3 else colors.text2
    val height = if (isPage) V2Spacing.sectionRowHeightPage else V2Spacing.sectionRowHeight
    val padding = if (isPage) V2Spacing.pageRowPadding else V2Spacing.sectionPadding
    val spokenMeta = listOfNotNull(meta, metaDetail).joinToString(SectionMetaSeparator)
    Layout(
        modifier = modifier
            .heightIn(min = height)
            .padding(horizontal = padding, vertical = V2Spacing.sectionVerticalPadding),
        content = {
            Text(
                text = drawnTitle.uppercase(),
                style = typography.section,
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
            titlePlaceable.placeRelative(0, (rowHeight - titlePlaceable.height) / 2)
            var x = rowWidth - endWidth
            if (metaPlaceable != null) {
                metaPlaceable.placeRelative(x, (rowHeight - metaPlaceable.height) / 2)
                x += metaPlaceable.width
            }
            if (showDetail && detailPlaceable != null) {
                detailPlaceable.placeRelative(x, (rowHeight - detailPlaceable.height) / 2)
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

private val launcherPill = RoundedCornerShape(50)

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

/** A setting slider drawn as [steps] circles spread over its width, lit up to [value]. */
@Composable
fun V2DotSlider(
    value: Float,
    modifier: Modifier = Modifier,
    steps: Int = 13,
    onValueChange: ((Float) -> Unit)? = null,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    sliderDescription: String? = null,
    sliderStateDescription: String? = null,
) {
    val colors = LauncherTheme.colors
    val clamped = value.coerceIn(0f, 1f)
    val animationsOff = rememberAnimationsDisabled()
    val haptic = LocalHapticFeedback.current
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val latestValue by rememberUpdatedState(clamped)
    val lit = remember { Animatable(clamped) }
    LaunchedEffect(clamped, animationsOff) {
        if (animationsOff) {
            lit.snapTo(clamped)
        } else {
            lit.animateTo(clamped, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        }
    }
    val percent = (clamped * 100).roundToInt()
    val description = sliderDescription ?: stringResource(R.string.v2_slider_percent, percent)
    val sliderModifier = if (onValueChange != null) {
        modifier
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(current = clamped, range = 0f..1f)
                setProgress { target ->
                    val next = target.coerceIn(0f, 1f)
                    onValueChange(next)
                    onValueChangeFinished?.invoke(next)
                    true
                }
            }
            .pointerInput(steps) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    var lastStep = (latestValue * steps).roundToInt()
                    fun report(fraction: Float) {
                        latestOnValueChange?.invoke(fraction)
                        val step = (fraction * steps).roundToInt()
                        if (step != lastStep) {
                            lastStep = step
                            haptic.performV2Haptic(V2HapticType.Tick)
                        }
                    }
                    var latest = (down.position.x / width).coerceIn(0f, 1f)
                    report(latest)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        latest = (change.position.x / width).coerceIn(0f, 1f)
                        report(latest)
                        change.consume()
                    }
                    latestOnValueChangeFinished?.invoke(latest)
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
                if (onValueChange == null) disabled()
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
            val litDots = lit.value * steps
            for (index in 0 until steps) {
                val local = (litDots - index).coerceIn(0f, 1f)
                drawCircle(
                    color = lerp(colors.dotOff, colors.text, local),
                    radius = radius,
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

/** Nothing OS pill switch: 40 x 28 with a 24 dp thumb in on-inverse, inside a 48 dp touch target. */
@Composable
fun V2Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    state: V2SwitchState? = null,
) {
    val colors = LauncherTheme.colors
    val disabled = rememberAnimationsDisabled()
    val switchState = state ?: rememberV2SwitchState(checked)
    LaunchedEffect(checked, disabled) { switchState.animateTo(checked, disabled) }
    val stateText = stringResource(if (checked) R.string.v2_on else R.string.v2_off)
    val toggleModifier = if (onCheckedChange == null) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier
            .toggleable(
                value = checked,
                interactionSource = null,
                indication = V2FocusRing,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics { stateDescription = stateText }
    }
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier = modifier
            .size(V2Spacing.switchWidth, V2Spacing.touchTarget)
            .clip(shape)
            .then(toggleModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(V2Spacing.switchWidth, V2Spacing.switchHeight)
                .clearAndSetSemantics {}
                .drawBehind {
                    val fraction = switchState.fraction
                    drawRoundRect(
                        color = lerp(colors.controlOff, colors.inverse, fraction),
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

/** A filter or tag chip, 36 high: selected fills inverse, unselected is an outlined pill. */
@Composable
fun V2Chip(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = LauncherTheme.colors
    val shapes = LauncherTheme.shapes
    val typography = LauncherTheme.typography
    val shape = shapes.pill
    val disabled = rememberAnimationsDisabled()
    val density = LocalDensity.current
    val hairlinePx = with(density) { V2Spacing.hairline.toPx() }
    val stroke = remember(hairlinePx) { Stroke(width = hairlinePx) }
    val fill = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected, disabled) {
        val target = if (selected) 1f else 0f
        if (disabled) {
            fill.snapTo(target)
        } else {
            fill.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
        }
    }
    // Cross the label colour once mid-tween instead of snapping at the start of the fill.
    val reversed by androidx.compose.runtime.derivedStateOf { fill.value >= 0.5f }
    val contentColor = if (reversed) colors.onInverse else colors.text2
    val contentStyle = if (reversed) typography.chipLabelSelected else typography.chipLabel
    val chipModifier = Modifier
        .heightIn(min = V2Spacing.chipHeight)
        .clip(shape)
        .drawBehind {
            val progress = fill.value
            val radius = CornerRadius(size.height / 2f)
            if (progress > 0f) {
                drawRoundRect(
                    color = colors.inverse,
                    topLeft = androidx.compose.ui.geometry.Offset.Zero,
                    size = Size(size.width, size.height),
                    cornerRadius = radius,
                    alpha = progress,
                )
            }
            if (progress < 1f) {
                drawRoundRect(
                    color = colors.line,
                    topLeft = androidx.compose.ui.geometry.Offset(hairlinePx / 2f, hairlinePx / 2f),
                    size = Size(size.width - hairlinePx, size.height - hairlinePx),
                    cornerRadius = radius,
                    alpha = 1f - progress,
                    style = stroke,
                )
            }
        }
    val content: @Composable () -> Unit = {
        Row(
            modifier = chipModifier.padding(horizontal = V2Spacing.chipPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.chipGap),
        ) {
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides contentColor) {
                if (leading != null) {
                    Box(Modifier.size(V2Spacing.iconSmall), contentAlignment = Alignment.Center) { leading() }
                }
                Text(
                    text = label,
                    style = contentStyle,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    if (onClick != null) {
        Box(
            modifier = modifier
                .heightIn(min = V2Spacing.touchTarget)
                .v2PressScale()
                .selectable(
                    selected = selected,
                    interactionSource = null,
                    indication = V2FocusRing,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) { content() }
    } else {
        val staticModifier = if (selected) modifier.semantics { this.selected = true } else modifier
        Box(modifier = staticModifier, contentAlignment = Alignment.Center) { content() }
    }
}

/** A pill action button: 44 high for Done, or compact 36 high with an icon for Copy/Send actions. */
enum class V2ActionStyle { Primary, Secondary }

@Composable
fun V2ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    style: V2ActionStyle = V2ActionStyle.Primary,
    destructive: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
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
    var buttonModifier = Modifier.heightIn(min = height).clip(shape)
    buttonModifier = when (style) {
        V2ActionStyle.Primary -> buttonModifier.background(if (destructive) colors.accent else colors.inverse)
        V2ActionStyle.Secondary -> buttonModifier.border(V2Spacing.hairline, colors.line, shape)
    }
    Box(
        modifier = modifier
            .heightIn(min = V2Spacing.touchTarget)
            .v2PressScale()
            .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = buttonModifier.padding(horizontal = horizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.actionButtonGap),
        ) {
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides contentColor) {
                if (leading != null) {
                    Box(Modifier.size(V2Spacing.iconSmall), contentAlignment = Alignment.Center) { leading() }
                }
                Text(
                    text = label,
                    style = when {
                        compact && style == V2ActionStyle.Primary -> typography.chipLabelSelected
                        compact -> typography.chipLabel
                        else -> typography.button
                    },
                    color = contentColor,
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

/** The head of an answer or action card: glyph, tracked kicker and an optional end meta. */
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
            text = kicker.uppercase(),
            style = LauncherTheme.typography.section,
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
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

/** A settings-style row with a leading glyph, title, optional subtitle and trailing control. */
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
