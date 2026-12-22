package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.ui.components.V2SurfaceSpecs
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled

/** How far a page slides as it comes and goes. */
private val PageSlide = 28.dp

/**
 * The one way a settings page gives way to another: the new page rises [PageSlide] and fades in
 * while the old one rises away, mirrored when going back (`forward` false).
 */
@Composable
private fun rememberSettingsPageTransform(): (forward: Boolean) -> ContentTransform {
    val animationsDisabled = rememberAnimationsDisabled()
    val slidePx = with(LocalDensity.current) { PageSlide.roundToPx() }
    return remember(animationsDisabled, slidePx) {
        { forward -> settingsPageTransform(forward, slidePx, animationsDisabled) }
    }
}

private fun settingsPageTransform(forward: Boolean, slidePx: Int, animationsDisabled: Boolean): ContentTransform {
    // Every page fills the screen, so there is no size to animate between.
    if (animationsDisabled) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
    val enterFrom = if (forward) slidePx else -slidePx
    val enter = fadeIn(V2SurfaceSpecs.enter(animationsDisabled = false)) +
        slideInVertically(V2SurfaceSpecs.slide(animationsDisabled = false)) { enterFrom }
    val exit = fadeOut(V2SurfaceSpecs.exit(animationsDisabled = false)) +
        slideOutVertically(V2SurfaceSpecs.slide(animationsDisabled = false)) { -enterFrom }
    return ContentTransform(enter, exit, sizeTransform = null)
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
    val pageTransform = rememberSettingsPageTransform()
    val savedPages = rememberSaveableStateHolder()
    LaunchedEffect(page) {
        pages
            .filter { other -> other != page && depthOf(other) >= depthOf(page) }
            .forEach { other -> savedPages.removeState(other.name) }
    }
    // The page alone is the target: a new target for the same page, such as a save answering part way
    // through a move, makes AnimatedContent drop the page on its way out.
    AnimatedContent(
        targetState = page,
        modifier = modifier,
        transitionSpec = { pageTransform(depthOf(targetState) >= depthOf(initialState)) },
        label = label,
    ) { shown ->
        val last = remember { LastState(state) }
        if (shown == page) last.state = state
        savedPages.SaveableStateProvider(shown.name) { content(last.state) }
    }
}

/** What a page was last shown with. Not snapshot state: only the page's own composition writes and reads it. */
private class LastState<S>(var state: S)

/**
 * A page drawn over Settings, which stays composed beneath it so Back lands on the page it left.
 * It comes and goes as a settings page does.
 */
@Composable
internal fun SettingsOverlayPage(visible: Boolean, content: @Composable () -> Unit) {
    val pageTransform = rememberSettingsPageTransform()
    AnimatedVisibility(
        visible = visible,
        enter = pageTransform(true).targetContentEnter,
        exit = pageTransform(false).initialContentExit,
        label = "settingsOverlayPage",
    ) {
        content()
    }
}
