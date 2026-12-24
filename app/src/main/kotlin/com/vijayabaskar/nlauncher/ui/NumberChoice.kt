package com.vijayabaskar.nlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FocusRing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.v2PressScale
import com.vijayabaskar.nlauncher.ui.tags.horizontalFadingEdges

/** Between a chip's type and its digits. */
private val ChipGap = 6.dp

/** The digits step back behind the type they tell apart. */
private const val TailAlpha = 0.75f

/** How far the chips fade at a side with more of them. */
private val ChipsFade = 16.dp

/**
 * The one row on a screen that is asking which of a contact's numbers to use. Put [modifier] on the
 * screen: a tap anywhere but on the question takes it back, and does nothing else; so does a
 * scroll. The screen calls [cancel] itself when something is typed.
 */
@Stable
internal class NumberChoice {
    private var row: RowSwipeState? = null
    private var screen: LayoutCoordinates? = null
    private var question: LayoutCoordinates? = null

    /** Marks [asker] as the one asking; a question still open elsewhere is taken back. */
    fun open(asker: RowSwipeState) {
        cancel()
        row = asker
    }

    fun cancel() {
        row?.asking?.value = null
        row = null
        question = null
    }

    /** [asker] no longer shows its question; by now another row may be asking, whose question stays. */
    fun closed(asker: RowSwipeState) {
        if (row === asker) cancel()
    }

    fun placed(coordinates: LayoutCoordinates) {
        question = coordinates
    }

    private fun isOnQuestion(position: Offset): Boolean {
        val within = screen?.takeIf(LayoutCoordinates::isAttached) ?: return false
        val asked = question?.takeIf(LayoutCoordinates::isAttached) ?: return false
        return within.localBoundingBoxOf(asked).contains(position)
    }

    private val scrolls = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            // The question's own chips scroll sideways.
            if (available.y != 0f) cancel()
            return Offset.Zero
        }
    }

    val modifier: Modifier = Modifier
        .onPlaced { screen = it }
        .nestedScroll(scrolls)
        .pointerInput(this) {
            awaitEachGesture {
                // On the way down to the children, so the tap that takes the question back opens nothing.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (row != null && !isOnQuestion(down.position)) {
                    cancel()
                    down.consume()
                }
            }
        }
}

/** Null where nothing can hold the question; a swipe there uses the main number. */
internal val LocalNumberChoice = staticCompositionLocalOf<NumberChoice?> { null }

/**
 * A contact's row while it asks which number [action] should use: the action's glyph and a chip per
 * number, the main one first and solid. It fills the row it stands in for.
 */
@Composable
internal fun NumberChoiceRow(
    name: String,
    contact: ContactItem,
    action: ResultAction,
    shape: Shape,
    choice: NumberChoice,
    asker: RowSwipeState,
) {
    val colors = LauncherTheme.colors
    val verb = stringResource(action.label())
    val title = stringResource(R.string.number_choice_title, verb, name)
    val scroll = rememberScrollState()
    // With the keyboard up the first Back lowers it, as anywhere in Search; the next one comes here.
    BackHandler { choice.cancel() }
    // The row may leave the list with its question open.
    DisposableEffect(choice, asker) { onDispose { choice.closed(asker) } }
    Row(
        modifier = Modifier
            .onPlaced { choice.placed(it) }
            .background(colors.tile2, shape)
            .semantics { paneTitle = title }
            .padding(start = V2Spacing.resultRowPaddingStart),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(V2Spacing.leadingPlate).background(colors.inverse, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            V2Icon(action.glyph(), V2Spacing.leadingGlyph, colors.onInverse)
        }
        Spacer(Modifier.width(V2Spacing.resultRowGap))
        Row(
            modifier = Modifier.weight(1f).horizontalFadingEdges(scroll, ChipsFade).horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(V2Spacing.stackGap),
        ) {
            contact.allNumbers.forEachIndexed { index, number ->
                NumberChip(verb = verb, number = number, isMain = index == 0, onClick = { asker.answer(action, number.number) })
            }
        }
        V2IconButton(
            glyph = V2Glyphs.Close,
            label = stringResource(R.string.number_choice_close),
            onClick = choice::cancel,
            glyphSize = V2Spacing.hintGlyph,
            tint = colors.text2,
        )
    }
}

@Composable
private fun NumberChip(verb: String, number: ContactNumber, isMain: Boolean, onClick: () -> Unit) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val shape = LauncherTheme.shapes.pill
    val ink = if (isMain) colors.onInverse else colors.text
    val label = number.label
    val spoken = if (label == null) {
        stringResource(R.string.action_on_number, verb, number.number)
    } else {
        stringResource(R.string.action_on_number_spoken, stringResource(R.string.action_on_number, verb, label), number.number)
    }
    Row(
        modifier = Modifier
            .v2PressScale()
            .height(V2Spacing.leadingPlate)
            .clip(shape)
            .background(if (isMain) colors.inverse else colors.tile3)
            .clickable(interactionSource = null, indication = V2FocusRing, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken }
            .padding(horizontal = V2Spacing.chipPaddingHorizontal),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The description says both, and the number in full.
        if (label != null) {
            Text(text = label, style = typography.optionSelected, color = ink, maxLines = 1, modifier = Modifier.clearAndSetSemantics {})
        }
        Text(
            text = numberTail(number.number),
            style = typography.accessory,
            color = ink.copy(alpha = TailAlpha),
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
