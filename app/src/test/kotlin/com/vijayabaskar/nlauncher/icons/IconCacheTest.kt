package com.vijayabaskar.nlauncher.icons

import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.IconSettings
import com.vijayabaskar.nlauncher.settings.IconShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconCacheTest {
    private val style = IconStyle(IconSettings(iconPackPackage = "app.lawnchair.lawnicons", themedIcons = true))
    private val key = AppIconKey(
        appId = "org.example/org.example.Home@0",
        appPackage = "org.example",
        sizePx = 144,
        style = style,
        override = null,
        calendarDay = null,
    )

    @Test
    fun keysBuiltFromEqualPartsAreEqual() {
        val same = AppIconKey("org.example/org.example.Home@0", "org.example", 144, style.copy(), null, null)

        assertEquals(key, same)
        assertEquals(key.hashCode(), same.hashCode())
        assertEquals(PackIconKey(IconRef("p", "d"), 96), PackIconKey(IconRef("p", "d"), 96))
    }

    @Test
    fun everythingThatChangesThePixelsChangesTheKey() {
        val variants = listOf(
            key.copy(appId = "org.example/org.example.Home@10"),
            key.copy(sizePx = 96),
            key.copy(style = style.copy(settings = style.settings.copy(themedIcons = false))),
            key.copy(style = style.copy(settings = style.settings.copy(shape = IconShape.Circle))),
            key.copy(style = style.copy(settings = style.settings.copy(iconPackPackage = null))),
            key.copy(style = style.copy(themedForegroundArgb = 0xFF000000.toInt())),
            key.copy(style = style.copy(themedBackgroundArgb = 0xFFFFFFFF.toInt())),
            key.copy(override = IconRef("app.lawnchair.lawnicons", "chrome")),
            key.copy(calendarDay = 10),
        )

        for (variant in variants) assertNotEquals(variant.toString(), key, variant)
        assertNotEquals(key.copy(calendarDay = 10), key.copy(calendarDay = 11))
    }

    @Test
    fun anAppIconDependsOnItsAppItsPackAndItsOverridePack() {
        val withOverride = key.copy(override = IconRef("com.other.pack", "chrome"))

        assertTrue(withOverride.dependsOn("org.example"))
        assertTrue(withOverride.dependsOn("app.lawnchair.lawnicons"))
        assertTrue(withOverride.dependsOn("com.other.pack"))
        assertFalse(withOverride.dependsOn("org.unrelated"))
        assertTrue(PackIconKey(IconRef("com.other.pack", "chrome"), 96).dependsOn("com.other.pack"))
        assertFalse(PackIconKey(IconRef("com.other.pack", "chrome"), 96).dependsOn("org.example"))
    }

    @Test
    fun evictsTheLeastRecentlyUsedOnceOverTheByteBound() {
        val cache = ByteBoundedLruCache<String, ByteArray>(maxBytes = 10) { value -> value.size.toLong() }
        cache.put("a", ByteArray(4))
        cache.put("b", ByteArray(4))
        cache.get("a")
        cache.put("c", ByteArray(4))

        assertNull(cache.get("b"))
        assertEquals(4, cache.get("a")?.size)
        assertEquals(4, cache.get("c")?.size)
        assertEquals(8, cache.sizeBytes)
    }

    @Test
    fun replacingAValueCountsOnlyTheNewOne() {
        val cache = ByteBoundedLruCache<String, ByteArray>(maxBytes = 10) { value -> value.size.toLong() }
        cache.put("a", ByteArray(6))
        cache.put("a", ByteArray(3))

        assertEquals(3, cache.sizeBytes)
    }

    @Test
    fun aValueLargerThanTheWholeCacheIsNotStored() {
        val cache = ByteBoundedLruCache<String, ByteArray>(maxBytes = 10) { value -> value.size.toLong() }
        cache.put("small", ByteArray(4))
        cache.put("huge", ByteArray(11))

        assertNull(cache.get("huge"))
        assertEquals(4, cache.get("small")?.size)
    }

    @Test
    fun removeIfDropsMatchingKeysAndTheirBytes() {
        val cache = ByteBoundedLruCache<IconCacheKey, ByteArray>(maxBytes = 100) { value -> value.size.toLong() }
        cache.put(key, ByteArray(5))
        cache.put(PackIconKey(IconRef("com.other.pack", "chrome"), 96), ByteArray(7))

        cache.removeIf { cached -> cached.dependsOn("org.example") }

        assertNull(cache.get(key))
        assertEquals(7, cache.sizeBytes)
    }
}
