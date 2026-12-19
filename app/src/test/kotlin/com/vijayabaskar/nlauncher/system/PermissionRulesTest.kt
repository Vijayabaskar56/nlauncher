package com.vijayabaskar.nlauncher.system

import com.vijayabaskar.nlauncher.search.RequiredAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionRulesTest {
    @Test
    fun theFirstTapShowsTheSystemDialog() {
        assertEquals(AccessAskStep.Request, accessAskStep(granted = false, askedBefore = false, showRationale = false))
    }

    @Test
    fun afterOneRefusalTheDialogIsShownAgain() {
        assertEquals(AccessAskStep.Request, accessAskStep(granted = false, askedBefore = true, showRationale = true))
    }

    @Test
    fun afterTheLastRefusalTheTapOpensAppSettings() {
        assertEquals(AccessAskStep.OpenSettings, accessAskStep(granted = false, askedBefore = true, showRationale = false))
    }

    @Test
    fun accessGrantedElsewhereIsOnlyRefreshed() {
        assertEquals(AccessAskStep.Refresh, accessAskStep(granted = true, askedBefore = true, showRationale = false))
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
    fun everyAccessNamesAtLeastOnePermissionOnEverySupportedAndroid() {
        (26..37).forEach { sdk ->
            RequiredAccess.entries.forEach { access -> assertTrue(permissionsFor(access, sdk).isNotEmpty()) }
        }
    }
}
