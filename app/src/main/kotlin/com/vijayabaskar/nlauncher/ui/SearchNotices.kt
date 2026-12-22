package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import kotlinx.coroutines.delay

/** Something just hidden, by [name], and how to bring it back. */
class HiddenNotice internal constructor(val name: String, val undo: () -> Unit)

/**
 * What was just hidden from Search or All apps, for the pill that offers Undo, as Home's does for a
 * removed tile. The activity owns one for each: the two surfaces overlap while one replaces the
 * other, and a shared one would play its haptic twice and be cleared by the surface leaving.
 */
@Stable
class SearchNotices {
    var current: HiddenNotice? by mutableStateOf(null)
        private set

    /** The query showing when the pill came up; null while there is no pill to draw. */
    private var shownFor: String? by mutableStateOf(null)

    fun hidden(name: String, query: String, undo: () -> Unit) {
        shownFor = query
        current = HiddenNotice(name, undo)
    }

    /**
     * Whether the pill belongs over [query]. The next keystroke makes it false, which takes the pill
     * out at once: nothing may leave slowly while a query is typed.
     */
    fun showsOver(query: String): Boolean = shownFor == query

    /** Whether there is a pill at all, for a surface where nothing is typed. */
    val hasPill: Boolean get() = shownFor != null

    /** Takes [notice] away once its time is up, unless a newer one has replaced it. */
    fun expire(notice: HiddenNotice) {
        if (current === notice) current = null
    }

    fun clear() {
        current = null
        shownFor = null
    }
}

/** "Hidden Chrome · Undo". Compose it only while [notices] has a pill: at rest it costs nothing. */
@Composable
internal fun SearchNoticePill(notices: SearchNotices, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    // Told a frame late, so a pill composed for this notice has a hidden state to rise from.
    var shown by remember { mutableStateOf<HiddenNotice?>(null) }
    val notice = notices.current
    LaunchedEffect(notice) {
        shown = notice
        if (notice == null) return@LaunchedEffect
        haptics.performV2Haptic(V2HapticType.Drop)
        delay(V2MessageWindowMs)
        notices.expire(notice)
    }
    DisposableEffect(notices) { onDispose { notices.clear() } }
    V2MessagePill(
        message = shown?.let { stringResource(R.string.launcher_hidden_notice, it.name) },
        modifier = modifier,
        actionLabel = stringResource(R.string.home_undo),
        onAction = {
            shown?.let { undone ->
                undone.undo()
                notices.expire(undone)
            }
        },
    )
}
