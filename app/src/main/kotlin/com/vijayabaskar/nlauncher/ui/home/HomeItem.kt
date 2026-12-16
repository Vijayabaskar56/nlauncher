package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.vijayabaskar.nlauncher.homegrid.CellRect

/**
 * One child of a home page: its stable [key], the cells it occupies as ([rect].x, [rect].y) with
 * [rect].spanX x [rect].spanY, and the content to place there. The page's layout pass reads the
 * rects; the content never reads them itself.
 */
@Stable
internal class HomePageItem(
    val key: String,
    val rect: CellRect,
    val content: @Composable () -> Unit,
)
