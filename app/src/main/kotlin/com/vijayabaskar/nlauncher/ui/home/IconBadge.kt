package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.MAX_BADGE_COUNT
import com.vijayabaskar.nlauncher.notifications.badgeLabel
import com.vijayabaskar.nlauncher.theme.LauncherTheme

private val BadgeMinSize = 16.dp
private val BadgeHorizontalPadding = 4.dp

/** How far the badge hangs past the icon's corner, so it marks the icon without covering it. */
private val BadgeOverhang = 5.dp
private val BadgeTextSize = 10.sp

/** The mark on an icon's corner for an app with [count] notifications. Draws nothing for none. */
@Composable
internal fun IconBadge(count: Int, modifier: Modifier = Modifier) {
    val label = badgeLabel(count) ?: return
    val spoken = if (count > MAX_BADGE_COUNT) {
        stringResource(R.string.badge_notification_count_many, MAX_BADGE_COUNT)
    } else {
        pluralStringResource(R.plurals.badge_notification_count, count, count)
    }
    val colors = LauncherTheme.colors

    Box(
        modifier = modifier
            // An offset moves the drawing without growing the icon's box, so rows keep their layout.
            .offset(x = BadgeOverhang, y = -BadgeOverhang)
            .defaultMinSize(minWidth = BadgeMinSize, minHeight = BadgeMinSize)
            .background(colors.accent, CircleShape)
            .padding(horizontal = BadgeHorizontalPadding)
            // Joins the row's spoken text; the title text that finds the row stays untouched.
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = LauncherTheme.typography.accessory.copy(
                fontSize = BadgeTextSize,
                lineHeight = BadgeTextSize,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.onAccent,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
