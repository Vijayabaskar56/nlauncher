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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.V2BackCard
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.components.rememberV2BackCard
import com.vijayabaskar.nlauncher.ui.components.v2BackBeneath
import com.vijayabaskar.nlauncher.ui.components.v2BackCard
import com.vijayabaskar.nlauncher.ui.components.v2ModalFocus
import com.vijayabaskar.nlauncher.ui.touchedBeneath
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Where one page is on its way in or out. */
private class PageMotion(shown: Boolean, val card: V2BackCard = V2BackCard()) {
    /** How far off its place it is, in [V2Motion.slide]s: 1 is below, where the next page comes from, and -1 above. */
    val travel = Animatable(0f)
    val alpha = Animatable(if (shown) 1f else 0f)

    /** Still drawn, though it may be on its way out. */
    var present by mutableStateOf(shown)

    /** Taken up by a Back swipe, as the page it leaves or the one it leads to. */
    var swiped by mutableStateOf(false)

    /** The page a Back swipe is taking off this one, until that has gone or is back in its place. */
    var above by mutableStateOf<PageMotion?>(null)

    /** The page its host shows. Not snapshot state: only the host's composition writes it, before any effect reads it. */
    var isCurrent = shown
}

private suspend fun V2BackCard.awaitRest() {
    snapshotFlow { isActive }.first { active -> !active }
}

/**
 * One settings page coming or going: it rises [V2Motion.slide] as it fades in, and rises away as the
 * next one comes; mirrored when going back ([forward] false). A Back swipe holds it as a card instead,
 * which leaves to the side when let go, or returns, with the page beneath drawn behind it. It takes
 * taps from its first frame, and none once it is on its way out. Turned around part way, it goes on
 * from where it is. [contentModifier] is for what the content alone keeps clear of, such as the system
 * bars, which the page itself runs under.
 */
@Composable
private fun SettingsPageSlot(
    motion: PageMotion,
    visible: Boolean,
    forward: Boolean,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animationsDisabled = rememberAnimationsDisabled()
    val swiped = motion.swiped
    val enterFrom = if (forward) 1f else -1f
    LaunchedEffect(motion, visible, swiped, animationsDisabled) {
        val arriving = !motion.present
        if (visible || swiped) motion.present = true
        val above = motion.above
        when {
            animationsDisabled -> {
                motion.travel.snapTo(0f)
                motion.alpha.snapTo(if (visible) 1f else 0f)
                motion.card.reset()
                motion.present = visible
            }
            visible || swiped -> {
                if (arriving) {
                    motion.travel.snapTo(if (swiped) 0f else enterFrom)
                    if (swiped) motion.alpha.snapTo(1f)
                }
                val isUnderFinger = visible && swiped
                if (!isUnderFinger) launch { motion.card.settleBack() }
                launch { motion.alpha.animateTo(1f, V2Motion.enter()) }
                launch { motion.travel.animateTo(0f, V2Motion.settle()) }
                if (!swiped && above != null) {
                    above.card.awaitRest()
                    motion.above = null
                }
            }
            // The swipe that brought it was called off: it stays until the page above covers it again.
            motion.present && above != null && above.isCurrent -> {
                above.card.awaitRest()
                motion.present = false
                motion.above = null
            }
            motion.present && motion.card.isActive -> {
                motion.card.leave()
                motion.present = false
                motion.alpha.snapTo(0f)
                motion.card.reset()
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
    val drawn = if (animationsDisabled) visible else visible || swiped || motion.present
    if (!drawn) return
    Box(
        modifier
            .graphicsLayer {
                if (!animationsDisabled) {
                    translationY = motion.travel.value * V2Motion.slide.toPx()
                    alpha = motion.alpha.value
                }
            }
            .v2BackBeneath(motion.above?.card)
            .v2BackCard(motion.card, ground = LauncherTheme.colors.bg)
            .then(if (visible) Modifier else Modifier.touchedBeneath())
            .then(contentModifier),
        propagateMinConstraints = true,
    ) { content() }
}

/**
 * Back from [leaving]. A swipe holds it as a card, with [beneath] drawn behind it. Let go, [onBack]
 * runs at once and the card leaves from there; called off, it returns. With no swipe to follow (the
 * Back button, or animations off) it only goes back.
 */
@Composable
private fun SettingsPageBackHandler(enabled: Boolean, leaving: PageMotion, beneath: PageMotion?, onBack: () -> Unit) {
    val animationsDisabled by rememberUpdatedState(rememberAnimationsDisabled())
    val currentOnBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled = enabled) { swipe ->
        leaving.card.begin()
        try {
            swipe.collect { event ->
                if (animationsDisabled) return@collect
                beneath?.above = leaving
                beneath?.swiped = true
                leaving.swiped = true
                leaving.card.follow(event)
            }
            currentOnBack()
        } finally {
            leaving.swiped = false
            beneath?.swiped = false
        }
    }
}

/** What Back does on a page: [onBack] goes to [page], which [SettingsPageHost] draws with [state] while a swipe is still deciding. */
internal class SettingsPageBack<P, S>(val page: P, val state: S, val onBack: () -> Unit)

/**
 * Shows [page], one of [pages], moving forward to a page as deep or deeper by [depthOf] and back to
 * a shallower one. Back finds the page beneath as it was left; a page that was itself left by Back
 * opens fresh next time. [content] draws [state], and a page on its way out keeps the last state it
 * was shown with, so [state] carries whatever the page must not lose meanwhile. [back] is what Back
 * does here, null where it belongs to whoever shows the host. The host reaches the edges of the
 * screen, so that a page swiped back is a whole one; [contentModifier] keeps what is on it clear of the
 * system bars.
 */
@Composable
internal fun <P : Enum<P>, S> SettingsPageHost(
    page: P,
    state: S,
    pages: List<P>,
    depthOf: (P) -> Int,
    back: SettingsPageBack<P, S>?,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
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
    motions.forEach { (shown, motion) -> motion.isCurrent = shown == page }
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
                    modifier = Modifier.zIndex(
                        when {
                            // On its way out to the side, it still covers the page it uncovers.
                            motion.card.isActive -> 2f
                            isCurrent -> 1f
                            else -> 0f
                        },
                    ),
                    contentModifier = contentModifier,
                ) {
                    val last = remember { LastState(state) }
                    if (isCurrent) last.state = state else if (motion.swiped && back != null) last.state = back.state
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
 * It comes and goes as a settings page does, and [onBack] closes it. Draw what is beneath it with
 * [v2BackBeneath] and the same [card].
 */
@Composable
internal fun SettingsOverlayPage(
    visible: Boolean,
    onBack: () -> Unit,
    card: V2BackCard = rememberV2BackCard(),
    content: @Composable () -> Unit,
) {
    val motion = remember(card) { PageMotion(shown = visible, card = card) }
    SettingsPageBackHandler(enabled = visible, leaving = motion, beneath = null, onBack = onBack)
    SettingsPageSlot(
        motion = motion,
        visible = visible,
        forward = visible,
        modifier = Modifier.v2ModalFocus(open = visible, onlyFromKeys = true),
        content = content,
    )
}
