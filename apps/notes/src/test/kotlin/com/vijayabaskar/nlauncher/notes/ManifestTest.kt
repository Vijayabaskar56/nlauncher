package com.vijayabaskar.nlauncher.notes

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** What other apps can reach in Notes, read from the merged manifest. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManifestTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val packages: PackageManager = context.packageManager

    @Test
    fun theServiceIsExportedOnlyToHoldersOfTheEcosystemPermission() {
        val service = packages.getServiceInfo(ComponentName(context, NotesPluginService::class.java), 0)

        assertTrue(service.exported)
        assertEquals("com.vijayabaskar.nlauncher.debug.permission.ECOSYSTEM", service.permission)
        assertEquals(Ecosystem.permission(context), service.permission)
        assertEquals(service.name, packages.resolveService(Intent(Ecosystem.ACTION_PLUGIN).setPackage(context.packageName), 0)?.serviceInfo?.name)
    }

    @Test
    fun openingAnItemAndNewNoteGoThroughTheGuardedEntry() {
        val intents = listOf(Ecosystem.openItemIntent(context.packageName, "1"), Ecosystem.newNoteIntent(context.packageName, "Milk"))

        intents.forEach { intent ->
            val entry = packages.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)!!.activityInfo
            assertEquals(NotesActivity.ECOSYSTEM_ENTRY, entry.name)
            assertEquals(Ecosystem.permission(context), entry.permission)
        }
    }

    @Test
    fun nothingElseIsReachableAndNothingCanLeaveThePhone() {
        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_PROVIDERS or PackageManager.GET_RECEIVERS
        val info: PackageInfo = packages.getPackageInfo(context.packageName, flags)

        assertFalse(Manifest.permission.INTERNET in info.requestedPermissions.orEmpty())
        assertEquals("no copy in the cloud backup", 0, info.applicationInfo!!.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        // Whoever's code it comes from, but for the empty screen the Compose tests bring.
        val open = (info.activities.orEmpty().toList() + info.services.orEmpty() + info.receivers.orEmpty())
            .filter { component -> component.exported && component.name != "androidx.activity.ComponentActivity" }
            .associate { component -> component.name to if (component is ServiceInfo) component.permission else (component as ActivityInfo).permission }
        val ecosystem = Ecosystem.permission(context)
        assertEquals(
            mapOf(
                NotesActivity::class.java.name to null,
                NotesActivity.ECOSYSTEM_ENTRY to ecosystem,
                NotesPluginService::class.java.name to ecosystem,
                // Only adb and the system hold this one. It installs the app's own startup profile.
                "androidx.profileinstaller.ProfileInstallReceiver" to Manifest.permission.DUMP,
            ),
            open,
        )
        assertTrue(info.providers.orEmpty().none { provider -> provider.exported })
    }
}
