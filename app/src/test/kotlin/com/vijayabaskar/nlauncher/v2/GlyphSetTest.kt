package com.vijayabaskar.nlauncher.v2

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.VectorPath
import com.vijayabaskar.nlauncher.ui.components.V2_GLYPH_STROKE
import com.vijayabaskar.nlauncher.ui.components.toAndroidPath
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Keeps the launcher's glyphs one set: one grid, one stroke, one place they come from. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GlyphSetTest {
    @Test
    fun everyGlyphIsTheSameRoundLineOnTheSameGrid() {
        val glyphs = everyGlyph()
        assertTrue("no glyphs found", glyphs.isNotEmpty())
        glyphs.forEach { (name, glyph) ->
            assertEquals("$name's grid", 24f to 24f, glyph.viewportWidth to glyph.viewportHeight)
            glyph.root.forEach { node ->
                val line = node as VectorPath
                assertEquals("$name is filled", null, line.fill)
                assertEquals("$name's stroke", V2_GLYPH_STROKE, line.strokeLineWidth)
                assertEquals("$name's caps", StrokeCap.Round, line.strokeLineCap)
                assertEquals("$name's joins", StrokeJoin.Round, line.strokeLineJoin)
            }
        }
    }

    /** Lucide draws inside two units of padding, which is what makes the glyphs one optical size. */
    @Test
    fun everyGlyphStaysInsideTheGridsPadding() {
        val outside = everyGlyph().mapNotNull { (name, glyph) ->
            val bounds = android.graphics.RectF().also { rect -> glyph.toAndroidPath().computeBounds(rect, true) }
            val isInside = bounds.left >= MIN && bounds.top >= MIN && bounds.right <= MAX && bounds.bottom <= MAX
            if (isInside) null else "$name $bounds"
        }
        assertEquals("glyphs drawn past the padding", emptyList<String>(), outside)
    }

    @Test
    fun noTwoGlyphsAreTheSameDrawing() {
        val twins = everyGlyph().groupBy { (_, glyph) -> glyph.name }.filterValues { same -> same.size > 1 }.keys
        assertEquals("drawn twice under different names", emptySet<String>(), twins)
    }

    @Test
    fun noScreenDrawsItsOwnGlyph() {
        val kit = File("../ui/src/main/kotlin/com/vijayabaskar/nlauncher/ui/components/V2Glyphs.kt").canonicalFile
        val drawn = listOf("src/main", "../ui/src/main", "../ui/catalog/src/main", "../notes/src/main")
            .flatMap { root -> File(root).walkTopDown().filter { file -> file.extension == "kt" && file.canonicalFile != kit } }
            .filter { file -> "ImageVector.Builder" in file.readText() }
            .map(File::getPath)
        assertEquals("take the glyph from V2Glyphs, or add it there", emptyList<String>(), drawn)
    }

    private companion object {
        const val MIN = 1f
        const val MAX = 23f
    }
}
