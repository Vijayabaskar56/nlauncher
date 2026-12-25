package com.vijayabaskar.nlauncher.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.notes.pad.Stack
import com.vijayabaskar.nlauncher.notes.text.onOneLine
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2IconPlate
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SettingsDivider
import com.vijayabaskar.nlauncher.ui.components.V2SettingsGroupCard
import com.vijayabaskar.nlauncher.ui.components.V2SettingsRow
import com.vijayabaskar.nlauncher.ui.components.V2SettingsTrailing
import com.vijayabaskar.nlauncher.ui.components.V2TextField
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import com.vijayabaskar.nlauncher.ui.components.v2NamedButton
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.flow.first

private object CardSizes {
    val corner = 18.dp
    val head = Stack.STEP.dp

    /** The line with the count and the buttons, with the room around it. */
    val foot = 60.dp
    const val LINES = 5
    val rim = 3.dp
    val tick = 22.dp

    /** What stands at the bottom of the page: New and the search field, or the tools. */
    val low = 56.dp
    val tools = 72.dp
}

/** The most of a card's head that the note's age takes. */
private const val AGE_PART = 0.5f

/** From this many notes on, there is a search field. */
private const val SEARCH_FROM = 8

/** Every note as a card of one stack, to open, search or pick. */
@Composable
internal fun AllNotes(viewModel: NotesViewModel, grow: Grow, bottom: Dp, onShare: (List<Note>) -> Unit, modifier: Modifier = Modifier) {
    val cards = viewModel.cards
    val picked = viewModel.picked
    val searches = viewModel.query.isNotBlank()
    val now = remember(cards) { viewModel.now() }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            val header = Modifier.graphicsLayer { alpha = if (grow.isMoving) 1 - grow.part else 1f }
            if (picked == null) Header(header, onPick = if (viewModel.written.isEmpty()) null else ({ viewModel.startPicking() })) else PickingBar(viewModel, picked.ids.size, header)
            Rack(viewModel, cards, now, grow, clear = bottom + CardSizes.low + V2Spacing.stackGap * 3, Modifier.weight(1f).padding(top = 4.dp))
        }
        val low = Modifier.align(Alignment.BottomCenter)
        if (picked != null) {
            Tools(viewModel, picked.ids, onShare, low.fadesCards().padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = FadeRoom, bottom = bottom + V2Spacing.stackGap))
        } else {
            LowBar(viewModel, bottom, hasSearch = searches || viewModel.query.isNotEmpty() || viewModel.written.size >= SEARCH_FROM, modifier = low)
        }
    }
}

@Composable
private fun Header(modifier: Modifier, onPick: (() -> Unit)?) {
    Row(modifier.then(PageBar), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.notes_title),
            style = LauncherTheme.typography.pageTitleCompact.copy(fontSize = 30.sp, lineHeight = 35.sp),
            color = LauncherTheme.colors.text,
            modifier = Modifier.weight(1f).padding(start = V2Spacing.pageMargin).semantics { heading() },
        )
        if (onPick != null) WordButton(stringResource(R.string.pick_start), onPick)
    }
}

@Composable
private fun PickingBar(viewModel: NotesViewModel, count: Int, modifier: Modifier) {
    Row(modifier.then(PageBar), verticalAlignment = Alignment.CenterVertically) {
        V2IconButton(V2Glyphs.Close, stringResource(R.string.pick_stop), onClick = viewModel::endPicking)
        Text(
            text = if (count == 0) stringResource(R.string.pick_none) else stringResource(R.string.pick_count, count),
            style = LauncherTheme.typography.title,
            color = LauncherTheme.colors.text,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        val hasAll = viewModel.picked?.hasAll(viewModel.cards) == true
        WordButton(stringResource(if (hasAll) R.string.pick_clear else R.string.pick_all), viewModel::togglePickedAll)
    }
}

@Composable
private fun WordButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.height(V2Spacing.touchTarget).v2PressScale().v2NamedButton(label, onClick).padding(horizontal = V2Spacing.pageMargin),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = LauncherTheme.typography.button, color = LauncherTheme.colors.text) }
}

/** How tall each open card is, in dp. Measured when first asked for. */
private class CardHeights(private val cards: List<Note>, private val query: String, private val measurer: TextMeasurer, private val style: TextStyle, private val width: Int, private val density: Density) {
    private val known = arrayOfNulls<Float>(cards.size)

    operator fun get(index: Int): Float = known[index] ?: with(density) {
        val lines = measurer.measure(cards[index].peek(query), style, constraints = Constraints(maxWidth = width.coerceAtLeast(1)), maxLines = CardSizes.LINES)
        (CardSizes.head + lines.size.height.toDp() + CardSizes.foot).value
    }.also { height -> known[index] = height }
}

/** The cards. Where each stands follows from the scroll while they are placed, so scrolling composes only cards that come into sight. */
@Composable
private fun Rack(viewModel: NotesViewModel, cards: List<Note>, now: Long, grow: Grow, clear: Dp, modifier: Modifier) {
    val density = LocalDensity.current
    val step = with(density) { Stack.STEP.dp.toPx() }
    val open = remember { cards.indexOfFirst { note -> note.id == viewModel.openNote?.id } }
    val scroll = rememberScrollState((max(0, open) * step).roundToInt())
    val query = viewModel.query
    // Another search starts at the top.
    var searched by remember { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (query != searched) scroll.scrollTo(0)
        searched = query
    }
    var width by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    var afterHeight by remember { mutableIntStateOf(0) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val measurer = rememberTextMeasurer()
    val style = peekStyle()
    val inset = with(density) { (V2Spacing.pageMargin + V2Spacing.pageRowPadding).roundToPx() * 2 }
    val heights = remember(cards, query, measurer, style, width, density) { CardHeights(cards, query, measurer, style, width - inset, density) }
    val stack = remember(heights) { Stack(cards.size, heights::get) }

    /** Past the last card, the whole stack goes up with the page. */
    fun past(): Int = max(0, scroll.value - (max(0, cards.size - 1) * step).roundToInt())

    fun Density.cardAt(index: Int): Rect {
        val top = stack.tops(stack.reached(scroll.value.toDp().value), index..index)[0].dp.toPx() - past()
        val side = V2Spacing.pageMargin.toPx()
        return Rect(bounds.left + side, bounds.top + top, bounds.right - side, bounds.top + top + heights[index].dp.toPx())
    }
    // The heights of the first composition were measured before the width was known.
    val placeOfOpen by rememberUpdatedState { with(density) { cardAt(open) } }
    val measuredWidth by rememberUpdatedState(width)
    LaunchedEffect(Unit) {
        if (open in cards.indices) snapshotFlow { !bounds.isEmpty && measuredWidth > 0 }.first { it }
        grow.shrink(if (open in cards.indices) placeOfOpen() else null)
    }

    val snap = rememberSnapFlingBehavior(remember(scroll, stack, step) { CardSnap(scroll, stack, step) })
    val sight by remember(stack, density) {
        derivedStateOf { with(density) { stack.inSight(scroll.value.toDp().value, height.toDp().value) } }
    }
    val front by remember(stack, density) { derivedStateOf { with(density) { stack.front(scroll.value.toDp().value) } } }
    Box(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates -> bounds = coordinates.boundsInRoot() }
            .layout { measurable, constraints ->
                width = constraints.maxWidth
                height = constraints.maxHeight
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .clipToBounds()
            .verticalScroll(scroll, overscrollEffect = null, flingBehavior = snap),
    ) {
        Layout(
            content = {
                for (index in sight) {
                    val note = cards.getOrNull(index) ?: continue
                    key(note.id) {
                        Card(
                            viewModel = viewModel,
                            note = note,
                            query = query,
                            age = if (note.id == viewModel.openNote?.id) stringResource(R.string.card_current) else openedWords(ageOf(note.openedAt, now)),
                            isFront = index == front,
                            showsAll = index == front || index == cards.lastIndex,
                            shown = {
                                val at = stack.reached(scroll.value.toDp().value)
                                val toNext = if (index == cards.lastIndex) null else stack.tops(at, index..index + 1).let { (own, next) -> next - own }
                                stack.shown(index, toNext).dp.toPx()
                            },
                            onOpen = {
                                grow.open(with(density) { cardAt(index) })
                                viewModel.showPage(note.id)
                            },
                        )
                    }
                }
                After(viewModel, isEmpty = cards.isEmpty())
            },
        ) { measurables, constraints ->
            val side = V2Spacing.pageMargin.roundToPx()
            val wide = constraints.maxWidth - side * 2
            val shown = sight
            val placed = measurables.dropLast(1).mapIndexed { place, card ->
                card.measure(Constraints.fixed(wide, heights[shown.first + place].dp.roundToPx()))
            }
            val after = measurables.last().measure(Constraints(minWidth = wide, maxWidth = wide))
            val range = stack.range(height.toDp().value, after.height.toDp().value, clear.value).dp.roundToPx()
            layout(constraints.maxWidth, height + range) {
                val reached = stack.reached(scroll.value.toDp().value)
                val stands = scroll.value - past()
                if (placed.isNotEmpty()) {
                    val tops = stack.tops(reached, shown)
                    placed.forEachIndexed { place, card -> card.place(side, stands + tops[place].dp.roundToPx()) }
                }
                after.place(side, stands + stack.end(reached).dp.roundToPx())
            }
        }
    }
}

/** Lets a fling run its course, and settles on the nearest card. */
private class CardSnap(private val scroll: ScrollState, private val stack: Stack, private val step: Float) : SnapLayoutInfoProvider {
    private fun settled(at: Float) = stack.settled(at / step * Stack.STEP) / Stack.STEP * step

    override fun calculateApproachOffset(velocity: Float, decayOffset: Float): Float {
        val last = max(0, stack.count - 1) * step
        return if (scroll.value + decayOffset >= last) decayOffset else max(0f, abs(decayOffset) - step) * decayOffset.sign
    }

    override fun calculateSnapOffset(velocity: Float): Float {
        // What is left of a fling carries on to the card ahead.
        val ahead = if (abs(velocity) < CARRIES) 0f else step / 2 * velocity.sign
        return (settled(max(0f, scroll.value + ahead)) - scroll.value).coerceIn(-scroll.value.toFloat(), (scroll.maxValue - scroll.value).toFloat())
    }

    private companion object {
        /** In pixels a second. */
        const val CARRIES = 200f
    }
}

@Composable
private fun peekStyle(): TextStyle = LauncherTheme.typography.title.copy(fontSize = 16.sp, lineHeight = 24.sp)

@Composable
private fun Card(
    viewModel: NotesViewModel,
    note: Note,
    query: String,
    age: String,
    isFront: Boolean,
    showsAll: Boolean,
    shown: Density.() -> Float,
    onOpen: () -> Unit,
) {
    val colors = LauncherTheme.colors
    val haptic = LocalHapticFeedback.current
    val picked = viewModel.picked
    val isPicked = picked != null && note.id in picked.ids
    val ink = if (isPicked || (isFront && picked == null)) colors.text else colors.text2
    val ground = if (isPicked) colors.tile2 else colors.tile
    val title = note.title.ifEmpty { stringResource(R.string.note_picture_only) }
    val onClick = { if (viewModel.picked == null) onOpen() else viewModel.togglePicked(note.id) }
    val onHold = {
        haptic.performV2Haptic(V2HapticType.Lift)
        if (viewModel.picked == null) viewModel.startPicking(note.id) else viewModel.togglePicked(note.id)
    }
    val pinLabel = stringResource(if (note.pinned) R.string.action_unpin else R.string.action_pin)
    val tearLabel = stringResource(R.string.action_tear_off)
    val deleteLabel = stringResource(R.string.action_delete)
    val pickLabel = stringResource(R.string.pick_start)
    val spoken = listOfNotNull(title, age, stringResource(R.string.card_pinned).takeIf { note.pinned }).joinToString()
    Box(
        Modifier
            .drawWithContent {
                val corner = CornerRadius(CardSizes.corner.toPx())
                val rim = CardSizes.rim.toPx()
                clipRect(top = -rim, bottom = shown()) {
                    drawRoundRect(colors.bg, Offset(0f, -rim), size, corner)
                    drawRoundRect(ground, cornerRadius = corner)
                    this@drawWithContent.drawContent()
                }
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .combinedClickable(interactionSource = null, indication = null, onLongClick = onHold, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    if (picked == null) {
                        role = Role.Button
                        customActions = listOf(
                            CustomAccessibilityAction(pinLabel) { viewModel.togglePins(setOf(note.id)); true },
                            CustomAccessibilityAction(tearLabel) { viewModel.tearOff(setOf(note.id)); true },
                            CustomAccessibilityAction(deleteLabel) { viewModel.delete(note.id); true },
                        )
                    } else {
                        role = Role.Checkbox
                        toggleableState = ToggleableState(isPicked)
                    }
                    onClick { onClick(); true }
                    onLongClick(pickLabel) { onHold(); true }
                },
        ) {
            Row(
                Modifier.fillMaxWidth().height(CardSizes.head).padding(horizontal = V2Spacing.pageRowPadding),
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (picked != null) Tick(isPicked, Modifier.padding(end = 6.dp))
                Text(lit(nearMatch(title, query), query), style = LauncherTheme.typography.title, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (note.pinned) V2Icon(NoteGlyphs.Pin, V2Spacing.iconSmall, ink)
                Text(
                    text = age,
                    style = LauncherTheme.typography.subtitle,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // In very large type it would leave no room for the title.
                    modifier = Modifier.layout { words, constraints ->
                        val placed = words.measure(constraints.copy(maxWidth = (constraints.maxWidth * AGE_PART).roundToInt()))
                        layout(placed.width, placed.height) { placed.place(0, 0) }
                    },
                )
            }
            Text(
                text = lit(note.peek(query), query),
                style = peekStyle(),
                color = colors.text2,
                maxLines = CardSizes.LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = V2Spacing.pageRowPadding),
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = V2Spacing.pageRowPadding, end = V2Spacing.stackGap, bottom = 6.dp).height(V2Spacing.touchTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = characters(note.doc.characterCount),
                style = LauncherTheme.typography.data,
                color = colors.text2,
                modifier = Modifier.weight(1f).clearAndSetSemantics { },
            )
            // The next card covers the buttons of the others.
            if (picked == null && showsAll) {
                V2IconButton(if (note.pinned) NoteGlyphs.Unpin else NoteGlyphs.Pin, pinLabel, onClick = { viewModel.togglePins(setOf(note.id)) }, tint = ink)
                V2IconButton(V2Glyphs.Trash, deleteLabel, onClick = { viewModel.delete(note.id) }, tint = ink)
            }
        }
    }
}

@Composable
private fun Tick(isOn: Boolean, modifier: Modifier = Modifier) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.pill
    Box(
        modifier.size(CardSizes.tick).then(if (isOn) Modifier.background(colors.inverse, shape) else Modifier.border(V2Spacing.radioOutline, colors.text3, shape)),
        contentAlignment = Alignment.Center,
    ) { if (isOn) V2Icon(V2Glyphs.Check, 14.dp, colors.onInverse) }
}

/** [text] with what was searched for in bold. */
@Composable
private fun lit(text: String, query: String): AnnotatedString {
    val bright = SpanStyle(color = LauncherTheme.colors.text, fontWeight = FontWeight.Bold)
    return remember(text, query, bright) {
        buildAnnotatedString {
            append(text)
            for (match in matchesIn(text, query)) addStyle(bright, match.first, match.last + 1)
        }
    }
}

/** Under the last card: the two piles that are off the pad, or that there is nothing. */
@Composable
private fun After(viewModel: NotesViewModel, isEmpty: Boolean) {
    val query = viewModel.query.trim()
    Column(verticalArrangement = Arrangement.spacedBy(V2Spacing.pageMargin)) {
        if (isEmpty) {
            Box(Modifier.padding(top = 40.dp)) {
                if (query.isEmpty()) {
                    V2Message(stringResource(R.string.notes_empty), actionLabel = stringResource(R.string.note_new), onAction = { viewModel.startNote() })
                } else {
                    V2Message(stringResource(R.string.notes_none_found, query), actionLabel = stringResource(R.string.notes_start_one), onAction = { viewModel.startNote(query) })
                }
            }
        }
        val torn = viewModel.torn.size
        val deleted = viewModel.trash.size
        if (viewModel.picked == null && query.isEmpty() && torn + deleted > 0) {
            V2SettingsGroupCard {
                if (torn > 0) PileRow(NoteGlyphs.Pile, stringResource(R.string.torn_title), torn) { viewModel.sheet = NotesSheet.TornOff }
                if (torn > 0 && deleted > 0) V2SettingsDivider()
                if (deleted > 0) PileRow(V2Glyphs.Trash, stringResource(R.string.trash_title), deleted) { viewModel.sheet = NotesSheet.Trash }
            }
        }
    }
}

@Composable
private fun PileRow(glyph: androidx.compose.ui.graphics.vector.ImageVector, title: String, count: Int, onClick: () -> Unit) {
    V2SettingsRow(
        title = title,
        leading = { V2Icon(glyph, V2Spacing.pageGlyph, LauncherTheme.colors.text) },
        value = count.toString(),
        trailing = V2SettingsTrailing.ValueOnly,
        onClick = onClick,
    )
}

/** The room over what stands at the bottom, where the cards fade out. */
private val FadeRoom = 28.dp

@Composable
private fun Modifier.fadesCards(): Modifier {
    val ground = LauncherTheme.colors.bg
    return drawBehind { drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.45f to ground)) }
}

@Composable
private fun LowBar(viewModel: NotesViewModel, bottom: Dp, hasSearch: Boolean, modifier: Modifier) {
    val focus = LocalFocusManager.current
    Row(
        modifier
            .fillMaxWidth()
            .then(if (hasSearch) Modifier.fadesCards() else Modifier)
            .padding(start = V2Spacing.pageMargin, end = V2Spacing.pageMargin, top = if (hasSearch) FadeRoom else 0.dp, bottom = bottom + V2Spacing.stackGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (hasSearch) {
            V2TextField(
                value = viewModel.query,
                onValueChange = { viewModel.query = it.onOneLine() },
                placeholder = stringResource(R.string.notes_search),
                leading = { V2Icon(V2Glyphs.Search, V2Spacing.pageGlyph, LauncherTheme.colors.text2) },
                trailing = if (viewModel.query.isEmpty()) null else ({
                    V2IconButton(V2Glyphs.Close, stringResource(R.string.notes_search_clear), onClick = { viewModel.query = "" }, tint = LauncherTheme.colors.text2)
                }),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        V2IconButton(
            V2Glyphs.Plus, stringResource(R.string.note_new), onClick = { viewModel.startNote() },
            plate = V2IconPlate.Inverse, plateSize = CardSizes.low, glyphSize = V2Spacing.pageGlyph,
        )
    }
}

/** What can be done to the picked notes. */
@Composable
private fun Tools(viewModel: NotesViewModel, ids: Set<String>, onShare: (List<Note>) -> Unit, modifier: Modifier) {
    val unpins = viewModel.picked?.unpins(viewModel.written) == true
    Row(
        modifier.fillMaxWidth().height(CardSizes.tools).background(LauncherTheme.colors.tile2, LauncherTheme.shapes.pill),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isOn = ids.isNotEmpty()
        Tool(if (unpins) NoteGlyphs.Unpin else NoteGlyphs.Pin, stringResource(if (unpins) R.string.action_unpin else R.string.action_pin), isOn, Modifier.weight(1f)) { viewModel.togglePins(ids) }
        Tool(V2Glyphs.Send, stringResource(R.string.action_share), isOn, Modifier.weight(1f)) { onShare(viewModel.written.filter { note -> note.id in ids }) }
        Tool(NoteGlyphs.Pile, stringResource(R.string.action_tear_off), isOn, Modifier.weight(1f)) { viewModel.tearOff(ids) }
        Tool(V2Glyphs.Trash, stringResource(R.string.action_delete), isOn, Modifier.weight(1f)) { viewModel.deletePicked() }
    }
}

@Composable
private fun Tool(glyph: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .height(CardSizes.tools)
            .v2PressScale(enabled)
            .v2NamedButton(label, onClick, enabled = enabled)
            .graphicsLayer { alpha = if (enabled) 1f else V2Spacing.disabledAlpha },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        V2Icon(glyph, V2Spacing.pageGlyph, LauncherTheme.colors.text)
        Text(label, style = LauncherTheme.typography.subtitle.copy(fontSize = 13.sp, lineHeight = 18.sp), color = LauncherTheme.colors.text, maxLines = 1)
    }
}
