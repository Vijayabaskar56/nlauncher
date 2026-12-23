package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.home.touchedBeneath

/**
 * One settings page coming or going: it rises [V2Motion.slide] as it fades in, and rises away as the
 * next one comes; mirrored when going back ([forward] false). It takes taps from its first frame, and
 * none once it is on its way out. Turned around part way, it goes back from where it is.
 */
@Composable
private fun SettingsPageSlot(visible: Boolean, forward: Boolean, label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val animationsDisabled = rememberAnimationsDisabled()
    val slidePx = with(LocalDensity.current) { V2Motion.slide.roundToPx() }
    val enterFrom = if (forward) slidePx else -slidePx
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (animationsDisabled) {
            EnterTransition.None
        } else {
            fadeIn(V2Motion.enter()) + slideInVertically(V2Motion.settleOffset) { enterFrom }
        },
        exit = if (animationsDisabled) {
            ExitTransition.None
        } else {
            fadeOut(V2Motion.fast()) + slideOutVertically(V2Motion.settleOffset) { -enterFrom }
        },
        label = label,
    ) {
        Box(if (visible) Modifier else Modifier.touchedBeneath(), propagateMinConstraints = true) { content() }
    }
}

/**
 * Shows [page], one of [pages], moving forward to a page as deep or deeper by [depthOf] and back to
 * a shallower one. Back finds the page beneath as it was left; a page that was itself left by Back
 * opens fresh next time. [content] draws [state], and a page on its way out keeps the last state it
 * was shown with, so [state] carries whatever the page must not lose meanwhile.
 */
@Composable
internal fun <P : Enum<P>, S> SettingsPageHost(
    page: P,
    state: S,
    pages: List<P>,
    depthOf: (P) -> Int,
    label: String,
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
    // Not AnimatedContent: turned back part way, it keeps the leaving page on top, where it takes the taps.
    Box(modifier, propagateMinConstraints = true) {
        pages.forEach { shown ->
            key(shown) {
                val isCurrent = shown == page
                SettingsPageSlot(
                    visible = isCurrent,
                    forward = move.forward,
                    label = label,
                    modifier = Modifier.zIndex(if (isCurrent) 1f else 0f),
                ) {
                    val last = remember { LastState(state) }
                    if (isCurrent) last.state = state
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
 * It comes and goes as a settings page does.
 */
@Composable
internal fun SettingsOverlayPage(visible: Boolean, content: @Composable () -> Unit) {
    SettingsPageSlot(visible = visible, forward = visible, label = "settingsOverlayPage", content = content)
}
