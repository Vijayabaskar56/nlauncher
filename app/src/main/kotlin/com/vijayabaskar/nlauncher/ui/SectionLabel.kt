package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vijayabaskar.nlauncher.ui.components.V2SectionLabelRow
import com.vijayabaskar.nlauncher.ui.components.V2SectionTone

/**
 * Legacy alias kept for sheets and sections outside Settings: a tracked mono uppercase label
 * whose semantics keep the title as written. Delegates to [V2SectionLabelRow] so there is one
 * label recipe and one spacing/palette token set.
 */
@Composable
internal fun SectionLabel(
    title: String,
    modifier: Modifier = Modifier,
) {
    V2SectionLabelRow(
        title = title,
        tone = V2SectionTone.Page,
        modifier = modifier,
    )
}
