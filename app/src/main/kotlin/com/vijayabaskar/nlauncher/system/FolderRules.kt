package com.vijayabaskar.nlauncher.system

// Where a file's folder is, in the words the system's Files app opens folders by. Plain Kotlin with
// no Android imports, so it is unit tested.

/** What the media store calls the phone's own shared storage (`MediaStore.VOLUME_EXTERNAL_PRIMARY`). */
private const val MEDIA_PRIMARY_VOLUME = "external_primary"

/** What the storage provider calls the same storage. */
private const val DOCUMENTS_PRIMARY_ROOT = "primary"

private const val PRIMARY_PATH = "/storage/emulated/"
private const val STORAGE_PATH = "/storage/"

/**
 * The storage provider's id for the folder at [relativePath] on [volume], both as the media store
 * gives them on Android 10 and later: `Download/Work/` on `external_primary` is
 * `primary:Download/Work`. A memory card's volume is its id in lower case, which the storage
 * provider writes in upper case.
 */
fun folderDocumentId(volume: String, relativePath: String): String {
    val root = if (volume == MEDIA_PRIMARY_VOLUME) DOCUMENTS_PRIMARY_ROOT else volume.uppercase()
    return "$root:${relativePath.trim('/')}"
}

/**
 * The same id worked out from a file's whole [path], which is all Android 9 and earlier have. Null
 * for a file outside shared storage, which the Files app cannot show.
 */
fun folderDocumentIdOfPath(path: String): String? {
    val folder = path.substringBeforeLast('/', missingDelimiterValue = "")
    return when {
        // `/storage/emulated/<user>/<folder>`: the user's own storage is always "primary" to them.
        "$folder/".startsWith(PRIMARY_PATH) -> {
            val belowUser = folder.removePrefix(PRIMARY_PATH).substringAfter('/', missingDelimiterValue = "")
            "$DOCUMENTS_PRIMARY_ROOT:$belowUser"
        }
        folder.startsWith(STORAGE_PATH) -> {
            val card = folder.removePrefix(STORAGE_PATH)
            "${card.substringBefore('/')}:${card.substringAfter('/', missingDelimiterValue = "")}"
        }
        else -> null
    }
}
