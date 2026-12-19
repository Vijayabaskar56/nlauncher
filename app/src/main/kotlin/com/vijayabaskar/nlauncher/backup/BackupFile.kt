package com.vijayabaskar.nlauncher.backup

import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.PaletteColors
import com.vijayabaskar.nlauncher.settings.SettingsJson
import com.vijayabaskar.nlauncher.settings.UnreadableSettingsException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

const val BACKUP_FORMAT = "nlauncher-backup"
const val BACKUP_FORMAT_VERSION = 1
const val BACKUP_MIME_TYPE = "application/json"
const val MAX_BACKUP_BYTES = 1 shl 20

private const val FORMAT_KEY = "format"
private const val FORMAT_VERSION_KEY = "formatVersion"
private const val CREATED_AT_KEY = "createdAtMs"
private const val APP_VERSION_KEY = "appVersion"
private const val SETTINGS_KEY = "settings"

/** The settings keys that make a settings object something the user meant to save. */
private val SETTINGS_KEYS = setOf(
    "theme",
    "icons",
    "appOverrides",
    "favoriteApps",
    "hiddenApps",
    "appTags",
    "searchEngine",
    "appListOrder",
    "allAppsLayout",
    "learnFromUsage",
    "home",
    "resultTags",
    "favoriteResults",
)

/** 0xFF000000 as a signed Int: the alpha bit every palette colour must carry. */
private const val OPAQUE_ALPHA = -0x1000000

private val backupJson = Json { prettyPrint = true }

private val BACKUP_FILE_NAME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm", Locale.ROOT)

enum class BackupRefusal { TooLarge, NotText, NotABackup, NewerFormat }

data class BackupCounts(
    val favorites: Int,
    /** Hidden apps and hidden results of other kinds. */
    val hiddenItems: Int,
    /** Results with at least one tag, of every kind. */
    val taggedItems: Int,
    val appOverrides: Int,
    val customPalettes: Int,
    val widgets: Int,
    val changedGestures: Int,
    val homeTiles: Int = 0,
)

data class Backup(
    /** Decoded, sanitized, with palettes deduped and every colour opaque. */
    val settings: LauncherSettings,
    /** 0 when missing or unreadable. */
    val createdAtMs: Long,
    /** Empty when missing or unreadable. */
    val appVersion: String,
    val counts: BackupCounts,
    /** File entries minus kept entries, summed over groups. */
    val leftOutEntries: Int,
)

sealed interface BackupRead {
    data class Read(val backup: Backup) : BackupRead
    data class Refused(val reason: BackupRefusal) : BackupRead
}

object BackupFile {
    fun encode(settings: LauncherSettings, createdAtMs: Long, appVersion: String): ByteArray {
        val document = buildJsonObject {
            put(FORMAT_KEY, BACKUP_FORMAT)
            put(FORMAT_VERSION_KEY, BACKUP_FORMAT_VERSION)
            put(CREATED_AT_KEY, createdAtMs)
            put(APP_VERSION_KEY, appVersion)
            put(SETTINGS_KEY, SettingsJson.json.parseToJsonElement(SettingsJson.encode(settings)))
        }
        return backupJson.encodeToString(JsonObject.serializer(), document).encodeToByteArray()
    }

    /**
     * Reads a backup file, or refuses it without defaulting. Each check is a guard against
     * treating a file that is not a backup as an empty settings document.
     */
    fun decode(bytes: ByteArray): BackupRead {
        if (bytes.size > MAX_BACKUP_BYTES) return BackupRead.Refused(BackupRefusal.TooLarge)

        val text = try {
            bytes.decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            return BackupRead.Refused(BackupRefusal.NotText)
        }.removePrefix("\uFEFF")

        if (text.isBlank()) return BackupRead.Refused(BackupRefusal.NotABackup)
        val root = try {
            SettingsJson.json.parseToJsonElement(text)
        } catch (_: SerializationException) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        } catch (_: IllegalArgumentException) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        } as? JsonObject ?: return BackupRead.Refused(BackupRefusal.NotABackup)

        if (root[FORMAT_KEY].strictString() != BACKUP_FORMAT) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        }

        val versionElement = root[FORMAT_VERSION_KEY]
        if (versionElement !is JsonPrimitive || versionElement.isString) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        }
        val formatVersion = versionElement.intOrNull ?: return BackupRead.Refused(BackupRefusal.NotABackup)
        if (formatVersion < 1) return BackupRead.Refused(BackupRefusal.NotABackup)
        if (formatVersion > BACKUP_FORMAT_VERSION) return BackupRead.Refused(BackupRefusal.NewerFormat)

        val settingsObject = root[SETTINGS_KEY] as? JsonObject
            ?: return BackupRead.Refused(BackupRefusal.NotABackup)
        if (settingsObject.keys.none { key -> key in SETTINGS_KEYS }) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        }

        val rawEntries = rawEntryCounts(settingsObject)
        val decoded = try {
            SettingsJson.decode(settingsObject.toString())
        } catch (_: UnreadableSettingsException) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        } catch (_: SerializationException) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        } catch (_: IllegalArgumentException) {
            return BackupRead.Refused(BackupRefusal.NotABackup)
        }

        // A palette id is a map key for edit and delete, and a transparent imported colour would
        // make every screen unreadable, so both are fixed here where the store path has no reason to.
        val palettes = decoded.theme.customPalettes
            .distinctBy { palette -> palette.id }
            .map { palette -> palette.copy(colors = palette.colors.opaque()) }
        val settings = decoded.copy(theme = decoded.theme.copy(customPalettes = palettes))

        val counts = settings.entryCounts()
        val leftOutEntries = rawEntries.leftOut(counts)

        return BackupRead.Read(
            Backup(
                settings = settings,
                createdAtMs = root[CREATED_AT_KEY].strictLong() ?: 0L,
                appVersion = root[APP_VERSION_KEY].strictString().orEmpty(),
                counts = counts,
                leftOutEntries = leftOutEntries,
            ),
        )
    }
}

fun backupFileName(at: LocalDateTime): String =
    "nlauncher-backup-${at.format(BACKUP_FILE_NAME_FORMAT)}.json"

private fun LauncherSettings.entryCounts(): BackupCounts = BackupCounts(
    // A file from an older build holds only the app-keyed fields, a newer one only the result-keyed
    // ones; restoring moves the first into the second, so both count.
    favorites = (favoriteApps.mapNotNull(::appKey) + favoriteResults).distinct().size,
    hiddenItems = hiddenApps.size + hiddenResults.size,
    taggedItems = (appTags.keys.mapNotNull(::appKey) + resultTags.keys).distinct().size,
    appOverrides = appOverrides.size,
    customPalettes = theme.customPalettes.size,
    widgets = home.widgets.size,
    changedGestures = home.gestures.size,
    homeTiles = home.tiles?.size ?: 0,
)

private fun rawEntryCounts(settings: JsonObject): BackupCounts {
    val theme = settings["theme"] as? JsonObject
    val home = settings["home"] as? JsonObject
    return BackupCounts(
        favorites = settings.sizeOf<JsonArray>("favoriteApps") + settings.sizeOf<JsonArray>("favoriteResults"),
        hiddenItems = settings.sizeOf<JsonArray>("hiddenApps") + settings.sizeOf<JsonArray>("hiddenResults"),
        taggedItems = settings.sizeOf<JsonObject>("appTags") + settings.sizeOf<JsonObject>("resultTags"),
        appOverrides = (settings["appOverrides"] as? JsonObject)?.size ?: 0,
        customPalettes = (theme?.get("customPalettes") as? JsonArray)?.size ?: 0,
        widgets = (home?.get("widgets") as? JsonArray)?.size ?: 0,
        changedGestures = (home?.get("gestures") as? JsonObject)?.size ?: 0,
        homeTiles = (home?.get("tiles") as? JsonArray)?.size ?: 0,
    )
}

private fun BackupCounts.leftOut(kept: BackupCounts): Int = listOf(
    favorites - kept.favorites,
    hiddenItems - kept.hiddenItems,
    taggedItems - kept.taggedItems,
    appOverrides - kept.appOverrides,
    customPalettes - kept.customPalettes,
    widgets - kept.widgets,
    changedGestures - kept.changedGestures,
    homeTiles - kept.homeTiles,
).sumOf { difference -> difference.coerceAtLeast(0) }

/** Null for a blank id, which names no app and which `ResultKey` refuses. */
private fun appKey(appId: String): String? = appId.takeIf(String::isNotBlank)?.let { id -> ResultKey(ResultKind.App, id).serialized }

private inline fun <reified T : JsonElement> JsonObject.sizeOf(key: String): Int = when (val element = get(key) as? T) {
    is JsonArray -> element.size
    is JsonObject -> element.size
    else -> 0
}

private fun PaletteColors.opaque(): PaletteColors = PaletteColors(
    background = background or OPAQUE_ALPHA,
    backgroundSecondary = backgroundSecondary or OPAQUE_ALPHA,
    text = text or OPAQUE_ALPHA,
    selection = selection or OPAQUE_ALPHA,
    accent = accent or OPAQUE_ALPHA,
    red = red or OPAQUE_ALPHA,
    orange = orange or OPAQUE_ALPHA,
    yellow = yellow or OPAQUE_ALPHA,
    green = green or OPAQUE_ALPHA,
    blue = blue or OPAQUE_ALPHA,
    purple = purple or OPAQUE_ALPHA,
    magenta = magenta or OPAQUE_ALPHA,
)

private fun JsonElement?.strictString(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonElement?.strictLong(): Long? =
    (this as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
