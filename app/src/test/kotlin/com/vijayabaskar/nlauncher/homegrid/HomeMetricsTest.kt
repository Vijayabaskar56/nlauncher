package com.vijayabaskar.nlauncher.homegrid

import com.vijayabaskar.nlauncher.settings.HomeLayout
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMetricsTest {
    @Test
    fun defaultCellMathAt411x819() {
        val metrics = measureHomeMetrics(
            pageWidth = 411f,
            pageAreaHeight = 819f,
            columns = 4,
            rows = 5,
            iconScalePercent = 100,
            showLabels = true,
            labelLineHeight = 16f,
        )

        assertEquals(12f, metrics.gap, 0.001f)
        assertEquals(81.75f, metrics.cellWidth, 0.001f)
        assertEquals(154.2f, metrics.cellHeight, 0.001f)
        assertEquals(24f, metrics.labelBlock, 0.001f)
        assertEquals(64f, metrics.iconSize, 0.001f)
        assertEquals(104f, metrics.dockHeight, 0.001f)
    }

    @Test
    fun defaultCellMathAt360x640() {
        val metrics = measureHomeMetrics(
            pageWidth = 360f,
            pageAreaHeight = 640f,
            columns = 4,
            rows = 5,
            iconScalePercent = 100,
            showLabels = true,
            labelLineHeight = 16f,
        )

        assertEquals(69f, metrics.cellWidth, 0.001f)
        assertEquals(118.4f, metrics.cellHeight, 0.001f)
        assertEquals(61f, metrics.iconSize, 0.001f)
        assertEquals(24f, metrics.labelBlock, 0.001f)
        assertEquals(101f, metrics.dockHeight, 0.001f)
    }

    @Test
    fun iconSizeScalesAndClampsToTheCell() {
        // 6x7 at 360x640: cellWidth = 42, cellHeight = 81.14; the 8 dp inset and label block leave 34 dp.
        val compact = measureHomeMetrics(
            pageWidth = 360f,
            pageAreaHeight = 640f,
            columns = 6,
            rows = 7,
            iconScalePercent = 100,
            showLabels = true,
            labelLineHeight = 16f,
        )
        assertEquals(34f, compact.iconSize, 0.001f)

        val small = measureHomeMetrics(360f, 640f, 6, 7, iconScalePercent = 80, showLabels = true, labelLineHeight = 16f)
        assertEquals(34f, small.iconSize, 0.001f)

        val large = measureHomeMetrics(360f, 640f, 6, 7, iconScalePercent = 120, showLabels = true, labelLineHeight = 16f)
        assertEquals(34f, large.iconSize, 0.001f)

        val tiny = measureHomeMetrics(
            pageWidth = 100f,
            pageAreaHeight = 100f,
            columns = 3,
            rows = 4,
            iconScalePercent = 100,
            showLabels = true,
            labelLineHeight = 16f,
        )
        assertEquals(32f, tiny.iconSize, 0.001f)
    }

    @Test
    fun labelsOffRemovesTheLabelBlockAndShortensTheDock() {
        val withLabels = measureHomeMetrics(411f, 819f, 4, 5, 100, showLabels = true, labelLineHeight = 16f)
        val withoutLabels = measureHomeMetrics(411f, 819f, 4, 5, 100, showLabels = false, labelLineHeight = 16f)

        assertEquals(0f, withoutLabels.labelBlock, 0.001f)
        assertEquals(64f, withoutLabels.iconSize, 0.001f)
        assertEquals(withLabels.dockHeight - 24f, withoutLabels.dockHeight, 0.001f)
    }

    @Test
    fun widgetRectsSpanCellsAndTheGapsBetweenThem() {
        val metrics = measureHomeMetrics(411f, 819f, 4, 5, 100, showLabels = true, labelLineHeight = 16f)

        assertEquals(81.75f, metrics.widgetWidth(1), 0.001f)
        assertEquals(175.5f, metrics.widgetWidth(2), 0.001f)
        assertEquals(363f, metrics.widgetWidth(4), 0.001f)
        assertEquals(154.2f, metrics.widgetHeight(1), 0.001f)
        assertEquals(320.4f, metrics.widgetHeight(2), 0.001f)
    }

    /** The bands, page, dock and search button fill the height Home is given, whatever the icons. */
    @Test
    fun theFrameFillsTheHeightItIsGiven() {
        for (scale in listOf(HomeLayout.MIN_ICON_SCALE, 100, HomeLayout.MAX_ICON_SCALE)) {
            val layout = HomeLayout(columns = 5, rows = 6, iconScalePercent = scale, showLabels = true)
            val frame = measureHomeFrame(width = 412f, height = 853f, layout = layout, labelLineHeight = 15f)

            val page = frame.cells.widgetHeight(layout.rows)
            assertEquals(853f, 10f + page + 16f + frame.dockHeight + 10f + 60f, 0.01f)
            assertEquals(frame.cells.iconSize + 8f + 15f + 16f, frame.dockHeight, 0.01f)
        }
    }
}
