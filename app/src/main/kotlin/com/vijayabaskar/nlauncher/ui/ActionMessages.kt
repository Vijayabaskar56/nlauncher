package com.vijayabaskar.nlauncher.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2MessagePill
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic
import kotlinx.coroutines.delay

/**
 * What came of an action whose sheet has closed, said over Search. The activity owns it: the sheet
 * that asked is gone by the time there is an answer.
 */
@Stable
internal class ActionMessages {
    /** One message. Each is a new object, so the same words twice restart their time. */
    class Message(@param:StringRes val text: Int, val isSuccess: Boolean)

    var current: Message? by mutableStateOf(null)
        private set

    fun show(@StringRes text: Int, isSuccess: Boolean = false) {
        current = Message(text, isSuccess)
    }

    /** Answers a tap on Add to Home, whichever way it went. */
    fun show(outcome: AddToHomeOutcome) = when (outcome) {
        AddToHomeOutcome.Added -> show(R.string.pin_added, isSuccess = true)
        AddToHomeOutcome.AlreadyThere -> show(R.string.action_add_to_home_already)
        AddToHomeOutcome.NoRoom -> show(R.string.action_add_to_home_no_room)
    }

    /** Clears [message] once its time is up, unless a newer one has replaced it. */
    fun expire(message: Message) {
        if (current === message) current = null
    }
}

/** Shows [messages] just above the search field, and above the keyboard while it is up. */
@Composable
internal fun ActionMessagePill(messages: ActionMessages, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val message = messages.current
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        haptic.performV2Haptic(if (message.isSuccess) V2HapticType.Drop else V2HapticType.Reject)
        delay(V2MessageWindowMs)
        messages.expire(message)
    }
    Box(modifier = modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        V2MessagePill(
            message = message?.let { shown -> stringResource(shown.text) },
            success = message?.isSuccess == true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = V2Spacing.searchMargin)
                .padding(bottom = V2Spacing.askPillCompactHeight + V2Spacing.searchMargin * 2),
        )
    }
}
