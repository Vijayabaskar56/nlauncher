package com.vijayabaskar.nlauncher.ui.components

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import com.vijayabaskar.nlauncher.theme.V2Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V2SurfaceSpecsTest {
    @Test
    fun `surfaces come and go on the same springs as Search`() {
        assertEquals(V2Motion.backdropSpring, V2SurfaceSpecs.enter(animationsDisabled = false))
        assertEquals(V2Motion.sheetExitSpring, V2SurfaceSpecs.exit(animationsDisabled = false))
        assertTrue(V2SurfaceSpecs.slide(animationsDisabled = false) is SpringSpec)
    }

    @Test
    fun `reduced motion snaps every surface transition`() {
        assertTrue(V2SurfaceSpecs.enter(animationsDisabled = true) is SnapSpec)
        assertTrue(V2SurfaceSpecs.exit(animationsDisabled = true) is SnapSpec)
        assertTrue(V2SurfaceSpecs.slide(animationsDisabled = true) is SnapSpec)
    }
}
