package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.settings.FontChoice
import com.vijayabaskar.nlauncher.settings.LayoutDensity

private const val PANEL_RADIUS_FACTOR = 1.5f
private const val ROW_RADIUS_FACTOR = 1f
private const val SHEET_RADIUS_FACTOR = 1.75f
private const val BADGE_RADIUS_FACTOR = 0.5f
private const val PILL_PERCENT = 50

private const val QUERY_TEXT_SP = 20f
private const val TITLE_TEXT_SP = 16f
private const val SUBTITLE_TEXT_SP = 13f
private const val ACCESSORY_TEXT_SP = 13f
private const val BODY_TEXT_SP = 15f
private const val HEADING_TEXT_SP = 22f
private const val ICON_LABEL_TEXT_SP = 12f
private const val ICON_LABEL_LINE_HEIGHT_SP = 16f
private const val CLOCK_TEXT_SP = 48f
private const val BADGE_TEXT_SP = 10f
private const val PAGE_TITLE_TEXT_SP = 34f
private const val PAGE_TITLE_LINE_HEIGHT_SP = 40f
private const val CARD_HEADER_TEXT_SP = 24f
private const val CARD_HEADER_LINE_HEIGHT_SP = 28f
private const val WIDGET_TITLE_TEXT_SP = 20f
private const val WIDGET_TITLE_LINE_HEIGHT_SP = 24f
private const val ANSWER_VALUE_TEXT_SP = 44f
private const val ANSWER_VALUE_LINE_HEIGHT_SP = 48f
private const val SECTION_LABEL_TEXT_SP = 11f
private const val SECTION_LABEL_LINE_HEIGHT_SP = 16f
private const val SECTION_LABEL_TRACKING_EM = 0.08f
private const val DATA_TEXT_SP = 14f
private const val DATA_LINE_HEIGHT_SP = 20f
private const val CAPTION_TEXT_SP = 11f
private const val CAPTION_LINE_HEIGHT_SP = 14f
private const val CAPTION_TRACKING_EM = 0.04f
private const val TABULAR_FIGURES = "tnum"

/** The smallest height a tappable row or field may have, from Android's accessibility guidance. */
internal const val MIN_TOUCH_TARGET_DP = 48

/** Fixed spacing and sizing of the home grid, in dp. */
object HomeMetrics {
    val padH = 16.dp
    val gap = 8.dp
    val labelGap = 4.dp
    val baseIcon = 48.dp
    val searchButton = 48.dp
    val indicatorBand = 16.dp
    val dockVerticalPadding = 8.dp
    val edgeFlipBandWidth = 32.dp
    val edgeFlipRearmDistance = 8.dp
    val verticalSwipeThreshold = 72.dp
    val folderCardMaxWidth = 360.dp
    val pageDotSize = 6.dp
    val pageActiveDotWidth = 16.dp
    val pageDotGap = 8.dp
    val badgeOverhang = 5.dp
}

/** How long each home motion runs, shared by every screen that animates the same way. */
object LauncherMotion {
    const val searchEnterMs = 220
    const val searchExitMs = 180
    const val folderOpenMs = 220
    const val folderCloseMs = 180
    const val folderDragOutMs = 400
    const val scrimInMs = 150
    const val scrimOutMs = 120
    const val indicatorMs = 150
    const val pageFlipDwellMs = 500
    val easing: Easing = FastOutSlowInEasing
}

/**
 * Every rounded shape scales from one base radius, so they stay in proportion. Pills are fully
 * rounded whatever the base, except at 0, where a user who chose square corners gets square pills.
 */
internal fun shapesFor(cornerRadiusDp: Int): LauncherShapes {
    val radius = cornerRadiusDp.dp
    val sheetRadius = radius * SHEET_RADIUS_FACTOR
    val pill = if (cornerRadiusDp == 0) RoundedCornerShape(0.dp) else RoundedCornerShape(PILL_PERCENT)
    return LauncherShapes(
        panel = RoundedCornerShape(radius * PANEL_RADIUS_FACTOR),
        row = RoundedCornerShape(radius * ROW_RADIUS_FACTOR),
        field = pill,
        chip = pill,
        sheet = RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius),
        pill = pill,
        badge = RoundedCornerShape(radius * BADGE_RADIUS_FACTOR),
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
        trackingEm: Float? = null,
        features: String? = null,
    ): TextStyle {
        val base = TextStyle(
            fontFamily = family,
            fontSize = (sizeSp * textScale).sp,
            fontWeight = weight,
            letterSpacing = if (trackingEm == null) TextUnit.Unspecified else trackingEm.em,
            fontFeatureSettings = features,
        )
        return if (lineHeightSp == null) base else base.copy(lineHeight = (lineHeightSp * textScale).sp)
    }

    return LauncherTypography(
        query = style(QUERY_TEXT_SP),
        title = style(TITLE_TEXT_SP, FontWeight.Medium),
        subtitle = style(SUBTITLE_TEXT_SP),
        section = style(
            SECTION_LABEL_TEXT_SP,
            FontWeight.Medium,
            lineHeightSp = SECTION_LABEL_LINE_HEIGHT_SP,
            family = LauncherFonts.mono,
            trackingEm = SECTION_LABEL_TRACKING_EM,
        ),
        accessory = style(ACCESSORY_TEXT_SP),
        body = style(BODY_TEXT_SP),
        heading = style(HEADING_TEXT_SP, FontWeight.SemiBold),
        iconLabel = style(ICON_LABEL_TEXT_SP, FontWeight.Medium, lineHeightSp = ICON_LABEL_LINE_HEIGHT_SP),
        clock = style(CLOCK_TEXT_SP, FontWeight.Bold, lineHeightSp = CLOCK_TEXT_SP, family = LauncherFonts.dot),
        badge = style(BADGE_TEXT_SP, FontWeight.SemiBold, lineHeightSp = BADGE_TEXT_SP),
        pageTitle = style(PAGE_TITLE_TEXT_SP, lineHeightSp = PAGE_TITLE_LINE_HEIGHT_SP, family = LauncherFonts.serif),
        cardHeader = style(CARD_HEADER_TEXT_SP, lineHeightSp = CARD_HEADER_LINE_HEIGHT_SP, family = LauncherFonts.serif),
        widgetTitle = style(WIDGET_TITLE_TEXT_SP, lineHeightSp = WIDGET_TITLE_LINE_HEIGHT_SP, family = LauncherFonts.serif),
        answerValue = style(
            ANSWER_VALUE_TEXT_SP,
            FontWeight.Bold,
            lineHeightSp = ANSWER_VALUE_LINE_HEIGHT_SP,
            family = LauncherFonts.dot,
        ),
        data = style(
            DATA_TEXT_SP,
            FontWeight.Medium,
            lineHeightSp = DATA_LINE_HEIGHT_SP,
            family = LauncherFonts.mono,
            features = TABULAR_FIGURES,
        ),
        caption = style(
            CAPTION_TEXT_SP,
            lineHeightSp = CAPTION_LINE_HEIGHT_SP,
            family = LauncherFonts.mono,
            trackingEm = CAPTION_TRACKING_EM,
        ),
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

private val ComfortableMetrics = LauncherMetrics(
    screenEdgePadding = 16.dp,
    searchFieldHeight = 56.dp,
    rowHeight = 52.dp,
    rowIconSize = 36.dp,
    rowHorizontalPadding = 12.dp,
    rowIconGap = 12.dp,
    sectionHeaderHeight = 32.dp,
)

private val SpaciousMetrics = LauncherMetrics(
    screenEdgePadding = 20.dp,
    searchFieldHeight = 64.dp,
    rowHeight = 60.dp,
    rowIconSize = 44.dp,
    rowHorizontalPadding = 16.dp,
    rowIconGap = 16.dp,
    sectionHeaderHeight = 40.dp,
)

internal fun metricsFor(density: LayoutDensity): LauncherMetrics = when (density) {
    LayoutDensity.Compact -> CompactMetrics
    LayoutDensity.Comfortable -> ComfortableMetrics
    LayoutDensity.Spacious -> SpaciousMetrics
}
