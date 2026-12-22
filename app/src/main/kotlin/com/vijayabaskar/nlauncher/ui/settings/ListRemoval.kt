package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2HapticType
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.performV2Haptic

/** Shows [text] in the page's message pill, with an Undo button that runs [undo] when it is given. */
internal typealias PostMessage = (text: String, undo: (() -> Unit)?) -> Unit

/**
 * The X that takes a row out of its list: it asks nothing, since the message that follows has an
 * Undo. [label] names the row, as in "Remove Chrome".
 */
@Composable
internal fun ListRemoveButton(label: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    V2IconButton(
        glyph = V2Glyphs.Close,
        label = label,
        onClick = {
            haptic.performV2Haptic(V2HapticType.Drop)
            onRemove()
        },
        tint = LauncherTheme.colors.text2,
        modifier = modifier,
    )
}
