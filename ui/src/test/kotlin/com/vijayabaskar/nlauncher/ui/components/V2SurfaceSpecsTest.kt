package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.SnapSpec
import com.vijayabaskar.nlauncher.theme.V2Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V2SurfaceSpecsTest {
    @Test
    fun `surfaces come and go on the same spring as Search`() {
        assertEquals(V2Motion.settle(), V2SurfaceSpecs.enter(animationsDisabled = false))
        assertEquals(V2Motion.settle(), V2SurfaceSpecs.exit(animationsDisabled = false))
        assertEquals(V2Motion.settleOffset, V2SurfaceSpecs.slide(animationsDisabled = false))
    }

    @Test
    fun `reduced motion snaps every surface transition`() {
        assertTrue(V2SurfaceSpecs.enter(animationsDisabled = true) is SnapSpec)
        assertTrue(V2SurfaceSpecs.exit(animationsDisabled = true) is SnapSpec)
        assertTrue(V2SurfaceSpecs.slide(animationsDisabled = true) is SnapSpec)
    }
}
