package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import kotlin.math.roundToInt

/**
 * The home page dots reading [pagerState]'s current page inside this small scope, so neither
 * HomeScreen nor a page lambda observes page changes.
 */
@Composable
internal fun HomePageIndicator(pagerState: androidx.compose.foundation.pager.PagerState, pageCount: Int, modifier: Modifier = Modifier) {
    PageIndicator(pageCount = pageCount, currentPage = pagerState.currentPage, modifier = modifier)
}

/**
 * The home page dots in their always-reserved band. Drawn only when there is more than one page;
 * screen readers get the current page as one phrase. The active pill's width and colour spring
 * in the measure and draw phases, so a page change never recomposes per frame.
 */
@Composable
internal fun PageIndicator(pageCount: Int, currentPage: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (pageCount <= 1) return@Box
        val description = stringResource(R.string.home_page_of, currentPage + 1, pageCount)
        val colors = LauncherTheme.colors
        Row(
            horizontalArrangement = Arrangement.spacedBy(HomeMetrics.pageDotGap),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics { contentDescription = description },
        ) {
            repeat(pageCount) { index ->
                PageDot(
                    active = index == currentPage,
                    inactiveColor = colors.dotOff,
                    activeColor = colors.text,
                    modifier = Modifier.testTag("page_dot_$index"),
                )
            }
        }
    }
}

@Composable
private fun PageDot(
    active: Boolean,
    inactiveColor: androidx.compose.ui.graphics.Color,
    activeColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(if (active) 1f else 0f) }
    LaunchedEffect(active) {
        progress.animateTo(
            targetValue = if (active) 1f else 0f,
            animationSpec = V2Motion.flingSpring,
        )
    }
    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val fraction = progress.value
                val width = (HomeMetrics.pageDotSize.toPx() +
                    (HomeMetrics.pageActiveDotWidth - HomeMetrics.pageDotSize).toPx() * fraction).roundToInt()
                val height = HomeMetrics.pageDotSize.toPx().roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) { placeable.place(0, 0) }
            }
            .clip(LauncherTheme.shapes.chip)
            .drawBehind {
                drawRect(color = lerp(inactiveColor, activeColor, progress.value))
            },
    )
}
