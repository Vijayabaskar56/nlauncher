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
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.notifications.MAX_BADGE_COUNT
import com.vijayabaskar.nlauncher.notifications.badgeLabel
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import kotlinx.coroutines.launch

private val BadgeMinSize = 16.dp

/** Narrow enough that one digit leaves the badge a circle; two or more stretch it into a pill. */
private val BadgeHorizontalPadding = 4.dp

/** The size a new badge pops in from. */
private const val BadgePopScale = 0.7f

/**
 * The mark on an icon's corner for an app with [count] notifications. Draws nothing for none. A badge
 * that arrives while its icon is on screen pops in, and one that goes fades out; one that is already
 * there when the icon appears is simply drawn, and a changed count swaps its digits at once.
 */
@Composable
internal fun IconBadge(count: Int, modifier: Modifier = Modifier) {
    val visible = count > 0
    // Keep the last positive count while the badge fades out; plain array, not state.
    val lastCount = remember { intArrayOf(count) }
    if (visible) lastCount[0] = count
    val displayCount = lastCount[0]
    val disabled = rememberAnimationsDisabled()
    val alpha = remember { Animatable(if (visible) 1f else 0f) }
    val scale = remember { Animatable(if (visible) 1f else BadgePopScale) }
    var rendered by remember { mutableStateOf(visible) }

    LaunchedEffect(visible, disabled) {
        if (visible) {
            rendered = true
            if (disabled) {
                alpha.snapTo(1f)
                scale.snapTo(1f)
            } else if (alpha.value < 1f || scale.value != 1f) {
                // Skipped for a badge already whole: Search builds rows while a query is typed, and an
                // animation from 1 to 1 would still ask for frames.
                launch { alpha.animateTo(1f, tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut)) }
                scale.animateTo(1f, V2Motion.menuScaleSpring)
            }
        } else if (rendered) {
            if (!disabled) alpha.animateTo(0f, tween(V2Motion.pressDurationMs, easing = V2Motion.EaseOut))
            alpha.snapTo(0f)
            scale.snapTo(BadgePopScale)
            rendered = false
        }
    }

    if (!rendered) return
    val label = badgeLabel(displayCount) ?: return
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
