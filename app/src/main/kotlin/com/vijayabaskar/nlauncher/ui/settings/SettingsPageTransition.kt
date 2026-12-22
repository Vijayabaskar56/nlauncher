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
 * Shows the page [target] is on, out of [pages], moving forward to a page as deep or deeper by
 * [depthOf] and back to a shallower one. Back finds the page beneath as it was left; a page that
 * was itself left by Back opens fresh next time. A page on its way out keeps drawing the last
 * target it had, so [target] carries whatever the page must not lose meanwhile.
 */
@Composable
internal fun <T, P : Enum<P>> SettingsPageHost(
    target: T,
    pageOf: (T) -> P,
    pages: List<P>,
    depthOf: (P) -> Int,
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val pageTransform = rememberSettingsPageTransform()
    val savedPages = rememberSaveableStateHolder()
    val page = pageOf(target)
    LaunchedEffect(page) {
        pages
            .filter { other -> other != page && depthOf(other) >= depthOf(page) }
            .forEach { other -> savedPages.removeState(other.name) }
    }
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentKey = pageOf,
        transitionSpec = { pageTransform(depthOf(pageOf(targetState)) >= depthOf(pageOf(initialState))) },
        label = label,
    ) { shown ->
        savedPages.SaveableStateProvider(pageOf(shown).name) { content(shown) }
    }
}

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
