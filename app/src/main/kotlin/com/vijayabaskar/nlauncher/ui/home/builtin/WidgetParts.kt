package com.vijayabaskar.nlauncher.ui.home.builtin

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.home.clock.DOT_FILL
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlinx.coroutines.flow.collectLatest

/** The new content fades in as the old, faster, fades out. [initialScale] below 1 also grows the new one in. */
private fun widgetContentSwap(animationsDisabled: Boolean, initialScale: Float): ContentTransform {
    if (animationsDisabled) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
    var enter = fadeIn(tween(V2Motion.contentFadeInMs, easing = V2Motion.EaseOut))
    if (initialScale < 1f) {
        enter += scaleIn(tween(V2Motion.contentFadeInMs, easing = V2Motion.EaseOut), initialScale = initialScale)
    }
    val exit = fadeOut(tween(V2Motion.contentFadeOutMs, easing = V2Motion.EaseOut))
    return ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = false))
}

/**
 * [state] drawn by [content], fading over when its [kind] changes: access was given, the first read
 * arrived, another track started. New data of the same kind only redraws. It fades inside a plate
 * that stays put; [initialScale] below 1 also grows the new content in.
 */
@Composable
internal fun <S> WidgetStateFade(
    state: S,
    kind: (S) -> Any,
    modifier: Modifier = Modifier,
    initialScale: Float = 1f,
    content: @Composable (S) -> Unit,
) {
    val disabled = rememberAnimationsDisabled()
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = { widgetContentSwap(disabled, initialScale) },
        contentKey = kind,
        label = "widgetState",
    ) { shown -> content(shown) }
}

/**
 * What a widget shows instead of its content: a glyph, a title, a hint and, when the widget needs
 * something from the user, one action. One row when the widget is short, a stack when it is tall;
 * the hint gives way first when room runs out.
 */
@Composable
internal fun WidgetMessage(
    glyph: ImageVector,
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    narrowTitle: String = title,
) {
    BoxWithConstraints(modifier = modifier) {
        val width = maxWidth
        val height = maxHeight
        BuiltinPlate(padding = PaddingValues(0.dp)) {
            WidgetMessageBody(width, height, glyph, title, hint, actionLabel, onAction, narrowTitle)
        }
    }
}

/** [WidgetMessage] without its plate, for a widget of [width] x [height] whose plate stays while its state changes. */
@Composable
internal fun WidgetMessageBody(
    width: Dp,
    height: Dp,
    glyph: ImageVector,
    title: String,
    hint: String?,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    /** What a short, narrow widget says, where [title] and [hint] cannot fit: beside an action, its own name. */
    narrowTitle: String = title,
) {
    val hasAction = actionLabel != null && onAction != null
    // Too narrow for any words beside or above an action, at any height.
    val actionOnly = width < TinyWidth && hasAction
    val compact = height < MessageStackHeight || actionOnly
    // The same limit as the content that takes the message's place, so nothing shifts when it does.
    val padding = if (height < CompactHeight || actionOnly) CompactWidgetPlatePadding else WidgetPlatePadding
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        if (actionOnly) {
            // Too narrow for any words beside it: the glyph rides on the button.
            V2ActionButton(
                label = actionLabel.orEmpty(),
                onClick = onAction,
                compact = true,
                leading = { Icon(glyph, contentDescription = null, modifier = Modifier.size(V2Spacing.iconSmall)) },
                modifier = Modifier.align(Alignment.Center).semantics { contentDescription = "$narrowTitle, ${actionLabel.orEmpty()}" },
            )
        } else if (compact) {
            Row(modifier = Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                // Narrow and short: the glyph and hint step aside, and the title may wrap,
                // or gives way to the widget's name beside an action.
                val narrow = width < NarrowWidth
                if (!narrow) {
                    WidgetGlyph(glyph)
                    Spacer(Modifier.width(WidgetGap))
                }
                WidgetText(
                    title = if (narrow) narrowTitle else title,
                    subtitle = hint.takeIf { !narrow },
                    titleLines = if (narrow && !hasAction) 2 else 1,
                    subtitleLines = HintLines,
                    modifier = Modifier.weight(1f),
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.width(V2Spacing.stackGap))
                    V2ActionButton(label = actionLabel, onClick = onAction, compact = true)
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                WidgetGlyph(glyph)
                Spacer(Modifier.weight(1f))
                WidgetText(title, hint, titleLines = 2, subtitleLines = HintLines, modifier = Modifier.fillMaxWidth())
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(WidgetGap))
                    V2ActionButton(label = actionLabel, onClick = onAction, compact = true)
                }
            }
        }
    }
}

private const val HintLines = 2

/** A widget's title with the [subtitle] under it. */
@Composable
internal fun WidgetText(title: String, subtitle: String?, titleLines: Int, modifier: Modifier = Modifier, subtitleLines: Int = 1) {
    val colors = LauncherTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(WidgetTextGap)) {
        Text(
            text = title,
            style = LauncherTheme.typography.titleStrong,
            color = colors.text,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = LauncherTheme.typography.subtitle,
                color = colors.text2,
                maxLines = subtitleLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Between the parts of a widget: artwork and text, text and controls. */
internal val WidgetGap = V2Spacing.cardGap

/** Between a title and the line under it. */
internal val WidgetTextGap = 2.dp

/** A message stacks glyph, text and action only with room for all three. */
private val MessageStackHeight = 168.dp

/** Narrower than this, a one-row widget drops its glyph or artwork, and a tall one stacks its parts. */
internal val NarrowWidth = 220.dp

/**
 * Lets the content reach [start] and [end] past its place, into the plate's padding: a row's press
 * fill around its text, or a button whose target is wider than its glyph.
 */
internal fun Modifier.widgetOverhang(start: Dp = 0.dp, end: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val startPx = start.roundToPx()
    val extraPx = startPx + end.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extraPx))
    layout((placeable.width - extraPx).coerceAtLeast(constraints.minWidth), placeable.height) {
        placeable.placeRelative(-startPx, 0)
    }
}

/** Dots across a disc: eleven to a side, the rim and the label lit, the groove and spindle dark. */
private const val DiscDots = 11

/** The disc's dots and a dark cell on either side, so the rim keeps clear of the tile's edge. */
private const val DiscCells = DiscDots + 2

/**
 * A record drawn in dots, for a track with no artwork. Lit dots in the text ink, the rest in the
 * unlit-dot token, on the nested plate.
 */
@Composable
internal fun DotDisc(modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val lit = colors.text
    val off = colors.dotOff
    val ground = colors.tile2
    Canvas(modifier = modifier) {
        drawRect(ground)
        val pitch = size.minDimension / DiscCells
        val radius = pitch * DOT_FILL / 2f
        val middle = (DiscDots - 1) / 2f
        for (row in 0 until DiscDots) {
            for (column in 0 until DiscDots) {
                val distance = hypot(column - middle, row - middle) / middle
                val color = when {
                    distance > 1.05f -> continue
                    distance > 0.82f -> lit
                    distance > 0.42f -> off
                    distance > 0.15f -> lit
                    else -> off
                }
                drawCircle(color, radius, center + Offset((column - middle) * pitch, (row - middle) * pitch))
            }
        }
    }
}

/** A figure's lit dots in [color], at the clock's fill. It keeps the art's aspect, so give it a height. */
@Composable
internal fun DotFigure(art: DotArt, color: Color, modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier
            .aspectRatio(art.columns.toFloat() / art.rows, matchHeightConstraintsFirst = true)
            .drawBehind {
                val pitch = size.height / art.rows
                val radius = pitch * DOT_FILL / 2f
                for (row in 0 until art.rows) {
                    for (column in 0 until art.columns) {
                        if (art.isLit(column, row)) drawCircle(color, radius, Offset((column + 0.5f) * pitch, (row + 0.5f) * pitch))
                    }
                }
            },
    )
}

/** The gap from one progress dot to the next. */
internal val ProgressPitch = 6.dp

/** Whether a line that shows [shown] of its dots lit should run to [target] rather than step there. */
internal fun progressJumps(shown: Float, target: Float): Boolean = abs(target - shown) > 1f

/** How lit dot [index] is, 0 to 1, on a line with [litDots] lit: the leading dot takes the remainder. */
internal fun progressDotLevel(index: Int, litDots: Float): Float = (litDots - index).coerceIn(0f, 1f)

/**
 * A row of dots lit from the start up to [fraction], the way Nothing's widgets draw a level. The
 * leading dot brightens as the track moves through it. A step within a dot shows at once; a seek or
 * a new track runs to its place. [fraction] is read off composition, so a moving line never
 * recomposes the widget, and the line animates only when the value moves.
 *
 * [spoken] is the line's state for a screen reader. Keep its text from changing often: TalkBack
 * reads out each change while the widget holds its focus.
 */
@Composable
internal fun DotProgress(fraction: () -> Float, modifier: Modifier = Modifier, spoken: (() -> String)? = null) {
    val lit = LauncherTheme.colors.text
    val off = LauncherTheme.colors.dotOff
    val disabled = rememberAnimationsDisabled()
    val shown = remember { Animatable(fraction().coerceIn(0f, 1f)) }
    val pitchPx = with(LocalDensity.current) { ProgressPitch.toPx() }
    val dotCount = remember { mutableIntStateOf(1) }
    LaunchedEffect(fraction, disabled) {
        snapshotFlow { fraction().coerceIn(0f, 1f) }.collectLatest { target ->
            val dots = dotCount.intValue
            if (!disabled && progressJumps(shown.value * dots, target * dots)) {
                shown.animateTo(target, tween(V2Motion.smallStateDurationMs, easing = V2Motion.smallStateEasing))
            } else {
                shown.snapTo(target)
            }
        }
    }
    val state = if (spoken == null) Modifier else Modifier.semantics { stateDescription = spoken() }
    Spacer(
        modifier = modifier
            .height(ProgressPitch)
            .then(state)
            .onSizeChanged { size -> dotCount.intValue = progressDotCount(size.width.toFloat(), pitchPx) }
            .drawBehind {
                val count = progressDotCount(size.width, pitchPx)
                val litDots = shown.value * count
                val radius = pitchPx * V2Spacing.sliderDotScale / 2f
                val start = (size.width - pitchPx * count) / 2 + pitchPx / 2
                for (index in 0 until count) {
                    drawCircle(lerp(off, lit, progressDotLevel(index, litDots)), radius, Offset(start + pitchPx * index, size.height / 2))
                }
            },
    )
}

private fun progressDotCount(width: Float, pitch: Float): Int = floor(width / pitch).toInt().coerceAtLeast(1)
