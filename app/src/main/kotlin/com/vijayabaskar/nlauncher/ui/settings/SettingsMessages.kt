package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.v2MessageWindowMs
import kotlinx.coroutines.delay

/** A message on show. Not a data class: the same words shown twice are two messages, each with its own time. */
internal class SettingsMessage(
    val text: String,
    val actionLabel: String?,
    val success: Boolean,
    val onAction: () -> Unit,
    val onExpired: () -> Unit,
)

/** Tells the user something on [SettingsMessageHost]'s pill. A new message takes the place of the last. */
@Stable
internal class SettingsMessages(private val isHosted: Boolean = true) {
    private val shown = mutableStateOf<SettingsMessage?>(null)

    val current: SettingsMessage? get() = shown.value

    /**
     * Shows [text], with a button when [actionLabel] is set, such as "Undo". [success] draws a check,
     * for a result that is off screen. [onExpired] runs once the button can no longer be tapped and was
     * not, for what an Undo was holding on to. The caller plays the haptic, when a finger asked for this.
     */
    fun show(
        text: String,
        actionLabel: String? = null,
        success: Boolean = false,
        onExpired: () -> Unit = {},
        onAction: () -> Unit = {},
    ) {
        clear()
        if (isHosted) shown.value = SettingsMessage(text, actionLabel, success, onAction, onExpired) else onExpired()
    }

    /** Takes the message away, as its time running out does. */
    fun clear() {
        val expired = shown.value ?: return
        shown.value = null
        expired.onExpired()
    }

    /** Runs the message's button, which takes the message away. */
    internal fun act() {
        val message = shown.value ?: return
        shown.value = null
        message.onAction()
    }
}

/** Posts to this pill what a list did, with "Undo" where there is something to put back. */
@Composable
internal fun rememberPostMessage(messages: SettingsMessages): PostMessage {
    val undoLabel = stringResource(R.string.home_undo)
    return remember(messages, undoLabel) {
        { text, undo -> messages.show(text, actionLabel = undoLabel.takeIf { undo != null }, onAction = undo ?: {}) }
    }
}

/** Where a settings page posts its messages. Without a [SettingsMessageHost] around it, they go nowhere. */
internal val LocalSettingsMessages = staticCompositionLocalOf { SettingsMessages(isHosted = false) }

/**
 * Draws [content] and, over its bottom edge, the pill for whatever is posted to
 * [LocalSettingsMessages]. Each message stays [v2MessageWindowMs]. Give [modifier] the window insets, keyboard included, so the pill clears them.
 */
@Composable
internal fun SettingsMessageHost(
    modifier: Modifier = Modifier,
    messages: SettingsMessages = remember { SettingsMessages() },
    /** Keeps the message clear of the system bars, where [content] runs under them. */
    messageModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    DisposableEffect(messages) { onDispose(messages::clear) }
    CompositionLocalProvider(LocalSettingsMessages provides messages) {
        Box(modifier = modifier) {
            content()
            CurrentMessage(messages, Modifier.align(Alignment.BottomCenter).then(messageModifier).padding(V2Spacing.pageMargin))
        }
    }
}

/** Reads the message on its own, so showing one never recomposes the page behind it. */
@Composable
private fun CurrentMessage(messages: SettingsMessages, modifier: Modifier) {
    val message = messages.current
    val windowMs = v2MessageWindowMs(hasAction = message?.actionLabel != null)
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        delay(windowMs)
        messages.clear()
    }
    V2MessagePill(
        message = message?.text,
        actionLabel = message?.actionLabel,
        success = message?.success == true,
        onAction = messages::act,
        modifier = modifier,
    )
}
