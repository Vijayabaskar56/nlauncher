package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.SettingRow
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import com.vijayabaskar.nlauncher.ui.components.V2CollapsedHeaderGap
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PageBar
import com.vijayabaskar.nlauncher.ui.components.V2PageBigTitle
import com.vijayabaskar.nlauncher.ui.components.V2PageHeader
import com.vijayabaskar.nlauncher.ui.components.rememberV2PageScroll
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import kotlin.math.roundToInt

/** How far scrolled content fades out at the page's top and bottom edges. */
private val FadeEdge = 28.dp

/** A settings page's header, with the space under it. */
@Composable
internal fun SettingsPageHeader(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    V2PageHeader(title = title, onBack = onBack, modifier = modifier)
}

/**
 * A scrolling settings page: the header, then [content] on the page ground. Content fades out at
 * whichever edge has more to scroll to, instead of being cut flat. With [onBack], the arrow stays
 * pinned and the big title scrolls under its bar, which then shows a small title and a hairline. An
 * item [pinned] with [pin] stays in sight under that bar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsScrollPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    pin: SettingsPin? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (onBack != null) {
        SettingsDetailPage(title = title, onBack = onBack, state = scrollState, modifier = modifier) { bigTitle ->
            CompositionLocalProvider(LocalBringIntoViewSpec provides (pin ?: LocalBringIntoViewSpec.current)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .settingsFadingEdges(scrollState, fadesTop = false)
                        .verticalScroll(scrollState)
                        .padding(horizontal = V2Spacing.pageMargin),
                ) {
                    bigTitle()
                    content()
                    Spacer(Modifier.height(V2Spacing.pageTailSection))
                }
            }
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg)
            .settingsFadingEdges(scrollState)
            .verticalScroll(scrollState)
            .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = V2Spacing.pageTopPadding),
    ) {
        SettingsPageHeader(title = title, onBack = onBack)
        content()
        Spacer(Modifier.height(V2Spacing.pageTailSection))
    }
}

/**
 * A page with a pinned [V2PageBar] over [content], which scrolls with [state] and puts the big title
 * it is given first in what it scrolls; the palette editor scrolls its own content this way. The
 * arrow and the big title sit where [SettingsPageHeader] puts them. What scrolls ends flat at the bar:
 * give its [settingsFadingEdges] no top fade.
 */
@Composable
internal fun SettingsDetailPage(
    title: String,
    onBack: () -> Unit,
    state: ScrollableState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(bigTitle: @Composable () -> Unit) -> Unit,
) {
    val scroll = rememberV2PageScroll(state)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg)
            .nestedScroll(scroll.settle)
            .padding(top = V2Spacing.pageTopPadding),
    ) {
        V2PageBar(title = title, onBack = onBack, scroll = scroll)
        content { V2PageBigTitle(title = title, scroll = scroll) }
    }
}

/**
 * Fades content to transparent at an edge that has more to scroll to. The fade grows with the first
 * [edge] of scrolling, so it never snaps on. Without [fadesTop] the top edge cuts flat, for a page
 * under a [V2PageBar]. Put it before the scroll modifier.
 */
internal fun Modifier.settingsFadingEdges(state: ScrollableState, edge: Dp = FadeEdge, fadesTop: Boolean = true): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val edgePx = edge.toPx().coerceAtMost(size.height / 2)
            if (edgePx <= 0f) return@drawWithContent
            val topFade = if (fadesTop) (state.hiddenAbovePx() / edgePx).coerceIn(0f, 1f) else 0f
            val bottomFade = (state.hiddenBelowPx() / edgePx).coerceIn(0f, 1f)
            if (topFade > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 1f - topFade),
                        1f to Color.Black,
                        startY = 0f,
                        endY = edgePx,
                    ),
                    size = Size(size.width, edgePx),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (bottomFade > 0f) {
                val top = size.height - edgePx
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black,
                        1f to Color.Black.copy(alpha = 1f - bottomFade),
                        startY = top,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, edgePx),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

/** The most of a page a [pinned] item may cover. On a shorter one, as on its side, it scrolls away. */
private const val MaxPinnedShare = 0.4f

/**
 * Where the one [pinned] item of a page that scrolls with [scroll] rests, and how far it is held back.
 * As the page's [BringIntoViewSpec] it brings a focused row out from under that item, not just on screen.
 */
@Stable
@OptIn(ExperimentalFoundationApi::class)
internal class SettingsPin(private val scroll: ScrollState) : BringIntoViewSpec {
    private var top by mutableIntStateOf(0)
    private var height by mutableIntStateOf(0)

    /** The space kept between the page's bar and the item. */
    var gap by mutableIntStateOf(0)
        private set

    private val holds: Boolean get() = height > 0 && height <= scroll.viewportSize * MaxPinnedShare

    /** What it covers at the top of the page once it is held. */
    val coveredHeight: Int get() = if (holds) gap + height else 0

    /** How far it has to move down its page to stay in sight. */
    val shift: Int get() = if (holds) (scroll.value - (top - gap)).coerceAtLeast(0) else 0

    fun placedAt(top: Int, height: Int, gap: Int) {
        this.top = top
        this.height = height
        this.gap = gap
    }

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        super.calculateScrollDistance(offset - coveredHeight, size, containerSize - coveredHeight)
}

/**
 * Keeps this, the first item of its page, in sight under the bar: it scrolls up with the big title, comes
 * to rest where the collapsed header leaves it, and the rest of the page goes on under it.
 */
@Composable
internal fun Modifier.pinned(pin: SettingsPin): Modifier {
    val ground = LauncherTheme.colors.bg
    val gap = with(LocalDensity.current) { V2CollapsedHeaderGap.roundToPx() }
    return this
        .zIndex(1f)
        .onPlaced { coordinates -> pin.placedAt(coordinates.positionInParent().y.roundToInt(), coordinates.size.height, gap) }
        .graphicsLayer { translationY = pin.shift.toFloat() }
        .drawBehind {
            if (pin.shift == 0) return@drawBehind
            val fade = V2Spacing.pageGroupGap.toPx()
            drawRect(ground, topLeft = Offset(0f, -pin.gap.toFloat()), size = Size(size.width, pin.gap + size.height))
            drawRect(
                brush = Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)), startY = size.height, endY = size.height + fade),
                topLeft = Offset(0f, size.height),
                size = Size(size.width, fade),
            )
        }
}

/** How much content is scrolled off the top, or "plenty" where the state cannot say. */
private fun ScrollableState.hiddenAbovePx(): Float = when {
    !canScrollBackward -> 0f
    this is ScrollState -> value.toFloat()
    this is LazyListState && firstVisibleItemIndex == 0 -> firstVisibleItemScrollOffset.toFloat()
    else -> Float.MAX_VALUE
}

/** How much content is still below the bottom edge, or "plenty" where the state cannot say. */
private fun ScrollableState.hiddenBelowPx(): Float {
    if (!canScrollForward) return 0f
    if (this is ScrollState) return (maxValue - value).toFloat()
    if (this !is LazyListState) return Float.MAX_VALUE
    val last = layoutInfo.visibleItemsInfo.lastOrNull() ?: return Float.MAX_VALUE
    if (last.index < layoutInfo.totalItemsCount - 1) return Float.MAX_VALUE
    return (last.offset + last.size - layoutInfo.viewportEndOffset + layoutInfo.afterContentPadding).toFloat()
}

/**
 * One rounded card of settings rows. Rows sit apart by a thin cut of the page ground. [link] is the
 * card's own page in search, for a card that has one nearer than the page's ([LocalSettingsLink]).
 */
@Composable
internal fun SettingsCard(modifier: Modifier = Modifier, link: String? = null, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalSettingsLink provides (link ?: LocalSettingsLink.current)) {
        V2SettingsGroupCard(modifier = modifier, content = content)
    }
}

/** The space between two cards. */
@Composable
internal fun SettingsCardGap() {
    Spacer(Modifier.height(V2Spacing.pageGroupGap))
}

/**
 * The label over a card, read as a heading. [isFirst] is for the label right under the page title,
 * which has its own space above.
 */
@Composable
internal fun SettingsSectionLabel(title: String, modifier: Modifier = Modifier, isFirst: Boolean = false) {
    V2SectionLabelRow(
        title = title,
        tone = V2SectionTone.Page,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (isFirst) 0.dp else V2Spacing.cardGap),
    )
}

/** A settings row's leading glyph, in the line style every row shares. */
@Composable
internal fun SettingsRowIcon(row: SettingRow, tint: Color = LauncherTheme.colors.text) {
    V2Icon(SettingRowGlyphs.forRow(row), V2Spacing.pageGlyph, tint)
}

/** The cut between two rows of a [SettingsCard]. */
@Composable
internal fun SettingsDivider() {
    V2SettingsDivider()
}
