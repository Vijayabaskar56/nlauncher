package com.vijayabaskar.nlauncher.notes

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What other apps can reach in Notes, read from the manifest it brings into the launcher. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManifestTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val packages: PackageManager = context.packageManager

    @Test
    fun openingAnItemAndNewNoteGoThroughTheEntryOnlyTheLauncherCanStart() {
        val intents = listOf(Ecosystem.openItemIntent(context.packageName, "1"), Ecosystem.newNoteIntent(context.packageName, "Milk"))

        intents.forEach { intent ->
            val entry = packages.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)!!.activityInfo
            assertEquals(NotesActivity.ECOSYSTEM_ENTRY, entry.name)
            assertFalse(entry.exported)
        }
    }

    @Test
    fun nothingElseIsReachable() {
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_PROVIDERS or PackageManager.GET_RECEIVERS
        val info: PackageInfo = packages.getPackageInfo(context.packageName, flags)

        // Whoever's code it comes from, but for the screens the test libraries bring to a library's test manifest.
        val open = (info.activities.orEmpty().toList() + info.services.orEmpty() + info.receivers.orEmpty())
            .filter { component -> component.exported && component.name != "androidx.activity.ComponentActivity" && !component.name.startsWith("androidx.test.") }
            .map { component -> component.name }
        // The profile installer's receiver comes with the app that holds Notes, not with this module.
        assertEquals(listOf(NotesActivity::class.java.name), open - "androidx.profileinstaller.ProfileInstallReceiver")
        assertTrue(info.providers.orEmpty().none { provider -> provider.exported })
    }

    @Test
    fun theNotesScreenHasATaskOfItsOwn() {
        val screen = packages.getPackageInfo(context.packageName, PackageManager.GET_ACTIVITIES).activities.orEmpty()
            .first { activity: ActivityInfo -> activity.name == NotesActivity::class.java.name }

        // Home's own task is the app's: a screen in it would be closed by every press of Home.
        assertNotEquals(context.applicationInfo.taskAffinity, screen.taskAffinity)
    }

    @Test
    fun theNotesAreKeptOutsideWhatAndroidBacksUp() {
        val file = NoteStore.getInstance(context).file()

        assertTrue(file.path, file.startsWith(File(context.noBackupFilesDir, "notes")))
    }
}
