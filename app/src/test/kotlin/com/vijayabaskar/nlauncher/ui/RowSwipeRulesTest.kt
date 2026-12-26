package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.UserHandle
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingCategory
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Which row answers to which swipe, and how far it goes. Robolectric only for an app's component and user. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RowSwipeRulesTest {
    private val mobile = ContactNumber("+44 20 7946 0958", "Mobile")
    private val work = ContactNumber("+44 20 7946 0142", "Work")

    private fun person(phones: List<String> = emptyList(), emails: List<String> = emptyList()) =
        ContactResult(ContactItem(lookupKey = "k", lookupUri = "content://contacts/k", name = "Anna", phones = phones, emails = emails))

    private fun app(profile: ProfileKind = ProfileKind.Personal) = AppResult(
        InstalledApp(
            component = ComponentName("com.example.maps", ".Main"),
            user = UserHandle.getUserHandleForUid(0),
            userSerial = 0L,
            label = "Maps",
            profile = profile,
        ),
    )

    private fun event(place: String?) = EventResult(EventItem(eventId = 1, title = "Dinner", beginMs = 0, endMs = 1, place = place))

    @Test
    fun aContactIsCalledOrTextedAndOnlyEmailedWithoutANumber() {
        assertEquals(RowSwipes(ResultAction.Call, ResultAction.Message), rowSwipes(person(listOf(mobile.number), listOf("anna@example.com"))))
        assertEquals(RowSwipes(ResultAction.Email, null), rowSwipes(person(emails = listOf("anna@example.com"))))
        assertNull(rowSwipes(person()))
    }

    @Test
    fun anAppIsStarredOrUnstarredAndLookedUp_inEveryProfile() {
        for (kind in listOf(ProfileKind.Personal, ProfileKind.Work)) {
            assertEquals(RowSwipes(ResultAction.AddToFavourites, ResultAction.AppInfo), rowSwipes(app(kind)))
            assertEquals(RowSwipes(ResultAction.RemoveFromFavourites, ResultAction.AppInfo), rowSwipes(app(kind), isFavorite = true))
        }
    }

    @Test
    fun aShortcutIsStarredOrUnstarredAndItsAppLookedUp() {
        val owner = app().app
        val shortcut = ShortcutResult(AppShortcut(owner.component.packageName, "home", owner.user, 0L, "Home", owner.component), owner)
        assertEquals(RowSwipes(ResultAction.AddToFavourites, ResultAction.AppInfo), rowSwipes(shortcut))
        assertEquals(RowSwipes(ResultAction.RemoveFromFavourites, ResultAction.AppInfo), rowSwipes(shortcut, isFavorite = true))
        assertEquals("no app in the list to look up", RowSwipes(ResultAction.AddToFavourites, null), rowSwipes(shortcut.copy(app = null)))
    }

    @Test
    fun aSettingIsStarredOrUnstarred() {
        val setting = SettingResult(
            SettingDestination("setting:wifi", "Wi-Fi", emptyList(), SettingTarget.Launcher(LauncherSettingsSection.Search), SettingCategory.Network),
        )
        assertEquals(RowSwipes(ResultAction.AddToFavourites, null), rowSwipes(setting))
        assertEquals(RowSwipes(ResultAction.RemoveFromFavourites, null), rowSwipes(setting, isFavorite = true))
    }

    @Test
    fun aFileShowsItsFolderAndAnEventItsPlace_andBothAreShared() {
        val file = FileResult(FileItem(contentUri = "content://media/external/file/1", name = "Lease.pdf"))
        assertEquals(RowSwipes(ResultAction.ShowInFolder, ResultAction.Share), rowSwipes(file))
        assertEquals(RowSwipes(ResultAction.Directions, ResultAction.Share), rowSwipes(event("12 High Street")))
        assertEquals(RowSwipes(null, ResultAction.Share), rowSwipes(event(null)))
        assertEquals(RowSwipes(null, ResultAction.Share), rowSwipes(event(" ")))
    }

    @Test
    fun aLinkIsCopiedOrShared() {
        val links = listOf(
            ArticleResult(ArticleItem(title = "Mercury", url = "https://en.example.org/Mercury", source = "Wikipedia")),
            WebsiteResult(WebsiteItem(url = "https://example.org", title = "Example")),
            CommandResult(OpenLink(url = "https://example.org", display = "example.org")),
        )
        for (link in links) {
            assertEquals(RowSwipes(ResultAction.CopyLink, ResultAction.Share), rowSwipes(link))
            assertTrue(link.linkUrl.orEmpty().startsWith("https://"))
        }
    }

    @Test
    fun answersNotesQuickActionsAndTheAccessRowDoNotSwipe() {
        assertNull("starring a note would store its title", rowSwipes(NoteResult("com.example.notes", "1", "Market list", null)))
        assertNull(rowSwipes(CommandResult(Calculation("6 × 7", "42"))))
        assertNull(rowSwipes(QuickActionResult(QuickAction.Call(mobile.number), mobile.number)))
        assertNull(rowSwipes(AccessResult(listOf(RequiredAccess.Contacts))))
    }

    @Test
    fun onlySeveralNumbersWithoutADefaultAskWhich() {
        val both = ContactItem("k", "content://contacts/k", "Anna", phones = listOf(mobile.number, work.number), numbers = listOf(mobile, work))
        assertTrue(both.asksWhichNumber)
        assertFalse(both.copy(hasDefaultNumber = true).asksWhichNumber)
        assertFalse(both.copy(phones = listOf(mobile.number), numbers = listOf(mobile)).asksWhichNumber)
        // A source that gives no types still has its numbers.
        assertEquals(listOf(ContactNumber(mobile.number), ContactNumber(work.number)), both.copy(numbers = emptyList()).allNumbers)
    }

    @Test
    fun aNumbersTailIsItsLastFourDigits() {
        assertEquals("…0958", numberTail("+44 20 7946 0958"))
        assertEquals("…0958", numberTail("(020) 7946-09 58"))
        assertEquals("a short code is shown whole", "1234", numberTail("1234"))
    }

    @Test
    fun aDragIsASwipeOnlyWhenClearlySideways() {
        assertEquals(RowDrag.Undecided, rowDrag(dx = 7f, dy = 0f, slop = 8f))
        assertEquals(RowDrag.Swipe, rowDrag(dx = 8f, dy = 0f, slop = 8f))
        assertEquals(RowDrag.Swipe, rowDrag(dx = -20f, dy = 15f, slop = 8f))
        assertEquals("a tie scrolls", RowDrag.Scroll, rowDrag(dx = 10f, dy = 10f, slop = 8f))
        assertEquals("the list has it from its own slop on", RowDrag.Scroll, rowDrag(dx = 10f, dy = 9f, slop = 8f))
        assertEquals(RowDrag.Scroll, rowDrag(dx = 2f, dy = -9f, slop = 8f))
        assertEquals(RowDrag.Undecided, rowDrag(dx = 8f, dy = 7f, slop = 8f))
    }

    @Test
    fun theRowFollowsTheFingerThenResists() {
        assertEquals(88f, rowSwipeTravel(88f, hasAction = true), 0f)
        assertEquals(-132f, rowSwipeTravel(-132f, hasAction = true), 0f)
        assertEquals(142f, rowSwipeTravel(172f, hasAction = true), 0f)
        assertEquals(-142f, rowSwipeTravel(-172f, hasAction = true), 0f)
    }

    @Test
    fun aSideWithNoActionGivesAtMostALittleAndNeverArms() {
        assertEquals(15f, rowSwipeTravel(100f, hasAction = false), 0.01f)
        assertEquals(-24f, rowSwipeTravel(-400f, hasAction = false), 0f)
        assertFalse(isRowSwipeArmed(200f, hasAction = false))
    }

    @Test
    fun aRowArmsAtTheLineBothWays() {
        assertFalse(isRowSwipeArmed(87.9f, hasAction = true))
        assertTrue(isRowSwipeArmed(88f, hasAction = true))
        assertTrue(isRowSwipeArmed(-88f, hasAction = true))
    }

    @Test
    fun aCaughtRowStaysWhereItWas() {
        for (travel in listOf(-150f, -40f, 0f, 60f, 132f, 145f)) {
            assertEquals(travel, rowSwipeTravel(rowSwipeDragAt(travel, hasAction = true), hasAction = true), 0.01f)
        }
        assertEquals(12f, rowSwipeTravel(rowSwipeDragAt(12f, hasAction = false), hasAction = false), 0.01f)
    }
}
