package com.vijayabaskar.nlauncher.icons

import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.CancellationException
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

private const val APPFILTER = "appfilter"
private const val DRAWABLE_LIST = "drawable"
private const val GRAYSCALE_MAP = "grayscale_icon_map"
private const val XML_TYPE = "xml"
private const val RAW_TYPE = "raw"
private const val XML_EXTENSION = ".xml"
private val drawableTypes = listOf("drawable", "mipmap")
private val bitmapExtensions = listOf(".png", ".webp", ".jpg", ".jpeg", ".gif")

/** Nine-patches decode to plain bitmaps with their stretch markers showing, so they go through Resources. */
private const val NINE_PATCH_EXTENSION = ".9.png"

/** One pack, parsed once. Holds the pack's [resources] so drawables load without a second lookup. */
internal class LoadedPack(
    val packageName: String,
    private val resources: Resources,
    val index: PackIndex,
) {
    /**
     * The picker's drawables that exist in the pack. Lazy because checking thousands of names is
     * only worth it once someone opens the picker, not before the first icon draws.
     */
    val pickerDrawables: List<String> by lazy {
        index.pickerDrawables.filter { name -> resources.drawableId(packageName, name) != 0 }
    }

    /** The named drawable, decoded no larger than needed for [targetPx]. Null when missing or unreadable. */
    fun drawable(name: String, targetPx: Int): Drawable? {
        val id = resources.drawableId(packageName, name)
        if (id == 0) return null
        return orNullOnFailure { loadDrawable(resources, id, targetPx) }
    }

    /** The pack's monochrome glyph for every activity of [appPackage]. Null when it maps none. */
    fun glyph(appPackage: String, targetPx: Int): Drawable? {
        val name = index.glyphFor(appPackage)?.let(resources::drawableName) ?: return null
        return drawable(name, targetPx)
    }

    fun bitmapDrawable(bitmap: Bitmap): Drawable = BitmapDrawable(resources, bitmap)
}

/** Reads [packageName]'s icon files. Null when the package is gone. */
internal fun loadPack(packageManager: PackageManager, packageName: String): LoadedPack? {
    val resources = try {
        packageManager.getResourcesForApplication(packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        return null
    }
    val appFilter = readPackXml(resources, packageName, APPFILTER, IconPackParser::parseAppFilter) ?: AppFilter()
    val grayscaleMapId = resources.getIdentifier(GRAYSCALE_MAP, XML_TYPE, packageName)
    // The first icon needs only the appfilter. The other two files are as large again on a big
    // pack (Lawnicons: 10,000 and 14,000 entries), so each waits for its first reader.
    val index = PackIndex(
        appFilter = appFilter,
        pickerList = lazy {
            readPackXml(resources, packageName, DRAWABLE_LIST, IconPackParser::parseDrawableList).orEmpty()
        },
        glyphsByPackage = lazy {
            if (grayscaleMapId == 0) {
                emptyMap()
            } else {
                readResourceXml(resources, grayscaleMapId, IconPackParser::parseGrayscaleMap).orEmpty()
            }
        },
        isThemedPack = grayscaleMapId != 0,
    )
    return LoadedPack(packageName, resources, index)
}

/**
 * Runs [block], turning any failure into null. A pack is third-party code: its resources can be
 * malformed, vanish mid-read when it is uninstalled, or be too large to decode. Cancellation still
 * propagates so a cancelled load stops.
 */
internal inline fun <T> orNullOnFailure(block: () -> T?): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
} catch (_: OutOfMemoryError) {
    // An image too large to decode, or a drawable nested deep enough to overflow the stack, comes
    // from one icon; dropping that icon keeps the launcher alive.
    null
} catch (_: StackOverflowError) {
    null
}

/** A pack's XML from `res/xml`, then `res/raw`, then `assets`, whichever exists first. */
private fun <T> readPackXml(resources: Resources, packageName: String, name: String, parse: (XmlPullParser) -> T): T? {
    val xmlId = resources.getIdentifier(name, XML_TYPE, packageName)
    if (xmlId != 0) return readResourceXml(resources, xmlId, parse)
    val rawId = resources.getIdentifier(name, RAW_TYPE, packageName)
    if (rawId != 0) return orNullOnFailure { resources.openRawResource(rawId).use { parseStream(it, parse) } }
    return orNullOnFailure { resources.assets.open(name + XML_EXTENSION).use { parseStream(it, parse) } }
}

private fun <T> readResourceXml(resources: Resources, id: Int, parse: (XmlPullParser) -> T): T? = orNullOnFailure {
    val parser = resources.getXml(id)
    try {
        parse(parser)
    } finally {
        parser.close()
    }
}

// A factory parser leaves DOCTYPE processing off, unlike Xml.newPullParser(), so a hostile file
// cannot expand nested entities into memory.
private fun <T> parseStream(stream: InputStream, parse: (XmlPullParser) -> T): T {
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(stream, null)
    return parse(parser)
}

// A resource name never starts with a digit, and getIdentifier reads an all-digit name as a raw id.
private fun isResourceName(name: String): Boolean =
    name.isNotEmpty() &&
        (name.first().isLetter() || name.first() == '_') &&
        name.all { char -> char.isLetterOrDigit() || char == '_' || char == '.' }

/**
 * The drawable's id, or 0. Names with `:` or `/` are refused because [Resources.getIdentifier] would
 * read them as a fully qualified name and reach another package's or type's resources.
 */
private fun Resources.drawableId(packageName: String, name: String): Int {
    if (!isResourceName(name)) return 0
    return drawableTypes.firstNotNullOfOrNull { type ->
        getIdentifier(name, type, packageName).takeIf { it != 0 }
    } ?: 0
}

private fun Resources.drawableName(reference: DrawableReference): String? = when (reference) {
    is DrawableReference.Name -> reference.name
    is DrawableReference.ResourceId -> orNullOnFailure {
        reference.id.takeIf { getResourceTypeName(it) in drawableTypes }?.let(::getResourceEntryName)
    }
}

private fun loadDrawable(resources: Resources, id: Int, targetPx: Int): Drawable? {
    val value = TypedValue()
    resources.getValue(id, value, true)
    val file = value.string?.toString().orEmpty().lowercase()
    val isBitmapFile = bitmapExtensions.any(file::endsWith) && !file.endsWith(NINE_PATCH_EXTENSION)
    if (!isBitmapFile) return ResourcesCompat.getDrawable(resources, id, null)
    return decodeSampled(resources, id, targetPx)
}

/** Decodes a bitmap resource at the smallest power-of-two reduction that still covers [targetPx]. */
private fun decodeSampled(resources: Resources, id: Int, targetPx: Int): Drawable? {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inScaled = false
    }
    BitmapFactory.decodeResource(resources, id, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetPx)
        inScaled = false
    }
    val bitmap = BitmapFactory.decodeResource(resources, id, options) ?: return null
    return BitmapDrawable(resources, bitmap)
}
