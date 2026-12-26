package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.homegrid.HomeFrameMetrics
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.measureHomeFrame
import com.vijayabaskar.nlauncher.settings.BuiltinWidgetKind
import com.vijayabaskar.nlauncher.settings.HomeSettings
import com.vijayabaskar.nlauncher.settings.HomeTile
import com.vijayabaskar.nlauncher.settings.PlacedWidget
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.settings.TileKind
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import com.vijayabaskar.nlauncher.theme.LauncherColors
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.WallpaperPlate
import com.vijayabaskar.nlauncher.theme.WallpaperTone
import com.vijayabaskar.nlauncher.ui.components.V2AppearancePreview
import com.vijayabaskar.nlauncher.ui.components.V2HomePreview
import com.vijayabaskar.nlauncher.ui.components.V2HomePreviewState
import com.vijayabaskar.nlauncher.ui.components.V2Icon
import com.vijayabaskar.nlauncher.ui.components.V2PreviewGrid
import com.vijayabaskar.nlauncher.ui.components.V2PreviewItem
import com.vijayabaskar.nlauncher.ui.components.V2PreviewStage
import com.vijayabaskar.nlauncher.ui.components.homePreviewContentHeight
import com.vijayabaskar.nlauncher.ui.home.HomeClockPreview
import com.vijayabaskar.nlauncher.ui.home.HomeIcons
import com.vijayabaskar.nlauncher.ui.home.HomeTileFace
import com.vijayabaskar.nlauncher.ui.home.HomeTileView
import com.vijayabaskar.nlauncher.ui.home.LocalHomeShortcuts
import com.vijayabaskar.nlauncher.ui.home.WallpaperLook
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetPreview
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetGlyph
import com.vijayabaskar.nlauncher.ui.home.dockSlotWidth
import com.vijayabaskar.nlauncher.ui.home.homeTileView
import com.vijayabaskar.nlauncher.ui.home.label
import com.vijayabaskar.nlauncher.ui.home.wallpaperDimAlpha
import com.vijayabaskar.nlauncher.widgets.WidgetCells

/** How strongly the preview shows a clock that is not on Home. */
private const val StandInAlpha = 0.45f

/** What the live previews draw Home from. Icons change with the settings, so [iconStyleKey] reloads them. */
@Stable
class HomePreviewSource(
    /** Installed apps by id; null until they are read, which leaves placeholders. */
    val apps: Map<String, InstalledApp>?,
    val hiddenApps: Set<String>,
    /** Home's icons under the colours of the theme they are drawn in. */
    val icons: (LauncherColors) -> HomeIcons,
    val iconStyleKey: Any,
    /** Null when Android publishes no colours for the wallpaper; the previews then sit on the page's own ground. */
    val wallpaper: WallpaperLook?,
) {
    companion object {
        /** Previews and tests: no apps, so every tile is a placeholder. */
        val None = HomePreviewSource(
            apps = null,
            hiddenApps = emptySet(),
            icons = { HomeIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }) },
            iconStyleKey = Unit,
            wallpaper = null,
        )
    }
}

/** The wallpaper's main colour under the "Dim wallpaper" setting, and the tone its ink is picked for. */
private class PreviewWallpaper(val color: Color, val tone: WallpaperTone)

private fun previewWallpaper(look: WallpaperLook?, ground: Color, dimPercent: Int): PreviewWallpaper {
    val color = Color.Black.copy(alpha = wallpaperDimAlpha(dimPercent)).compositeOver(look?.primary ?: ground)
    val toneOfGround = if (color.luminance() > 0.5f) WallpaperTone.Light else WallpaperTone.Dark
    return PreviewWallpaper(color, look?.toneAt(dimPercent) ?: toneOfGround)
}

/** One thing the Home miniature draws: where it is, and what it is. */
private sealed interface PreviewPiece {
    val item: V2PreviewItem

    class Tile(override val item: V2PreviewItem, val view: HomeTileView, val showLabel: Boolean) : PreviewPiece
    class Widget(override val item: V2PreviewItem, val widget: PlacedWidget) : PreviewPiece
    class StandInClock(override val item: V2PreviewItem) : PreviewPiece
    class MediaRow(override val item: V2PreviewItem) : PreviewPiece
}

/**
 * The Home screen page's preview: the first page of [home] as Home would draw it now, its dock and the
 * search bar. [iconScalePercent] is read here alone, so a drag of its slider redraws only the preview.
 */
@Composable
internal fun SettingsHomePreview(
    home: HomeSettings,
    iconScalePercent: () -> Int,
    theme: ThemeSettings,
    source: HomePreviewSource,
    modifier: Modifier = Modifier,
) {
    val wallpaper = previewWallpaper(source.wallpaper, LauncherTheme.colors.bg, theme.wallpaperDimPercent)
    val shown = home.copy(layout = home.layout.copy(iconScalePercent = iconScalePercent()))
    V2PreviewStage(modifier) {
        NLauncherHomeTheme(theme, wallpaper.tone) { HomeMiniature(shown, source, wallpaper.color) }
    }
}

@Composable
private fun HomeMiniature(home: HomeSettings, source: HomePreviewSource, wallpaper: Color) {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val labelLine = LauncherTheme.typography.iconLabel.lineHeight.value * LocalDensity.current.fontScale
    val layout = home.layout
    val frame = remember(screenWidth, screenHeight, layout, labelLine) {
        measureHomeFrame(screenWidth.value, homePreviewContentHeight(screenHeight).value, layout, labelLine)
    }
    val shortcuts = LocalHomeShortcuts.current.byId
    fun tilesOn(page: Int): List<PreviewPiece> = previewTiles(home, page).mapNotNull { tile ->
        val view = homeTileView(tile, source.apps, source.hiddenApps, shortcuts) ?: return@mapNotNull null
        val isDocked = page == HomeTile.DOCK_PAGE
        val item = V2PreviewItem(key = isDocked to view.key, x = tile.x, y = if (isDocked) 0 else tile.y, isIcon = true)
        PreviewPiece.Tile(item, view, showLabel = isDocked || layout.showLabels)
    }.distinctBy { piece -> piece.item.key }

    val pagePieces = remember(home, source.apps, source.hiddenApps, shortcuts) { firstPagePieces(home) + tilesOn(page = 0) }
    val dockPieces = remember(home, source.apps, source.hiddenApps, shortcuts) { tilesOn(HomeTile.DOCK_PAGE) }
    val pieces = remember(pagePieces, dockPieces) { (pagePieces + dockPieces).associateBy { piece -> piece.item.key } }

    V2HomePreview(
        state = V2HomePreviewState(
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            page = pageGrid(home, frame, pagePieces.map(PreviewPiece::item)),
            dock = dockGrid(home, frame, screenWidth.value, labelLine, dockPieces.map(PreviewPiece::item)),
            showStatusBar = !home.hideStatusBar,
        ),
        wallpaper = wallpaper,
        searchHint = stringResource(R.string.home_search_placeholder),
        description = stringResource(R.string.settings_home_preview, layout.columns, layout.rows),
        modifier = Modifier.fillMaxWidth().height(V2Spacing.homePreviewHeight),
    ) { item -> pieces[item.key]?.let { piece -> PieceContent(piece, home, source, frame) } }
}

/** Everything but the tiles on Home's first page. */
private fun firstPagePieces(home: HomeSettings): List<PreviewPiece> = buildList {
    val columns = home.layout.columns
    HomeGrid.reservedRow(home)?.takeIf { row -> row < home.layout.rows }?.let { row ->
        add(PreviewPiece.MediaRow(V2PreviewItem(key = "media", x = 0, y = row, spanX = columns)))
    }
    firstPageWidgets(home).distinctBy(PlacedWidget::appWidgetId).forEach { widget ->
        val spanX = widget.spanX.coerceIn(1, columns - widget.x)
        val spanY = widget.spanY.coerceIn(1, home.layout.rows - widget.y)
        add(PreviewPiece.Widget(V2PreviewItem(key = widget.appWidgetId, widget.x, widget.y, spanX, spanY), widget))
    }
    standInClockRow(home)?.let { row ->
        add(PreviewPiece.StandInClock(V2PreviewItem(key = "clock", x = 0, y = row, spanX = columns)))
    }
}

private fun pageGrid(home: HomeSettings, frame: HomeFrameMetrics, items: List<V2PreviewItem>) = V2PreviewGrid(
    columns = home.layout.columns,
    rows = home.layout.rows,
    cellWidth = frame.cells.cellWidth.dp,
    cellHeight = frame.cells.cellHeight.dp,
    gapX = frame.cells.gap.dp,
    gapY = frame.cells.gap.dp,
    iconSize = frame.cells.iconSize.dp,
    labelBlock = frame.cells.labelBlock.dp,
    items = items,
)

/** The dock spreads its slots over the whole row, and always shows labels. */
private fun dockGrid(home: HomeSettings, frame: HomeFrameMetrics, screenWidth: Float, labelLine: Float, items: List<V2PreviewItem>): V2PreviewGrid {
    val columns = home.layout.columns
    val rowWidth = screenWidth.dp - HomeMetrics.padH * 2
    val slotWidth = dockSlotWidth(rowWidth, columns)
    return V2PreviewGrid(
        columns = columns,
        rows = 1,
        cellWidth = slotWidth,
        cellHeight = frame.dockHeight.dp,
        gapX = (rowWidth - slotWidth * columns) / (columns - 1),
        gapY = 0.dp,
        iconSize = frame.cells.iconSize.dp,
        labelBlock = HomeMetrics.labelGap + labelLine.dp,
        items = items,
    )
}

@Composable
private fun PieceContent(piece: PreviewPiece, home: HomeSettings, source: HomePreviewSource, frame: HomeFrameMetrics) {
    when (piece) {
        is PreviewPiece.Tile -> PreviewTile(piece.view, source, frame.cells.iconSize.dp, piece.showLabel)
        is PreviewPiece.StandInClock -> PreviewClock(home, frame, spanY = 1, Modifier.alpha(StandInAlpha))
        is PreviewPiece.MediaRow -> MediaRowPlate()
        is PreviewPiece.Widget -> when (val kind = piece.widget.builtinKind) {
            BuiltinWidgetKind.Clock -> PreviewClock(home, frame, piece.item.spanY)
            // Another app's widget can only be drawn by its host, on Home itself.
            null -> WallpaperPlate(LauncherTheme.shapes.widget, Modifier.fillMaxSize()) {
                V2Icon(builtinWidgetGlyph(null), V2Spacing.appIcon, LauncherTheme.colors.text2, Modifier.align(Alignment.Center))
            }
            else -> BuiltinWidgetPreview(kind, WidgetCells(piece.item.spanX, piece.item.spanY))
        }
    }
}

@Composable
private fun PreviewTile(view: HomeTileView, source: HomePreviewSource, iconSize: Dp, showLabel: Boolean, onCard: Boolean = false) {
    val colors = LauncherTheme.colors
    HomeTileFace(
        view = view,
        label = view.label(),
        icons = remember(source, colors) { source.icons(colors) },
        iconStyleKey = source.iconStyleKey to colors,
        badgeCount = { 0 },
        iconSize = iconSize,
        showLabels = showLabel,
        onCard = onCard,
    )
}

@Composable
private fun PreviewClock(home: HomeSettings, frame: HomeFrameMetrics, spanY: Int, modifier: Modifier = Modifier) {
    HomeClockPreview(
        face = home.clockFace,
        showNextAlarm = home.showNextAlarm,
        showBattery = home.showBattery,
        rowHeight = frame.cells.widgetHeight(spanY).dp,
        modifier = modifier,
    )
}

/** The row the media card keeps, empty on Home until something plays. */
@Composable
private fun MediaRowPlate() {
    val ink = LauncherTheme.homeInk
    val shape = LauncherTheme.shapes.widget
    Box(Modifier.fillMaxSize().background(ink.dotOff, shape).border(V2Spacing.hairline, ink.dotOff, shape))
}

/**
 * The Appearance page's preview: a few of the user's own tiles as Home draws them, and a row of text.
 * [theme] is read here alone, so dragging a slider restyles only the preview until it is let go.
 */
@Composable
internal fun SettingsAppearancePreview(
    home: HomeSettings,
    theme: () -> ThemeSettings,
    source: HomePreviewSource,
    modifier: Modifier = Modifier,
) {
    val shown = theme()
    val wallpaper = previewWallpaper(source.wallpaper, LauncherTheme.colors.tile3, shown.wallpaperDimPercent)
    val shortcuts = LocalHomeShortcuts.current.byId
    val tiles = remember(home, source.apps, source.hiddenApps, shortcuts) {
        val placed = appearancePreviewOrder(home).mapNotNull { tile -> homeTileView(tile, source.apps, source.hiddenApps, shortcuts) }
        val placedIds = placed.map { view -> view.tile.appId }
        val others = source.apps.orEmpty().values
            .filter { app -> app.id !in placedIds && app.id !in source.hiddenApps }
            .sortedBy { app -> app.label.lowercase() }
            .map { app -> HomeTileView.App(appTile(app.id), app) }
        val placeholders = List(APPEARANCE_PREVIEW_TILES) { index -> HomeTileView.App(appTile("placeholder:$index"), app = null) }
        (placed + others + placeholders).take(APPEARANCE_PREVIEW_TILES)
    }
    NLauncherHomeTheme(shown, wallpaper.tone) {
        V2AppearancePreview(
            title = stringResource(R.string.settings_appearance_preview_title),
            subtitle = stringResource(R.string.settings_appearance_preview_text),
            wallpaper = wallpaper.color,
            description = stringResource(R.string.settings_appearance_preview),
            modifier = modifier,
            leading = { size -> PreviewTile(tiles.firstOrNull { it is HomeTileView.App } ?: tiles.first(), source, size, showLabel = false, onCard = true) },
            icons = tiles.map { view -> { PreviewTile(view, source, HomeMetrics.baseIcon, showLabel = true) } },
        )
    }
}

private fun appTile(appId: String) = HomeTile(kind = TileKind.App, page = 0, x = 0, y = 0, appId = appId)
