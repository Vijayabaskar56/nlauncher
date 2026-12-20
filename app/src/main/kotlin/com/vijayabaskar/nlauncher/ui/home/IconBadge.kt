package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.MAX_BADGE_COUNT
import com.vijayabaskar.nlauncher.notifications.badgeLabel
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled

private val BadgeMinSize = HomeMetrics.indicatorBand
private val BadgeHorizontalPadding = HomeMetrics.labelGap

/**
 * The mark on an icon's corner for an app with [count] notifications. Draws nothing for none.
 * Only a badge appearing (0 -> >0) or disappearing (>0 -> 0) animates; count changes within a
 * visible badge swap their digits immediately.
 */
@Composable
internal fun IconBadge(count: Int, modifier: Modifier = Modifier) {
    val visible = count > 0
    // Keep the last positive count while the badge fades out; plain array, not state.
    val lastCount = remember { intArrayOf(count) }
    if (visible) lastCount[0] = count
    val displayCount = lastCount[0]
    val label = badgeLabel(displayCount) ?: return
    val disabled = rememberAnimationsDisabled()
    val alpha = remember { Animatable(if (visible) 0f else 1f) }
    val scale = remember { Animatable(if (visible) 0.7f else 1f) }
    var rendered by remember { mutableStateOf(visible) }

    LaunchedEffect(visible, disabled) {
        if (visible) {
            rendered = true
            if (disabled) {
                alpha.snapTo(1f)
                scale.snapTo(1f)
            } else {
                alpha.animateTo(1f, tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut))
                scale.animateTo(1f, V2Motion.pressReleaseSpring)
            }
        } else if (rendered) {
            if (disabled) {
                alpha.snapTo(0f)
            } else {
                alpha.animateTo(0f, tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut))
            }
            rendered = false
        }
    }

    if (!rendered) return
    val spoken = if (displayCount > MAX_BADGE_COUNT) {
        stringResource(R.string.badge_notification_count_many, MAX_BADGE_COUNT)
    } else {
        pluralStringResource(R.plurals.badge_notification_count, displayCount, displayCount)
    }
    val colors = LauncherTheme.colors

    Box(
        modifier = modifier
            // An offset moves the drawing without growing the icon's box, so rows keep their layout.
            .offset(x = HomeMetrics.badgeOverhang, y = -HomeMetrics.badgeOverhang)
            .graphicsLayer {
                this.alpha = alpha.value
                scaleX = scale.value
                scaleY = scale.value
            }
            .defaultMinSize(minWidth = BadgeMinSize, minHeight = BadgeMinSize)
            .background(colors.inverse, LauncherTheme.shapes.pill)
            .padding(horizontal = BadgeHorizontalPadding)
            // Joins the row's spoken text; the title text that finds the row stays untouched.
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = LauncherTheme.typography.badge,
            color = colors.onInverse,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
