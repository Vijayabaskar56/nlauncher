package com.vijayabaskar.nlauncher.sdk

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ServiceInfo
import android.content.pm.Signature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EcosystemTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val packages = shadowOf(context.packageManager)

    @Before
    fun signThisApp() {
        packages.getInternalMutablePackageInfo(context.packageName).sign(OUR_KEY)
    }

    @Test
    fun onlyServicesGuardedByTheEcosystemPermissionAreFound() {
        val trusted = installPluginService("com.example.notes", Ecosystem.permission(context))
        installPluginService("com.example.copycat", permission = null)
        installPluginService("com.example.otherkey", "com.example.otherkey.permission.ECOSYSTEM")

        assertEquals(listOf(trusted), Ecosystem.installedPlugins(context))
    }

    @Test
    fun anAppSignedWithAnotherKeyIsNotFoundEvenWithOurPermissionsName() {
        installPluginService("com.example.impostor", Ecosystem.permission(context), key = "BB")

        assertEquals(emptyList<ComponentName>(), Ecosystem.installedPlugins(context))
    }

    @Test
    fun theNoteTakerIsThePluginThatHandlesNewNotes() {
        val music = installPluginService("com.example.music", Ecosystem.permission(context))
        val notes = installPluginService("com.example.notes", Ecosystem.permission(context))
        assertNull(Ecosystem.noteTaker(context, listOf(music, notes)))

        val entry = ComponentName("com.example.notes", "com.example.notes.Entry")
        packages.addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = entry.packageName
                name = entry.className
                exported = true
                applicationInfo = ApplicationInfo().apply { packageName = entry.packageName }
            },
        )
        packages.addIntentFilterForActivity(
            entry,
            IntentFilter(Ecosystem.ACTION_NEW_NOTE).apply { addCategory(Intent.CATEGORY_DEFAULT) },
        )

        assertEquals("com.example.notes", Ecosystem.noteTaker(context, listOf(music, notes)))
    }

    private fun installPluginService(packageName: String, permission: String?, key: String = OUR_KEY): ComponentName {
        val component = ComponentName(packageName, "$packageName.PluginService")
        val service = ServiceInfo().apply {
            this.packageName = packageName
            name = component.className
            exported = true
            this.permission = permission
            applicationInfo = ApplicationInfo().apply { this.packageName = packageName }
        }
        packages.installPackage(
            PackageInfo().apply {
                this.packageName = packageName
                applicationInfo = service.applicationInfo
                sign(key)
            },
        )
        packages.addOrUpdateService(service)
        packages.addIntentFilterForService(component, IntentFilter(Ecosystem.ACTION_PLUGIN))
        return component
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.sign(key: String) {
        signatures = arrayOf(Signature(key))
    }

    private companion object {
        const val OUR_KEY = "AA"
    }
}
