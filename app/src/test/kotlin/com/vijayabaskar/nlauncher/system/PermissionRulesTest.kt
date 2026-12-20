package com.vijayabaskar.nlauncher.system

import com.vijayabaskar.nlauncher.search.RequiredAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionRulesTest {
    @Test
    fun theFirstTapShowsTheSystemDialog() {
        assertEquals(AccessAskStep.Request, accessAskStep(granted = false, rationaleSeenBefore = false, showRationale = false))
    }

    @Test
    fun afterOneRefusalTheDialogIsShownAgain() {
        assertEquals(AccessAskStep.Request, accessAskStep(granted = false, rationaleSeenBefore = true, showRationale = true))
    }

    @Test
    fun afterTheLastRefusalTheTapOpensAppSettings() {
        assertEquals(AccessAskStep.OpenSettings, accessAskStep(granted = false, rationaleSeenBefore = true, showRationale = false))
    }

    @Test
    fun aDialogDismissedWithoutAnAnswerIsShownAgain() {
        // Dismissing never turns the rationale on, so nothing says the dialog is gone.
        assertEquals(AccessAskStep.Request, accessAskStep(granted = false, rationaleSeenBefore = false, showRationale = false))
    }

    @Test
    fun accessGrantedElsewhereIsOnlyRefreshed() {
        assertEquals(AccessAskStep.Refresh, accessAskStep(granted = true, rationaleSeenBefore = true, showRationale = false))
    }

    @Test
    fun filesNeedOnePermissionPerMediaTypeFromAndroid13() {
        assertEquals(listOf("android.permission.READ_EXTERNAL_STORAGE"), permissionsFor(RequiredAccess.Media, sdkInt = 32))
        assertEquals(
            listOf("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO"),
            permissionsFor(RequiredAccess.Media, sdkInt = 33),
        )
    }

    @Test
    fun picksFromAndroid14sPartialPhotoAccessCountAsFilesAccess() {
        // "Select photos" grants only this one; search then reads the picked photos and videos.
        assertEquals(
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO",
                "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
            ),
            permissionsFor(RequiredAccess.Media, sdkInt = 34),
        )
    }

    @Test
    fun everyAccessNamesAtLeastOnePermissionOnEverySupportedAndroid() {
        (26..37).forEach { sdk ->
            RequiredAccess.entries.forEach { access -> assertTrue(permissionsFor(access, sdk).isNotEmpty()) }
        }
    }

    @Test
    fun oneTapAsksForEveryAccessTheDialogCanStillShow() {
        val plan = accessAskPlan(
            linkedMapOf(
                RequiredAccess.Contacts to AccessAskStep.Request,
                RequiredAccess.Calendar to AccessAskStep.Refresh,
                RequiredAccess.Media to AccessAskStep.Request,
            ),
        )
        assertEquals(AccessAskPlan(request = listOf(RequiredAccess.Contacts, RequiredAccess.Media), openSettings = false), plan)
    }

    @Test
    fun anAccessRefusedForGoodDoesNotStopTheOthersBeingAsked() {
        val plan = accessAskPlan(linkedMapOf(RequiredAccess.Contacts to AccessAskStep.OpenSettings, RequiredAccess.Calendar to AccessAskStep.Request))
        assertEquals(AccessAskPlan(request = listOf(RequiredAccess.Calendar), openSettings = false), plan)
    }

    @Test
    fun onlyWhenNoDialogCanShowDoesTheTapOpenSettings() {
        val plan = accessAskPlan(linkedMapOf(RequiredAccess.Contacts to AccessAskStep.OpenSettings, RequiredAccess.Calendar to AccessAskStep.Refresh))
        assertEquals(AccessAskPlan(request = emptyList(), openSettings = true), plan)
    }
}
