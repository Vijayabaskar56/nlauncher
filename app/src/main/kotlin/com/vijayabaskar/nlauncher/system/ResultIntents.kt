package com.vijayabaskar.nlauncher.system

import android.app.DownloadManager
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import java.net.URLEncoder

// The intents a result row's swipe and hold menu hand to other apps. Where several would do they
// come best first, and SystemActions starts the first one an app takes.

private const val PLAIN_TEXT = "text/plain"
private const val ANY_TYPE = "*/*"

/** The provider behind shared storage and memory cards in the system's Files app. */
private const val STORAGE_DOCUMENTS = "com.android.externalstorage.documents"
private const val GOOGLE_MAPS = "com.google.android.apps.maps"

/** [text] for the share sheet, with [title] as the subject for apps that ask for one, such as email. */
internal fun shareTextIntent(text: String, title: String? = null): Intent {
    val send = Intent(Intent.ACTION_SEND).setType(PLAIN_TEXT).putExtra(Intent.EXTRA_TEXT, text)
    title?.let { send.putExtra(Intent.EXTRA_SUBJECT, it) }
    return Intent.createChooser(send, null)
}

/** The file at [contentUri] for the share sheet; the app picked there may read it, and nothing else. */
internal fun shareFileIntent(contentUri: String, mimeType: String?): Intent {
    val uri = Uri.parse(contentUri)
    val send = Intent(Intent.ACTION_SEND)
        .setType(mimeType ?: ANY_TYPE)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The grant travels with the clip, through the chooser to the app picked.
    send.clipData = ClipData.newRawUri(null, uri)
    return Intent.createChooser(send, null)
}

/**
 * Ways to show the folder with [documentId] (see [folderDocumentId]) in the system's Files app: at
 * that folder, else the Files app as it opens, else its downloads. Without an id only the last two.
 * The folder intent grants nothing: the Files app reads storage itself, and this app may not hand
 * out access it does not have.
 */
internal fun folderIntents(documentId: String?): List<Intent> = listOfNotNull(
    documentId?.let { id ->
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(DocumentsContract.buildDocumentUri(STORAGE_DOCUMENTS, id), DocumentsContract.Document.MIME_TYPE_DIR)
    },
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES)
    } else {
        null
    },
    Intent(DownloadManager.ACTION_VIEW_DOWNLOADS),
)

/**
 * Ways to get directions to [place]: Google Maps' own directions screen, which waits for the user
 * to press start, else the place in whichever maps app there is.
 */
internal fun directionsIntents(place: String): List<Intent> = listOf(
    Intent(Intent.ACTION_VIEW, Uri.parse(directionsUrl(place))).setPackage(GOOGLE_MAPS),
    Intent(Intent.ACTION_VIEW, Uri.parse(geoUri(place))),
)

private fun directionsUrl(place: String): String =
    "https://www.google.com/maps/dir/?api=1&destination=" + URLEncoder.encode(place.trim(), "UTF-8")
