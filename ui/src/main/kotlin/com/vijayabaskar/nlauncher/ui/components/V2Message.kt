package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing

/**
 * Where there is nothing to show: one sentence that says so and what to do about it, with the button
 * that does it when [actionLabel] and [onAction] are both given.
 *
 * It has no entrance, because in Search it can come and go with every key.
 */
@Composable
fun V2Message(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(V2Spacing.sheetPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(V2Spacing.pageRowGap),
    ) {
        Text(
            text = text,
            style = LauncherTheme.typography.body,
            color = LauncherTheme.colors.text2,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            V2ActionButton(label = actionLabel, onClick = onAction, compact = true, style = V2ActionStyle.Secondary)
        }
    }
}
