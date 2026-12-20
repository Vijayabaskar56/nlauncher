package com.vijayabaskar.nlauncher.icons

import com.vijayabaskar.nlauncher.settings.IconRef

/** Identifies one cached bitmap. Two equal keys must draw the same pixels. */
internal sealed interface IconCacheKey {
    /** True when a change to [packageName] can change this bitmap. */
    fun dependsOn(packageName: String): Boolean
}

/**
 * One icon request. It holds only what the caller knows, so the cache can be read while composing,
 * before the icon pack is loaded. A pack's calendar icon also depends on the day; the cache stores
 * that day beside the bitmap and treats a stale one as a miss.
 */
internal data class AppIconKey(
    val appId: String,
    val appPackage: String,
    val sizePx: Int,
    val style: IconStyle,
    val override: IconRef?,
    /** A suspended app is drawn greyed with a pause badge. */
    val suspended: Boolean = false,
) : IconCacheKey {
    override fun dependsOn(packageName: String): Boolean =
        packageName == appPackage ||
            packageName == style.settings.iconPackPackage ||
            packageName == override?.packPackage
}

internal data class PackIconKey(val icon: IconRef, val sizePx: Int) : IconCacheKey {
    override fun dependsOn(packageName: String): Boolean = packageName == icon.packPackage
}

/** A least-recently-used cache bounded by the total [sizeOf] its values, not by their count. */
internal class ByteBoundedLruCache<K : Any, V : Any>(
    private val maxBytes: Long,
    private val sizeOf: (V) -> Long,
) {
    private val entries = LinkedHashMap<K, V>(INITIAL_CAPACITY, LOAD_FACTOR, true)
    private var usedBytes = 0L

    val sizeBytes: Long
        @Synchronized get() = usedBytes

    @Synchronized
    fun get(key: K): V? = entries[key]

    /** A value larger than the whole cache is not stored, so it cannot flush everything else. */
    @Synchronized
    fun put(key: K, value: V) {
        val bytes = sizeOf(value)
        if (bytes > maxBytes) return
        entries.put(key, value)?.let { previous -> usedBytes -= sizeOf(previous) }
        usedBytes += bytes
        trimToMax()
    }

    /** Stores only if [condition] holds, checked under the same lock [removeIf] takes. */
    @Synchronized
    fun putIf(key: K, value: V, condition: () -> Boolean) {
        if (condition()) put(key, value)
    }

    @Synchronized
    fun removeIf(predicate: (K) -> Boolean) {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (predicate(entry.key)) {
                usedBytes -= sizeOf(entry.value)
                iterator.remove()
            }
        }
    }

    private fun trimToMax() {
        val iterator = entries.entries.iterator()
        while (usedBytes > maxBytes && iterator.hasNext()) {
            usedBytes -= sizeOf(iterator.next().value)
            iterator.remove()
        }
    }

    private companion object {
        const val INITIAL_CAPACITY = 64
        const val LOAD_FACTOR = 0.75f
    }
}
