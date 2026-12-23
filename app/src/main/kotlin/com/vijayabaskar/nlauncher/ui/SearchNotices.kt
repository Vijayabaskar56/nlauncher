package com.vijayabaskar.nlauncher.ui

import androidx.annotation.StringRes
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
import com.vijayabaskar.nlauncher.ui.components.v2MessageWindowMs
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import kotlinx.coroutines.delay

/**
 * What came of an action, in the words of [text] with [name] in them. Each is a new object, so the
 * same words twice restart their time. With [undo] the pill offers to take the action back.
 */
class SearchNotice internal constructor(
    @param:StringRes val text: Int,
    internal val haptic: V2HapticType,
    val name: String? = null,
    val isSuccess: Boolean = false,
    val undo: (() -> Unit)? = null,
)

/**
 * What came of an action on a result, for the one message pill over Search or All apps: the sheet
 * that asked has closed by then. The activity owns one for each surface: the two overlap while one
 * replaces the other, and a shared one would play its haptic twice and be cleared by the surface
 * leaving.
 */
@Stable
class SearchNotices {
    var current: SearchNotice? by mutableStateOf(null)
        private set

    /** The query showing when the pill came up; null while there is no pill to draw. */
    private var shownFor: String? by mutableStateOf(null)

    /** [name] was hidden, and [undo] brings it back, as Home's pill does for a removed tile. */
    fun hidden(name: String, query: String, undo: () -> Unit) =
        show(SearchNotice(R.string.launcher_hidden_notice, V2HapticType.Drop, name = name, undo = undo), query)

    fun failed(@StringRes text: Int, query: String) = show(SearchNotice(text, V2HapticType.Reject), query)

    /** An action that left no other trace worked. */
    fun done(@StringRes text: Int, query: String) = show(SearchNotice(text, V2HapticType.Drop, isSuccess = true), query)

    /** Answers a tap on Add to Home, whichever way it went. */
    fun addedToHome(outcome: AddToHomeOutcome, query: String) = when (outcome) {
        AddToHomeOutcome.Added -> show(SearchNotice(R.string.pin_added, V2HapticType.Drop, isSuccess = true), query)
        AddToHomeOutcome.AlreadyThere -> failed(R.string.action_add_to_home_already, query)
        AddToHomeOutcome.NoRoom -> failed(R.string.action_add_to_home_no_room, query)
    }

    private fun show(notice: SearchNotice, query: String) {
        shownFor = query
        current = notice
    }

    /**
     * Whether the pill belongs over [query]. The next keystroke makes it false, which takes the pill
     * out at once: nothing may leave slowly while a query is typed.
     */
    fun showsOver(query: String): Boolean = shownFor == query

    /** Whether there is a pill at all, for a surface where nothing is typed. */
    val hasPill: Boolean get() = shownFor != null

    /** Takes [notice] away once its time is up, unless a newer one has replaced it. */
    fun expire(notice: SearchNotice) {
        if (current === notice) current = null
    }

    fun clear() {
        current = null
        shownFor = null
    }
}

/** "Hidden Chrome · Undo" or "Added to Home". Compose it only while [notices] has a pill: at rest it costs nothing. */
@Composable
internal fun SearchNoticePill(notices: SearchNotices, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    // Told a frame late, so a pill composed for this notice has a hidden state to rise from.
    var shown by remember { mutableStateOf<SearchNotice?>(null) }
    val notice = notices.current
    val windowMs = v2MessageWindowMs(hasAction = notice?.undo != null)
    LaunchedEffect(notice) {
        shown = notice
        if (notice == null) return@LaunchedEffect
        haptics.performV2Haptic(notice.haptic)
        delay(windowMs)
        notices.expire(notice)
    }
    DisposableEffect(notices) { onDispose { notices.clear() } }
    V2MessagePill(
        message = shown?.let { said -> said.name?.let { stringResource(said.text, it) } ?: stringResource(said.text) },
        modifier = modifier,
        success = shown?.isSuccess == true,
        actionLabel = shown?.undo?.let { stringResource(R.string.home_undo) },
        onAction = {
            shown?.let { undone ->
                undone.undo?.invoke()
                notices.expire(undone)
            }
        },
    )
}
