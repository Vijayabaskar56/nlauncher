package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.layout.onSizeChanged
import com.vijayabaskar.nlauncher.theme.V2Motion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.uikit.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing

/** The back arrow's visible size inside its 48 dp touch target. */
private val BackArrow = 24.dp

/** A page's back button: a plain arrow with no plate, in a 48 dp touch target. */
@Composable
fun V2BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
) {
    val description = contentDescription.ifEmpty { stringResource(R.string.v2_back) }
    Box(
        modifier = modifier
            .size(V2Spacing.touchTarget)
            .v2PressScale()
            .v2NamedButton(label = description, onClickAction = onClick),
        contentAlignment = Alignment.Center,
    ) {
        V2Icon(V2Glyphs.ArrowLeft, BackArrow, LauncherTheme.colors.text)
    }
}

/**
 * A page's header: the back arrow, the dot title under it, then [V2Spacing.pageTitleBottomGap]
 * whatever comes first on the page. With no [onBack] it is a main page: no arrow, a larger title.
 */
@Composable
fun V2PageHeader(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    backDescription: String = "",
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = V2Spacing.pageTitleBottomGap)) {
        if (onBack != null) {
            // The arrow, not its touch target, lines up with the title.
            val touchOverhang = (V2Spacing.touchTarget - BackArrow) / 2
            V2BackButton(
                onClick = onBack,
                contentDescription = backDescription,
                modifier = Modifier.offset(x = V2Spacing.pageTitleInset - touchOverhang),
            )
            Spacer(Modifier.height(V2Spacing.backTitleGap))
        }
        V2PageTitle(
            title = title,
            compact = onBack != null,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = V2Spacing.pageTitleInset),
        )
    }
}

/** How far a page scrolls, once its big title is gone, while the small one fades in. */
private val TitleHandover = 12.dp

/** The space between the bar and the page's first item once the header has collapsed. */
val V2CollapsedHeaderGap = V2Spacing.pageTitleBottomGap - TitleHandover

/**
 * How a page's header follows its scrolling [state]. The big title must be the first thing the state
 * scrolls: the first child of a scrolled column, or a lazy list's first item. Put [settle] on a
 * parent of what scrolls, so a page that is let go never rests with its title cut in half.
 */
@Stable
class V2PageScroll internal constructor(
    private val state: ScrollableState,
    private val handoverPx: Int,
    private val backGapPx: Int,
    private val barHalfPx: Int,
    private val decay: DecayAnimationSpec<Float>,
    private val isInstant: Boolean,
) {
    internal var titleHeightPx by mutableIntStateOf(0)

    private val geometry get() = V2PageHeaderGeometry(titleHeightPx, backGapPx, barHalfPx, handoverPx)

    /** How far the title travels from its rest box to the bar; the scroll at which it gets there. */
    internal val titleTravel: Float get() = geometry.travel

    /** The offset at which the header has collapsed and content below it rests under the bar. */
    internal val headerCollapse: Int get() = geometry.collapsedAt

    /** How far the page is from its top, or endless where a lazy list no longer has the title. */
    private val scrolled: Float
        get() = when (state) {
            is ScrollState -> state.value.toFloat()
            is LazyListState -> if (state.firstVisibleItemIndex > 0) Float.POSITIVE_INFINITY else state.firstVisibleItemScrollOffset.toFloat()
            else -> 0f
        }

    /** 0 at the page's top, rising to 1 as the title settles beside the bar. Read it while drawing. */
    val titleProgress: Float get() = geometry.titleProgressAt(scrolled)

    internal fun titleScale(progress: Float, barScale: Float): Float = geometry.titleScaleAt(progress, barScale)

    internal fun titleShift(progress: Float, restShift: Float): Float = geometry.titleShiftAt(progress, restShift)

    /** Brings the page back to its top, gliding there unless animations are off. */
    suspend fun scrollToTop() {
        when (state) {
            is ScrollState -> if (isInstant) state.scrollTo(0) else state.animateScrollTo(0)
            is LazyListState -> if (isInstant) state.scrollToItem(0) else state.animateScrollToItem(0)
        }
    }

    /** Lands a fling at one end of the header when it would have stopped part way through it. */
    val settle: NestedScrollConnection = object : NestedScrollConnection {
        override suspend fun onPreFling(available: Velocity): Velocity {
            if (isInstant) return Velocity.Zero
            return if (settleFrom(velocity = -available.y)) Velocity(0f, available.y) else Velocity.Zero
        }

        // A lazy list cannot say how far off its title is until it is back, so a long fling ends here.
        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            settleFrom(velocity = 0f)
            return Velocity.Zero
        }
    }

    /** Takes over a page let go at [velocity], if it would rest part way through the header. */
    private suspend fun settleFrom(velocity: Float): Boolean {
        val from = scrolled
        val header = geometry
        val coast = decay.calculateTargetValue(0f, velocity)
        val rest = header.restFor(landing = from + coast) ?: return false
        // A page too short to collapse can only show its last rows from here.
        val isAtEnd = !state.canScrollForward && velocity >= 0f
        if (isAtEnd) return false
        val distance = rest - from
        state.scroll {
            var moved = 0f
            fun moveTo(position: Float) {
                scrollBy(position - moved)
                moved = position
            }
            when {
                isInstant -> moveTo(distance)
                header.isLongFling(coast) -> {
                    val stretch = distance / coast
                    AnimationState(initialValue = 0f, initialVelocity = velocity).animateDecay(decay) { moveTo(value * stretch) }
                }
                else -> animate(
                    initialValue = 0f,
                    targetValue = distance,
                    initialVelocity = velocity,
                    animationSpec = V2Motion.settle(visibilityThreshold = 1f),
                ) { position, _ -> moveTo(position) }
            }
        }
        return true
    }
}

@Composable
fun rememberV2PageScroll(state: ScrollableState): V2PageScroll {
    val density = LocalDensity.current
    val handoverPx = with(density) { TitleHandover.roundToPx() }
    val backGapPx = with(density) { V2Spacing.backTitleGap.roundToPx() }
    val barHalfPx = with(density) { (V2Spacing.touchTarget / 2).roundToPx() }
    val decay = rememberSplineBasedDecay<Float>()
    val isInstant = rememberAnimationsDisabled()
    return remember(state, handoverPx, backGapPx, barHalfPx, decay, isInstant) {
        V2PageScroll(state, handoverPx, backGapPx, barHalfPx, decay, isInstant)
    }
}

/**
 * A page's pinned bar, as wide as the page: the back arrow, and beside it the title. The title is
 * the page's one continuous element: at rest it sits big under the arrow, and as the page scrolls
 * it shrinks and moves up and left until it settles exactly beside the arrow, then stays pinned.
 * Scrolling back grows it back. Once settled, a tap on it scrolls the page back to the top. The big
 * title ([V2PageBigTitle]) stays the page's heading for screen readers; the bar's title is
 * announced only as that button when settled.
 */
@Composable
fun V2PageBar(
    title: String,
    onBack: () -> Unit,
    scroll: V2PageScroll,
    modifier: Modifier = Modifier,
    backDescription: String = "",
) {
    val settled by remember(scroll) { derivedStateOf { scroll.titleProgress >= 1f } }
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val layoutSign = if (isRtl) -1f else 1f
    // The arrow, not its touch target, lines up with the title.
    val touchOverhang = (V2Spacing.touchTarget - BackArrow) / 2
    val typography = LauncherTheme.typography
    val barScale = typography.pageBarTitle.fontSize.value / typography.pageTitleCompact.fontSize.value
    // The arrow's touch target starts here, and the title's start edge beside it.
    val arrowStart = V2Spacing.pageMargin + V2Spacing.pageTitleInset - touchOverhang
    val titleStart = arrowStart + V2Spacing.touchTarget
    // The bar's title box has the same width as the big title's reserved box, so it wraps the same
    // way; at rest it shifts onto that box, mirroring in RTL so it moves beside the arrow there.
    val restShiftX = with(density) { (touchOverhang - V2Spacing.touchTarget).toPx() } * layoutSign
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(V2Spacing.touchTarget),
    ) {
        val titleWidth = maxWidth - (V2Spacing.pageMargin + V2Spacing.pageTitleInset) * 2
        V2BackButton(
            onClick = onBack,
            contentDescription = backDescription,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = arrowStart),
        )
        val scope = rememberCoroutineScope()
        val toTop = stringResource(R.string.v2_scroll_to_top)
        Text(
            text = title.uppercase(),
            style = typography.pageTitleCompact,
            color = LauncherTheme.colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = titleStart)
                .requiredWidth(titleWidth)
                .graphicsLayer {
                    val progress = scroll.titleProgress
                    val scale = scroll.titleScale(progress, barScale)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, 0.5f)
                    translationX = scroll.titleShift(progress, restShiftX)
                    translationY = scroll.titleShift(progress, scroll.titleTravel)
                }
                .then(
                    if (settled) {
                        Modifier.v2NamedButton(
                            label = toTop,
                            onClickAction = { scope.launch { scroll.scrollToTop() } },
                            indication = null,
                        )
                    } else {
                        Modifier.clearAndSetSemantics {}
                    },
                ),
        )
    }
}

/**
 * The space the title takes in the page's scrolled content, then [V2Spacing.pageTitleBottomGap]
 * whatever comes next. The title itself is drawn by [V2PageBar] and morphs into the bar; this
 * reserves its rest height, including the bar's inset, and keeps the big title as the page's
 * heading for screen readers.
 */
@Composable
fun V2PageBigTitle(title: String, scroll: V2PageScroll, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = V2Spacing.pageTitleBottomGap)) {
        Spacer(Modifier.height(V2Spacing.pageTopPadding + V2Spacing.touchTarget + V2Spacing.backTitleGap))
        V2PageTitle(
            title = title,
            compact = true,
            maxLines = 2,
            modifier = Modifier
                .onSizeChanged { size -> scroll.titleHeightPx = size.height }
                .padding(horizontal = V2Spacing.pageTitleInset)
                .graphicsLayer { alpha = 0f },
        )
    }
}

/**
 * One line in two inks: [ink] across the span of x positions [inkSpan] returns, [rest] either side of
 * it. The span is read while drawing, so moving it neither recomposes nor lays the text out again.
 */
@Composable
internal fun V2TwoInkText(
    text: String,
    style: TextStyle,
    ink: Color,
    rest: Color,
    inkSpan: DrawScope.() -> ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
) {
    val pass = remember { InkPass() }
    BasicText(
        text = text,
        style = style,
        // Asked again on each drawContent() below, so one text layout draws in either ink.
        color = { if (pass.isInked) ink else rest },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.drawWithContent {
            val span = inkSpan()
            val start = span.start.coerceIn(0f, size.width)
            val end = span.endInclusive.coerceIn(0f, size.width)
            if (start > 0f || end < size.width) {
                pass.isInked = false
                clipRect(left = start, right = end, clipOp = ClipOp.Difference) { this@drawWithContent.drawContent() }
            }
            if (end > start) {
                pass.isInked = true
                clipRect(left = start, right = end) { this@drawWithContent.drawContent() }
            }
        },
    )
}

/** Which ink [V2TwoInkText] is drawing now; written and read inside one draw, so it is not state. */
private class InkPass {
    var isInked = false
}

/** The 26 dp gesture area the design boards draw at the bottom of a screen. */
@Composable
fun V2GestureBar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(V2Spacing.gestureBarHeight),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(V2Spacing.gestureHandleWidth, V2Spacing.gestureHandleHeight)
                .background(LauncherTheme.colors.text3, RoundedCornerShape(50)),
        )
    }
}

/** One font preview tile, 92 high with a selected outline and a tracked uppercase name. */
@Composable
fun V2FontTile(
    name: String,
    sample: String,
    fontFamily: FontFamily,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.group
    val selection = rememberV2StateFraction(selected)
    val density = LocalDensity.current
    val outlinePx = with(density) { V2Spacing.radioOutline.toPx() }
    Column(
        modifier = modifier
            .heightIn(min = V2Spacing.fontTileHeight)
            .v2PressScale()
            .clip(shape)
            .background(colors.tile, shape)
            .drawBehind {
                val progress = selection.value
                if (progress > 0f) {
                    val strokeWidth = outlinePx * progress
                    val inset = strokeWidth / 2f
                    val baseCorner = shape.topStart.toPx(size, this)
                    drawRoundRect(
                        color = colors.text,
                        alpha = progress,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - strokeWidth, size.height - strokeWidth),
                        cornerRadius = CornerRadius(
                            (baseCorner - inset).coerceAtLeast(0f),
                            (baseCorner - inset).coerceAtLeast(0f),
                        ),
                        style = Stroke(width = strokeWidth),
                    )
                }
            }
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = V2FocusRing(shape),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = V2Spacing.fontTilePaddingHorizontal, vertical = V2Spacing.fontTilePaddingVertical),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = sample,
            style = typography.fontSample.copy(fontFamily = fontFamily),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(
            text = name.uppercase(),
            style = typography.section,
            // Turns with the outline, in the same draw.
            color = { lerp(colors.text2, colors.text, selection.value) },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(name) },
        )
    }
}

/** The row of two font preview tiles drawn on the Appearance page. */
@Composable
fun V2FontTilesRow(
    tiles: List<@Composable (Modifier) -> Unit>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.fontTileGap),
    ) {
        tiles.forEach { tile -> tile(Modifier.weight(1f)) }
    }
}
