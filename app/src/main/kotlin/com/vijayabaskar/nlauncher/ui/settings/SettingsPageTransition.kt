package com.vijayabaskar.nlauncher.ui.settings

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.v2ModalFocus
import com.vijayabaskar.nlauncher.ui.touchedBeneath
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Where one page is on its way in or out. A Back swipe moves it through [follow]; [SettingsPageSlot] does the rest. */
private class PageMotion(shown: Boolean) {
    /** How far off its place it is, in [V2Motion.slide]s: 1 is below, where the next page comes from, and -1 above. */
    val travel = Animatable(0f)
    val alpha = Animatable(if (shown) 1f else 0f)

    /** Still drawn, though it may be on its way out. */
    var present by mutableStateOf(shown)

    /** Under the finger of a Back swipe, so nothing else moves it. */
    var followed by mutableStateOf(false)

    suspend fun follow(travel: Float, alpha: Float) {
        this.travel.snapTo(travel)
        this.alpha.snapTo(alpha.coerceIn(0f, 1f))
    }
}

/**
 * One settings page coming or going: it rises [V2Motion.slide] as it fades in, and rises away as the
 * next one comes; mirrored when going back ([forward] false). It takes taps from its first frame, and
 * none once it is on its way out. Turned around part way, or let go of by a Back swipe, it goes on from
 * where it is.
 */
@Composable
private fun SettingsPageSlot(
    motion: PageMotion,
    visible: Boolean,
    forward: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animationsDisabled = rememberAnimationsDisabled()
    val followed = motion.followed
    val enterFrom = if (forward) 1f else -1f
    LaunchedEffect(motion, visible, followed, animationsDisabled) {
        val arriving = !motion.present
        if (visible || followed) motion.present = true
        when {
            followed -> Unit
            animationsDisabled -> {
                motion.follow(travel = 0f, alpha = if (visible) 1f else 0f)
                motion.present = visible
            }
            visible -> {
                if (arriving) motion.travel.snapTo(enterFrom)
                launch { motion.alpha.animateTo(1f, V2Motion.enter()) }
                motion.travel.animateTo(0f, V2Motion.settle())
            }
            motion.present -> {
                coroutineScope {
                    val leaving = launch { motion.travel.animateTo(-enterFrom, V2Motion.settle()) }
                    motion.alpha.animateTo(0f, V2Motion.fast())
                    leaving.cancel()
                }
                motion.present = false
            }
        }
    }
    val drawn = if (animationsDisabled) visible else visible || followed || motion.present
    if (!drawn) return
    Box(
        modifier
            .graphicsLayer {
                if (!animationsDisabled) {
                    translationY = motion.travel.value * V2Motion.slide.toPx()
                    alpha = motion.alpha.value
                }
            }
            .then(if (visible) Modifier else Modifier.touchedBeneath()),
        propagateMinConstraints = true,
    ) { content() }
}

/**
 * Back from [leaving]. A swipe takes it down and out with the finger, and brings [beneath] into its
 * place: the first fades before the second shows, so their rows are never read through each other.
 * Let go, [onBack] runs at once and both go on from there; called off, both return. With no swipe to
 * follow (the Back button, or animations off) it only goes back.
 */
@Composable
private fun SettingsPageBackHandler(enabled: Boolean, leaving: PageMotion, beneath: PageMotion?, onBack: () -> Unit) {
    val animationsDisabled by rememberUpdatedState(rememberAnimationsDisabled())
    val currentOnBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled = enabled) { swipe ->
        try {
            swipe.collect { event ->
                if (animationsDisabled) return@collect
                leaving.followed = true
                beneath?.followed = true
                val progress = event.progress.coerceIn(0f, 1f)
                leaving.follow(travel = progress, alpha = 1f - progress / BackSwipeTurn)
                beneath?.follow(travel = progress - 1f, alpha = (progress - BackSwipeTurn) / (BackSwipeShown - BackSwipeTurn))
            }
            currentOnBack()
        } finally {
            leaving.followed = false
            beneath?.followed = false
        }
    }
}

/** How far through a Back swipe the page it leaves has faded out, and the one beneath starts to show. */
private const val BackSwipeTurn = 0.2f

/** How far through it the page beneath shows in full: within the length of an ordinary swipe. */
private const val BackSwipeShown = 0.5f

/** What Back does on a page: [onBack] goes to [page], which [SettingsPageHost] draws with [state] while a swipe is still deciding. */
internal class SettingsPageBack<P, S>(val page: P, val state: S, val onBack: () -> Unit)

/**
 * Shows [page], one of [pages], moving forward to a page as deep or deeper by [depthOf] and back to
 * a shallower one. Back finds the page beneath as it was left; a page that was itself left by Back
 * opens fresh next time. [content] draws [state], and a page on its way out keeps the last state it
 * was shown with, so [state] carries whatever the page must not lose meanwhile. [back] is what Back
 * does here, null where it belongs to whoever shows the host.
 */
@Composable
internal fun <P : Enum<P>, S> SettingsPageHost(
    page: P,
    state: S,
    pages: List<P>,
    depthOf: (P) -> Int,
    back: SettingsPageBack<P, S>?,
    modifier: Modifier = Modifier,
    content: @Composable (S) -> Unit,
) {
    val savedPages = rememberSaveableStateHolder()
    LaunchedEffect(page) {
        pages
            .filter { other -> other != page && depthOf(other) >= depthOf(page) }
            .forEach { other -> savedPages.removeState(other.name) }
    }
    val move = remember { LastMove(page) }
    if (move.page != page) {
        move.forward = depthOf(page) >= depthOf(move.page)
        move.page = page
    }
    val motions = remember(pages) { pages.associateWith { shown -> PageMotion(shown = shown == page) } }
    // A swipe called off sends the page beneath back up, as opening this one did.
    if (motions.getValue(page).followed) move.forward = true
    SettingsPageBackHandler(
        enabled = back != null,
        leaving = motions.getValue(page),
        beneath = back?.page?.takeIf { beneath -> beneath != page }?.let(motions::getValue),
        onBack = { back?.onBack?.invoke() },
    )
    // Not AnimatedContent: turned back part way, it keeps the leaving page on top, where it takes the taps.
    Box(modifier, propagateMinConstraints = true) {
        pages.forEach { shown ->
            key(shown) {
                val motion = motions.getValue(shown)
                val isCurrent = shown == page
                SettingsPageSlot(
                    motion = motion,
                    visible = isCurrent,
                    forward = move.forward,
                    modifier = Modifier.zIndex(if (isCurrent) 1f else 0f),
                ) {
                    val last = remember { LastState(state) }
                    if (isCurrent) last.state = state else if (motion.followed && back != null) last.state = back.state
                    savedPages.SaveableStateProvider(shown.name) { content(last.state) }
                }
            }
        }
    }
}

/** The page last moved to, and which way that was. Not snapshot state: only the host's composition writes and reads it. */
private class LastMove<P>(var page: P, var forward: Boolean = true)

/** What a page was last shown with. Not snapshot state: only the page's own composition writes and reads it. */
private class LastState<S>(var state: S)

/**
 * A page drawn over Settings, which stays composed beneath it so Back lands on the page it left.
 * It comes and goes as a settings page does, and [onBack] closes it.
 */
@Composable
internal fun SettingsOverlayPage(visible: Boolean, onBack: () -> Unit, content: @Composable () -> Unit) {
    val motion = remember { PageMotion(shown = visible) }
    SettingsPageBackHandler(enabled = visible, leaving = motion, beneath = null, onBack = onBack)
    SettingsPageSlot(
        motion = motion,
        visible = visible,
        forward = visible,
        modifier = Modifier.v2ModalFocus(open = visible, onlyFromKeys = true),
        content = content,
    )
}
