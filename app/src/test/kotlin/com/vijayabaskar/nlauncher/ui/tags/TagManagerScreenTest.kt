package com.vijayabaskar.nlauncher.ui.tags

import android.content.ContentResolver
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.RowIcons
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class TagManagerScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var resolver: ContentResolver
    private var previousScale = 1f

    private val chat = ResultKey(ResultKind.Contact, "chat").serialized
    private val mail = ResultKey(ResultKind.Contact, "mail").serialized
    private val workAndHome = LauncherSettings(
        tagList = listOf(TagEntry("Work"), TagEntry("Home")),
        resultTags = mapOf(chat to listOf("Work"), mail to listOf("Home")),
    )
    private val settings = mutableStateOf(workAndHome)
    private var leftManager = 0

    @Before
    fun enableAnimations() {
        resolver = RuntimeEnvironment.getApplication().contentResolver
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreAnimations() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
    }

    private fun setManager(start: LauncherSettings = workAndHome, initialTag: String? = null) {
        settings.value = start
        rule.setContent {
            val current = settings.value
            val content = remember(current) {
                val tags = current.effectiveTags()
                TagManagerContent(
                    tags = tags,
                    itemsByTag = tags.associate { tag ->
                        tag.name to current.taggedKeys(tag.name).map { key ->
                            val parsed = ResultKey.parse(key)!!
                            MarkedEntry(parsed, "Item ${parsed.value}", result = null)
                        }
                    },
                    favorites = emptyList(),
                    pickable = emptyList(),
                )
            }
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Light), surface = V2Surface.Page) {
                TagManagerScreen(
                    content = content,
                    icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null }),
                    iconStyleKey = 0,
                    onEdit = { transform -> settings.value = transform(settings.value) },
                    onBack = { leftManager++ },
                    initialTag = initialTag,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun renameTo(name: String) {
        rule.onNodeWithText("Rename").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement(name)
        rule.onNodeWithText("Save").performClick()
        rule.waitForIdle()
    }

    private fun topOf(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    // Renaming

    @Test
    fun renamingToAnotherTagsNameAsksBeforeMerging() {
        setManager(initialTag = "Work")

        renameTo("home")

        assertEquals("nothing merges before the question is answered", workAndHome, settings.value)
        rule.onNodeWithText("Merge with Home?").assertExists()
        rule.onNodeWithText("Merge").performClick()
        rule.waitForIdle()

        assertEquals(listOf(TagEntry("Home")), settings.value.tagList)
        assertEquals(mapOf(chat to listOf("Home"), mail to listOf("Home")), settings.value.resultTags)
        rule.onNodeWithText("Item mail").assertExists()
    }

    @Test
    fun cancellingTheMergeKeepsBothTags() {
        setManager(initialTag = "Work")

        renameTo("Home")
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()

        assertEquals(workAndHome, settings.value)
        rule.onNodeWithText("Item chat").assertExists()
    }

    @Test
    fun changingOnlyTheCaseOfATagRenamesItWithoutAQuestion() {
        setManager(initialTag = "Work")

        renameTo("WORK")

        assertEquals(listOf(TagEntry("WORK"), TagEntry("Home")), settings.value.tagList)
    }

    @Test
    fun renamingToNothingAsksForAName() {
        setManager(initialTag = "Work")

        renameTo("  ")

        rule.onNodeWithText("Enter a name").assertExists()
        assertEquals(workAndHome, settings.value)
    }

    // New tag

    @Test
    fun aBlankNewTagAsksForANameUntilSomethingIsTyped() {
        setManager()
        rule.onNodeWithText("New tag").performClick()
        rule.onNodeWithText("Enter a name").assertDoesNotExist()

        rule.onNodeWithText("Create").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Enter a name").assertExists()
        rule.onNode(hasSetTextAction()).performTextInput("T")
        rule.waitForIdle()
        rule.onNodeWithText("Enter a name").assertDoesNotExist()
    }

    @Test
    fun aNewTagWithATakenNameSaysSo() {
        setManager()
        rule.onNodeWithText("New tag").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("work")

        rule.onNodeWithText("Create").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("You already have this tag").assertExists()
        assertEquals(workAndHome, settings.value)
    }

    // Moving between pages

    private val longList = LauncherSettings(tagList = (1..30).map { number -> TagEntry("Tag $number") })

    @Test
    fun backReturnsToTheSamePlaceInTheList() {
        setManager(longList)
        rule.onNodeWithText("Tag 29").performScrollTo()
        val before = topOf("Tag 29")

        rule.onNodeWithText("Tag 29").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Tag 29").assertIsDisplayed()
        assertEquals(before.value, topOf("Tag 29").value, 0.5f)
    }

    @Test
    fun aTagOpenedAgainStartsAtItsTop() {
        val keys = (1..30).map { number -> ResultKey(ResultKind.Contact, "c$number").serialized }
        setManager(LauncherSettings(tagList = listOf(TagEntry("Work")), resultTags = keys.associateWith { listOf("Work") }))
        rule.onNodeWithText("Work").performClick()
        rule.waitForIdle()
        val top = topOf("Rename")
        rule.onNodeWithText("Delete tag").performScrollTo()

        // The system Back: the page's own arrow has scrolled away.
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithText("Work").performClick()
        rule.waitForIdle()

        assertEquals(top.value, topOf("Rename").value, 0.5f)
    }

    @Test
    fun aPageSlidesInFromBelowAndTurnsBackFromWhereItIs() {
        setManager()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Work").performClick()
        rule.mainClock.advanceTimeBy(64)

        val midway = topOf("Rename")
        rule.mainClock.advanceTimeBy(2_000)
        val rest = topOf("Rename")
        assertTrue("the page is below its place midway: $midway against $rest", midway > rest)
        assertTrue("and never further than 28 dp", midway - rest <= 28.dp)

        // Back part way through opening again: the page leaves from where it had got to.
        rule.onNodeWithContentDescription("Back").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Work").performClick()
        rule.mainClock.advanceTimeBy(64)
        val interruptedAt = topOf("Rename")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertTrue("no jump when turned back", topOf("Rename") - interruptedAt < 14.dp)
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Rename").assertDoesNotExist()
        rule.onNodeWithText("New tag").assertExists()
        assertEquals(0, leftManager)
    }

    @Test
    fun withAnimationsOffAPageIsThereAtOnce() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        setManager()
        rule.mainClock.autoAdvance = false

        rule.onNodeWithText("Work").performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val first = topOf("Rename")
        rule.onNodeWithText("New tag").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(1_000)

        assertEquals(topOf("Rename").value, first.value, 0f)
    }

    @Test
    fun aDeletedTagKeepsItsRowsWhileItsPageLeaves() {
        setManager(initialTag = "Work")
        rule.onNodeWithText("Delete tag").performScrollTo().performClick()
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Delete").performClick()
        rule.mainClock.advanceTimeBy(60)

        rule.onNodeWithText("Item chat").assertExists()
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithText("Item chat").assertDoesNotExist()
        assertEquals(listOf(TagEntry("Home")), settings.value.tagList)
    }

    @Test
    fun renamingATagStaysOnItsPageWithoutATransition() {
        setManager(initialTag = "Work")
        rule.onNodeWithText("Rename").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Office")
        rule.waitForIdle()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Save").performClick()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }

        rule.onNodeWithText("Office").assertExists()
        rule.onAllNodesWithText("Show on Search").assertCountEquals(1)
    }
}
