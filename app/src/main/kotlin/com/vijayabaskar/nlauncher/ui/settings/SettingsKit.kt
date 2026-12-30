package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.vijayabaskar.nlauncher.ui.components.V2ProgressiveBlurBottomBand
import com.vijayabaskar.nlauncher.ui.components.V2ProgressiveBlurTopBand
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.rememberV2PageScroll
import com.vijayabaskar.nlauncher.ui.components.v2ProgressiveBlurEdges
import kotlin.math.roundToInt

/** A settings page's header, with the space under it. */
@Composable
internal fun SettingsPageHeader(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    V2PageHeader(title = title, onBack = onBack, modifier = modifier)
}

/**
 * The status bar's height over a Settings page. A page draws its ground under the status bar and
 * scrolls its content beneath it, so the top edge's blur reaches the screen's top; it puts this
 * much space above its header itself.
 */
internal val LocalSettingsTopInset = compositionLocalOf { 0.dp }

/** The navigation bar's height under a Settings page, which scrolls its content beneath it too. */
internal val LocalSettingsBottomInset = compositionLocalOf { 0.dp }

/**
 * Blurs a Settings page's content where it scrolls under either system bar, with bands that reach
 * the screen's edges. [topBand] is the band below the status bar.
 */
@Composable
internal fun Modifier.settingsBlurEdges(state: ScrollableState, topBand: Dp = V2ProgressiveBlurTopBand): Modifier =
    v2ProgressiveBlurEdges(
        state,
        topBand = LocalSettingsTopInset.current + topBand,
        bottomBand = LocalSettingsBottomInset.current + V2ProgressiveBlurBottomBand,
    )

/** The space after a page's last row, which also keeps it clear of the navigation bar. */
@Composable
internal fun SettingsPageTail() {
    Spacer(Modifier.height(V2Spacing.pageTailSection + LocalSettingsBottomInset.current))
}

/**
 * A scrolling settings page: the header, then [content] on the page ground. Content scrolling under
 * the top or bottom edge is progressively blurred and faded into the page ground. With [onBack], the
 * arrow stays pinned and the title morphs into the bar beside it. An item [pinned] with [pin] stays
 * in sight under that bar.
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
    val topInset = LocalSettingsTopInset.current
    if (onBack != null) {
        SettingsDetailPage(title = title, onBack = onBack, state = scrollState, modifier = modifier) { bigTitle ->
            // A pinned item rests under the bar's gap, so the top band covers that gap too and
            // eases to clear at the item's top rather than blurring the item itself.
            val topBand = if (pin != null) V2ProgressiveBlurTopBand + V2CollapsedHeaderGap else V2ProgressiveBlurTopBand
            CompositionLocalProvider(LocalBringIntoViewSpec provides (pin ?: LocalBringIntoViewSpec.current)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .settingsBlurEdges(scrollState, topBand = topBand)
                        .verticalScroll(scrollState)
                        .padding(horizontal = V2Spacing.pageMargin),
                ) {
                    bigTitle()
                    content()
                    SettingsPageTail()
                }
            }
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg)
            .settingsBlurEdges(scrollState)
            .verticalScroll(scrollState)
            .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = topInset + V2Spacing.pageTopPadding),
    ) {
        SettingsPageHeader(title = title, onBack = onBack)
        content()
        SettingsPageTail()
    }
}

/**
 * A page with a pinned [V2PageBar] over [content], which scrolls with [state] and puts the big title
 * it is given first in what it scrolls; the palette editor scrolls its own content this way. The
 * arrow and the big title sit where [SettingsPageHeader] puts them. The content runs under the bar,
 * so give its [v2ProgressiveBlurEdges] both edges.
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
    val topInset = LocalSettingsTopInset.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherTheme.colors.bg)
            .nestedScroll(scroll.settle),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            content {
                Column {
                    Spacer(Modifier.height(topInset))
                    V2PageBigTitle(title = title, scroll = scroll)
                }
            }
        }
        V2PageBar(
            title = title,
            onBack = onBack,
            scroll = scroll,
            modifier = Modifier.align(Alignment.TopStart).padding(top = topInset + V2Spacing.pageTopPadding),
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
    private var header by mutableIntStateOf(0)

    /** The space from the page's top to the item once held: under the bar and its gap. */
    var gap by mutableIntStateOf(0)
        private set

    private val holds: Boolean get() = height > 0 && height <= (scroll.viewportSize - header) * MaxPinnedShare

    /** What it covers at the top of the page once it is held. */
    val coveredHeight: Int get() = if (holds) gap + height else 0

    /** How far it has to move down its page to stay in sight. */
    val shift: Int get() = if (holds) (scroll.value - (top - gap)).coerceAtLeast(0) else 0

    fun placedAt(top: Int, height: Int, gap: Int, header: Int) {
        this.top = top
        this.height = height
        this.gap = gap
        this.header = header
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
    val density = LocalDensity.current
    val topInset = LocalSettingsTopInset.current
    val barBottom = with(density) { (topInset + V2Spacing.pageTopPadding + V2Spacing.touchTarget).roundToPx() }
    val gap = with(density) { (topInset + V2Spacing.pageTopPadding + V2Spacing.touchTarget + V2CollapsedHeaderGap).roundToPx() }
    return this
        .zIndex(1f)
        .onPlaced { coordinates -> pin.placedAt(coordinates.positionInParent().y.roundToInt(), coordinates.size.height, gap, barBottom) }
        .graphicsLayer { translationY = pin.shift.toFloat() }
        .drawBehind {
            if (pin.shift == 0) return@drawBehind
            val fade = V2Spacing.pageGroupGap.toPx()
            val cover = (pin.gap - barBottom).coerceAtLeast(0)
            val margin = V2Spacing.pageMargin.toPx()
            drawRect(
                ground,
                topLeft = Offset(-margin, -cover.toFloat()),
                size = Size(size.width + margin * 2, cover + size.height),
            )
            drawRect(
                brush = Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)), startY = size.height, endY = size.height + fade),
                topLeft = Offset(-margin, size.height),
                size = Size(size.width + margin * 2, fade),
            )
        }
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
