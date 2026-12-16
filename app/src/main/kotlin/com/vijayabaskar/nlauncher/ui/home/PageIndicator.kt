package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherMotion
import com.vijayabaskar.nlauncher.theme.LauncherTheme

private val DotSize = 4.dp
private val ActiveDotWidth = 16.dp
private val DotGap = 6.dp

/**
 * The home page dots reading [pagerState]'s current page inside this small scope, so neither
 * HomeScreen nor a page lambda observes page changes.
 */
@Composable
internal fun HomePageIndicator(pagerState: PagerState, pageCount: Int, modifier: Modifier = Modifier) {
    PageIndicator(pageCount = pageCount, currentPage = pagerState.currentPage, modifier = modifier)
}

/**
 * The home page dots in their always-reserved band. Drawn only when there is more than one page;
 * screen readers get the current page as one phrase.
 */
@Composable
internal fun PageIndicator(pageCount: Int, currentPage: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (pageCount <= 1) return@Box
        val description = stringResource(R.string.home_page_of, currentPage + 1, pageCount)
        val colors = LauncherTheme.colors
        Row(
            horizontalArrangement = Arrangement.spacedBy(DotGap),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        ) {
            repeat(pageCount) { index ->
                val isActive = index == currentPage
                val width by animateDpAsState(
                    targetValue = if (isActive) ActiveDotWidth else DotSize,
                    animationSpec = tween(LauncherMotion.indicatorMs, easing = LauncherMotion.easing),
                    label = "pageIndicatorDot",
                )
                Box(
                    modifier = Modifier
                        .size(width = width, height = DotSize)
                        .clip(LauncherTheme.shapes.chip)
                        .background(if (isActive) colors.accent else colors.textTertiary),
                )
            }
        }
    }
}
