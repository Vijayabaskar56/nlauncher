package com.vijayabaskar.nlauncher.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.vijayabaskar.nlauncher.settings.FontChoice
import com.vijayabaskar.nlauncher.settings.LayoutDensity

private const val PANEL_RADIUS_FACTOR = 1.5f
private const val ROW_RADIUS_FACTOR = 0.75f
private const val FIELD_RADIUS_FACTOR = 1f
private const val CHIP_RADIUS_FACTOR = 0.5f

private const val QUERY_TEXT_SP = 20f
private const val TITLE_TEXT_SP = 16f
private const val SUBTITLE_TEXT_SP = 13f
private const val SECTION_TEXT_SP = 12f
private const val ACCESSORY_TEXT_SP = 13f
private const val BODY_TEXT_SP = 15f
private const val HEADING_TEXT_SP = 22f
private const val ICON_LABEL_TEXT_SP = 12f
private const val ICON_LABEL_LINE_HEIGHT_SP = 16f
private const val CLOCK_TEXT_SP = 44f
private const val BADGE_TEXT_SP = 10f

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
    val pageDotSize = 4.dp
    val pageActiveDotWidth = 16.dp
    val pageDotGap = 6.dp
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

/** Every shape scales from one base radius, so they stay in proportion. */
internal fun shapesFor(cornerRadiusDp: Int): LauncherShapes {
    val radius = cornerRadiusDp.dp
    return LauncherShapes(
        panel = RoundedCornerShape(radius * PANEL_RADIUS_FACTOR),
        row = RoundedCornerShape(radius * ROW_RADIUS_FACTOR),
        field = RoundedCornerShape(radius * FIELD_RADIUS_FACTOR),
        chip = RoundedCornerShape(radius * CHIP_RADIUS_FACTOR),
    )
}

internal fun fontFamilyFor(font: FontChoice): FontFamily = when (font) {
    FontChoice.System -> FontFamily.Default
    FontChoice.Monospace -> FontFamily.Monospace
    FontChoice.Serif -> FontFamily.Serif
}

internal fun typographyFor(font: FontChoice, textScale: Float): LauncherTypography {
    val family = fontFamilyFor(font)
    fun style(sizeSp: Float, weight: FontWeight = FontWeight.Normal, lineHeightSp: Float? = null): TextStyle {
        val base = TextStyle(
            fontFamily = family,
            fontSize = (sizeSp * textScale).sp,
            fontWeight = weight,
        )
        return if (lineHeightSp == null) base else base.copy(lineHeight = (lineHeightSp * textScale).sp)
    }

    return LauncherTypography(
        query = style(QUERY_TEXT_SP),
        title = style(TITLE_TEXT_SP, FontWeight.Medium),
        subtitle = style(SUBTITLE_TEXT_SP),
        section = style(SECTION_TEXT_SP, FontWeight.SemiBold),
        accessory = style(ACCESSORY_TEXT_SP),
        body = style(BODY_TEXT_SP),
        heading = style(HEADING_TEXT_SP, FontWeight.SemiBold),
        iconLabel = style(ICON_LABEL_TEXT_SP, FontWeight.Medium, lineHeightSp = ICON_LABEL_LINE_HEIGHT_SP),
        clock = style(CLOCK_TEXT_SP, FontWeight.SemiBold),
        badge = style(BADGE_TEXT_SP, FontWeight.SemiBold, lineHeightSp = BADGE_TEXT_SP),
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
    rowIconSize = 28.dp,
    rowHorizontalPadding = 10.dp,
    rowIconGap = 10.dp,
    sectionHeaderHeight = 28.dp,
)

private val ComfortableMetrics = LauncherMetrics(
    screenEdgePadding = 16.dp,
    searchFieldHeight = 56.dp,
    rowHeight = 52.dp,
    rowIconSize = 32.dp,
    rowHorizontalPadding = 12.dp,
    rowIconGap = 12.dp,
    sectionHeaderHeight = 32.dp,
)

private val SpaciousMetrics = LauncherMetrics(
    screenEdgePadding = 20.dp,
    searchFieldHeight = 64.dp,
    rowHeight = 60.dp,
    rowIconSize = 40.dp,
    rowHorizontalPadding = 16.dp,
    rowIconGap = 16.dp,
    sectionHeaderHeight = 40.dp,
)

internal fun metricsFor(density: LayoutDensity): LauncherMetrics = when (density) {
    LayoutDensity.Compact -> CompactMetrics
    LayoutDensity.Comfortable -> ComfortableMetrics
    LayoutDensity.Spacious -> SpaciousMetrics
}
