package com.vijayabaskar.nlauncher.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2ActionButton
import com.vijayabaskar.nlauncher.ui.components.V2FillIndication
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2Message
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.currentV2TextLayouts
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import java.time.ZoneId

/** A picture in a row stands 2 dp past the plate's slot on each side, so the texts keep their line. */
private val RowPicture = 44.dp

/** Space over the top line of app tiles, whose circles would otherwise sit close to the card's round corners. */
private val TilesTop = 6.dp
private const val OwnTextLayouts = 24

/** Moves the play button's plate out to where a row's other buttons ended, 8 dp from the card's edge. */
private val PlayButtonOverhang = 10.dp

/** Which words a card row shows besides its result's own. */
internal enum class CardRowWords {
    Plain,

    /** A web search on another engine than the usual one, which its row names. */
    NamesEngine,

    /** One of the places to search after no match: the row names the place, not the query. */
    Elsewhere,
}

/** What a row of the typed list's cards needs besides its result; the same for every keystroke, so rows can skip. */
@Immutable
internal data class CardRow(
    val marks: TitleMarks,
    val words: CardRowWords = CardRowWords.Plain,
)

/** Holds the result a typed row last drew; a plain holder, since swapping it must not recompose. */
private class RowResult(var value: LauncherResult)

/**
 * [result], or the instance this row drew before when the new one draws the same. Typing further
 * re-ranks every match with new highlights, which reach the titles through [TitleMarks] instead,
 * so a row that stays keeps equal parameters and skips recomposing.
 */
@Composable
private fun rememberRowResult(result: LauncherResult): LauncherResult {
    val held = remember { RowResult(result) }
    if (!held.value.drawsSameAs(result)) held.value = result
    return held.value
}

private class LineResults<T : LauncherResult>(var value: List<T>)

/** [rememberRowResult] for a line of several results: the list it drew before while every one of them draws the same. */
@Composable
private fun <T : LauncherResult> rememberLineResults(results: List<T>): List<T> {
    val held = remember { LineResults(results) }
    val before = held.value
    val isSame = before.size == results.size && before.indices.all { index -> before[index].drawsSameAs(results[index]) }
    if (!isSame) held.value = results
    return held.value
}

/** The entries a typed list last drew and the query they were for; plain, since changing them must not recompose. */
private class ShownCards {
    var query: String? = null
    var entries: List<CardEntry>? = null
}

/** Whether a reversed list sits at its anchor, the field: its first row whole at the bottom, and no finger on it. */
private fun LazyListState.restsAtField(): Boolean =
    !isScrollInProgress && firstVisibleItemScrollOffset == 0 && shouldKeepScrollAnchor(firstVisibleItemIndex, previousAnchor = 0)

/**
 * The matches as one card per kind, drawn up from the field: lazily, so a query with a hundred
 * matches composes only the rows on screen, and keyed by result, so a re-rank moves rows instead of
 * rebuilding them. A new query starts at the field again rather than following the old top row.
 */
@Composable
internal fun TypedQueryList(
    query: String,
    builtFor: String,
    sections: List<ResultSection>,
    layout: CardLayout,
    highlighted: LauncherResult?,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
    onDismissAccessRow: () -> Unit,
    onOpenKind: ((ResultFilter) -> Unit)?,
    onResetFilters: (() -> Unit)?,
    onShareMorePhotos: (() -> Unit)?,
    /** Set when documents could be among the files but the phone hides them; see [rememberDocumentsAccessAsk]. */
    onAllowDocuments: (() -> Unit)?,
) {
    val entries = remember(sections, layout) { typedCards(sections, layout) }
    val listState = rememberLazyListState()
    val shown = remember { ShownCards() }
    if (shown.query != builtFor) {
        // Before the measure that sees the new rows, so the list does not keep the old top row in view.
        listState.requestScrollToItem(0)
        shown.query = builtFor
    } else if (shown.entries !== entries && Snapshot.withoutReadObservation { listState.restsAtField() }) {
        // A section that lands late (rates, an article, a site's card) can join below the rows in view; a
        // keyed list would keep following the old bottom row and leave it under the fold. Only while
        // the list still rests at the field: one the user scrolled stays where they left it.
        listState.requestScrollToItem(0)
    }
    val marks = remember { TitleMarks() }
    if (shown.entries !== entries) for (entry in entries) marks.show(entry.results)
    shown.entries = entries
    MatchCountAnnouncement(sections)
    if (entries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            V2Message(text = stringResource(R.string.launcher_no_results, query))
        }
        return
    }
    val row = remember(marks) { CardRow(marks) }
    val engineRow = remember(row) { row.copy(words = CardRowWords.NamesEngine) }
    val elsewhereRow = remember(row) { row.copy(words = CardRowWords.Elsewhere) }
    val litId = highlighted?.id
    LazyColumn(
        state = listState,
        reverseLayout = true,
        modifier = Modifier.fillMaxSize(),
    ) {
        if (onAllowDocuments != null) {
            item(key = "documents-access", contentType = "documents-access") {
                DocumentsAccessRow(onAllowDocuments, Modifier.padding(top = V2Spacing.stackGap))
            }
        }
        items(
            count = entries.size,
            key = { index -> entries[index].key },
            contentType = { index -> entries[index]::class },
        ) { index ->
            when (val entry = entries[index]) {
                is CardEntry.Label -> CardLabel(entry, onOpenKind)
                is CardEntry.Gap -> Spacer(Modifier.height(V2Spacing.stackGap))
                is CardEntry.FilterNote -> FilterNote(entry.kinds, onResetFilters)
                is CardEntry.Access -> ProductionAccessRow(
                    result = entry.result,
                    onAllow = { onLaunch(entry.result, null) },
                    onDismiss = onDismissAccessRow,
                )
                is CardEntry.Answer -> {
                    val result = rememberRowResult(entry.result)
                    val command = (result as? CommandResult)?.command
                    if (command is Calculation || command is Conversion || command is CurrencyConversion) {
                        ProductionAnswerCard(
                            result = result,
                            command = command,
                            isHighlighted = result.id == litId,
                            onLaunch = onLaunch,
                            onShowActions = onShowActions,
                        )
                    } else {
                        ProductionResultRow(
                            result = result,
                            isHighlighted = result.id == litId,
                            topHit = result.id == litId,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount(result),
                            onLaunch = onLaunch,
                            onShowActions = onShowActions,
                        )
                    }
                }
                is CardEntry.Row -> {
                    val result = rememberRowResult(entry.result)
                    val isLit = result.id == litId
                    val look = when {
                        entry.elsewhere -> elsewhereRow
                        result.namesEngine(builtFor) -> engineRow
                        else -> row
                    }
                    CardPlate(entry.place) {
                        ProductionResultRow(
                            result = result,
                            isHighlighted = isLit,
                            topHit = isLit,
                            icons = icons,
                            iconStyleKey = iconStyleKey,
                            badgeCount = badgeCount(result),
                            onLaunch = onLaunch,
                            onShowActions = onShowActions,
                            showKind = false,
                            swipeShape = cardShape(entry.place),
                            card = look,
                        )
                    }
                }
                is CardEntry.Tiles -> CardPlate(entry.place) {
                    AppTiles(
                        results = rememberLineResults(entry.results),
                        columns = entry.columns,
                        isTop = entry.place == CardPlace.First || entry.place == CardPlace.Only,
                        litId = litId.takeIf { entry.results.any { result -> result.id == litId } },
                        marks = marks,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        badgeCount = badgeCount,
                        onLaunch = onLaunch,
                        onShowActions = onShowActions,
                    )
                }
                is CardEntry.AppShortcuts -> CardPlate(CardPlace.Only) {
                    AppShortcutPair(
                        shortcuts = rememberLineResults(entry.results),
                        litId = litId.takeIf { entry.results.any { result -> result.id == litId } },
                        marks = marks,
                        icons = icons,
                        iconStyleKey = iconStyleKey,
                        onLaunch = onLaunch,
                        onShowActions = onShowActions,
                    )
                }
                is CardEntry.Photos -> PhotoStrip(
                    photos = rememberLineResults(entry.results),
                    litId = litId.takeIf { entry.results.any { result -> result.id == litId } },
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    onLaunch = onLaunch,
                    onShowActions = onShowActions,
                    onShareMore = onShareMorePhotos.takeIf { entry.shareMore },
                )
                is CardEntry.PhotoLine -> PhotoGridLine(
                    photos = rememberLineResults(entry.results),
                    litId = litId.takeIf { entry.results.any { result -> result.id == litId } },
                    marks = marks,
                    icons = icons,
                    iconStyleKey = iconStyleKey,
                    onLaunch = onLaunch,
                    onShowActions = onShowActions,
                    onShareMore = onShareMorePhotos.takeIf { entry.shareMore },
                )
            }
        }
    }
}

/** Whether a prefix in [query] chose the engine, which its terms no longer hold. */
private fun LauncherResult.namesEngine(query: String): Boolean =
    ((this as? CommandResult)?.command as? WebSearch)?.let { search -> search.terms.trim() != query.trim() } == true

/** Tells TalkBack how many results a query has, as they change. The cards show it to everyone else. */
@Composable
private fun MatchCountAnnouncement(sections: List<ResultSection>) {
    val count = remember(sections) {
        sections.flatMap(ResultSection::results).count { result -> result !is AccessResult && result !is CommandResult && result !is QuickActionResult }
    }
    if (count == 0) return
    val spoken = pluralStringResource(R.plurals.launcher_section_results_count, count, count)
    Box(
        Modifier.fillMaxWidth().height(V2Spacing.hairline).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = spoken
        },
    )
}

/** The part of a card one line draws: the tile, with only the corners its place has. */
@Composable
private fun CardPlate(place: CardPlace, content: @Composable () -> Unit) {
    val shape = cardShape(place)
    Box(Modifier.fillMaxWidth().background(LauncherTheme.colors.tile, shape).clip(shape)) { content() }
}

/** The corners of a card's line at [place]. */
@Composable
internal fun cardShape(place: CardPlace): Shape {
    val group = LauncherTheme.shapes.group
    val square = CornerSize(0.dp)
    return when (place) {
        CardPlace.Only -> group
        CardPlace.First -> group.copy(bottomStart = square, bottomEnd = square)
        CardPlace.Middle -> RectangleShape
        CardPlace.Last -> group.copy(topStart = square, topEnd = square)
    }
}

@StringRes
private fun cardLabel(kind: CardKind): Int = when (kind) {
    CardKind.Apps -> R.string.filter_apps
    CardKind.Shortcuts -> R.string.card_label_shortcuts
    CardKind.Settings -> R.string.card_label_settings
    CardKind.Contacts -> R.string.launcher_section_contacts
    CardKind.Events -> R.string.launcher_section_events
    CardKind.Notes -> R.string.filter_notes
    CardKind.Photos -> R.string.launcher_section_photos
    CardKind.Files -> R.string.launcher_section_files
    CardKind.Articles -> R.string.launcher_section_articles
    CardKind.Websites -> R.string.launcher_section_websites
    CardKind.Link -> R.string.card_label_link
    CardKind.Web -> R.string.card_web_search
}

/** The name over a card and, when its kind has more than the card draws, how many, on a button that shows them all. */
@Composable
private fun CardLabel(label: CardEntry.Label, onOpenKind: ((ResultFilter) -> Unit)?) {
    val title = when (val title = label.title) {
        is CardTitle.Kind -> stringResource(cardLabel(title.kind))
        is CardTitle.App -> title.name
        is CardTitle.Elsewhere -> stringResource(if (title.filtered) R.string.card_search_with else R.string.card_no_match)
    }
    val more = label.more
    val filter = label.filter
    if (more == null || filter == null || onOpenKind == null) {
        V2SectionLabelRow(title = title, modifier = Modifier.fillMaxWidth())
        return
    }
    val colors = LauncherTheme.colors
    val description = stringResource(R.string.card_show_all, more, title)
    // Over the lines above and below, so the button keeps its whole target though the label is shorter.
    Box(Modifier.fillMaxWidth().zIndex(1f), contentAlignment = Alignment.CenterEnd) {
        V2SectionLabelRow(title = title, modifier = Modifier.fillMaxWidth())
        Box(Modifier.height(V2Spacing.sectionRowHeight), contentAlignment = Alignment.CenterEnd) {
            Row(
                modifier = Modifier
                    .requiredHeight(V2Spacing.touchTarget)
                    .widthIn(min = V2Spacing.touchTarget)
                    .v2PressScale()
                    .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button) { onOpenKind(filter) }
                    .semantics { contentDescription = description }
                    .padding(start = V2Spacing.resultRowPaddingEnd, end = V2Spacing.stackGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap / 2, Alignment.End),
            ) {
                Text(
                    text = more.toString(),
                    style = LauncherTheme.typography.accessory,
                    color = colors.text2,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics {},
                )
                V2Icon(ActionGlyphs.Open, V2Spacing.actionGlyph, colors.text2)
            }
        }
    }
}

/** The most kinds a note names; past that the list says less than "these filters". */
private const val NamedKinds = 3

/** "Nothing in files", with a button back to the default filters. */
@Composable
private fun FilterNote(kinds: List<ResultFilter>, onReset: (() -> Unit)?) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.row
    val locale = LocalConfiguration.current.locales[0]
    val names = kinds.map { kind -> stringResource(filterLabel(kind)).lowercase(locale) }
    val text = if (names.isEmpty() || names.size > NamedKinds) {
        stringResource(R.string.launcher_nothing_filtered)
    } else {
        var joined = names.first()
        for (name in names.drop(1)) joined = stringResource(R.string.card_or, joined, name)
        stringResource(R.string.card_nothing_in, joined)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.resultRowHeight)
            .background(colors.glass, shape)
            .border(V2Spacing.hairline, colors.glassLine, shape)
            .padding(start = V2Spacing.resultRowPaddingEnd, end = V2Spacing.stackGap / 2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.searchGap),
    ) {
        Text(
            text = text,
            style = LauncherTheme.typography.body,
            color = colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onReset != null) V2ActionButton(label = stringResource(R.string.filter_reset), onClick = onReset, compact = true)
    }
}

/** One line of the apps card in the grid layout, best match first. */
@Composable
private fun AppTiles(
    results: List<LauncherResult>,
    columns: Int,
    isTop: Boolean,
    litId: String?,
    marks: TitleMarks,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: (LauncherResult) -> Int,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = V2Spacing.stackGap / 2,
                end = V2Spacing.stackGap / 2,
                top = if (isTop) TilesTop else 0.dp,
                bottom = V2Spacing.stackGap / 2,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        for (result in results) {
            key(result.id) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                    SearchGridTile(
                        result = result,
                        icons = if (result.id == litId) icons else icons.onCard,
                        iconStyleKey = iconStyleKey,
                        badgeCount = badgeCount(result),
                        onLaunch = onLaunch,
                        onShowActions = onShowActions,
                        lit = result.id == litId,
                        titleMarks = marks.of(result.id),
                    )
                }
            }
        }
        repeat(columns - results.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** The one matching app's shortcuts, side by side in one card. */
@Composable
private fun AppShortcutPair(
    shortcuts: List<ShortcutResult>,
    litId: String?,
    marks: TitleMarks,
    icons: RowIcons,
    iconStyleKey: Any?,
    onLaunch: (LauncherResult, icon: Rect?) -> Unit,
    onShowActions: (LauncherResult) -> Unit,
) {
    val colors = LauncherTheme.colors
    val shape = LauncherTheme.shapes.group
    val measurer = currentV2TextLayouts(OwnTextLayouts)
    val actionsLabel = stringResource(R.string.launcher_show_actions)
    val openLabel = stringResource(R.string.launcher_open)
    val rowActions = LocalResultRowActions.current
    val rowFavorites = LocalRowFavorites.current
    val resources = LocalResources.current
    Row(Modifier.fillMaxWidth()) {
        for (shortcut in shortcuts) {
            key(shortcut.id) {
                val isLit = shortcut.id == litId
                val iconBounds = remember { mutableStateOf<Rect?>(null) }
                Box(Modifier.weight(1f)) {
                    RowSwipe(result = shortcut, ground = colors.tile, shape = shape) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = V2Spacing.touchTarget)
                                .clip(shape)
                                .then(if (isLit) Modifier.background(colors.tile2, shape).border(V2Spacing.hairline, colors.glassLine, shape) else Modifier)
                                .combinedClickable(
                                    interactionSource = null,
                                    indication = if (isLit) V2FillIndication(colors.tile3) else selectionIndication(),
                                    role = Role.Button,
                                    onClickLabel = openLabel,
                                    onLongClickLabel = actionsLabel,
                                    onLongClick = { onShowActions(shortcut) },
                                    onClick = { onLaunch(shortcut, iconBounds.value) },
                                )
                                .semantics {
                                    if (isLit) selected = true
                                    customActions = listOf(
                                        CustomAccessibilityAction(actionsLabel) {
                                            onShowActions(shortcut)
                                            true
                                        },
                                    ) + rowSwipeAccessibilityActions(shortcut, rowFavorites, rowActions, resources)
                                }
                                .padding(horizontal = V2Spacing.resultRowPaddingEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(V2Spacing.searchGap),
                        ) {
                            Box(Modifier.onGloballyPositioned { coordinates -> iconBounds.value = coordinates.boundsInWindow() }) {
                                AsyncIcon(
                                    key = Pair(shortcut.id, iconStyleKey),
                                    size = V2Spacing.leadingGlyph,
                                    load = { sizePx -> icons.load(shortcut, sizePx) },
                                    cached = { sizePx -> icons.cached(shortcut, sizePx) },
                                    lastShown = { icons.lastShown(shortcut) },
                                )
                            }
                            RowText(shortcut.title, LauncherTheme.typography.option, colors.text, ellipsis = true, measurer, marks.of(shortcut.id))
                        }
                    }
                }
            }
        }
    }
}

/**
 * What a row of a card draws: the kind is the card's label, so the second line holds only what
 * tells this result apart, and a file's size stands at the end.
 */
@Composable
internal fun CardRowBody(
    result: LauncherResult,
    topHit: Boolean,
    highlight: Boolean,
    card: CardRow,
    icons: RowIcons,
    iconStyleKey: Any?,
    badgeCount: Int,
    onLeadingBounds: (Rect) -> Unit = {},
) {
    val elsewhere = if (card.words == CardRowWords.Elsewhere) placeToSearch(result) else null
    val isAudio = result is FileResult && kindOf(result.file) == FileKind.Audio
    val audio = (result as? FileResult)?.file?.takeIf { isAudio }
    val preview = LocalAudioPreview.current.takeIf { audio != null }
    val isPlaying = audio != null && preview?.isPlaying(audio) == true
    val end = (result as? FileResult)?.file?.sizeLabel?.takeUnless { isAudio }
    SearchResultRowBody(
        title = elsewhere?.name ?: result.title,
        kind = null,
        subtitle = if (elsewhere != null) null else cardSubtitle(result, card.words, isAudio),
        topHit = topHit,
        highlight = highlight,
        leading = {
            Box(Modifier.onGloballyPositioned { coordinates -> onLeadingBounds(coordinates.boundsInWindow()) }) {
                val glyph = elsewhere?.glyph
                if (glyph != null) {
                    V2Icon(glyph, V2Spacing.leadingGlyph, LauncherTheme.colors.text)
                } else {
                    CardRowLeading(result, topHit, icons, iconStyleKey)
                }
            }
        },
        trailing = when {
            audio != null && preview != null -> {
                { AudioPlayButton(audio, preview, Modifier.offset(x = PlayButtonOverhang), onLitRow = topHit, name = result.title) }
            }
            end != null -> {
                { RowEnd(end) }
            }
            else -> null
        },
        modifier = if (audio != null && preview != null) Modifier.fillMaxWidth().audioProgressLine(audio, preview) else Modifier.fillMaxWidth(),
        count = badgeCount,
        inCard = true,
        drawsPlate = elsewhere != null || !drawsOwnShape(result),
        titleMarks = if (elsewhere == null) card.marks.of(result.id) else null,
        liveSubtitle = if (isPlaying && audio != null && preview != null) {
            { AudioProgress(audio, preview) }
        } else {
            null
        },
    )
}

private class PlaceToSearch(val name: String, val glyph: ImageVector)

@Composable
private fun placeToSearch(result: LauncherResult): PlaceToSearch? {
    if (result is CommandResult) return PlaceToSearch(stringResource(R.string.card_web_search), V2Glyphs.Globe)
    return when (val action = (result as? QuickActionResult)?.action) {
        is QuickAction.ShowOnMap -> PlaceToSearch(stringResource(R.string.card_maps), V2Glyphs.Map)
        is QuickAction.SearchInApp -> PlaceToSearch(action.appLabel, V2Glyphs.Play)
        else -> null
    }
}

@Composable
private fun cardSubtitle(result: LauncherResult, words: CardRowWords, isAudio: Boolean): String? = when (result) {
    is ContactResult -> {
        val line = remember(result.contact) { contactLine(result.contact) }
        val text = line.text
        if (text != null && line.more > 0) stringResource(R.string.card_contact_more, text, line.more) else text
    }
    is FileResult -> {
        val file = result.file
        when {
            file.sizeLabel == null && file.dateLabel == null -> file.detail
            isAudio -> listOfNotNull(file.dateLabel, file.sizeLabel).joinToString(" · ")
            else -> file.dateLabel
        }
    }
    is CommandResult -> (result.command as? WebSearch)?.let { search ->
        if (words == CardRowWords.NamesEngine) stringResource(R.string.card_search_engine, search.engineName) else stringResource(R.string.card_search_the_web)
    }
    else -> result.subtitle
}

/** Whether [result]'s icon, picture or leaf takes the round plate's place. */
private fun drawsOwnShape(result: LauncherResult): Boolean = when (result) {
    is EventResult -> true
    is ContactResult -> result.hasImage
    is FileResult -> result.hasImage
    is AppResult, is ShortcutResult -> true
    is SettingResult, is CommandResult, is AccessResult,
    is ArticleResult, is WebsiteResult, is NoteResult, is QuickActionResult -> false
}

@Composable
private fun CardRowLeading(result: LauncherResult, topHit: Boolean, icons: RowIcons, iconStyleKey: Any?) {
    when {
        result is EventResult -> DateLeafPlate(result, topHit)
        result is ContactResult && result.hasImage ->
            ResultPicture(result, V2Spacing.leadingPlate, CircleShape, icons, iconStyleKey, lit = topHit)
        result is FileResult && result.hasImage ->
            ResultPicture(result, RowPicture, LauncherTheme.shapes.row, icons, iconStyleKey, lit = topHit, modifier = Modifier.requiredSize(RowPicture))
        // The lit row is already a shade up, so its icon stands on it as on the page.
        else -> ProductionRowIcon(result = result, icons = if (topHit) icons else icons.onCard, iconStyleKey = iconStyleKey, badgeCount = 0)
    }
}

/** A result's square picture cut to [shape], or its glyph on the same square until it loads and when it cannot. */
@Composable
internal fun ResultPicture(
    result: ProviderResult,
    size: Dp,
    shape: Shape,
    icons: RowIcons,
    iconStyleKey: Any?,
    modifier: Modifier = Modifier,
    lit: Boolean = false,
) {
    val colors = LauncherTheme.colors
    val glyph: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { V2Icon(providerGlyph(result), V2Spacing.leadingGlyph, colors.text) }
    }
    Box(modifier.size(size).clip(shape).background(if (lit) colors.tile3 else colors.tile2)) {
        if (!result.hasImage) {
            glyph()
        } else {
            AsyncIcon(
                key = Pair(result.id, iconStyleKey),
                size = size,
                load = { sizePx -> icons.load(result, sizePx) },
                cached = { sizePx -> icons.cached(result, sizePx) },
                placeholder = glyph,
            )
        }
    }
}

/** The day an event starts, as a leaf off a calendar. */
@Composable
private fun DateLeafPlate(result: EventResult, lit: Boolean) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val locale = LocalConfiguration.current.locales[0]
    val event = result.event
    val leaf = remember(event.beginMs, event.allDay, locale) { dateLeaf(event.beginMs, event.allDay, ZoneId.systemDefault(), locale) }
    Column(
        modifier = Modifier
            .size(V2Spacing.leadingPlate)
            .background(if (lit) colors.tile3 else colors.tile2, LauncherTheme.shapes.row)
            // The second line says when it is, in words.
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = leaf.weekday.uppercase(locale), style = typography.caption, color = colors.text2, maxLines = 1, softWrap = false)
        Text(text = leaf.day, style = typography.heading, color = colors.text, maxLines = 1, softWrap = false)
    }
}

/** A size at a row's end. */
@Composable
private fun RowEnd(text: String) {
    Text(text = text, style = LauncherTheme.typography.accessory, color = LauncherTheme.colors.text2, maxLines = 1, softWrap = false)
}
