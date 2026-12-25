package com.vijayabaskar.nlauncher.notes

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2IconButton
import com.vijayabaskar.nlauncher.ui.components.V2TextField

/** Looks for words in the open note. It stands in for the pad's bar. */
@Composable
internal fun FindBar(find: FindState, count: Int, onQuery: (String) -> Unit, onStep: (Int) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(PageBar, verticalAlignment = Alignment.CenterVertically) {
        V2TextField(
            value = find.query,
            onValueChange = onQuery,
            placeholder = stringResource(R.string.find_label),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onStep(1) }),
            trailing = if (find.query.isBlank()) null else ({
                Text(
                    text = if (count == 0) stringResource(R.string.find_none) else stringResource(R.string.find_count, find.current + 1, count),
                    style = LauncherTheme.typography.accessory,
                    color = LauncherTheme.colors.text2,
                    modifier = Modifier.padding(end = V2Spacing.pageMargin).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        V2IconButton(NoteGlyphs.Up, stringResource(R.string.find_previous), onClick = { onStep(-1) }, enabled = count > 0)
        V2IconButton(NoteGlyphs.Down, stringResource(R.string.find_next), onClick = { onStep(1) }, enabled = count > 0)
        V2IconButton(V2Glyphs.Close, stringResource(R.string.find_close), onClick = onClose)
    }
}
