package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ContactItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ActionRulesTest {
    @Test
    fun placeActions_offerDirectionsAndShareAfterOpen() {
        assertEquals(
            listOf(
                ResultAction.Open,
                ResultAction.Directions,
                ResultAction.Share,
                ResultAction.AddToFavourites,
                ResultAction.EditTags,
                ResultAction.Hide,
            ),
            placeActions(),
        )
        assertEquals(ResultAction.RemoveFromFavourites, placeActions(isFavorite = true)[3])
    }

    @Test
    fun resultActions_offerAnAppEverything() {
        assertEquals(
            listOf(
                ResultAction.Open,
                ResultAction.AddToHome,
                ResultAction.AddToFavourites,
                ResultAction.EditTags,
                ResultAction.Customise,
                ResultAction.Hide,
                ResultAction.AppInfo,
                ResultAction.Uninstall,
            ),
            resultActions(ActionTargetKind.App, isFavorite = false),
        )
    }

    @Test
    fun resultActions_hideAddToHomeForAnAppAlreadyOnHome() {
        val actions = resultActions(ActionTargetKind.App, isOnHome = true)

        assertFalse(ResultAction.AddToHome in actions)
        assertEquals(ResultAction.AddToFavourites, actions[1])
    }

    @Test
    fun resultActions_offerAddToHomeOnlyForAnApp() {
        assertFalse(ResultAction.AddToHome in resultActions(ActionTargetKind.Shortcut, hasOwnerApp = true))
        assertFalse(ResultAction.AddToHome in resultActions(ActionTargetKind.Setting))
        assertFalse(ResultAction.AddToHome in resultActions(ActionTargetKind.Answer))
        assertFalse(ResultAction.AddToHome in resultActions(ActionTargetKind.Web))
    }

    @Test
    fun resultActions_offerToRemoveAFavourite() {
        val actions = resultActions(ActionTargetKind.App, isFavorite = true)

        assertEquals(true, ResultAction.RemoveFromFavourites in actions)
        assertEquals(false, ResultAction.AddToFavourites in actions)
    }

    @Test
    fun resultActions_leaveUninstallOutForABuiltInSystemApp() {
        val actions = resultActions(ActionTargetKind.App, isSystemApp = true, isUpdatedSystemApp = false)

        assertEquals(ResultAction.AppInfo, actions.last())
    }

    @Test
    fun resultActions_offerToUninstallUpdatesOfAnUpdatedSystemApp() {
        val actions = resultActions(ActionTargetKind.App, isSystemApp = true, isUpdatedSystemApp = true)

        assertEquals(ResultAction.UninstallUpdates, actions.last())
    }

    @Test
    fun resultActions_offerAShortcutMarksAndItsAppsInfo() {
        assertEquals(
            listOf(ResultAction.Open, ResultAction.AddToFavourites, ResultAction.EditTags, ResultAction.Hide, ResultAction.AppInfo),
            resultActions(ActionTargetKind.Shortcut, hasOwnerApp = true),
        )
    }

    @Test
    fun resultActions_offerAShortcutWithoutAnAppNoAppInfo() {
        assertEquals(
            listOf(ResultAction.Open, ResultAction.AddToFavourites, ResultAction.EditTags, ResultAction.Hide),
            resultActions(ActionTargetKind.Shortcut, hasOwnerApp = false),
        )
    }

    @Test
    fun resultActions_offerASettingAndAFoundRowTheMarks() {
        val expected = listOf(ResultAction.Open, ResultAction.RemoveFromFavourites, ResultAction.EditTags, ResultAction.Hide)
        assertEquals(expected, resultActions(ActionTargetKind.Setting, isFavorite = true, hasOwnerApp = true))
        assertEquals(expected, resultActions(ActionTargetKind.Found, isFavorite = true))
    }

    @Test
    fun resultActions_offerAQuickActionOnlyOpen() {
        assertEquals(listOf(ResultAction.Open), resultActions(ActionTargetKind.QuickAction, isFavorite = true))
    }

    @Test
    fun resultActions_offerAnAnswerOnlyCopy() {
        assertEquals(listOf(ResultAction.Copy), resultActions(ActionTargetKind.Answer))
    }

    @Test
    fun resultActions_offerAWebRowOnlyOpen() {
        assertEquals(listOf(ResultAction.Open), resultActions(ActionTargetKind.Web))
    }

    @Test
    fun uninstallAction_coversEveryFlagCombination() {
        assertEquals(ResultAction.Uninstall, uninstallAction(isSystemApp = false, isUpdatedSystemApp = false))
        // The updated flag is only ever set on system apps; on its own it changes nothing.
        assertEquals(ResultAction.Uninstall, uninstallAction(isSystemApp = false, isUpdatedSystemApp = true))
        assertEquals(ResultAction.UninstallUpdates, uninstallAction(isSystemApp = true, isUpdatedSystemApp = true))
        assertNull(uninstallAction(isSystemApp = true, isUpdatedSystemApp = false))
    }

    @Test
    fun addTypedTags_keepsUnfinishedTextInTheField() {
        assertEquals(TagInput(tags = listOf("work"), remainder = "ma"), addTypedTags(listOf("work"), "ma", commitAll = false))
    }

    @Test
    fun addTypedTags_addsATagWhenACommaIsTyped() {
        assertEquals(TagInput(tags = listOf("work", "mail"), remainder = ""), addTypedTags(listOf("work"), "mail,", commitAll = false))
    }

    @Test
    fun addTypedTags_splitsAPastedList() {
        assertEquals(
            TagInput(tags = listOf("a", "b", "c"), remainder = " d"),
            addTypedTags(emptyList(), "a, b,,c, d", commitAll = false),
        )
    }

    @Test
    fun addTypedTags_commitsTheRemainderOnDone() {
        assertEquals(TagInput(tags = listOf("work", "mail"), remainder = ""), addTypedTags(listOf("work"), "  mail ", commitAll = true))
    }

    @Test
    fun addTypedTags_ignoresABlankFieldOnDone() {
        assertEquals(TagInput(tags = listOf("work"), remainder = ""), addTypedTags(listOf("work"), "   ", commitAll = true))
    }

    @Test
    fun addTypedTags_skipsATagThatDiffersOnlyInCase() {
        assertEquals(TagInput(tags = listOf("Work"), remainder = ""), addTypedTags(listOf("Work"), "work,", commitAll = false))
    }

    @Test
    fun cleanTags_trimsDropsBlanksAndRepeats() {
        assertEquals(listOf("Mail", "chat"), cleanTags(listOf(" Mail ", "", "  ", "mail", "chat", "CHAT")))
    }

    @Test
    fun cleanTags_capsOverlongTags() {
        val long = "a".repeat(60)
        assertEquals(listOf("a".repeat(MAX_TAG_LENGTH)), cleanTags(listOf(long)))
        assertEquals(listOf("work"), addTypedTags(emptyList(), " work,", commitAll = false).tags)
    }

    private fun person(phones: List<String> = emptyList(), emails: List<String> = emptyList()) =
        ContactItem(lookupKey = "k", lookupUri = "content://contacts/k", name = "Anna", phones = phones, emails = emails)

    @Test
    fun contactActions_offerCallMessageAndEmailWhereTheContactHasThem_thenMarks() {
        val marks = listOf(ResultAction.AddToFavourites, ResultAction.EditTags, ResultAction.Hide)
        assertEquals(
            listOf(ResultAction.Open, ResultAction.Call, ResultAction.Message, ResultAction.Email) + marks,
            contactActions(person(phones = listOf("555 0100"), emails = listOf("anna@example.com"))),
        )
        assertEquals(listOf(ResultAction.Open, ResultAction.Email) + marks, contactActions(person(emails = listOf("anna@example.com"))))
        assertEquals(listOf(ResultAction.Open, ResultAction.Call, ResultAction.Message) + marks, contactActions(person(phones = listOf("555 0100"))))
        assertEquals(listOf(ResultAction.Open) + marks, contactActions(person()))
        assertEquals(ResultAction.RemoveFromFavourites, contactActions(person(), isFavorite = true)[1])
    }

    @Test
    fun contactQuickAction_usesTheFirstNumberAndAddress() {
        val anna = person(phones = listOf("555 0111", "555 0100"), emails = listOf("anna@example.com", "a@work.example"))

        assertEquals(QuickAction.Call("555 0111"), contactQuickAction(anna, ResultAction.Call))
        assertEquals(QuickAction.Message("555 0111"), contactQuickAction(anna, ResultAction.Message))
        assertEquals(QuickAction.Email("anna@example.com"), contactQuickAction(anna, ResultAction.Email))
        assertNull(contactQuickAction(anna, ResultAction.Open))
        assertNull(contactQuickAction(person(), ResultAction.Call))
    }

    @Test
    fun contactRowButtons_callAndTextANumberElseEmail() {
        val both = person(phones = listOf("555 0100"), emails = listOf("anna@example.com"))

        assertEquals(listOf(ResultAction.Call, ResultAction.Message), contactRowButtons(both))
        assertEquals(listOf(ResultAction.Email), contactRowButtons(person(emails = listOf("anna@example.com"))))
        assertEquals(emptyList<ResultAction>(), contactRowButtons(person()))
    }
}
