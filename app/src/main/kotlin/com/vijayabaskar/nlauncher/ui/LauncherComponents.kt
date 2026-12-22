package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.vijayabaskar.nlauncher.icons.LiveIconExpiry
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2FillIndication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The smallest size a tappable control may have, per the Android accessibility guidelines. */
internal val MinTouchTarget = V2Spacing.touchTarget
internal val SeparatorThickness = V2Spacing.hairline
internal val GlyphSize = V2Spacing.leadingGlyph

/**
 * An icon that draws from memory when it can and loads off the main thread when it cannot.
 *
 * [cached] is read on every composition, so an icon already in memory is in the first frame,
 * however fast the list scrolls. On a miss it loads, and until the load lands it keeps whatever
 * it showed before, then [lastShown]: a style change or an app update swaps icons in place instead
 * of blanking them. Only an icon never drawn before draws [placeholder], or an empty square of
 * [size] when none is given.
 */
@Composable
internal fun AsyncIcon(
    key: Any?,
    size: Dp,
    load: suspend (sizePx: Int) -> ImageBitmap?,
    modifier: Modifier = Modifier,
    cached: (sizePx: Int) -> ImageBitmap? = { null },
    lastShown: () -> ImageBitmap? = { null },
    placeholder: (@Composable () -> Unit)? = null,
) {
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    // Bumped when a live icon (the clock's, a calendar's) goes stale, which asks for it again.
    var liveRefresh by remember { mutableIntStateOf(0) }
    val hit = remember(key, sizePx, liveRefresh) { cached(sizePx) }
    var loaded by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(key, sizePx, liveRefresh) {
        // A hit is recorded too, so the next miss keeps this icon rather than an older one.
        loaded = hit ?: load(sizePx)
    }
    val shown = hit ?: loaded ?: lastShown()
    RefreshWhenStale(shown) { liveRefresh++ }

    Box(modifier = modifier.size(size)) {
        // Every caller names the icon in a label beside it or in its own semantics.
        if (shown != null) {
            Image(bitmap = shown, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            placeholder?.invoke()
        }
    }
}

/**
 * Calls [refresh] once [icon] goes stale, if it is a live icon: only while it is on screen and the
 * launcher is resumed, so a clock in a list that is not showing never ticks.
 */
@Composable
private fun RefreshWhenStale(icon: ImageBitmap?, refresh: () -> Unit) {
    val expiresAt = icon?.let(LiveIconExpiry::of) ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentRefresh by rememberUpdatedState(refresh)
    LaunchedEffect(icon, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L))
            currentRefresh()
        }
    }
}

/**
 * What the A-Z rail beside an app list is doing: the [letter] it marks, whether a finger is on it,
 * and the scroll its last letter started. Search and All apps share it, so both jump alike.
 */
@Stable
internal class RailJumpState(private val scope: CoroutineScope) {
    var letter by mutableStateOf<Char?>(null)
        private set
    var touching by mutableStateOf(false)
    private var job: Job? = null

    /**
     * Marks [letter] and takes [list] to its [index]; a letter with no apps (a negative index) moves
     * nothing. A near jump scrolls there, so the eye can follow; a far one lands at once.
     */
    fun jump(letter: Char, list: LazyListState, index: Int, animationsDisabled: Boolean) {
        this.letter = letter
        if (index < 0) return
        job?.cancel()
        job = scope.launch {
            val nearby = abs(index - list.firstVisibleItemIndex) <= RailNearbyItems
            if (nearby && !animationsDisabled) list.animateScrollToItem(index) else list.scrollToItem(index)
        }
    }

    fun clearLetter() {
        letter = null
    }
}

/** The rail's state, whose letter fades a moment after the finger lifts. */
@Composable
internal fun rememberRailJumpState(): RailJumpState {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { RailJumpState(scope) }
    LaunchedEffect(state.touching, state.letter) {
        if (!state.touching && state.letter != null) {
            delay(RailLetterVisibleMs)
            state.clearLetter()
        }
    }
    return state
}

/** How many rows away a rail jump may be and still scroll there smoothly instead of at once. */
private const val RailNearbyItems = 12
private const val RailLetterVisibleMs = 600L

/** The kit's fill in a [color] of the caller's own, for the sheet buttons that have not moved to V2ActionButton. */
internal fun FillIndication(color: Color): V2FillIndication = V2FillIndication(color)

/** The kit's row press, spelled out. It is also what a `clickable` that names no indication draws. */
internal fun selectionIndication(): V2FillIndication = V2FillIndication()

/** A 48dp round button holding one glyph. */
@Composable
internal fun GlyphButton(
    glyph: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LauncherTheme.colors.textSecondary,
) {
    Box(
        modifier = modifier
            .size(MinTouchTarget)
            .clip(LauncherTheme.shapes.chip)
            .clickable(
                interactionSource = null,
                indication = selectionIndication(),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(GlyphSize),
        )
    }
}
