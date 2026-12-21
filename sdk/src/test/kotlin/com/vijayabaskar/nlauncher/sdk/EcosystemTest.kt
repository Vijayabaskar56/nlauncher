package com.vijayabaskar.nlauncher.sdk

import android.content.ComponentName
import android.content.Context
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ServiceInfo
import org.junit.Assert.assertEquals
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

    @Test
    fun onlyServicesGuardedByTheEcosystemPermissionAreFound() {
        val trusted = installPluginService("com.example.notes", Ecosystem.permission(context))
        installPluginService("com.example.copycat", permission = null)
        installPluginService("com.example.otherkey", "com.example.otherkey.permission.ECOSYSTEM")

        assertEquals(listOf(trusted), Ecosystem.installedPlugins(context))
    }

    private fun installPluginService(packageName: String, permission: String?): ComponentName {
        val component = ComponentName(packageName, "$packageName.PluginService")
        val service = ServiceInfo().apply {
            this.packageName = packageName
            name = component.className
            exported = true
            this.permission = permission
            applicationInfo = ApplicationInfo().apply { this.packageName = packageName }
        }
        val shadowPackageManager = shadowOf(context.packageManager)
        shadowPackageManager.installPackage(
            PackageInfo().apply {
                this.packageName = packageName
                applicationInfo = service.applicationInfo
            },
        )
        shadowPackageManager.addOrUpdateService(service)
        shadowPackageManager.addIntentFilterForService(component, IntentFilter(Ecosystem.ACTION_PLUGIN))
        return component
    }
}
