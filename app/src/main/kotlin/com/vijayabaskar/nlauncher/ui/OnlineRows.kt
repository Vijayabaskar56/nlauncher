package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2KeycapHint
import java.net.URI

// The two online rows that carry more than a title: an article with its intro, and a site's own
// preview of itself. Both sit inside ProductionResultRow, which owns the tap, long press, lift and
// the top hit's plate; at rest they have none, so only the row Enter opens looks chosen.

/**
 * A Wikipedia article: its lead image on the round plate, the title, the short description after
 * the kind, and two lines of the intro.
 */
@Composable
internal fun ArticleRowBody(result: ArticleResult, topHit: Boolean, icons: RowIcons, iconStyleKey: Any?) {
    val article = result.article
    OnlineRowBody(
        result = result,
        pictureSize = V2Spacing.leadingPlate,
        title = article.title,
        titleLines = 1,
        kindLine = listOfNotNull(stringResource(R.string.launcher_kind_article), article.description ?: article.source).joinToString(SEPARATOR),
        about = article.summary,
        topHit = topHit,
        icons = icons,
        iconStyleKey = iconStyleKey,
    )
}

/**
 * The site a typed address names, as it describes itself: its icon and title, the host it opens so
 * the user sees where a tap goes, and its description.
 */
@Composable
internal fun WebsiteRowBody(result: WebsiteResult, topHit: Boolean, icons: RowIcons, iconStyleKey: Any?) {
    val website = result.website
    OnlineRowBody(
        result = result,
        pictureSize = V2Spacing.appIcon,
        title = website.title,
        titleLines = SITE_TITLE_LINES,
        kindLine = listOf(stringResource(R.string.launcher_kind_website), hostOf(website.url)).joinToString(SEPARATOR),
        about = website.description,
        topHit = topHit,
        icons = icons,
        iconStyleKey = iconStyleKey,
    )
}

/** What both rows draw: the picture, the title, the kind under it, [about], and the top hit's keycap. */
@Composable
private fun OnlineRowBody(
    result: ProviderResult,
    pictureSize: Dp,
    title: String,
    titleLines: Int,
    kindLine: String,
    about: String?,
    topHit: Boolean,
    icons: RowIcons,
    iconStyleKey: Any?,
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = V2Spacing.resultRowHeight)
            .padding(
                start = V2Spacing.resultRowPaddingStart,
                end = V2Spacing.resultRowPaddingEnd,
                top = V2Spacing.stackGap,
                bottom = V2Spacing.stackGap,
            ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.resultRowGap),
    ) {
        OnlinePicture(result = result, size = pictureSize, icons = icons, iconStyleKey = iconStyleKey)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
            Text(
                text = title,
                style = if (topHit) typography.titleStrong else typography.title,
                color = colors.text,
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = kindLine,
                style = typography.subtitle,
                color = colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (about != null) {
                Text(
                    text = about,
                    style = typography.subtitle,
                    color = colors.text2,
                    maxLines = ABOUT_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = V2Spacing.hairline * 2),
                )
            }
        }
        // Decorative, as on the plain rows; level with the picture, not the middle of the text.
        if (topHit) {
            Box(Modifier.heightIn(min = V2Spacing.leadingPlate), contentAlignment = Alignment.Center) { V2KeycapHint() }
        }
    }
}

/**
 * The row's round plate, holding the result's picture once it loads and its glyph until then or
 * when it has none. [size] is the picture's: an article's lead image fills the plate, a site icon
 * sits in it like a glyph.
 */
@Composable
private fun OnlinePicture(result: ProviderResult, size: Dp, icons: RowIcons, iconStyleKey: Any?) {
    val colors = LauncherTheme.colors
    val glyph = providerGlyph(result)
    Box(
        modifier = Modifier
            .size(V2Spacing.leadingPlate)
            .clip(CircleShape)
            .background(colors.glass2, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!result.hasImage) {
            V2Icon(glyph, V2Spacing.leadingGlyph, colors.text)
            return@Box
        }
        AsyncIcon(
            key = Pair(result.id, iconStyleKey),
            size = size,
            load = { sizePx -> icons.load(result, sizePx) },
            // A loader hands back a square picture; the row crops it to its round plate.
            modifier = Modifier.clip(CircleShape),
            cached = { sizePx -> icons.cached(result, sizePx) },
            placeholder = { Box(Modifier.size(size), contentAlignment = Alignment.Center) { V2Icon(glyph, V2Spacing.leadingGlyph, colors.text) } },
        )
    }
}

private fun hostOf(url: String): String = try {
    URI(url).host?.removePrefix("www.")
} catch (_: Exception) {
    null
} ?: url

private const val SEPARATOR = " · "
private const val ABOUT_LINES = 2
private const val SITE_TITLE_LINES = 2
