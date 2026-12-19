package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.settings.FontChoice
import com.vijayabaskar.nlauncher.settings.LayoutDensity
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import kotlin.math.roundToInt

private const val PILL_PERCENT = 50
private const val DEFAULT_BASE_RADIUS_DP = 16f

private const val QUERY_TEXT_SP = 18f
private const val QUERY_LINE_HEIGHT_SP = 23f
private const val TITLE_TEXT_SP = 18f
private const val TITLE_LINE_HEIGHT_SP = 23f
private const val SUBTITLE_TEXT_SP = 14f
private const val SUBTITLE_LINE_HEIGHT_SP = 19f
private const val OPTION_TEXT_SP = 14f
private const val OPTION_LINE_HEIGHT_SP = 18f
private const val MENU_ITEM_TEXT_SP = 15f
private const val MENU_ITEM_LINE_HEIGHT_SP = 19f
private const val BODY_TEXT_SP = 15f
private const val BODY_LINE_HEIGHT_SP = 20f
private const val BUTTON_TEXT_SP = 15f
private const val BUTTON_LINE_HEIGHT_SP = 19f
private const val SMALL_LABEL_TEXT_SP = 11f
private const val SMALL_LABEL_LINE_HEIGHT_SP = 14f
private const val SECTION_LABEL_TEXT_SP = 11f
private const val SECTION_LABEL_LINE_HEIGHT_SP = 14f
private const val SECTION_LABEL_TRACKING_SP = 1f
private const val ACCESSORY_TEXT_SP = 11f
private const val ACCESSORY_LINE_HEIGHT_SP = 14f
private const val ACCESSORY_TRACKING_SP = 1f
private const val HEADING_TEXT_SP = 16f
private const val HEADING_LINE_HEIGHT_SP = 20f
private const val ICON_LABEL_TEXT_SP = 12f
private const val ICON_LABEL_LINE_HEIGHT_SP = 15f
private const val KEY_TEXT_SP = 17f
private const val KEY_LINE_HEIGHT_SP = 22f
private const val CLOCK_TEXT_SP = 112f
private const val CLOCK_LINE_HEIGHT_SP = 117.6f
private const val CLOCK_TRACKING_SP = -2f
private const val CLOCK_PAGE_TEXT_SP = 216f
private const val CLOCK_PAGE_LINE_HEIGHT_SP = 226.8f
private const val BADGE_TEXT_SP = 10f
// Nothing OS has no serif: large titles use the round-dot face (25 dp cap = 36 sp in Doto) and
// smaller headers the sans.
private const val PAGE_TITLE_TEXT_SP = 36f
private const val PAGE_TITLE_LINE_HEIGHT_SP = 41f
private const val PAGE_TITLE_COMPACT_SP = 30f
private const val PAGE_TITLE_COMPACT_LINE_HEIGHT_SP = 35f
private const val FOLDER_TITLE_SP = 24f
private const val FOLDER_TITLE_LINE_HEIGHT_SP = 30f
private const val SHEET_TITLE_SP = 24f
private const val SHEET_TITLE_LINE_HEIGHT_SP = 30f
private const val CARD_HEADER_TEXT_SP = 20f
private const val CARD_HEADER_LINE_HEIGHT_SP = 26f
private const val WIDGET_TITLE_TEXT_SP = 20f
private const val WIDGET_TITLE_LINE_HEIGHT_SP = 26f
private const val SMALL_TITLE_TEXT_SP = 18f
private const val SMALL_TITLE_LINE_HEIGHT_SP = 23f
private const val ANSWER_EQUALS_TEXT_SP = 40f
private const val ANSWER_EQUALS_LINE_HEIGHT_SP = 51f
private const val DRAFT_BODY_TEXT_SP = 16f
private const val DRAFT_BODY_LINE_HEIGHT_SP = 22.4f
private const val ANSWER_VALUE_TEXT_SP = 60f
private const val ANSWER_VALUE_LINE_HEIGHT_SP = 72f
private const val ANSWER_VALUE_TRACKING_SP = -1f
private const val ANSWER_FIGURE_TEXT_SP = 44f
private const val ANSWER_FIGURE_LINE_HEIGHT_SP = 53f
private const val ANSWER_FIGURE_TRACKING_SP = -1f
private const val STATUS_VALUE_TEXT_SP = 64f
private const val STATUS_VALUE_LINE_HEIGHT_SP = 64f
private const val WIDGET_FIGURE_TEXT_SP = 40f
private const val WIDGET_FIGURE_LINE_HEIGHT_SP = 48f
private const val COMPACT_FIGURE_TEXT_SP = 30f
private const val COMPACT_FIGURE_LINE_HEIGHT_SP = 36f
private const val MINI_FIGURE_TEXT_SP = 24f
private const val MINI_FIGURE_LINE_HEIGHT_SP = 29f
private const val DATA_TEXT_SP = 13f
private const val DATA_LINE_HEIGHT_SP = 17f
private const val CAPTION_TEXT_SP = 10f
private const val CAPTION_LINE_HEIGHT_SP = 13f
private const val CAPTION_TRACKING_SP = 0.6f
private const val RAIL_LETTER_TEXT_SP = 10f
private const val RAIL_LETTER_LINE_HEIGHT_SP = 13f
private const val EVENT_TIME_TEXT_SP = 13f
private const val EVENT_TIME_LINE_HEIGHT_SP = 17f
private const val STATUS_CLOCK_TEXT_SP = 13f
private const val STATUS_CLOCK_LINE_HEIGHT_SP = 17f
private const val CHIP_LABEL_TEXT_SP = 13f
private const val CHIP_LABEL_LINE_HEIGHT_SP = 17f
private const val COMPACT_OPTION_TEXT_SP = 12f
private const val COMPACT_OPTION_LINE_HEIGHT_SP = 15f
private const val DISPLAY_TITLE_TEXT_SP = 40f
private const val DISPLAY_TITLE_LINE_HEIGHT_SP = 46f
private const val PARAGRAPH_TEXT_SP = 14f
private const val PARAGRAPH_LINE_HEIGHT_SP = 19.6f
private const val FONT_SAMPLE_TEXT_SP = 28f
private const val FONT_SAMPLE_LINE_HEIGHT_SP = 36f
private const val PREVIEW_FIGURE_TEXT_SP = 20f
private const val PREVIEW_FIGURE_LINE_HEIGHT_SP = 24f
private const val TABULAR_FIGURES = "tnum"

/** The smallest height a tappable row or field may have, from Android's accessibility guidance. */
internal const val MIN_TOUCH_TARGET_DP = 48

/** Fixed spacing and sizing of the home grid, in dp. v2: 24 + 4 × 82 + 3 × 12 + 24 = 412. */
object HomeMetrics {
    val padH = 24.dp
    val gap = 12.dp
    val cell = 82.dp
    val twoCellTile = 176.dp
    val labelGap = 8.dp
    val baseIcon = 64.dp
    val searchButton = 60.dp
    val indicatorBand = 16.dp
    val dockVerticalPadding = 8.dp
    val edgeFlipBandWidth = 32.dp
    val edgeFlipRearmDistance = 8.dp
    val verticalSwipeThreshold = 72.dp
    val folderCardMaxWidth = 380.dp
    val pageDotSize = 6.dp
    val pageActiveDotWidth = 16.dp
    val pageDotGap = 6.dp
    val badgeOverhang = 5.dp

    /** Long-press menu pills: 300 wide, starting 24 in and 380 down from the home content top. */
    val menuStart: Dp = padH
    val menuTop = 380.dp
    val menuWidth = 300.dp
    val menuGap = 6.dp
    val menuSectionGap = 6.dp
    val menuGlyph = 20.dp
    val liftedTop = 688.dp
    val liftedTileWidth = 72.dp
    val liftedTileHeight = 87.dp
    val liftedIcon = 24.dp

    /** Edit mode chrome on a tile. */
    val removeBadge = 24.dp
    val removeBadgeOverhang = 6.dp
    val selectedStroke = 1.5.dp
    val resizeHandle = 16.dp
    val resizeHandleStroke = 3.dp

    /** The open folder card: 380 wide at most, 60% of the screen tall, corner 32. */
    const val folderMaxHeightFraction = 0.6f
    val folderCardWidth = 380.dp
    val folderCardPadding = 20.dp
    val folderCardBottomPadding = 18.dp
    val folderTitleMinHeight = 42.dp
    val folderGap = 18.dp
    val folderHeadGap = 10.dp
    val folderChipGap = 8.dp
    val folderBottomInset = 100.dp
    val folderHairline = 1.dp

    /** Dock slot, home icon glyph and top/bottom bands around the pager. */
    val dockSlotWidth = 72.dp
    val dockSlotInset = 4.dp
    val appGlyph = 24.dp
    val folderMiniGlyph = 13.dp
    val topBand = 10.dp
    val bottomBand = 10.dp
}

/** How long each home motion runs, shared by every screen that animates the same way. */
object LauncherMotion {
    const val searchEnterMs = V2Motion.surfaceEnterMs
    const val searchExitMs = V2Motion.surfaceExitMs
    const val folderOpenMs = V2Motion.folderOpenMs
    const val folderCloseMs = V2Motion.folderCloseMs
    const val folderDragOutMs = V2Motion.folderDragOutMs
    const val scrimInMs = V2Motion.scrimEnterMs
    const val scrimOutMs = V2Motion.scrimExitMs
    const val indicatorMs = V2Motion.indicatorMs
    const val pageFlipDwellMs = V2Motion.pageFlipDwellMs
    val easing: Easing = FastOutSlowInEasing
}

/**
 * Every rounded shape scales from the corner radius setting around the v2 defaults. At the
 * default 16 dp the tokens are the exact v2 radii (widget 18, card 18, group 16, row 12, key 8,
 * hint 6, sheet 24). Pills are fully rounded whatever the base, except at 0, where square corners win.
 */
internal fun shapesFor(cornerRadiusDp: Int): LauncherShapes {
    val pill = if (cornerRadiusDp == 0) RoundedCornerShape(0.dp) else RoundedCornerShape(PILL_PERCENT)
    val scale = if (cornerRadiusDp == 0) 0f else cornerRadiusDp / DEFAULT_BASE_RADIUS_DP
    fun radius(base: Dp) = (base.value * scale).roundToInt().dp
    val widget = radius(V2Radii.widget)
    val card = radius(V2Radii.card)
    val group = radius(V2Radii.group)
    val bubble = radius(V2Radii.bubble)
    val row = radius(V2Radii.row)
    val key = radius(V2Radii.key)
    val hint = radius(V2Radii.hint)
    val sheet = radius(V2Radii.sheet)
    return LauncherShapes(
        widget = RoundedCornerShape(widget),
        card = RoundedCornerShape(card),
        group = RoundedCornerShape(group),
        bubble = RoundedCornerShape(bubble),
        panel = RoundedCornerShape(group),
        row = RoundedCornerShape(row),
        key = RoundedCornerShape(key),
        hint = RoundedCornerShape(hint),
        field = pill,
        chip = pill,
        sheet = RoundedCornerShape(topStart = sheet, topEnd = sheet),
        pill = pill,
        badge = RoundedCornerShape(key),
    )
}

/** The family of the styles that follow the Font setting. "System" is the bundled UI face. */
internal fun fontFamilyFor(font: FontChoice): FontFamily = when (font) {
    FontChoice.System -> LauncherFonts.ui
    FontChoice.Monospace -> LauncherFonts.mono
    FontChoice.Serif -> FontFamily.Serif
}

internal fun typographyFor(font: FontChoice, textScale: Float): LauncherTypography {
    val uiFamily = fontFamilyFor(font)
    fun style(
        sizeSp: Float,
        weight: FontWeight = FontWeight.Normal,
        lineHeightSp: Float? = null,
        family: FontFamily = uiFamily,
        trackingSp: Float? = null,
        features: String? = null,
    ): TextStyle {
        val base = TextStyle(
            fontFamily = family,
            fontSize = (sizeSp * textScale).sp,
            fontWeight = weight,
            letterSpacing = if (trackingSp == null) TextUnit.Unspecified else (trackingSp * textScale).sp,
            fontFeatureSettings = features,
        )
        return if (lineHeightSp == null) base else base.copy(lineHeight = (lineHeightSp * textScale).sp)
    }

    fun mono(
        sizeSp: Float,
        lineHeightSp: Float? = null,
        trackingSp: Float? = null,
        weight: FontWeight = FontWeight.Normal,
        features: String? = null,
    ) = style(sizeSp, weight, lineHeightSp, LauncherFonts.mono, trackingSp, features)

    fun header(sizeSp: Float, lineHeightSp: Float? = null) =
        style(sizeSp, FontWeight.Normal, lineHeightSp, LauncherFonts.ui)

    fun dotTitle(sizeSp: Float, lineHeightSp: Float? = null) =
        style(sizeSp, FontWeight.Black, lineHeightSp, LauncherFonts.dotRound)

    fun figure(sizeSp: Float, lineHeightSp: Float? = null, trackingSp: Float? = null) =
        style(sizeSp, FontWeight.ExtraBold, lineHeightSp, LauncherFonts.dot, trackingSp)

    return LauncherTypography(
        query = style(QUERY_TEXT_SP, FontWeight.Normal, QUERY_LINE_HEIGHT_SP),
        queryActive = style(QUERY_TEXT_SP, FontWeight.Medium, QUERY_LINE_HEIGHT_SP),
        title = style(TITLE_TEXT_SP, FontWeight.Normal, TITLE_LINE_HEIGHT_SP),
        titleStrong = style(TITLE_TEXT_SP, FontWeight.Medium, TITLE_LINE_HEIGHT_SP),
        subtitle = style(SUBTITLE_TEXT_SP, FontWeight.Normal, SUBTITLE_LINE_HEIGHT_SP),
        option = style(OPTION_TEXT_SP, FontWeight.Normal, OPTION_LINE_HEIGHT_SP),
        optionSelected = style(OPTION_TEXT_SP, FontWeight.Medium, OPTION_LINE_HEIGHT_SP),
        menuItem = style(MENU_ITEM_TEXT_SP, FontWeight.Normal, MENU_ITEM_LINE_HEIGHT_SP),
        menuItemStrong = style(MENU_ITEM_TEXT_SP, FontWeight.Medium, MENU_ITEM_LINE_HEIGHT_SP),
        body = style(BODY_TEXT_SP, FontWeight.Normal, BODY_LINE_HEIGHT_SP),
        button = style(BUTTON_TEXT_SP, FontWeight.Medium, BUTTON_LINE_HEIGHT_SP),
        smallLabel = style(SMALL_LABEL_TEXT_SP, FontWeight.Normal, SMALL_LABEL_LINE_HEIGHT_SP),
        section = mono(SECTION_LABEL_TEXT_SP, SECTION_LABEL_LINE_HEIGHT_SP, SECTION_LABEL_TRACKING_SP),
        accessory = mono(ACCESSORY_TEXT_SP, ACCESSORY_LINE_HEIGHT_SP, ACCESSORY_TRACKING_SP),
        heading = style(HEADING_TEXT_SP, FontWeight.Medium, HEADING_LINE_HEIGHT_SP),
        iconLabel = style(ICON_LABEL_TEXT_SP, FontWeight.Normal, ICON_LABEL_LINE_HEIGHT_SP),
        key = style(KEY_TEXT_SP, FontWeight.Normal, KEY_LINE_HEIGHT_SP),
        clock = figure(CLOCK_TEXT_SP, CLOCK_LINE_HEIGHT_SP, CLOCK_TRACKING_SP),
        clockPage = figure(CLOCK_PAGE_TEXT_SP, CLOCK_PAGE_LINE_HEIGHT_SP, CLOCK_TRACKING_SP),
        badge = style(BADGE_TEXT_SP, FontWeight.Medium, BADGE_TEXT_SP),
        pageTitle = dotTitle(PAGE_TITLE_TEXT_SP, PAGE_TITLE_LINE_HEIGHT_SP),
        pageTitleCompact = dotTitle(PAGE_TITLE_COMPACT_SP, PAGE_TITLE_COMPACT_LINE_HEIGHT_SP),
        folderTitle = header(FOLDER_TITLE_SP, FOLDER_TITLE_LINE_HEIGHT_SP),
        sheetTitle = header(SHEET_TITLE_SP, SHEET_TITLE_LINE_HEIGHT_SP),
        cardHeader = header(CARD_HEADER_TEXT_SP, CARD_HEADER_LINE_HEIGHT_SP),
        widgetTitle = header(WIDGET_TITLE_TEXT_SP, WIDGET_TITLE_LINE_HEIGHT_SP),
        smallTitle = header(SMALL_TITLE_TEXT_SP, SMALL_TITLE_LINE_HEIGHT_SP),
        answerEquals = style(ANSWER_EQUALS_TEXT_SP, FontWeight.Normal, ANSWER_EQUALS_LINE_HEIGHT_SP),
        draftBody = style(DRAFT_BODY_TEXT_SP, FontWeight.Normal, DRAFT_BODY_LINE_HEIGHT_SP),
        answerValue = figure(ANSWER_VALUE_TEXT_SP, ANSWER_VALUE_LINE_HEIGHT_SP, ANSWER_VALUE_TRACKING_SP),
        answerFigure = figure(ANSWER_FIGURE_TEXT_SP, ANSWER_FIGURE_LINE_HEIGHT_SP, ANSWER_FIGURE_TRACKING_SP),
        statusValue = figure(STATUS_VALUE_TEXT_SP, STATUS_VALUE_LINE_HEIGHT_SP),
        widgetFigure = figure(WIDGET_FIGURE_TEXT_SP, WIDGET_FIGURE_LINE_HEIGHT_SP),
        compactFigure = figure(COMPACT_FIGURE_TEXT_SP, COMPACT_FIGURE_LINE_HEIGHT_SP),
        miniFigure = figure(MINI_FIGURE_TEXT_SP, MINI_FIGURE_LINE_HEIGHT_SP),
        data = mono(DATA_TEXT_SP, DATA_LINE_HEIGHT_SP, weight = FontWeight.Normal, features = TABULAR_FIGURES),
        caption = mono(CAPTION_TEXT_SP, CAPTION_LINE_HEIGHT_SP, CAPTION_TRACKING_SP),
        railLetter = mono(RAIL_LETTER_TEXT_SP, RAIL_LETTER_LINE_HEIGHT_SP),
        eventTime = mono(EVENT_TIME_TEXT_SP, EVENT_TIME_LINE_HEIGHT_SP),
        statusClock = style(STATUS_CLOCK_TEXT_SP, FontWeight.Medium, STATUS_CLOCK_LINE_HEIGHT_SP),
        chipLabel = style(CHIP_LABEL_TEXT_SP, FontWeight.Normal, CHIP_LABEL_LINE_HEIGHT_SP),
        chipLabelSelected = style(CHIP_LABEL_TEXT_SP, FontWeight.Medium, CHIP_LABEL_LINE_HEIGHT_SP),
        compactOption = style(COMPACT_OPTION_TEXT_SP, FontWeight.Normal, COMPACT_OPTION_LINE_HEIGHT_SP),
        compactOptionSelected = style(COMPACT_OPTION_TEXT_SP, FontWeight.Medium, COMPACT_OPTION_LINE_HEIGHT_SP),
        displayTitle = dotTitle(DISPLAY_TITLE_TEXT_SP, DISPLAY_TITLE_LINE_HEIGHT_SP),
        paragraph = style(PARAGRAPH_TEXT_SP, FontWeight.Normal, PARAGRAPH_LINE_HEIGHT_SP),
        fontSample = style(FONT_SAMPLE_TEXT_SP, FontWeight.Normal, FONT_SAMPLE_LINE_HEIGHT_SP),
        previewFigure = figure(PREVIEW_FIGURE_TEXT_SP, PREVIEW_FIGURE_LINE_HEIGHT_SP),
    )
}

/**
 * Material's type scale with the chosen font and text scale, so text inside Material components
 * (button labels, field text) follows the same settings as the launcher's own styles.
 */
internal fun materialTypographyFor(font: FontChoice, textScale: Float): Typography {
    val family = fontFamilyFor(font)
    val base = Typography()
    fun TextStyle.adapted(): TextStyle = copy(
        fontFamily = family,
        fontSize = if (fontSize.isSpecified) fontSize * textScale else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * textScale else lineHeight,
    )

    return Typography(
        displayLarge = base.displayLarge.adapted(),
        displayMedium = base.displayMedium.adapted(),
        displaySmall = base.displaySmall.adapted(),
        headlineLarge = base.headlineLarge.adapted(),
        headlineMedium = base.headlineMedium.adapted(),
        headlineSmall = base.headlineSmall.adapted(),
        titleLarge = base.titleLarge.adapted(),
        titleMedium = base.titleMedium.adapted(),
        titleSmall = base.titleSmall.adapted(),
        bodyLarge = base.bodyLarge.adapted(),
        bodyMedium = base.bodyMedium.adapted(),
        bodySmall = base.bodySmall.adapted(),
        labelLarge = base.labelLarge.adapted(),
        labelMedium = base.labelMedium.adapted(),
        labelSmall = base.labelSmall.adapted(),
        displayLargeEmphasized = base.displayLargeEmphasized.adapted(),
        displayMediumEmphasized = base.displayMediumEmphasized.adapted(),
        displaySmallEmphasized = base.displaySmallEmphasized.adapted(),
        headlineLargeEmphasized = base.headlineLargeEmphasized.adapted(),
        headlineMediumEmphasized = base.headlineMediumEmphasized.adapted(),
        headlineSmallEmphasized = base.headlineSmallEmphasized.adapted(),
        titleLargeEmphasized = base.titleLargeEmphasized.adapted(),
        titleMediumEmphasized = base.titleMediumEmphasized.adapted(),
        titleSmallEmphasized = base.titleSmallEmphasized.adapted(),
        bodyLargeEmphasized = base.bodyLargeEmphasized.adapted(),
        bodyMediumEmphasized = base.bodyMediumEmphasized.adapted(),
        bodySmallEmphasized = base.bodySmallEmphasized.adapted(),
        labelLargeEmphasized = base.labelLargeEmphasized.adapted(),
        labelMediumEmphasized = base.labelMediumEmphasized.adapted(),
        labelSmallEmphasized = base.labelSmallEmphasized.adapted(),
    )
}

private val CompactMetrics = LauncherMetrics(
    screenEdgePadding = 12.dp,
    searchFieldHeight = MIN_TOUCH_TARGET_DP.dp,
    rowHeight = MIN_TOUCH_TARGET_DP.dp,
    rowIconSize = 32.dp,
    rowHorizontalPadding = 10.dp,
    rowIconGap = 10.dp,
    sectionHeaderHeight = 28.dp,
)

/** The comfortable metrics: Nothing OS margin 12 and pill 56, row 56, leading plate 40, section row 30. */
private val ComfortableMetrics = LauncherMetrics(
    screenEdgePadding = 12.dp,
    searchFieldHeight = 56.dp,
    rowHeight = 56.dp,
    rowIconSize = 40.dp,
    rowHorizontalPadding = 14.dp,
    rowIconGap = 12.dp,
    sectionHeaderHeight = 30.dp,
)

private val SpaciousMetrics = LauncherMetrics(
    screenEdgePadding = 20.dp,
    searchFieldHeight = 72.dp,
    rowHeight = 64.dp,
    rowIconSize = 48.dp,
    rowHorizontalPadding = 18.dp,
    rowIconGap = 16.dp,
    sectionHeaderHeight = 36.dp,
)

internal fun metricsFor(density: LayoutDensity): LauncherMetrics = when (density) {
    LayoutDensity.Compact -> CompactMetrics
    LayoutDensity.Comfortable -> ComfortableMetrics
    LayoutDensity.Spacious -> SpaciousMetrics
}
