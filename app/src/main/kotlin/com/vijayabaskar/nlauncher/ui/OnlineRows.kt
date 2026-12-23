package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.ui.components.V2KeycapHint
import java.net.URI

// The two online rows that carry more than a title: an article with its intro, and a site's own
// preview of itself. Both sit inside ProductionResultRow, which owns the tap, long press, lift and
// the top hit's plate; at rest they have none, so only the row Enter opens looks chosen. Their
// card's label says which kind they are.

/** A Wikipedia article: its lead image, the title, where it is from and two lines of the intro. */
@Composable
internal fun ArticleRowBody(result: ArticleResult, topHit: Boolean, icons: RowIcons, iconStyleKey: Any?) {
    val article = result.article
    OnlineRowBody(
        result = result,
        title = article.title,
        source = listOfNotNull(article.source.takeIf(String::isNotEmpty), article.description).joinToString(SEPARATOR),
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
        title = website.title,
        source = hostOf(website.url),
        about = website.description,
        topHit = topHit,
        icons = icons,
        iconStyleKey = iconStyleKey,
    )
}

/** What both rows draw: the picture, the title, [source] under it, [about], and the top hit's keycap. */
@Composable
private fun OnlineRowBody(
    result: ProviderResult,
    title: String,
    source: String,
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
                top = V2Spacing.searchGap,
                bottom = V2Spacing.resultRowGap,
            ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(V2Spacing.resultRowGap),
    ) {
        // A picture stands 2 dp past the plate's slot on each side, as in the other cards' rows.
        Box(Modifier.size(V2Spacing.leadingPlate), contentAlignment = Alignment.Center) {
            if (result.hasImage) {
                ResultPicture(result, OnlinePicture, LauncherTheme.shapes.row, icons, iconStyleKey, Modifier.requiredSize(OnlinePicture), lit = topHit)
            } else {
                ResultPicture(result, V2Spacing.leadingPlate, CircleShape, icons, iconStyleKey, lit = topHit)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(V2Spacing.hairline)) {
            Text(
                text = title,
                style = if (topHit) typography.titleStrong else typography.title,
                color = colors.text,
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = source,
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

private fun hostOf(url: String): String = try {
    URI(url).host?.removePrefix("www.")
} catch (_: Exception) {
    null
} ?: url

private val OnlinePicture = 44.dp
private const val SEPARATOR = " · "
private const val ABOUT_LINES = 2
private const val TITLE_LINES = 2
