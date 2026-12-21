package com.vijayabaskar.nlauncher

import android.content.Context
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The launcher's debug build must use the debug-key permission name every sibling debug build uses. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EcosystemPermissionTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun debugBuildUsesTheDebugKeyPermissionName() {
        assertEquals("com.vijayabaskar.nlauncher.debug.permission.ECOSYSTEM", Ecosystem.permission(context))
    }
}
