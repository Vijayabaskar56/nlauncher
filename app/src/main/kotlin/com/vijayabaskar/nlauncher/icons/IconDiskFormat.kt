package com.vijayabaskar.nlauncher.icons

import com.vijayabaskar.nlauncher.settings.IconRef
import java.nio.ByteBuffer
import java.security.MessageDigest

/** What decides a rendered icon's pixels besides the request itself. */
internal data class IconEnvironment(
    /** NLauncher's own APK path, which changes on every install, so a new painter never reads old files. */
    val launcherBuild: String,
    /** The system build. An OTA can update a system app's icon without moving its APK. */
    val systemBuild: String,
    val densityDpi: Int,
    /** Apps can ship different icons for dark mode. */
    val isNight: Boolean,
)

/**
 * The installed version of each package an icon is drawn from. An APK path is used as the
 * version: Android moves an app to a new directory on every install or update.
 */
internal data class IconSourceVersions(
    val app: String,
    /** Null when no icon pack is chosen. */
    val pack: String?,
    /** Null when the user picked no replacement icon. */
    val overridePack: String?,
)

internal object IconDiskKeys {
    /**
     * Bump when the painter's output changes in a way a reinstall does not cover, such as a hot
     * reload, which edits the painter without moving the APK.
     */
    // 2: work and private apps carry NLauncher's own profile badge instead of the system's.
    // 3: legacy icons sit on a plate for every shape, and suspended apps are greyed with a pause badge.
    // 4: themed glyphs are measured and drawn at one size, and icons on a card take their own plate.
    const val RENDER_VERSION = 4
    private const val BUILD_FOLDER_LENGTH = 16

    /** A file name for [key]'s rendered icon. Any change to an input gives a different name. */
    fun appIcon(key: AppIconKey, versions: IconSourceVersions, environment: IconEnvironment): String {
        val settings = key.style.settings
        // Written out field by field: an enum's hashCode differs between processes, and a
        // data class's toString would change the name whenever a field is renamed.
        val parts = listOf(
            "app-icon",
            RENDER_VERSION.toString(),
            environment.launcherBuild,
            environment.systemBuild,
            environment.densityDpi.toString(),
            environment.isNight.toString(),
            key.appId,
            versions.app,
            key.sizePx.toString(),
            settings.iconPackPackage.orEmpty(),
            versions.pack.orEmpty(),
            settings.themedIcons.toString(),
            settings.shape.name,
            key.style.themedBackgroundArgb.toString(),
            key.style.themedForegroundArgb.toString(),
            key.override?.packPackage.orEmpty(),
            key.override?.drawableName.orEmpty(),
            versions.overridePack.orEmpty(),
            settings.forceThemedIcons.toString(),
            settings.liveIcons.toString(),
            settings.legacyIconInset.toString(),
            key.suspended.toString(),
        )
        return sha256Hex(parts)
    }

    /** A file name for one picker drawable as the pack ships it, drawn at [sizePx]. */
    fun packIcon(icon: IconRef, sizePx: Int, packVersion: String, environment: IconEnvironment): String =
        sha256Hex(
            listOf(
                "pack-icon",
                RENDER_VERSION.toString(),
                environment.launcherBuild,
                environment.systemBuild,
                environment.densityDpi.toString(),
                environment.isNight.toString(),
                icon.packPackage,
                icon.drawableName,
                packVersion,
                sizePx.toString(),
            ),
        )

    /**
     * The folder name for icons drawn by [launcherBuild]. Each build writes its own folder, so the
     * folders of older builds, which no current name can reach, can be deleted whole.
     */
    fun buildFolder(launcherBuild: String): String = sha256Hex(listOf("build", launcherBuild)).take(BUILD_FOLDER_LENGTH)

    /**
     * A file name for [packPackage]'s picker list. It starts with the package, so writing a new
     * version can find and delete the old one.
     */
    fun pickerList(packPackage: String, packVersion: String, launcherBuild: String): String =
        "$packPackage-" + sha256Hex(listOf("picker-list", RENDER_VERSION.toString(), packVersion, launcherBuild))

    private fun sha256Hex(parts: List<String>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        // A length prefix keeps ("ab", "c") and ("a", "bc") apart.
        for (part in parts) {
            val bytes = part.toByteArray(Charsets.UTF_8)
            digest.update(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(bytes.size).array())
            digest.update(bytes)
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }
}

/** A rendered icon as stored on disk: raw ARGB_8888 pixels, which decode faster than any image format. */
internal class StoredIcon(
    val width: Int,
    val height: Int,
    /** The day of the month a calendar icon was drawn for; null for every other icon. */
    val calendarDay: Int?,
    val pixels: ByteArray,
)

internal object IconFileCodec {
    private const val MAGIC = 0x4E4C4943 // "NLIC"
    private const val FORMAT = 1
    private const val NO_CALENDAR_DAY = -1
    private const val HEADER_BYTES = 5 * Int.SIZE_BYTES
    private const val BYTES_PER_PIXEL = 4
    private const val MAX_SIDE = 1024

    fun encode(icon: StoredIcon): ByteArray {
        require(icon.pixels.size == icon.width * icon.height * BYTES_PER_PIXEL) { "pixel count does not match the size" }
        return ByteBuffer.allocate(HEADER_BYTES + icon.pixels.size)
            .putInt(MAGIC)
            .putInt(FORMAT)
            .putInt(icon.width)
            .putInt(icon.height)
            .putInt(icon.calendarDay ?: NO_CALENDAR_DAY)
            .put(icon.pixels)
            .array()
    }

    /** Null for anything this build did not write whole: another format, a torn write, a foreign file. */
    fun decode(bytes: ByteArray): StoredIcon? {
        if (bytes.size < HEADER_BYTES) return null
        val buffer = ByteBuffer.wrap(bytes)
        if (buffer.int != MAGIC || buffer.int != FORMAT) return null
        val width = buffer.int
        val height = buffer.int
        val calendarDay = buffer.int.takeIf { day -> day != NO_CALENDAR_DAY }
        if (width !in 1..MAX_SIDE || height !in 1..MAX_SIDE) return null
        if (bytes.size != HEADER_BYTES + width * height * BYTES_PER_PIXEL) return null
        return StoredIcon(width, height, calendarDay, bytes.copyOfRange(HEADER_BYTES, bytes.size))
    }
}
