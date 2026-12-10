package com.vijayabaskar.nlauncher.icons

import java.time.LocalDate

/** A pack's icon for one activity. */
internal sealed interface PackEntry {
    val drawableName: String

    data class Static(override val drawableName: String) : PackEntry

    /** A calendar icon: [drawableName] shows [dayOfMonth], so the bitmap changes daily. */
    data class Calendar(override val drawableName: String, val dayOfMonth: Int) : PackEntry
}

/** Everything parsed from one pack, answering which drawable an app gets. */
internal class PackIndex(
    val appFilter: AppFilter = AppFilter(),
    /** The pack's `drawable.xml` list. Lazy because only the icon picker reads it. */
    private val pickerList: Lazy<List<String>> = lazyOf(emptyList()),
    /**
     * Monochrome glyphs by package name, from `grayscale_icon_map.xml`. Lazy because only a themed
     * icon for an app the appfilter does not name reads it.
     */
    private val glyphsByPackage: Lazy<Map<String, DrawableReference>> = lazyOf(emptyMap()),
    /**
     * The pack ships `grayscale_icon_map.xml`, so its icons are monochrome glyphs meant to be tinted,
     * even where a drawable has no monochrome layer (which Android only reads from 13 on).
     */
    val isThemedPack: Boolean = false,
) {
    val treatment: IconTreatment
        get() = appFilter.treatment

    /** A calendar entry wins over a static one, since it is the more specific of the two. */
    fun entryFor(packageName: String, className: String, today: LocalDate): PackEntry? {
        val key = componentKey(packageName, className)
        appFilter.calendarPrefixes[key]?.let { prefix ->
            return PackEntry.Calendar(prefix + today.dayOfMonth, today.dayOfMonth)
        }
        return appFilter.componentDrawables[key]?.let(PackEntry::Static)
    }

    fun glyphFor(packageName: String): DrawableReference? = glyphsByPackage.value[packageName]

    /** What the icon picker offers: the pack's own `drawable.xml` list, else every appfilter drawable. */
    val pickerDrawables: List<String>
        get() = pickerList.value.ifEmpty { appFilter.drawables }
}

/** Picks one of several images by [appId], so the same app always gets the same one. */
internal fun <T> List<T>.pickFor(appId: String): T? =
    if (isEmpty()) null else this[Math.floorMod(appId.hashCode(), size)]
