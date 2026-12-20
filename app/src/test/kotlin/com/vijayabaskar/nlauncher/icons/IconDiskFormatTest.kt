package com.vijayabaskar.nlauncher.icons

import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconDiskFormatTest {
    private val key = AppIconKey(
        appId = "org.example/org.example.Home@0",
        appPackage = "org.example",
        sizePx = 96,
        style = IconStyle(
            IconSettings(iconPackPackage = "app.lawnchair.lawnicons", themedIcons = true, shape = IconShape.System),
        ),
        override = null,
    )
    private val versions = IconSourceVersions(app = "/data/app/~~a/org.example-1/base.apk", pack = "/data/app/~~b/lawnicons/base.apk", overridePack = null)
    private val environment = IconEnvironment(
        launcherBuild = "/data/app/~~c/nlauncher/base.apk",
        systemBuild = "google/device/1:17/ABC/1:user/release-keys",
        densityDpi = 480,
        isNight = true,
    )
    private val name = IconDiskKeys.appIcon(key, versions, environment)

    @Test
    fun theSameRequestAlwaysGetsTheSameName() {
        val again = IconDiskKeys.appIcon(key.copy(style = key.style.copy()), versions.copy(), environment.copy())

        assertEquals(name, again)
        assertTrue(name.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun everyInputThatChangesThePixelsChangesTheName() {
        val settings = key.style.settings
        val variants = listOf(
            IconDiskKeys.appIcon(key.copy(appId = "org.example/org.example.Home@10"), versions, environment),
            IconDiskKeys.appIcon(key.copy(sizePx = 144), versions, environment),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(settings = settings.copy(themedIcons = false))), versions, environment),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(settings = settings.copy(shape = IconShape.Circle))), versions, environment),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(settings = settings.copy(iconPackPackage = null))), versions, environment),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(themedForegroundArgb = 0)), versions, environment),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(themedBackgroundArgb = 0)), versions, environment),
            IconDiskKeys.appIcon(key.copy(override = IconRef("app.lawnchair.lawnicons", "chrome")), versions, environment),
            IconDiskKeys.appIcon(key, versions.copy(app = "/data/app/~~z/org.example-2/base.apk"), environment),
            IconDiskKeys.appIcon(key, versions.copy(pack = "/data/app/~~y/lawnicons/base.apk"), environment),
            IconDiskKeys.appIcon(key, versions.copy(overridePack = "/data/app/~~x/other/base.apk"), environment),
            IconDiskKeys.appIcon(key, versions, environment.copy(launcherBuild = "/data/app/~~d/nlauncher/base.apk")),
            IconDiskKeys.appIcon(key, versions, environment.copy(systemBuild = "google/device/1:17/ABD/2:user/release-keys")),
            IconDiskKeys.appIcon(key, versions, environment.copy(densityDpi = 420)),
            IconDiskKeys.appIcon(key, versions, environment.copy(isNight = false)),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(settings = settings.copy(forceThemedIcons = true))), versions, environment),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(settings = settings.copy(liveIcons = false))), versions, environment),
            IconDiskKeys.appIcon(key.copy(style = key.style.copy(settings = settings.copy(legacyIconInset = 10))), versions, environment),
            IconDiskKeys.appIcon(key.copy(suspended = true), versions, environment),
        )

        for (variant in variants) assertNotEquals(name, variant)
        assertEquals(variants.size, variants.toSet().size)
    }

    @Test
    fun fieldBoundariesCannotCollide() {
        val split = key.copy(override = IconRef("ab", "c"))
        val shifted = key.copy(override = IconRef("a", "bc"))

        assertNotEquals(IconDiskKeys.appIcon(split, versions, environment), IconDiskKeys.appIcon(shifted, versions, environment))
    }

    @Test
    fun aPickerListNameStartsWithItsPackAndFollowsItsVersion() {
        val list = IconDiskKeys.pickerList("app.lawnchair.lawnicons", "/v1/base.apk", "/launcher/base.apk")

        assertTrue(list.startsWith("app.lawnchair.lawnicons-"))
        assertNotEquals(list, IconDiskKeys.pickerList("app.lawnchair.lawnicons", "/v2/base.apk", "/launcher/base.apk"))
        assertNotEquals(list, IconDiskKeys.pickerList("app.lawnchair.lawnicons", "/v1/base.apk", "/launcher2/base.apk"))
    }

    @Test
    fun aPackIconNameFollowsTheDrawableItsSizeAndThePackVersion() {
        val icon = IconRef("app.lawnchair.lawnicons", "chrome")
        val packIcon = IconDiskKeys.packIcon(icon, 120, "/v1/base.apk", environment)
        val variants = listOf(
            IconDiskKeys.packIcon(icon.copy(drawableName = "chrome_beta"), 120, "/v1/base.apk", environment),
            IconDiskKeys.packIcon(icon.copy(packPackage = "com.other.pack"), 120, "/v1/base.apk", environment),
            IconDiskKeys.packIcon(icon, 96, "/v1/base.apk", environment),
            IconDiskKeys.packIcon(icon, 120, "/v2/base.apk", environment),
            IconDiskKeys.packIcon(icon, 120, "/v1/base.apk", environment.copy(isNight = false)),
            IconDiskKeys.packIcon(icon, 120, "/v1/base.apk", environment.copy(launcherBuild = "/other/base.apk")),
        )

        assertEquals(packIcon, IconDiskKeys.packIcon(icon.copy(), 120, "/v1/base.apk", environment.copy()))
        for (variant in variants) assertNotEquals(packIcon, variant)
        assertNotEquals(packIcon, IconDiskKeys.appIcon(key, versions, environment))
    }

    @Test
    fun eachLauncherBuildGetsItsOwnFolder() {
        val folder = IconDiskKeys.buildFolder("/data/app/~~c/nlauncher/base.apk")

        assertEquals(folder, IconDiskKeys.buildFolder("/data/app/~~c/nlauncher/base.apk"))
        assertNotEquals(folder, IconDiskKeys.buildFolder("/data/app/~~d/nlauncher/base.apk"))
        assertTrue(folder.matches(Regex("[0-9a-f]{16}")))
    }

    @Test
    fun anIconSurvivesARoundTrip() {
        val pixels = ByteArray(2 * 3 * 4) { index -> index.toByte() }

        val decoded = IconFileCodec.decode(IconFileCodec.encode(StoredIcon(2, 3, calendarDay = 14, pixels)))

        requireNotNull(decoded)
        assertEquals(2, decoded.width)
        assertEquals(3, decoded.height)
        assertEquals(14, decoded.calendarDay)
        assertArrayEquals(pixels, decoded.pixels)
    }

    @Test
    fun anIconWithoutADayDecodesWithoutOne() {
        val decoded = IconFileCodec.decode(IconFileCodec.encode(StoredIcon(1, 1, calendarDay = null, ByteArray(4))))

        assertNull(requireNotNull(decoded).calendarDay)
    }

    @Test
    fun aTruncatedOrForeignFileDecodesToNothing() {
        val bytes = IconFileCodec.encode(StoredIcon(4, 4, calendarDay = null, ByteArray(4 * 4 * 4)))

        assertNull(IconFileCodec.decode(bytes.copyOf(bytes.size - 1)))
        assertNull(IconFileCodec.decode(bytes + 0))
        assertNull(IconFileCodec.decode(ByteArray(0)))
        assertNull(IconFileCodec.decode("not an icon at all, just some text".toByteArray()))
    }

    @Test
    fun anAbsurdSizeInTheHeaderDecodesToNothing() {
        val bytes = IconFileCodec.encode(StoredIcon(1, 1, calendarDay = null, ByteArray(4)))
        // Width sits after the magic number and the format version.
        bytes[8] = 0x7F

        assertNull(IconFileCodec.decode(bytes))
    }
}
