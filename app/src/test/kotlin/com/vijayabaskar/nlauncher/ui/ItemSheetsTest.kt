package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.components.V2MessageWindowMs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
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
    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

    /** Everything the sheet told its host, in order. */
    private val events = mutableListOf<String>()

    @Composable
    private fun Themed(content: @Composable () -> Unit) =
        NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher, content = content)

    @Composable
    private fun Panel(
        isFavorite: Boolean = false,
        isHidden: Boolean = false,
        tags: List<String> = emptyList(),
        app: InstalledApp = calculator,
        result: LauncherResult = AppResult(app),
        onAnswer: () -> Unit = {},
    ) = ResultActionPanel(
        onAnswer = onAnswer,
        result = result,
        isFavorite = isFavorite,
        isHidden = isHidden,
        isOnHome = false,
        tags = tags,
        icons = icons,
        iconStyleKey = 0,
        onOpen = { opened -> events += (opened as? QuickActionResult)?.action?.toString() ?: "open" },
        onSetFavorite = { _, _ -> events += "favourite" },
        onAddToHome = { events += "add to home" },
        onSaveTags = { _, saved -> events += "tags $saved" },
        onCustomize = { events += "customise" },
        onSetHidden = { _, hidden -> events += if (hidden) "hide" else "unhide" },
        onAppInfo = { events += "app info" },
        onUninstall = { events += "uninstall" },
        onDismiss = { events += "dismiss" },
    )

    private fun tap(text: String) = rule.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)

    private fun pressBack() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    /** Taps outside the sheet. */
    private fun tapOutside() = rule.onNode(
        SemanticsMatcher("the scrim") { node -> node.config.getOrNull(SemanticsActions.OnClick)?.label == "Dismiss" },
    ).performSemanticsAction(SemanticsActions.OnClick)

    // The action list.

    @Test
    fun everyActionIsThereFromTheFirstFrame() {
        // One that joined later would push the others up from under the finger.
        rule.mainClock.autoAdvance = false
        rule.setContent { Themed { Panel() } }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("App info").assertExists()
        rule.onNodeWithText("Uninstall").assertExists()
    }

    @Test
    fun theLongPressMenuExplainsWhatTheThingIs() {
        rule.setContent { Themed { Panel() } }
        tap("What is this?")
        rule.waitForIdle()
        rule.onNodeWithText("Calculator is an app on this phone", substring = true).assertExists()
    }

    @Test
    fun anAppThatCameWithThePhoneOffersOnlyWhatAndroidAllows() {
        var app by mutableStateOf(calculator.copy(isSystemApp = true))
        rule.setContent { Themed { key(app) { Panel(app = app) } } }
        rule.onNodeWithText("App info").assertExists()
        rule.onNodeWithText("Uninstall").assertDoesNotExist()

        app = app.copy(isUpdatedSystemApp = true)
        rule.onNodeWithText("Uninstall updates").assertExists()
    }

    @Test
    fun theFavouriteEntryDoesNotFlipWhileTheSheetIsOpen() {
        var isFavorite by mutableStateOf(false)
        rule.setContent { Themed { Panel(isFavorite = isFavorite) } }
        isFavorite = true
        rule.waitForIdle()
        rule.onNodeWithText("Add to favourites").assertExists()
    }

    @Test
    fun aHiddenRowOffersToUnhideIt() {
        rule.setContent { Themed { Panel(isHidden = true) } }
        rule.onNodeWithText("Hide").assertDoesNotExist()
        tap("Unhide")
        rule.waitForIdle()
        assertEquals(listOf("dismiss", "unhide"), events)
    }

    @Test
    fun aContactWithSeveralNumbersListsACallAndAMessageForEach() {
        val numbers = listOf(ContactNumber("+44 20 7946 0958", "Mobile"), ContactNumber("+44 20 7946 0142", "Work"))
        val sam = ContactItem(lookupKey = "sam", lookupUri = "content://contacts/sam", name = "Sam", phones = numbers.map(ContactNumber::number), numbers = numbers)
        rule.setContent { Themed { Panel(result = ContactResult(sam)) } }
        for (entry in listOf("Call mobile", "Call work", "Message mobile", "Message work")) rule.onNodeWithText(entry).assertExists()
        tap("Message work")
        rule.waitForIdle()
        assertEquals(listOf("dismiss", QuickAction.Message("+44 20 7946 0142").toString()), events)
    }

    /** Opens the menu on [result], picks [entry] and says what ran. */
    private fun pickOwnAction(result: LauncherResult, entry: String): List<String> {
        rule.setContent {
            CompositionLocalProvider(LocalResultRowActions provides ResultRowActions { on, action, _ -> events += "${action.name} ${on.title}" }) {
                Themed { Panel(result = result) }
            }
        }
        tap(entry)
        rule.waitForIdle()
        return events
    }

    @Test
    fun aFilesMenuShowsItInItsFolderAndSharesIt() {
        val plan = FileResult(FileItem(contentUri = "content://media/external/file/1", name = "plan.pdf"))
        assertEquals(listOf("dismiss", "ShowInFolder plan.pdf"), pickOwnAction(plan, "Show in folder"))
        rule.onNodeWithText("Share").assertExists()
    }

    @Test
    fun anEventsMenuHasDirectionsAndShare() {
        val dinner = EventResult(EventItem(eventId = 1, title = "Dinner", beginMs = 0, endMs = 1, place = "12 High Street"))
        assertEquals(listOf("dismiss", "Directions Dinner"), pickOwnAction(dinner, "Directions"))
        rule.onNodeWithText("Share").assertExists()
    }

    @Test
    fun aLinksMenuCopiesAndSharesIt() {
        val site = WebsiteResult(WebsiteItem(url = "https://example.com", title = "Example"))
        assertEquals(listOf("dismiss", "CopyLink Example"), pickOwnAction(site, "Copy link"))
        rule.onNodeWithText("Share").assertExists()
    }

    @Test
    fun aSecondActionOnceTheSheetIsAnsweredDoesNothing() {
        rule.setContent { Themed { Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tap("App info")
        tap("Hide")
        tap("Add to favourites")
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf("dismiss", "app info"), events)
    }

    @Test
    fun aPickClosesTheSheetAndRunsOnTheTap_andOnlyOnce() {
        rule.setContent { Themed { Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tap("Open")
        assertEquals("before another frame", listOf("dismiss", "open"), events)
        tap("Open")
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf("dismiss", "open"), events)
    }

    @Test
    fun aPickWhileTheSheetIsBeingDismissedDoesNothing() {
        rule.setContent { Themed { Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        pressBack()
        rule.mainClock.advanceTimeBy(32)
        tap("Customise")
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf("dismiss"), events)
    }

    // The tag editor.

    @Test
    fun aRowBehindAnAnsweredSheetIsNotOpenedByTheSameDoubleTap() {
        var now = 1_000L
        val answer = SheetAnswer { now }
        assertEquals("nothing chosen yet", false, answer.isDoubleTap())
        rule.setContent { Themed { Panel(onAnswer = answer::given) } }
        tap("Hide")
        now += 150
        assertTrue(answer.isDoubleTap())
        now += 300
        assertEquals("a later tap opens", false, answer.isDoubleTap())
    }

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
        assertEquals(listOf("dismiss", "tags [maths, sums, half]"), events)
    }

    @Test
    fun backWhileTheTagEditorsSheetLeavesGoesToThePageBehind() {
        rule.setContent {
            Themed {
                BackHandler { events += "back" }
                Panel(tags = listOf("maths"))
            }
        }
        tap("Edit tags")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        tapOutside()
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        pressBack()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(listOf("back"), events)
        rule.onNodeWithText("Save").assertExists()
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
    fun theEditorAndTheListTakeEachOthersPlaceAtOnce() {
        rule.setContent { Themed { Panel() } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        val editorTitle = "Tags for Calculator"

        tap("Edit tags")
        rule.waitUntilExists(editorTitle)
        rule.onNodeWithText("Edit tags").assertDoesNotExist()
        rule.mainClock.advanceTimeByFrame()
        val top = topOf(editorTitle)
        rule.mainClock.advanceTimeBy(500)
        assertEquals("in place from the start", top.value, topOf(editorTitle).value, 0.5f)

        pressBack()
        rule.waitUntilExists("Edit tags")
        rule.onNodeWithText(editorTitle).assertDoesNotExist()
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
        assertTrue(
            "no jump back, was $turned after $midway",
            kotlin.math.abs((turned - midway).value) < slid.value / 2,
        )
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

    /** The wait for drawn icons is for a pack coming in. Typing must not meet it, however slow the icons are. */
    @Test
    fun theFilterNarrowsTheIconsWithoutWaitingForThemToLoad() {
        rule.setContent {
            Themed {
                AppCustomizeSheet(
                    app = calculator,
                    override = null,
                    iconPacks = listOf(IconPack("pack.a", "Pack A")),
                    preferredPack = null,
                    loadAppIcon = { _, _ -> null },
                    cachedAppIcon = { _, _ -> null },
                    packIcons = { pack -> List(60) { index -> IconRef(pack, "icon_$index") } },
                    loadPackIcon = { _, _ -> awaitCancellation() },
                    cachedPackIcon = { _, _ -> null },
                    onSave = {},
                    onDismiss = {},
                )
            }
        }
        rule.waitUntilExists("icon 1", isDescription = true)

        rule.mainClock.autoAdvance = false
        rule.onNode(hasImeAction(ImeAction.Search)).performTextInput("icon_59")
        val typedAt = rule.mainClock.currentTime
        rule.waitUntilExists("icon 59", isDescription = true)
        rule.onNodeWithContentDescription("icon 1").assertDoesNotExist()
        val waitedMs = rule.mainClock.currentTime - typedAt
        assertTrue("shown as soon as it is filtered, was $waitedMs ms", waitedMs < 200)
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

    private fun showCustomise(override: AppOverride?, hasShortcuts: Boolean, onSave: (AppOverride?) -> Unit = {}) = rule.setContent {
        Themed {
            AppCustomizeSheet(
                app = calculator,
                override = override,
                iconPacks = emptyList(),
                preferredPack = null,
                loadAppIcon = { _, _ -> null },
                cachedAppIcon = { _, _ -> null },
                packIcons = { emptyList() },
                loadPackIcon = { _, _ -> null },
                cachedPackIcon = { _, _ -> null },
                onSave = onSave,
                onDismiss = {},
                hasShortcuts = hasShortcuts,
            )
        }
    }

    @Test
    fun customiseTurnsAnAppsShortcutsOffOnSave() {
        val saved = mutableListOf<AppOverride?>()
        showCustomise(override = null, hasShortcuts = true) { override -> saved += override }
        tap("Shortcuts in Search")
        rule.waitForIdle()
        assertEquals("nothing until Save", emptyList<AppOverride?>(), saved)
        tap("Save")
        rule.waitForIdle()
        assertEquals(listOf<AppOverride?>(AppOverride(shortcutsInSearch = false)), saved)
    }

    @Test
    fun anAppWithoutShortcutsHasNoSwitchForThem() {
        showCustomise(override = null, hasShortcuts = false)
        rule.onNodeWithText("Shortcuts in Search").assertDoesNotExist()
    }

    @Test
    fun shortcutsTurnedOffCanBeTurnedOnWhileTheyCannotBeRead() {
        showCustomise(override = AppOverride(shortcutsInSearch = false), hasShortcuts = false)
        rule.onNodeWithText("Shortcuts in Search").assertExists()
    }

    // Rename.

    private val sam = ContactResult(ContactItem(lookupKey = "sam", lookupUri = "content://contacts/sam", name = "Sam"))

    private fun showRename(savedName: String?) = rule.setContent {
        Themed {
            ResultRenameSheet(
                result = sam,
                savedName = savedName,
                icons = icons,
                iconStyleKey = 0,
                onSave = { name -> events += "name $name" },
                onDismiss = { events += "dismiss" },
            )
        }
    }

    private fun type(text: String) = rule.onNode(hasImeAction(ImeAction.Done)).performTextReplacement(text)

    @Test
    fun aContactsMenuRenamesIt() {
        assertEquals(listOf("dismiss", "customise"), pickOwnAction(sam, "Rename"))
    }

    @Test
    fun anEventsMenuHasNoRename() {
        rule.setContent { Themed { Panel(result = EventResult(EventItem(eventId = 1, title = "Dinner", beginMs = 0, endMs = 1))) } }
        rule.onNodeWithText("Rename").assertDoesNotExist()
    }

    @Test
    fun renameSavesTheTypedName() {
        showRename(savedName = null)
        type(" Brother ")
        tap("Save")
        rule.waitForIdle()
        assertEquals(listOf("dismiss", "name Brother"), events)
    }

    @Test
    fun anEmptiedFieldBringsTheOwnNameBack() {
        showRename(savedName = "Brother")
        type("")
        tap("Save")
        rule.waitForIdle()
        assertEquals(listOf("dismiss", "name null"), events)
    }

    @Test
    fun resetBringsTheOwnNameBack() {
        showRename(savedName = "Brother")
        tap("Reset")
        rule.waitForIdle()
        assertEquals(listOf("dismiss", "name null"), events)
    }

    @Test
    fun aNumberAsAContactsNameIsRefusedInWordsUntilTheNextKey() {
        showRename(savedName = null)
        type("+44 20 7946 0999")
        tap("Save")
        rule.waitForIdle()
        assertEquals(emptyList<String>(), events)
        rule.onNodeWithText("Use a name, not a number or address").assertExists()
        type("Sam 2")
        tap("Save")
        rule.waitForIdle()
        assertEquals(listOf("dismiss", "name Sam 2"), events)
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
}
