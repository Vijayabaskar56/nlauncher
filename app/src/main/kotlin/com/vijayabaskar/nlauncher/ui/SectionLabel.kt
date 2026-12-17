package com.vijayabaskar.nlauncher.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import com.vijayabaskar.nlauncher.theme.LauncherTheme

/**
 * A section label: small tracked mono in capitals. The capitals are only drawn; accessibility
 * reads and finds [title] as written, so a screen reader does not spell it out letter by letter
 * and a test can look the section up by its name.
 */
@Composable
internal fun SectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = LauncherTheme.colors.textTertiary,
) {
    Text(
        text = title.uppercase(),
        style = LauncherTheme.typography.section,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clearAndSetSemantics {
            heading()
            text = AnnotatedString(title)
        },
    )
}
