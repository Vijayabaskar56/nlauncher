package com.vijayabaskar.nlauncher.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import com.vijayabaskar.nlauncher.settings.CustomPalette
import com.vijayabaskar.nlauncher.theme.BuiltInPalettes
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeSpec
import com.vijayabaskar.nlauncher.theme.V2Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A palette's name is stored once it is finished, since each write redraws the whole launcher. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PaletteRenameTest {
    @get:Rule
    val rule = createComposeRule()

    private val renames = mutableListOf<String>()
    private var open by mutableStateOf(true)

    private fun showEditor() {
        rule.setContent {
            NLauncherTheme(ThemeSpec(), surface = V2Surface.Page) {
                if (open) {
                    PaletteEditorPage(
                        palette = CustomPalette(id = "mine", name = "Mine", isDark = true, colors = BuiltInPalettes.Dark.colors),
                        isInUse = true,
                        onRename = { name -> renames += name },
                        onUse = {},
                        onEditColor = {},
                        onShare = {},
                        onDelete = {},
                    )
                }
            }
        }
    }

    @Test
    fun theNameIsStoredOnDoneAndNotWhileTyping() {
        showEditor()
        val field = rule.onNode(hasSetTextAction())

        field.performTextReplacement("Eve")
        field.performTextReplacement("Evening")
        rule.runOnIdle { assertEquals(emptyList<String>(), renames) }

        field.performImeAction()
        rule.runOnIdle { assertEquals("Evening", renames.first()) }
    }

    @Test
    fun leavingTheEditorKeepsATypedName() {
        showEditor()
        rule.onNode(hasSetTextAction()).performTextReplacement("Evening")

        open = false

        rule.runOnIdle { assertEquals("Evening", renames.last()) }
    }
}
