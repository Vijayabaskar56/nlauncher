package com.vijayabaskar.nlauncher.system

import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchIntentsTest {
    @Test
    fun theAssistGestureOpensSearch() {
        assertEquals(LaunchPurpose.OpenSearch, launchPurpose("android.intent.action.ASSIST"))
    }

    @Test
    fun theSearchTileOpensSearch() {
        assertEquals(LaunchPurpose.OpenSearch, launchPurpose(LaunchActions.OPEN_SEARCH))
    }

    @Test
    fun pinRequestsAskTheUser() {
        assertEquals(LaunchPurpose.ConfirmPin, launchPurpose(LaunchActions.CONFIRM_PIN_SHORTCUT))
        assertEquals(LaunchPurpose.ConfirmPin, launchPurpose(LaunchActions.CONFIRM_PIN_APPWIDGET))
    }

    @Test
    fun aTappedLinkOpensSettings() {
        assertEquals(LaunchPurpose.OpenSettings, launchPurpose("android.intent.action.VIEW"))
    }

    @Test
    fun aPlainStartOrAnUnknownActionGoesHome() {
        assertEquals(LaunchPurpose.Home, launchPurpose("android.intent.action.MAIN"))
        assertEquals(LaunchPurpose.Home, launchPurpose(null))
    }
}
