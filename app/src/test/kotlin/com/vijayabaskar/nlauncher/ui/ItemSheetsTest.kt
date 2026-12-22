package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.AppSystemFlags
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The item sheets as the user meets them: what they show and when, how they move, and how they leave. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class ItemSheetsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resolver get() = rule.activity.contentResolver
    private var previousScale = 1f

    @Before
    fun rememberAnimatorScale() {
        previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreAnimatorScale() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
    }

    private fun disableAnimations() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private val calculator = InstalledApp(
        component = ComponentName("com.example.calculator", ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = "Calculator",
    )
    private val userApp = AppSystemFlags(isSystemApp = false, isUpdatedSystemApp = false)
    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    /** Everything the sheet told its host, in order. */
    private val events = mutableListOf<String>()

    @Composable
    private fun Themed(content: @Composable () -> Unit) =
        NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher, content = content)

    @Composable
    private fun Panel(
        isFavorite: Boolean = false,
        tags: List<String> = emptyList(),
        loadSystemFlags: suspend (InstalledApp) -> AppSystemFlags? = { null },
    ) = ResultActionPanel(
        result = AppResult(calculator),
        isFavorite = isFavorite,
        isOnHome = false,
        tags = tags,
        loadSystemFlags = loadSystemFlags,
        icons = icons,
        iconStyleKey = 0,
        onOpen = { events += "open" },
        onSetFavorite = { _, _ -> events += "favourite" },
        onAddToHome = { events += "add to home" },
        onSaveTags = { _, saved -> events += "tags $saved" },
        onCustomize = { events += "customise" },
        onHide = { events += "hide" },
        onAppInfo = { events += "app info" },
        onUninstall = { events += "uninstall" },
        onDismiss = { events += "dismiss" },
    )

    private fun tap(text: String) = rule.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)

    private fun pressBack() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    // The action list.

    @Test
    fun theSheetDrawsBeforeTheSystemAnswers_andUninstallGrowsInWhenItDoes() {
        val flags = CompletableDeferred<AppSystemFlags?>()
        rule.setContent { Themed { Panel(loadSystemFlags = { flags.await() }) } }
        rule.onNodeWithText("Open").assertExists()
        rule.onNodeWithText("App info").assertExists()
        rule.onNodeWithText("Uninstall").assertDoesNotExist()

        rule.mainClock.autoAdvance = false
        val restingTop = topOf("Open")
        flags.complete(userApp)
        rule.waitUntilExists("Uninstall")
        rule.mainClock.advanceTimeBy(48)
        val midTop = topOf("Open")
        rule.mainClock.advanceTimeBy(400)
        val settledTop = topOf("Open")
        assertEquals("one row taller", heightOf("Uninstall").value, (restingTop - settledTop).value, 1f)
        assertTrue("part way there, was $midTop", midTop < restingTop && midTop > settledTop)
    }

    @Test
    fun uninstallIsThereAtOnceWithAnimationsOff() {
        disableAnimations()
        val flags = CompletableDeferred<AppSystemFlags?>()
        rule.setContent { Themed { Panel(loadSystemFlags = { flags.await() }) } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        val restingTop = topOf("Open")
        flags.complete(userApp)
        rule.waitUntilExists("Uninstall")
        rule.mainClock.advanceTimeByFrame()
        assertEquals(heightOf("Uninstall").value, (restingTop - topOf("Open")).value, 1f)
    }

    @Test
    fun aLateAnswerDoesNotFlipTheFavouriteEntry() {
        val flags = CompletableDeferred<AppSystemFlags?>()
        var isFavorite by mutableStateOf(false)
        rule.setContent { Themed { Panel(isFavorite = isFavorite, loadSystemFlags = { flags.await() }) } }
        isFavorite = true
        rule.waitForIdle()
        flags.complete(userApp)
        rule.waitForIdle()
        rule.onNodeWithText("Uninstall").assertExists()
        rule.onNodeWithText("Add to favourites").assertExists()
    }

    @Test
    fun aPickRunsOnceAndOnlyAfterTheSheetHasClosed() {
        rule.setContent { Themed { Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tap("Open")
        tap("Open")
        rule.mainClock.advanceTimeBy(32)
        assertEquals("still closing", emptyList<String>(), events)
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf("dismiss", "open"), events)
    }

    @Test
    fun aPickSurvivesTheSheetBeingTakenAwayMidClose() {
        var isShown by mutableStateOf(true)
        rule.setContent { Themed { if (isShown) Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tap("Customise")
        rule.mainClock.advanceTimeBy(32)
        isShown = false
        rule.mainClock.advanceTimeBy(100)
        assertEquals(listOf("customise"), events)
    }

    // The tag editor.

    @Test
    fun backInTheTagEditorReturnsToTheListAndKeepsTheEdit() {
        rule.setContent { Themed { Panel(tags = listOf("maths")) } }
        tap("Edit tags")
        rule.waitForIdle()
        rule.onNode(hasImeAction(ImeAction.Done)).performTextInput("sums,half")
        pressBack()
        rule.waitForIdle()
        assertEquals("the sheet is still open", emptyList<String>(), events)
        rule.onNodeWithText("Save").assertDoesNotExist()

        tap("Edit tags")
        rule.waitForIdle()
        rule.onNodeWithText("sums").assertExists()
        tap("Save")
        rule.waitForIdle()
        assertEquals(listOf("tags [maths, sums, half]", "dismiss"), events)
    }

    @Test
    fun cancelDropsTheEdit_andBackFromTheListClosesTheSheet() {
        rule.setContent { Themed { Panel(tags = listOf("maths")) } }
        tap("Edit tags")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Remove tag maths").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.onNodeWithText("No tags yet").assertExists()
        tap("Cancel")
        rule.waitForIdle()
        tap("Edit tags")
        rule.waitForIdle()
        rule.onNodeWithText("maths").assertExists()

        pressBack()
        rule.waitForIdle()
        pressBack()
        rule.waitForIdle()
        assertEquals(listOf("dismiss"), events)
    }

    @Test
    fun theEditorComesInFromBelowAndLeavesTheSameWay() {
        rule.setContent { Themed { Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        val editorTitle = "Tags for Calculator"

        tap("Edit tags")
        rule.waitUntilExists(editorTitle)
        rule.mainClock.advanceTimeBy(32)
        assertTrue("the editor comes in below the list", topOf(editorTitle) > topOf("Calculator") + SlideMargin)

        // Turned around part way: the list comes back from above, with the editor still below it.
        pressBack()
        rule.mainClock.advanceTimeBy(48)
        assertTrue("the editor leaves below the list", topOf(editorTitle) > topOf("Calculator") + SlideMargin)
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText(editorTitle).assertDoesNotExist()
        rule.onNodeWithText("Edit tags").assertExists()
    }

    @Test
    fun theEditorIsInPlaceAtOnceWithAnimationsOff() {
        disableAnimations()
        rule.setContent { Themed { Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tap("Edit tags")
        rule.waitUntilExists("Tags for Calculator")
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Edit tags").assertDoesNotExist()
        val top = topOf("Tags for Calculator")
        rule.mainClock.advanceTimeBy(500)
        assertEquals(top.value, topOf("Tags for Calculator").value, 0.5f)
    }

    @Test
    fun removingAChipSlidesTheNextOneIntoItsPlace_andAChangeOfMindCarriesOnFromThere() {
        var tags by mutableStateOf(listOf("first", "second", "third"))
        rule.mainClock.autoAdvance = false
        rule.setContent { Themed { Box(Modifier.width(400.dp)) { TagChipFlow(tags, onRemove = { tags = tags - it }) } } }
        rule.mainClock.advanceTimeBy(100)
        val firstPlace = leftOfRemove("first")
        val secondPlace = leftOfRemove("second")

        rule.onNodeWithContentDescription("Remove tag first").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("gone from the tags on the tap", listOf("second", "third"), tags)
        rule.mainClock.advanceTimeBy(64)
        rule.onNodeWithContentDescription("Remove tag first").assertDoesNotExist()
        rule.onNodeWithText("first").assertDoesNotExist()
        val midway = leftOfRemove("second")
        val slid = secondPlace - firstPlace
        assertTrue("second is on its way, was $midway of $secondPlace", midway < secondPlace)

        // The first tag comes back while the others are still closing up.
        tags = listOf("first", "second", "third")
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val turned = leftOfRemove("second")
        assertTrue("no jump back, was $turned after $midway", turned < midway + slid / 2)
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(secondPlace.value, leftOfRemove("second").value, 1f)
        assertEquals(firstPlace.value, leftOfRemove("first").value, 1f)
        rule.onNodeWithText("third").assertExists()
    }

    @Test
    fun chipsAreInPlaceAtOnceWithAnimationsOff() {
        disableAnimations()
        var tags by mutableStateOf(listOf("first", "second"))
        rule.mainClock.autoAdvance = false
        rule.setContent { Themed { Box(Modifier.width(400.dp)) { TagChipFlow(tags, onRemove = { tags = tags - it }) } } }
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithContentDescription("Remove tag first").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        val place = leftOfRemove("second")
        rule.mainClock.advanceTimeBy(500)
        assertEquals(leftOfRemove("second").value, place.value, 0.5f)
        rule.onNodeWithContentDescription("Remove tag first").assertDoesNotExist()
    }

    // Customise.

    @Test
    fun theCustomiseSheetKeepsOneHeightWhileAPackLoads() {
        val packs = mapOf(
            "pack.a" to CompletableDeferred<List<IconRef>>(),
            "pack.b" to CompletableDeferred(),
        )
        rule.setContent {
            Themed {
                AppCustomizeSheet(
                    app = calculator,
                    override = null,
                    iconPacks = listOf(IconPack("pack.a", "Pack A"), IconPack("pack.b", "Pack B")),
                    preferredPack = null,
                    loadAppIcon = { _, _ -> null },
                    cachedAppIcon = { _, _ -> null },
                    packIcons = { pack -> packs.getValue(pack).await() },
                    loadPackIcon = { _, _ -> null },
                    cachedPackIcon = { _, _ -> null },
                    onSave = { saved -> events += "save $saved" },
                    onDismiss = { events += "dismiss" },
                )
            }
        }
        rule.onNodeWithText("Loading icons…").assertExists()
        val titleTop = topOf("Customise app")
        val pickerHeight = pickerHeight()

        packs.getValue("pack.a").complete(List(60) { index -> IconRef("pack.a", "icon_$index") })
        rule.waitUntilExists("icon 1", isDescription = true)
        assertEquals("loaded", titleTop.value, topOf("Customise app").value, 0.5f)
        assertEquals(pickerHeight.value, pickerHeight().value, 0.5f)

        tap("Pack B")
        rule.waitForIdle()
        rule.onNodeWithText("Loading icons…").assertExists()
        assertEquals("loading the next pack", titleTop.value, topOf("Customise app").value, 0.5f)
        packs.getValue("pack.b").complete(emptyList())
        rule.waitUntilExists("No icons match “”")
        assertEquals("empty", titleTop.value, topOf("Customise app").value, 0.5f)
    }

    @Test
    fun customiseSavesTheNewNameAndCloses() {
        val saved = mutableListOf<AppOverride?>()
        rule.setContent {
            Themed {
                AppCustomizeSheet(
                    app = calculator,
                    override = AppOverride(label = "Sums"),
                    iconPacks = emptyList(),
                    preferredPack = null,
                    loadAppIcon = { _, _ -> null },
                    cachedAppIcon = { _, _ -> null },
                    packIcons = { emptyList() },
                    loadPackIcon = { _, _ -> null },
                    cachedPackIcon = { _, _ -> null },
                    onSave = { override -> saved += override },
                    onDismiss = { events += "dismiss" },
                )
            }
        }
        rule.onNode(hasImeAction(ImeAction.Done)).performTextInput("Quick ")
        tap("Save")
        rule.waitForIdle()
        assertEquals(1, saved.size)
        assertTrue("was ${saved.single()}", saved.single()?.label.orEmpty().contains("Quick"))
        assertEquals(listOf("dismiss"), events)
    }

    // What the host does around the sheet.

    @Test
    fun aMessageShowsOverSearchForItsTimeAndGoes() {
        val notices = SearchNotices()
        rule.mainClock.autoAdvance = false
        rule.setContent { Themed { SearchNoticePill(notices) } }
        notices.addedToHome(AddToHomeOutcome.Added, query = "")
        rule.waitUntilExists("Added to Home")
        rule.mainClock.advanceTimeBy(V2MessageWindowMs - 500)
        rule.onNodeWithText("Added to Home").assertExists()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Added to Home").assertDoesNotExist()
        assertEquals(null, notices.current)
        assertEquals("No room on Home", rule.activity.getString(R.string.action_add_to_home_no_room))
    }

    private fun topOf(text: String): Dp = rule.onNodeWithText(text).getUnclippedBoundsInRoot().top

    private fun heightOf(text: String): Dp = rule.onNodeWithText(text).getUnclippedBoundsInRoot().run { bottom - top }

    private fun leftOfRemove(tag: String): Dp =
        rule.onNodeWithContentDescription("Remove tag $tag").getUnclippedBoundsInRoot().left

    private fun pickerHeight(): Dp = rule.onNodeWithTag(IconPickerTag).getUnclippedBoundsInRoot().run { bottom - top }

    /** Steps the test clock until [label] is composed, so a load on another thread has landed. */
    private fun androidx.compose.ui.test.junit4.ComposeTestRule.waitUntilExists(label: String, isDescription: Boolean = false) {
        waitUntil(timeoutMillis = 5_000) {
            // waitUntil leaves a paused clock alone, and nothing composes without a frame.
            if (!mainClock.autoAdvance) mainClock.advanceTimeByFrame()
            val node = if (isDescription) onNodeWithContentDescription(label) else onNodeWithText(label)
            runCatching { node.fetchSemanticsNode() }.isSuccess
        }
    }

    private companion object {
        /** The titles sit a few dp apart at rest; the slide puts most of 28 dp between them. */
        val SlideMargin = 10.dp
    }
}
