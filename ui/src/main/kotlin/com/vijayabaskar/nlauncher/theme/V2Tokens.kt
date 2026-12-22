package com.vijayabaskar.nlauncher.theme

import androidx.compose.ui.unit.dp

/** Which of the two v2 grounds a screen sits on. */
enum class V2Surface {
    /**
     * Wallpaper ground dimmed by v2-wallpaper-dim, glass tiles, always the dark token values
     * whatever the system theme says. Home, every Search screen, folders and All apps.
     */
    Launcher,

    /** Flat v2-bg ground with solid v2-tile cards; follows the system theme. Settings pages. */
    Page,
}

/** Blur radii in dp, from variables-v2.json. */
object V2Blur {
    const val glass = 28
    const val backdrop = 30
}

/**
 * Container corners, fitted to Nothing OS captures: settings groups 16, Quick Settings tiles and
 * Home plates 17 to 19. Controls are fully round through [LauncherShapes].
 */
object V2Radii {
    val widget = 18.dp
    val card = 18.dp
    val group = 16.dp
    val bubble = 14.dp
    val preview = 12.dp
    val row = 12.dp
    val sheet = 24.dp
    val key = 8.dp
    val hint = 6.dp
}

/** Spacing, heights and control sizes from DESIGN-v2 and the component sheet, in dp. */
object V2Spacing {
    val screenWidth = 412.dp
    val screenHeight = 915.dp
    val statusBarHeight = 36.dp
    val gestureBarHeight = 26.dp
    val gestureHandleWidth = 108.dp
    val gestureHandleHeight = 4.dp

    val pageTopPadding = 8.dp
    val pageMargin = 12.dp
    val pageTitleInset = 8.dp
    val pageTitleGap = 10.dp
    val pageMainTitleGap = 14.dp
    val pageGroupGap = 14.dp
    val pageRowPadding = 18.dp
    val pageRowGap = 12.dp
    val settingsDividerInset = 54.dp
    val pageGlyph = 22.dp
    val backButton = 40.dp
    val backGlyph = 20.dp
    val backTitleGap = 2.dp
    val accentSwatch = 32.dp
    val accentSwatchInner = 22.dp
    val accentSwatchGap = 4.dp
    val accentSwatchesWidth = 140.dp
    val sliderWidth = 104.dp
    val sliderValueWidth = 44.dp
    val fontTileHeight = 92.dp
    val fontTileGap = 12.dp
    val fontTilePaddingVertical = 14.dp
    val fontTilePaddingHorizontal = 18.dp
    val previewPhoneWidth = 84.dp
    val previewPhoneHeight = 150.dp
    val previewPaddingVertical = 16.dp
    val previewPaddingHorizontal = 20.dp
    val previewGap = 20.dp
    val pageTailMain = 99.dp
    val pageTailHome = 55.dp
    val pageNotePadding = 14.dp

    // The home grid's numbers live in HomeMetrics; these mirror them for components.
    val homeMargin = HomeMetrics.padH
    val homeCell = HomeMetrics.cell
    val gridGap = HomeMetrics.gap
    val twoCellTile = HomeMetrics.twoCellTile
    val appCircle = HomeMetrics.baseIcon

    val askPillHeight = 56.dp

    // The Search surfaces' denser chrome: a lower pill, plain icon buttons, tighter margins.
    val askPillCompactHeight = 52.dp
    val askPillCompactPaddingStart = 16.dp
    val askPillCompactContentGap = 10.dp
    val askPillCompactGlyph = 20.dp
    val searchMargin = 12.dp
    val searchPillGap = 6.dp
    val resultRowHeight = 56.dp
    val resultRowPaddingStart = 8.dp
    val resultRowPaddingEnd = 14.dp
    val resultRowGap = 12.dp
    val resultRowVerticalPadding = 4.dp
    val settingsRowHeight = 52.dp
    val pageRowVerticalPadding = 14.dp
    val settingsValueMaxWidth = 140.dp
    val attentionDot = 8.dp
    val chipHeight = 36.dp
    val chipPaddingHorizontal = 14.dp
    val chipGap = 6.dp
    val keyHeight = 42.dp
    val menuItemHeight = 52.dp
    val menuItemPaddingHorizontal = 18.dp
    val menuItemGap = 12.dp
    val menuItemNoteMaxWidth = 140.dp
    val overflowMenuWidth = 300.dp
    val overflowMenuGap = 6.dp
    val overflowMenuAnchorGap = 8.dp
    val overflowMenuMargin = 16.dp

    // The compact popup the overflow (three-dot) buttons open: one solid card of rows.
    val popupMenuWidth = 220.dp
    val popupMenuItemHeight = 48.dp
    val popupMenuPadding = 6.dp
    val popupMenuItemPaddingHorizontal = 14.dp
    val popupMenuItemGap = 12.dp
    val popupMenuElevation = 16.dp
    val sectionRowHeight = 30.dp
    val sectionPadding = 14.dp
    val sectionLabelGap = 8.dp
    val sectionMetaMaxWidth = 140.dp
    val sectionPageEndPadding = 14.dp
    val sectionVerticalPadding = 4.dp

    // Sheet and dialog chrome.
    val sheetHandleWidth = 32.dp
    val sheetHandleHeight = 4.dp
    val sheetHandleVerticalPadding = 12.dp
    val dialogPaddingHorizontal = 24.dp
    val dialogPaddingVertical = 32.dp
    val dialogMaxWidth = 340.dp
    val dialogPadding = 24.dp
    val dialogSpacing = 16.dp

    // Action and edit-bar geometry.
    val actionButtonHeight = 44.dp
    val actionButtonPaddingHorizontal = 22.dp
    val actionButtonCompactPaddingHorizontal = 14.dp
    val actionButtonGap = 6.dp
    val editBarHeight = 64.dp
    val editBarPaddingStart = 24.dp
    val editBarPaddingEnd = 10.dp
    val editBarActionGap = 20.dp
    val editBarIcon = 20.dp
    val editBarIconGap = 4.dp

    // Card and tile paddings and gaps.
    val answerCardPaddingStart = 20.dp
    val answerCardPaddingTop = 18.dp
    val answerCardPaddingEnd = 20.dp
    val answerCardPaddingBottom = 20.dp
    val answerCardSpacing = 16.dp
    val answerCardActionGap = 8.dp
    val answerEqualsGap = 14.dp
    val briefCardPaddingStart = 18.dp
    val briefCardPaddingTop = 14.dp
    val briefCardPaddingEnd = 14.dp
    val briefCardPaddingBottom = 14.dp
    val briefCardActionSize = 40.dp
    val briefCardGap = 14.dp
    val focusTilePaddingStart = 18.dp
    val focusTilePaddingTop = 16.dp
    val focusTilePaddingEnd = 16.dp
    val focusTilePaddingBottom = 18.dp
    val focusPlaySize = 36.dp
    val focusPlayGlyph = 15.dp
    val focusTitleGap = 8.dp
    val batteryPillWidth = 176.dp
    val batteryPillHeight = 82.dp
    val batteryPillPaddingHorizontal = 22.dp
    val batteryPillGap = 10.dp
    val batteryDotSize = 5.dp
    val batteryBarHeight = 7.dp

    // Segmented control geometry.
    val segmentedVisualHeight = 44.dp
    val segmentedCompactHeight = 32.dp
    val segmentedOptionHeight = 36.dp
    val segmentedCompactOptionHeight = 26.dp
    val segmentedTrackPadding = 4.dp
    val segmentedCompactTrackPadding = 3.dp
    val segmentedOptionPaddingHorizontal = 12.dp
    val segmentedOptionPaddingVertical = 4.dp

    // Small component literals.
    val dotBarPadding = 1.dp
    val dotChartSize = 6.dp
    val dotChartGap = 4.dp
    val metaGap = 8.dp
    val folderGridGapLarge = 12.dp
    val folderGridGapSmall = 8.dp
    val folderGridPaddingLarge = 16.dp
    val folderGridPaddingSmall = 10.dp
    val folderGridIconLarge = 17.dp
    val folderGridIconSmall = 13.dp
    val pagePreviewGap = 10.dp

    /** Control diameters, named by height. */
    val leadingPlate = 40.dp
    val lens = 44.dp
    val enter = 44.dp
    val folderCircle = 48.dp
    val smallIcon = 36.dp
    val switchWidth = 40.dp
    val switchHeight = 28.dp
    val switchThumb = 24.dp
    val iconSmall = 16.dp
    val touchTarget = 48.dp
    val focusRing = 2.dp

    /** The glyph, title and control of a disabled component; a line saying why stays at full text2. */
    const val disabledAlpha = 0.38f

    /** Inset of a sheet's contents from its sides. */
    val sheetPadding = 24.dp

    /** Under a page title, whatever comes first. */
    val pageTitleBottomGap = 24.dp

    /** Page rows by their content; one line is [settingsRowHeight]. */
    val rowHeightTwoLines = 71.dp
    val rowHeightThreeLines = 90.dp

    /** A row led by a real app or person icon of [leadingPlate] size. */
    val rowHeightWithIcon = 60.dp
    val hintWidth = 30.dp
    val hintHeight = 24.dp
    val hintGlyph = 14.dp
    val sectionRowHeightPage = 34.dp
    val spanValueWidth = 64.dp
    val choiceRowPadding = 12.dp
    val pageTailSection = 24.dp
    val fieldLabelGap = 6.dp
    val fieldBorderFocused = 1.5.dp
    val paletteCardWidth = 104.dp
    val paletteThumbnailHeight = 64.dp
    val paletteThumbnailPadding = 8.dp
    val paletteCardSpacing = 10.dp
    val paletteCardLabelSpacing = 6.dp
    val paletteSelectedBorder = 2.dp
    val paletteAccentBarWidth = 20.dp
    val paletteAccentBarHeight = 4.dp
    val paletteDotSize = 8.dp
    val paletteDotGap = 3.dp
    val palettePreviewPadding = 12.dp
    val palettePreviewItemGap = 6.dp
    val palettePreviewFieldHeight = 36.dp
    val palettePreviewRowHeight = 36.dp
    val palettePreviewIconSize = 20.dp
    const val palettePreviewPlaceholderAlpha = 0.45f
    val colorSquareThumb = 20.dp
    val colorThumbStroke = 2.dp
    val colorHueTrackHeight = 16.dp
    val colorHueThumb = 24.dp
    val hueThumbLift = 4.dp
    const val colorHueStops = 7
    val pageDotSize = HomeMetrics.pageDotSize
    val pageActiveDotWidth = HomeMetrics.pageActiveDotWidth
    val pageDotGap = HomeMetrics.pageDotGap
    val radioDot = 18.dp
    val radioDotInner = 6.dp
    val radioOutline = 1.5.dp
    val markSize = 18.dp
    val barDotSize = 8.dp
    val barHeight = 10.dp
    /** Slider dot diameter as a share of its cell; dots.js uses size 0.7. */
    const val sliderDotScale = 0.7f
    val sliderDotHeight = 8.dp
    val hairline = 1.dp
    val searchGap = 10.dp
    val stackGap = 8.dp
    val cardGap = 12.dp
    val quickActionInset = 6.dp
    val pageTitleCompactLineHeight = 52.dp
    val alphabetRailWidth = 20.dp
    val quickActionsHeight = 87.dp
    val letterHeaderHeight = 28.dp
    val letterHeaderStart = 22.dp
    val overviewGap = 14.dp
    val overviewHeadHeight = 32.dp
    val overviewIcon = 20.dp
    val overviewLabelGap = 6.dp
    val appIcon = 24.dp
    val leadingGlyph = 20.dp
    val answerLeadingGlyph = 18.dp
    val actionGlyph = 16.dp
    val editGlyph = 15.dp
    val suggestedGap = 4.dp
    val widgetPreviewWidth = 96.dp
    val widgetPreviewHeight = 64.dp
    val sheetGridMaxHeight = 320.dp
    val chipAreaMaxHeight = 168.dp
    val iconBadge = 12.dp
    val railNearThreshold = 600.dp
}

/** The exact light and dark values of every v2-* colour token. */
@JvmInline
internal value class V2ColorSet(
    val values: Map<String, Long>,
) {
    operator fun get(token: String): Long = values.getValue(token)
}

// Sampled from Nothing OS dark (Settings, Quick Settings, Home) at full resolution on the A024.
// Greys sit a step off the sample where the sample misses 4.5:1 on a surface text is drawn on.
internal val V2DarkColors = V2ColorSet(
    mapOf(
        "v2-bg" to 0xFF000000,
        "v2-tile" to 0xFF1B1B1B,
        "v2-tile-2" to 0xFF303030,
        "v2-tile-3" to 0xFF474747,
        "v2-line" to 0x30FFFFFF,
        "v2-text" to 0xFFF1F1F1,
        // Nothing draws #919191; that is 4.2:1 on tile-2, so lifted to 4.6:1.
        "v2-text-2" to 0xFF999999,
        "v2-text-3" to 0xFF858585,
        "v2-dot-off" to 0x2BFFFFFF,
        // Lifted from #EB2A32 so destructive labels reach 4.5:1 on the #1B1B1B card.
        "v2-accent" to 0xFFF33A42,
        // White on this red is 3.8:1; black is 5.0:1.
        "v2-on-accent" to 0xFF000000,
        "v2-inverse" to 0xFFFFFFFF,
        "v2-on-inverse" to 0xFF121212,
        "v2-on-inverse-2" to 0xFF5E5E5E,
        "v2-on-inverse-dot" to 0x30000000,
        "v2-control-off" to 0xFF929292,
        "v2-scrim" to 0xC7000000,
        // Nothing's Home circles are a near-opaque dark plate that takes a faint wallpaper tint.
        "v2-glass" to 0xE01B1B1B,
        "v2-glass-2" to 0x17FFFFFF,
        "v2-glass-line" to 0x0FFFFFFF,
        "v2-scrim-glass" to 0x73000000,
        "v2-search-veil" to 0x73000000,
        "v2-wallpaper-dim" to 0x0D000000,
        "v2-kbd" to 0xFF000000,
        "v2-key" to 0xFF303030,
        "v2-key-2" to 0xFF1B1B1B,
    ),
)

// Sampled from Nothing OS light (Settings, Quick Settings) on the A024.
internal val V2LightColors = V2ColorSet(
    mapOf(
        "v2-bg" to 0xFFF1F1F1,
        "v2-tile" to 0xFFFCFCFC,
        "v2-tile-2" to 0xFFEAEAEA,
        "v2-tile-3" to 0xFFC6C6C6,
        "v2-line" to 0x37000000,
        "v2-text" to 0xFF1B1B1B,
        // Nothing draws #777777; that is 4.0:1 on the page, so darkened to 4.5:1 on every tile.
        "v2-text-2" to 0xFF666666,
        "v2-text-3" to 0xFF686868,
        "v2-dot-off" to 0x24000000,
        "v2-accent" to 0xFFC4141B,
        "v2-on-accent" to 0xFFFFFFFF,
        "v2-inverse" to 0xFF1B1B1B,
        "v2-on-inverse" to 0xFFFCFCFC,
        "v2-on-inverse-2" to 0xFFA6A6A6,
        "v2-on-inverse-dot" to 0x38FFFFFF,
        "v2-control-off" to 0xFF929292,
        "v2-scrim" to 0x80000000,
        "v2-glass" to 0xE0FCFCFC,
        "v2-glass-2" to 0x0F000000,
        "v2-glass-line" to 0x14000000,
        "v2-scrim-glass" to 0x40FFFFFF,
        // 90% of v2-bg: over a black wallpaper secondary text still reaches about 4:1.
        "v2-search-veil" to 0xE6F1F1F1,
        "v2-wallpaper-dim" to 0x0D000000,
        "v2-kbd" to 0xFFE2E2E2,
        "v2-key" to 0xFFFCFCFC,
        "v2-key-2" to 0xFFD1D1D1,
    ),
)

internal fun v2ColorSet(isDark: Boolean): V2ColorSet = if (isDark) V2DarkColors else V2LightColors
