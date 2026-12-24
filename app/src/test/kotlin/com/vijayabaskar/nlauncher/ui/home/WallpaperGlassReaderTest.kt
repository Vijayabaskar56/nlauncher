package com.vijayabaskar.nlauncher.ui.home

import android.Manifest
import android.app.Application
import android.app.WallpaperInfo
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.os.Environment
import android.os.Parcel
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowEnvironment
import org.robolectric.shadows.ShadowWallpaperManager

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WallpaperGlassReaderTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun setWallpaper(argb: Int, width: Int = 1080, height: Int = 2400) {
        shadowOf(context).grantPermissions(Manifest.permission.SET_WALLPAPER)
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(argb) }
        WallpaperManager.getInstance(context).setBitmap(picture, null, true, WallpaperManager.FLAG_SYSTEM)
    }

    @Test
    @Config(shadows = [AllFilesAccess::class])
    fun aStillWallpaperGivesASmallCopyInItsOwnColours() {
        setWallpaper(0xFF204060.toInt())

        val glass = requireNotNull(readGlass(context, current = null)).glass

        assertEquals(97 to 216, glass.image.width to glass.image.height)
        assertEquals(glass.darkest, glass.lightest)
        assertTrue("blue leads", glass.lightest.blue > glass.lightest.red)
    }

    @Test
    fun withoutAccessTheFileIsNotAskedFor() {
        setWallpaper(0xFF204060.toInt())

        assertFalse(canReadWallpaper(context))
        assertNull(readGlass(context, current = null))
    }

    /** Photo access is not enough from Android 13 on: Android would hand over its default wallpaper. */
    @Test
    fun storageAccessIsEnoughOnlyBeforeAndroid13() {
        shadowOf(context).grantPermissions(Manifest.permission.READ_EXTERNAL_STORAGE)

        assertFalse(canReadWallpaper(context))
    }

    @Test
    @Config(sdk = [32])
    fun storageAccessIsEnoughOnAndroid12() {
        shadowOf(context).grantPermissions(Manifest.permission.READ_EXTERNAL_STORAGE)

        assertTrue(canReadWallpaper(context))
    }

    @Test
    @Config(shadows = [AllFilesAccess::class])
    fun aPhoneOnItsDefaultWallpaperHasNoGlass() {
        assertNull(readGlass(context, current = null))
    }

    @Test
    @Config(shadows = [AllFilesAccess::class, LiveWallpaper::class])
    fun aLiveWallpaperHasNoGlassEvenWithAnOldPictureUnderIt() {
        setWallpaper(0xFF204060.toInt())

        assertNotNull(WallpaperManager.getInstance(context).wallpaperInfo)
        assertNull(readGlass(context, current = null))
    }

    /** Robolectric gives every open file the same stat, so an older version here stands for a new file. */
    @Test
    @Config(shadows = [AllFilesAccess::class])
    fun onlyANewFileIsReadAgain() {
        setWallpaper(0xFFFFFFFF.toInt())
        val white = requireNotNull(readGlass(context, current = null))
        setWallpaper(0xFF000000.toInt())

        assertSame(white, readGlass(context, white))
        val older = StoredGlass(white.version.copy(modifiedAt = white.version.modifiedAt - 1), white.glass)
        assertEquals(0xFF000000.toInt(), readGlass(context, older)?.glass?.lightest?.toArgb())
    }

    @Implements(WallpaperManager::class)
    class LiveWallpaper : ShadowWallpaperManager() {
        @Implementation
        override fun getWallpaperInfo(): WallpaperInfo = WallpaperInfo.CREATOR.createFromParcel(Parcel.obtain())
    }
}

/** The user has given the app access to all files, which Robolectric has no switch for. */
@Implements(Environment::class)
class AllFilesAccess : ShadowEnvironment() {
    companion object {
        @JvmStatic
        @Implementation
        fun isExternalStorageManager(): Boolean = true
    }
}
