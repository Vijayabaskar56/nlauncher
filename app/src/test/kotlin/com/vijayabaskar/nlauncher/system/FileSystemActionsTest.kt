package com.vijayabaskar.nlauncher.system

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What opening a file and asking for access to all files hand to the system. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FileSystemActionsTest {
    private val context = RuntimeEnvironment.getApplication()
    private val actions = SystemActions(context)

    @Test
    fun aDocumentOpensByItsContentUriWithReadAccessForTheAppThatOpensIt() {
        assertTrue(actions.openFile("content://media/external/file/7", "application/pdf"))

        val opened = shadowOf(context).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals("content://media/external/file/7", opened.dataString)
        assertEquals("application/pdf", opened.type)
        assertTrue(opened.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun allFilesAccessOpensThisAppsOwnPage() {
        assertTrue(actions.openAllFilesAccess())

        val opened = shadowOf(context).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, opened.action)
        assertEquals("package:${context.packageName}", opened.dataString)
    }

    @Test
    fun aPhoneWithoutThatPageOpensTheListOfApps() {
        shadowOf(context).checkActivities(true)
        val settings = ComponentName("com.example.settings", "com.example.settings.AllFiles")
        shadowOf(context.packageManager).addActivityIfNotPresent(settings)
        shadowOf(context.packageManager).addIntentFilterForActivity(
            settings,
            IntentFilter(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply { addCategory(Intent.CATEGORY_DEFAULT) },
        )

        assertTrue(actions.openAllFilesAccess())
        assertEquals(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION, shadowOf(context).nextStartedActivity.action)
    }

    @Test
    fun aPhoneWithNeitherPageSaysSoInsteadOfCrashing() {
        shadowOf(context).checkActivities(true)

        assertFalse(actions.openAllFilesAccess())
    }
}
