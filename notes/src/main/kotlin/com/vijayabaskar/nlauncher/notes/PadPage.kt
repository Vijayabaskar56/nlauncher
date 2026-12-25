package com.vijayabaskar.nlauncher.notes

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.util.lerp
import com.vijayabaskar.nlauncher.notes.pad.Fold
import com.vijayabaskar.nlauncher.notes.pad.HOLE_COUNT
import com.vijayabaskar.nlauncher.notes.pad.PadState
import com.vijayabaskar.nlauncher.notes.pad.Paper
import com.vijayabaskar.nlauncher.notes.pad.PullLook
import com.vijayabaskar.nlauncher.notes.pad.Spot
import com.vijayabaskar.nlauncher.notes.pad.Turn
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.v2NamedButton
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import kotlin.math.atan2

/** The pad's own measures. */
internal object PadSizes {
    val strip = 32.dp
    val corner = 18.dp

    /** Where the page starts, under the strip. */
    val pageTop = 31.dp
    val holesTop = 28.dp
    val hole = 7.dp
    val holesInset = 12.dp
    val edge = 5.dp
    const val EDGES = 3
    val foot = 64.dp

    /** The narrowest foot whose centred arrows clear the button at its start. */
    val footWithArrows = 288.dp
    val cornerWidth = 60.dp
    val tearZone = 52.dp

    /** Scrolled this far, the note's title moves to the bar. */
    val titleGone = 40.dp
}

/** The colours of paper that the kit has no name for. */
private class PadColors(val strip: Color, val under: Color, val back: List<Color>)

@Composable
private fun padColors(): PadColors {
    val colors = LauncherTheme.colors
    return remember(colors) {
        if (colors.isDark) {
            PadColors(strip = colors.tile2, under = Color(0xFF121212), back = listOf(colors.tile, Color(0xFF3A3A3A), colors.tile2))
        } else {
            PadColors(strip = colors.tile3, under = colors.tile2, back = listOf(colors.tile3, colors.bg, Color(0xFFE2E2E2)))
        }
    }
}

/** What the pad's buttons do that it cannot do itself. */
internal class PadActions(val onAll: () -> Unit, val onActions: () -> Unit, val onNew: () -> Unit, val onMenu: (FormatMenu) -> Unit, val onLink: () -> Unit, val onImage: () -> Unit)

/** One note, on top of the pad of all of them, with the bar over it and the format bar under it. */
@Composable
internal fun PadPage(viewModel: NotesViewModel, state: PadState, field: NoteFieldState, pictures: NotePictures, grow: Grow, actions: PadActions, modifier: Modifier = Modifier) {
    val open = viewModel.openNote
    val find = viewModel.find
    Column(modifier.fillMaxSize()) {
        if (find != null) {
            FindBar(find, viewModel.matches.size, onQuery = viewModel::find, onStep = viewModel::findNext, onClose = viewModel::endFind)
        } else {
            PadBar(viewModel, open, field, actions, Modifier.graphicsLayer { alpha = grow.part })
        }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = V2Spacing.pageMargin, top = V2Spacing.stackGap, end = V2Spacing.pageMargin)
                .onGloballyPositioned { coordinates -> grow.pad = coordinates.boundsInRoot() }
                .growing(grow),
        ) {
            val look = rememberNoteLook(viewModel.textScale, constraints.maxWidth)
            val format = FootButton(NoteGlyphs.Text, stringResource(R.string.format_open)) {
                state.finish()
                viewModel.isFormatting = true
                field.write()
            }
            Pad(viewModel, open, state, field, look, pictures, format)
        }
        if (open != null && viewModel.isFormatting && find == null) {
            FormatBar(open.editor, onMenu = actions.onMenu, onChange = { viewModel.change(it) }, onLink = actions.onLink, onImage = actions.onImage, onClose = { viewModel.isFormatting = false })
        }
    }
}

@Composable
private fun PadBar(viewModel: NotesViewModel, open: OpenNote?, field: NoteFieldState, actions: PadActions, modifier: Modifier) {
    val past = with(LocalDensity.current) { PadSizes.titleGone.toPx() }
    val isTitleGone by remember(field, past) { derivedStateOf { field.scrolled > past } }
    Row(modifier.then(PageBar), verticalAlignment = Alignment.CenterVertically) {
        V2IconButton(V2Glyphs.ArrowLeft, stringResource(R.string.all_open), onClick = actions.onAll)
        Row(Modifier.weight(1f).padding(horizontal = V2Spacing.stackGap), verticalAlignment = Alignment.CenterVertically) {
            when {
                open == null -> Unit
                field.isWriting -> {
                    V2IconButton(NoteGlyphs.Undo, stringResource(R.string.note_undo), onClick = viewModel::undo, enabled = open.history.canUndo, modifier = Modifier.offset(x = -V2Spacing.pageMargin))
                    V2IconButton(NoteGlyphs.Redo, stringResource(R.string.note_redo), onClick = viewModel::redo, enabled = open.history.canRedo, modifier = Modifier.offset(x = -V2Spacing.pageMargin))
                }
                isTitleGone -> Text(
                    text = open.editor.doc.title,
                    style = noteTextStyle(),
                    color = LauncherTheme.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        V2IconButton(V2Glyphs.MoreVertical, stringResource(R.string.actions_title), onClick = actions.onActions)
        V2IconButton(V2Glyphs.Plus, stringResource(R.string.note_new), onClick = actions.onNew)
    }
}

/** A page's bar, 48 high. */
internal val PageBar = Modifier.fillMaxWidth().padding(start = V2Spacing.pageMargin, end = V2Spacing.stackGap).height(V2Spacing.touchTarget)

/** The button at the foot of the page, on the side away from the fold. */
internal class FootButton(val glyph: ImageVector, val label: String, val onClick: () -> Unit)

/**
 * The pad itself: the strip, the open page on the pages under it, and the foot. [lead] is the foot's button. With
 * [onOpen] the strip has a button for it, and without [pinches] two fingers are left to whoever is around the pad.
 */
@Composable
internal fun Pad(
    viewModel: NotesViewModel,
    open: OpenNote?,
    state: PadState,
    field: NoteFieldState,
    look: NoteLook,
    pictures: NotePictures,
    lead: FootButton,
    onOpen: (() -> Unit)? = null,
    pinches: Boolean = true,
) {
    val colors = LauncherTheme.colors
    val padColors = padColors()
    val pages = viewModel.pages
    val isStill = open != null && !field.isWriting && viewModel.find == null
    // While a page comes back down, that page is on top already.
    val top = if (state.turn == Turn.Previous) viewModel.index - 1 else viewModel.index
    val next = pages.getOrNull(top + 1)
    val isFolded = isStill && next != null
    val hint = stringResource(R.string.note_placeholder)
    val density = LocalDensity.current
    val pageShape = RoundedCornerShape(bottomStart = PadSizes.corner, bottomEnd = PadSizes.corner)
    val left = (pages.lastIndex - top).coerceIn(0, PadSizes.EDGES)
    val ink = remember(density, padColors) { PaperInk(padColors.back, density) }
    val page = Modifier.fillMaxSize().topPage(state, isFolded, ink)
    val quietLook = remember(look) { look.copy(text = look.quiet) }

    /** As the notes are at this moment, which may be ahead of what is composed. */
    fun rules() = PadRules(
        canPull = viewModel.canTear,
        canTurn = viewModel.openNote != null && !field.isWriting && viewModel.find == null,
        canPinch = pinches && viewModel.openNote != null && viewModel.find == null,
        // The page that is coming back down has the open one after it.
        hasNext = viewModel.hasPage(1) || state.turn == Turn.Previous,
        hasPrevious = viewModel.hasPage(-1),
        scale = viewModel.textScale,
    )
    var pad: LayoutCoordinates? by remember { mutableStateOf(null) }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates -> pad = coordinates }
            .drawBehind { if (open != null) drawEdges(left, listOf(colors.tile2, colors.tile, colors.tile2), colors.bg) }
            .padGestures(
                state = state,
                haptic = LocalHapticFeedback.current,
                rules = ::rules,
                // An item at the top is dragged by its handle, and does not take the page along.
                isTaken = { at ->
                    val handle = field.handle?.takeIf(LayoutCoordinates::isAttached)
                    handle != null && pad?.localBoundingBoxOf(handle)?.contains(at) == true
                },
                strip = PadSizes.strip,
                tearZone = PadSizes.tearZone,
                corner = Size(PadSizes.cornerWidth.value, PadSizes.foot.value),
                onPinch = { scale -> viewModel.say(NotesNotice.TextSize(Math.round(scale * 100))) },
                onPinched = viewModel::changeTextScale,
            ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = PadSizes.pageTop)
                .onSizeChanged { size -> state.paper = with(density) { Paper(size.width.toDp().value, size.height.toDp().value) } },
        ) {
            if (isStill && state.turn != Turn.Previous && next != null) {
                Preview(next, quietLook, pictures, hint, padColors.under, Modifier.fillMaxSize().clip(pageShape))
            } else if (state.isPulled) {
                // The blank page that comes up when the last one goes.
                Box(Modifier.fillMaxSize().background(padColors.under, pageShape))
            }

            val isUnder = state.turn == Turn.Previous
            Box((if (isUnder) Modifier.fillMaxSize() else page).background(if (isUnder) padColors.under else colors.tile, pageShape).clip(pageShape)) {
                if (open != null) {
                    NoteWords(
                        viewModel, open, look, pictures, field,
                        Modifier.fillMaxSize().graphicsLayer { alpha = if (state.isPinching) 0f else if (isUnder) UNDER_ALPHA else 1f },
                    )
                }
                if (open != null && state.isPinching) PinchedWords(open, look, pictures, field, state, hint)
            }
            if (isUnder) pages.getOrNull(top)?.let { previous -> Preview(previous, look, pictures, hint, colors.tile, page.clip(pageShape)) }

            if (open != null && viewModel.find == null && !viewModel.isFormatting) {
                Box(page.clip(pageShape)) {
                    Foot(
                        index = top,
                        count = pages.size,
                        isPinned = pages.getOrNull(top)?.pinned == true,
                        showsPages = !field.isWriting && pages.size > 1,
                        lead = lead,
                        onTurn = state::turn,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
            Box(Modifier.fillMaxSize().clip(pageShape).drawBehind { fold(state, isFolded)?.let { fold -> with(ink) { drawBack(fold) } } })
            if (isFolded) {
                Box(
                    Modifier
                        // The fold is on the right in every language.
                        .align(AbsoluteAlignment.BottomRight)
                        .size(PadSizes.cornerWidth, PadSizes.foot)
                        // A drag that starts here is the pad's, and not the system's Back.
                        .systemGestureExclusion()
                        // The arrow beside it says the same. It comes before the click, whose semantics it clears.
                        .clearAndSetSemantics { }
                        .clickable(interactionSource = null, indication = null) { state.turn(Turn.Next) },
                )
            }
        }
        Strip(state, padColors.strip, isPinned = open?.note?.pinned == true, teaches = viewModel.canTear && viewModel.teachesTearing, onOpen)
    }
}

/** The words of a page under or over the open one, without a second editor. Laid out once, and drawn on every frame. */
@Composable
private fun Preview(note: Note, look: NoteLook, pictures: NotePictures, hint: String, ground: Color, modifier: Modifier) {
    val doc = note.doc
    Box(
        modifier.background(ground).drawWithCache {
            val preview = NotePreview(doc, look, pictures, size.height.toInt())
            onDrawBehind {
                pictures.ready
                drawIntoCanvas { canvas -> preview.draw(canvas.nativeCanvas, hint = hint) }
            }
        },
    )
}

/** The words in sight, laid out again for each new size while two fingers move. The field follows when they let go. */
@Composable
private fun PinchedWords(open: OpenNote, look: NoteLook, pictures: NotePictures, field: NoteFieldState, state: PadState, hint: String) {
    val place = remember(open.id) { field.scroller?.place }
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val scaled = look.copy(scale = state.pinch ?: look.scale)
            val preview = NotePreview(open.editor.doc, scaled, pictures, size.height.toInt() + field.scroller.partOver(place), first = place?.first ?: 0)
            val top = place?.let { (_, part) -> preview.topAt(part) } ?: look.padTop.toFloat()
            onDrawBehind { drawIntoCanvas { canvas -> preview.draw(canvas.nativeCanvas, top, hint) } }
        },
    )
}

/** How much of the line at the top is already past it, in pixels. */
private fun NoteScroller?.partOver(place: Pair<Int, Float>?): Int {
    val (line, part) = place ?: return 0
    return ((this?.field?.lineBox(line)?.height() ?: 0) * part * 2).toInt().coerceAtLeast(0)
}

/** The button that opens the format bar, and which page this is. The words fade out under it. */
@Composable
private fun Foot(index: Int, count: Int, isPinned: Boolean, showsPages: Boolean, lead: FootButton, onTurn: (Turn) -> Unit, modifier: Modifier = Modifier) {
    // It belongs to the paper, whose corner folds on the right in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { FootRow(index, count, isPinned, showsPages, lead, onTurn, modifier) }
}

@Composable
private fun FootRow(index: Int, count: Int, isPinned: Boolean, showsPages: Boolean, lead: FootButton, onTurn: (Turn) -> Unit, modifier: Modifier) {
    val ground = LauncherTheme.colors.tile
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(PadSizes.foot)
            .drawBehind { drawRect(Brush.verticalGradient(0f to ground.copy(alpha = 0f), 0.45f to ground)) },
    ) {
        // On a pad too narrow for the arrows beside the button, the count stays and a swipe turns the page.
        val hasArrows = maxWidth >= PadSizes.footWithArrows
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(V2Spacing.stackGap)
                .size(V2Spacing.touchTarget)
                .v2PressScale()
                .v2NamedButton(lead.label, lead.onClick)
                .background(LauncherTheme.colors.tile2, LauncherTheme.shapes.pill),
            contentAlignment = Alignment.Center,
        ) { V2Icon(lead.glyph, V2Spacing.pageGlyph, LauncherTheme.colors.text) }
        if (showsPages) {
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                if (hasArrows) V2IconButton(V2Glyphs.ArrowLeft, stringResource(R.string.pad_previous), onClick = { onTurn(Turn.Previous) }, enabled = index > 0)
                val spoken = listOfNotNull(stringResource(R.string.pad_place, index + 1, count), stringResource(R.string.card_pinned).takeIf { isPinned }).joinToString()
                Text(
                    text = "${index + 1}/$count",
                    style = LauncherTheme.typography.miniFigure,
                    color = LauncherTheme.colors.text,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.widthIn(min = CountWidth).clearAndSetSemantics {
                        contentDescription = spoken
                        // Says which page a turn has come to.
                        liveRegion = LiveRegionMode.Polite
                    },
                )
                if (hasArrows) V2IconButton(NoteGlyphs.Forward, stringResource(R.string.pad_next), onClick = { onTurn(Turn.Next) }, enabled = index < count - 1)
            }
        }
    }
}

private val CountWidth = 66.dp

/** The strip the page hangs from, with its holes. */
@Composable
private fun Strip(state: PadState, color: Color, isPinned: Boolean, teaches: Boolean, onOpen: (() -> Unit)?) {
    val colors = LauncherTheme.colors
    val says = when {
        state.isReady -> R.string.pad_let_go
        state.isPulled -> R.string.pad_keep_pulling
        teaches -> R.string.pad_hint
        else -> null
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(PadSizes.strip)
            .background(color, RoundedCornerShape(topStart = PadSizes.corner, topEnd = PadSizes.corner)),
    ) {
        if (isPinned && says == null) {
            V2Icon(NoteGlyphs.Pin, V2Spacing.iconSmall, colors.text, Modifier.padding(start = V2Spacing.pageRowPadding, top = 7.dp))
        }
        if (says == null) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = V2Spacing.pageMargin).size(V2Spacing.sheetHandleWidth, V2Spacing.sheetHandleHeight).background(colors.text2, LauncherTheme.shapes.pill))
        } else {
            Text(
                text = stringResource(says),
                style = LauncherTheme.typography.subtitle,
                color = colors.text,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
            )
        }
        if (onOpen != null && !state.isPulled) {
            Box(
                Modifier.align(Alignment.TopEnd).size(PadSizes.strip).v2PressScale().v2NamedButton(stringResource(R.string.widget_open_notes), onOpen),
                contentAlignment = Alignment.Center,
            ) { V2Icon(V2Glyphs.Resize, V2Spacing.iconSmall, colors.text2) }
        }
    }
    Box(
        Modifier.fillMaxWidth().padding(horizontal = PadSizes.holesInset).offset(y = PadSizes.holesTop).height(PadSizes.hole).drawBehind {
            val torn = state.tornHoles
            val step = (size.width - size.height) / (HOLE_COUNT - 1)
            repeat(HOLE_COUNT) { hole ->
                drawCircle(if (hole < torn) colors.accent else colors.bg, radius = size.height / 2, center = Offset(size.height / 2 + step * hole, size.height / 2))
            }
        },
    )
}

/** The pages left under this one, as edges below it. */
private fun DrawScope.drawEdges(count: Int, colors: List<Color>, ground: Color) {
    val corner = CornerRadius(PadSizes.corner.toPx())
    val height = PadSizes.corner.toPx() * 2
    val line = 1.5.dp.toPx()
    for (edge in count - 1 downTo 0) {
        val top = Offset(0f, size.height + PadSizes.edge.toPx() * (edge + 1) - height)
        drawRoundRect(ground, top, Size(size.width, height), corner)
        drawRoundRect(colors[edge], top, Size(size.width, height - line), corner)
    }
}

/** How the top page is folded now: under the finger, or at rest by the corner that shows there is more. */
private fun fold(state: PadState, isFolded: Boolean): Fold? {
    val corner = when {
        state.turn != null -> state.corner
        isFolded && !state.isPulled && state.paper.width > 0 -> state.paper.folded
        else -> return null
    }
    return state.paper.fold(corner)
}

/** What moves and folds with the top page. All of it is read as it draws. */
private fun Modifier.topPage(state: PadState, isFolded: Boolean, ink: PaperInk): Modifier = graphicsLayer {
    if (state.isPulled) {
        val pulled = PullLook(state.pull)
        translationY = lerp(pulled.drop, state.paper.fall, state.fall).dp.toPx()
        rotationZ = lerp(pulled.tilt, FALL_TILT, state.fall)
        transformOrigin = TransformOrigin(0.5f, 0f)
    }
}.drawWithContent {
    val fold = fold(state, isFolded)
    if (fold == null) drawContent() else clipPath(with(ink) { flat(fold) }) { this@drawWithContent.drawContent() }
}

private const val FALL_TILT = 9f

/** What makes the page under the top one's words as quiet as they are in its preview. */
private const val UNDER_ALPHA = 0.6f

/** What a folded page is cut and drawn with. A turn draws it on every frame, so all of it is made once. */
private class PaperInk(shades: List<Color>, density: Density) {
    /** Runs from 0 to 1 along x, and is laid from the crease to the shade's end for each fold. */
    private val shade = LinearGradient(0f, 0f, 1f, 0f, shades.map(Color::toArgb).toIntArray(), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    private val place = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = shade }

    /** Drawn on its own, since a shadow layer under a shader comes out far too faint. */
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SHADOW
        maskFilter = BlurMaskFilter(with(density) { 11.dp.toPx() }, BlurMaskFilter.Blur.NORMAL)
    }
    private val flat = Path()
    private val back = Path()

    /** What is left of the page lying flat. */
    fun DrawScope.flat(fold: Fold): Path = flat.through(fold.flat, density)

    /** The back of the page, darkest at the crease. */
    fun DrawScope.drawBack(fold: Fold) {
        val along = (fold.shadeEnd - fold.crease) * density
        place.setScale(along.length, 1f)
        place.postRotate(Math.toDegrees(atan2(along.y, along.x).toDouble()).toFloat())
        place.postTranslate(fold.crease.x * density, fold.crease.y * density)
        shade.setLocalMatrix(place)
        val shape = back.through(fold.back, density).asAndroidPath()
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPath(shape, shadow)
            canvas.nativeCanvas.drawPath(shape, paint)
        }
    }

    private fun Path.through(spots: List<Spot>, density: Float): Path = apply {
        rewind()
        spots.forEachIndexed { index, spot -> if (index == 0) moveTo(spot.x * density, spot.y * density) else lineTo(spot.x * density, spot.y * density) }
        close()
    }

    private companion object {
        const val SHADOW = 0x66000000
    }
}
