package com.vijayabaskar.nlauncher.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Method

class MaterialColorsTest {
    /**
     * Black and white carry no hue, so a role may share them with the baseline: the scrim, and
     * an on-colour that [blackOrWhiteOn] picked for contrast.
     */
    private val neutrals = setOf(Color.Black, Color.White)

    /** Every colour role, found by reflection so a role added by a Material update is checked too. */
    private val roleGetters: List<Pair<String, Method>> = ColorScheme::class.java.methods
        .filter { method -> method.name.startsWith("get") && method.parameterCount == 0 && method.returnType == Long::class.javaPrimitiveType }
        .map { method -> method.name.removePrefix("get").substringBefore('-') to method }

    private fun ColorScheme.role(getter: Method): Color = Color((getter.invoke(this) as Long).toULong())

    private fun schemeFor(palette: BuiltInPalette, isDark: Boolean): ColorScheme =
        resolveTokens(palette.colors, ThemeSettings(), isDark).colors.toMaterialColorScheme()

    private val cases = listOf(
        Triple(BuiltInPalettes.Dark, true, darkColorScheme()),
        Triple(BuiltInPalettes.Black, true, darkColorScheme()),
        Triple(BuiltInPalettes.Light, false, lightColorScheme()),
    )

    @Test
    fun reflectionFindsEveryRole() {
        assertTrue("found ${roleGetters.size} roles", roleGetters.size >= 48)
    }

    @Test
    fun noRoleKeepsAMaterialBaselineHue() {
        for ((palette, isDark, baseline) in cases) {
            val scheme = schemeFor(palette, isDark)
            for ((name, getter) in roleGetters) {
                val ours = scheme.role(getter)
                if (ours in neutrals) continue
                assertNotEquals("${palette.id} $name", baseline.role(getter), ours)
            }
        }
    }

    @Test
    fun surfacesMaterialComponentsSitOnKeepSecondaryTextReadable() {
        for ((palette, isDark, _) in cases) {
            val scheme = schemeFor(palette, isDark)
            // Text fields and switch tracks, sheets, and the plain surface.
            val surfaces = mapOf(
                "surfaceContainerHighest" to scheme.surfaceContainerHighest,
                "surfaceContainerLow" to scheme.surfaceContainerLow,
                "surface" to scheme.surface,
            )
            for ((surfaceName, surface) in surfaces) {
                val ratio = contrastRatio(scheme.onSurfaceVariant, surface)
                assertTrue("${palette.id} onSurfaceVariant on $surfaceName is $ratio", ratio >= MIN_TEXT_CONTRAST)
                assertTrue(contrastRatio(scheme.onSurface, surface) >= MIN_TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun primaryIsTheAccentWithReadableContent() {
        for ((palette, isDark, _) in cases) {
            val scheme = schemeFor(palette, isDark)
            assertTrue(scheme.primary == Color(palette.colors.accent))
            assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= MIN_TERTIARY_TEXT_CONTRAST)
        }
    }

    @Test
    fun surfacesAreOpaqueEvenWhenThePanelIsTranslucent() {
        val scheme = resolveTokens(BuiltInPalettes.Dark.colors, ThemeSettings(backgroundOpacity = 0.2f), true)
            .colors.toMaterialColorScheme()

        for (surface in listOf(scheme.surface, scheme.background, scheme.surfaceContainerLow, scheme.surfaceContainerHighest)) {
            assertTrue(surface.alpha == 1f)
        }
    }
}
