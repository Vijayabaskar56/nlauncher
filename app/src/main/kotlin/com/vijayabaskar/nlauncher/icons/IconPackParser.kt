package com.vijayabaskar.nlauncher.icons

import org.xmlpull.v1.XmlPullParser

/** What a pack does to an app it has no icon for: draw the app's own icon over, under and through these. */
internal data class IconTreatment(
    /** Drawable names drawn behind the app icon. */
    val backs: List<String> = emptyList(),
    /** Drawable names whose opaque pixels are cut out of the app icon. */
    val masks: List<String> = emptyList(),
    /** Drawable names drawn over the app icon. */
    val upons: List<String> = emptyList(),
    /** How large the app icon is drawn, as a fraction of the full icon. */
    val scale: Float = 1f,
) {
    val isEmpty: Boolean
        get() = backs.isEmpty() && masks.isEmpty() && upons.isEmpty() && scale == 1f
}

/** The parts of a pack's `appfilter.xml` this launcher uses. Components are keyed by [componentKey]. */
internal data class AppFilter(
    val componentDrawables: Map<String, String> = emptyMap(),
    /** Prefix of the drawable for each day of the month; the day, unpadded, is appended. */
    val calendarPrefixes: Map<String, String> = emptyMap(),
    val treatment: IconTreatment = IconTreatment(),
) {
    /** Every drawable an `<item>` names, in file order, without duplicates. */
    val drawables: List<String>
        get() = componentDrawables.values.distinct()
}

/** A drawable named in a pack's XML, before it is looked up in the pack's resources. */
internal sealed interface DrawableReference {
    data class Name(val name: String) : DrawableReference

    /** Compiled resource XML hands references over as `@<id>` rather than `@drawable/<name>`. */
    data class ResourceId(val id: Int) : DrawableReference
}

/** The key [AppFilter] and [PackIndex] use for an activity: `package/fully.qualified.Class`. */
internal fun componentKey(packageName: String, className: String): String = "$packageName/$className"

/**
 * Reads icon-pack XML. Free of Android imports so it runs in JVM tests. Every function returns what
 * it read before the first malformed tag instead of throwing: a broken pack still gives what it can.
 */
internal object IconPackParser {
    /** Lawnicons, among the largest packs, has about 8,000 entries; the cap bounds a hostile file. */
    const val MAX_TAGS = 200_000

    /** A pack's own scale above this would push the app icon far past the icon's edges. */
    const val MAX_PACK_SCALE = 2f

    private const val TAG_ITEM = "item"
    private const val ATTRIBUTE_COMPONENT = "component"
    private const val ATTRIBUTE_DRAWABLE = "drawable"
    private const val COMPONENT_PREFIX = "ComponentInfo{"
    private const val COMPONENT_SUFFIX = "}"
    private const val IMAGE_ATTRIBUTE_PREFIX = "img"
    private val drawableResourceTypes = setOf("drawable", "mipmap")

    fun parseAppFilter(parser: XmlPullParser): AppFilter {
        val components = LinkedHashMap<String, String>()
        val calendars = LinkedHashMap<String, String>()
        val backs = mutableListOf<String>()
        val masks = mutableListOf<String>()
        val upons = mutableListOf<String>()
        var scale = 1f
        forEachStartTag(parser) {
            when (parser.name) {
                TAG_ITEM -> {
                    val component = parser.attribute(ATTRIBUTE_COMPONENT)?.let(::parseComponentInfo)
                    val drawable = parser.attribute(ATTRIBUTE_DRAWABLE)?.trim()
                    if (component != null && !drawable.isNullOrEmpty()) components.putIfAbsent(component, drawable)
                }

                "calendar" -> {
                    val component = parser.attribute(ATTRIBUTE_COMPONENT)?.let(::parseComponentInfo)
                    val prefix = parser.attribute("prefix")?.trim()
                    if (component != null && !prefix.isNullOrEmpty()) calendars.putIfAbsent(component, prefix)
                }

                "iconback" -> backs += parser.imageAttributes()
                "iconmask" -> masks += parser.imageAttributes()
                "iconupon" -> upons += parser.imageAttributes()
                "scale" -> parser.attribute("factor")?.let(::parseScale)?.let { scale = it }
            }
        }
        return AppFilter(components, calendars, IconTreatment(backs, masks, upons, scale))
    }

    /** The drawables a pack's `drawable.xml` lists for its icon picker, in file order. */
    fun parseDrawableList(parser: XmlPullParser): List<String> {
        val drawables = LinkedHashSet<String>()
        forEachStartTag(parser) {
            if (parser.name == TAG_ITEM) {
                parser.attribute(ATTRIBUTE_DRAWABLE)?.trim()?.takeIf { it.isNotEmpty() }?.let(drawables::add)
            }
        }
        return drawables.toList()
    }

    /**
     * A themed pack's `grayscale_icon_map.xml`: one monochrome glyph per package, for apps that ship
     * no monochrome layer. References stay unresolved: a large pack maps thousands of packages, and
     * looking each one up in the pack's resources costs seconds for glyphs nobody draws.
     */
    fun parseGrayscaleMap(parser: XmlPullParser): Map<String, DrawableReference> {
        val glyphs = LinkedHashMap<String, DrawableReference>()
        forEachStartTag(parser) {
            if (parser.name == "icon") {
                val packageName = parser.attribute("package")?.trim()
                val drawable = parseDrawableReference(parser.attribute(ATTRIBUTE_DRAWABLE))
                if (!packageName.isNullOrEmpty() && drawable != null) glyphs.putIfAbsent(packageName, drawable)
            }
        }
        return glyphs
    }

    /** `ComponentInfo{pkg/cls}` to a [componentKey], expanding the `pkg/.Cls` shorthand. Null when malformed. */
    fun parseComponentInfo(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith(COMPONENT_PREFIX) || !trimmed.endsWith(COMPONENT_SUFFIX)) return null
        val body = trimmed.substring(COMPONENT_PREFIX.length, trimmed.length - COMPONENT_SUFFIX.length)
        val packageName = body.substringBefore('/', missingDelimiterValue = "").trim()
        val className = body.substringAfter('/', missingDelimiterValue = "").trim()
        if (packageName.isEmpty() || className.isEmpty() || className == ".") return null
        val fullClassName = if (className.startsWith('.')) packageName + className else className
        return componentKey(packageName, fullClassName)
    }

    /** Accepts a bare name, `@drawable/name`, `@pkg:mipmap/name` and the compiled `@<id>` form. */
    fun parseDrawableReference(raw: String?): DrawableReference? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (!value.startsWith("@")) return DrawableReference.Name(value)
        val body = value.substring(1)
        val id = body.toIntOrNull() ?: body.removePrefix("0x").takeIf { it != body }?.toLongOrNull(radix = 16)?.toInt()
        if (id != null) return id.takeIf { it != 0 }?.let(DrawableReference::ResourceId)
        val type = body.substringBefore('/', missingDelimiterValue = "").substringAfter(':')
        val name = body.substringAfter('/', missingDelimiterValue = "")
        if (type !in drawableResourceTypes || name.isEmpty()) return null
        return DrawableReference.Name(name)
    }

    private fun parseScale(raw: String): Float? {
        val factor = raw.trim().toFloatOrNull() ?: return null
        val isUsable = factor.isFinite() && factor > 0f && factor <= MAX_PACK_SCALE
        return factor.takeIf { isUsable }
    }

    private fun XmlPullParser.attribute(name: String): String? = getAttributeValue(null, name)

    private fun XmlPullParser.imageAttributes(): List<String> = (0 until attributeCount)
        .filter { index -> getAttributeName(index).startsWith(IMAGE_ATTRIBUTE_PREFIX) }
        .mapNotNull { index -> getAttributeValue(index)?.trim()?.takeIf { it.isNotEmpty() } }

    private inline fun forEachStartTag(parser: XmlPullParser, onStartTag: () -> Unit) {
        var tags = 0
        // A malformed or hostile file can fail anywhere, with any exception the parser chooses;
        // stopping there keeps every tag read so far.
        try {
            while (parser.next() != XmlPullParser.END_DOCUMENT && tags < MAX_TAGS) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                tags++
                onStartTag()
            }
        } catch (_: Exception) {
        }
    }
}
