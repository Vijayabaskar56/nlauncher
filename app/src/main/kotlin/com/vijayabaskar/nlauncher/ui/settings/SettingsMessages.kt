package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import kotlinx.coroutines.delay

/** A message on show. Not a data class: the same words shown twice are two messages, each with its own time. */
internal class SettingsMessage(
    val text: String,
    val actionLabel: String?,
    val success: Boolean,
    val onAction: () -> Unit,
)

/** Tells the user something on [SettingsMessageHost]'s pill. A new message takes the place of the last. */
@Stable
internal class SettingsMessages(private val isHosted: Boolean = true) {
    private val shown = mutableStateOf<SettingsMessage?>(null)

    val current: SettingsMessage? get() = shown.value

    /**
     * Shows [text], with a button when [actionLabel] is set, such as "Undo". [success] draws a check,
     * for a result that is off screen. The caller plays the haptic, when a finger asked for this.
     */
    fun show(text: String, actionLabel: String? = null, success: Boolean = false, onAction: () -> Unit = {}) {
        if (isHosted) shown.value = SettingsMessage(text, actionLabel, success, onAction)
    }

    fun clear() {
        shown.value = null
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
 * [LocalSettingsMessages]. Each message stays [V2MessageWindowMs], or longer when the user has asked
 * Android for more time. Give [modifier] the window insets, keyboard included, so the pill clears them.
 */
@Composable
internal fun SettingsMessageHost(
    modifier: Modifier = Modifier,
    messages: SettingsMessages = remember { SettingsMessages() },
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSettingsMessages provides messages) {
        Box(modifier = modifier) {
            content()
            CurrentMessage(messages, Modifier.align(Alignment.BottomCenter).padding(V2Spacing.pageMargin))
        }
    }
}

/** Reads the message on its own, so showing one never recomposes the page behind it. */
@Composable
private fun CurrentMessage(messages: SettingsMessages, modifier: Modifier) {
    val message = messages.current
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        val windowMs = accessibility?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = V2MessageWindowMs,
            containsText = true,
            containsControls = message.actionLabel != null,
        )
        delay(windowMs ?: V2MessageWindowMs)
        messages.clear()
    }
    V2MessagePill(
        message = message?.text,
        actionLabel = message?.actionLabel,
        success = message?.success == true,
        onAction = {
            messages.clear()
            message?.onAction?.invoke()
        },
        modifier = modifier,
    )
}
