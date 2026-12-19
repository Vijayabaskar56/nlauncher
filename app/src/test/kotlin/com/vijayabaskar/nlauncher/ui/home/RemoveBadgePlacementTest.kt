package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.theme.HomeMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A tap on an item's centre in edit mode must never land on its remove badge, at any size. */
class RemoveBadgePlacementTest {
    private val sizes = (30..220).map { it.dp }

    private fun assertCentreClear(kind: String, itemSize: Dp, placement: RemoveBadgePlacement) {
        val hitEnd = placement.offset + placement.hitSize
        assertTrue(
            "$kind at $itemSize: the badge's touch area reaches $hitEnd, past the centre ${itemSize / 2}",
            hitEnd < itemSize / 2,
        )
        assertTrue("$kind at $itemSize: touch area smaller than the badge", placement.hitSize >= HomeMetrics.removeBadge)
    }

    @Test
    fun anAppCircleBadgeNeverCoversItsCentre() {
        sizes.forEach { size -> assertCentreClear("app", size, tileRemoveBadge(isCircle = true, shapeSize = size)) }
    }

    @Test
    fun aFolderBadgeNeverCoversItsCentre() {
        sizes.forEach { size -> assertCentreClear("folder", size, tileRemoveBadge(isCircle = false, shapeSize = size)) }
    }

    @Test
    fun aWidgetBadgeNeverCoversItsCentre() {
        sizes.forEach { size ->
            assertCentreClear("widget", size, widgetRemoveBadge(width = size, height = size))
            assertCentreClear("wide widget", size, widgetRemoveBadge(width = size * 3, height = size))
        }
    }

    @Test
    fun theBadgeKeepsAComfortableTouchAreaOnRegularItems() {
        assertEquals(RemoveBadgeMaxHit, tileRemoveBadge(isCircle = true, shapeSize = 64.dp).hitSize)
        assertEquals(RemoveBadgeMaxHit, tileRemoveBadge(isCircle = false, shapeSize = 64.dp).hitSize)
        assertEquals(RemoveBadgeMaxHit, widgetRemoveBadge(width = 176.dp, height = 176.dp).hitSize)
    }

    @Test
    fun aRegularWidgetKeepsItsBadgeInsideItsCorner() {
        val placement = widgetRemoveBadge(width = 176.dp, height = 176.dp)
        assertEquals(18.dp, placement.offset + placement.hitSize / 2)
    }
}
