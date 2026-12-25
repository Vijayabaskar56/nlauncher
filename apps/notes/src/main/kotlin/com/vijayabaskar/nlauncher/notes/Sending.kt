package com.vijayabaskar.nlauncher.notes

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.vijayabaskar.nlauncher.notes.text.toPlainText

/**
 * The most letters handed to another app at once. Android passes a megabyte between apps at most, at two bytes
 * a letter, and an app that asks for more crashes.
 */
private const val MAX_SENT = 300_000

/** Copies [clip], or returns false and leaves the clipboard alone when it is too long. */
internal fun Context.copy(clip: ClipData): Boolean {
    val item = clip.getItemAt(0)
    if ((item.text?.length ?: 0) + (item.htmlText?.length ?: 0) > MAX_SENT) return false
    getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    return true
}

/** Offers [notes] to other apps as plain text. False when that is too long. */
internal fun Context.share(notes: List<Note>): Boolean {
    val text = notes.joinToString("\n\n") { note -> note.doc.toPlainText() }
    // Android's own chooser adds the text to the message twice more.
    if (text.length > MAX_SENT / 3) return false
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    if (notes.size == 1) send.putExtra(Intent.EXTRA_SUBJECT, notes.single().title)
    startActivity(Intent.createChooser(send, null))
    return true
}

internal fun Context.openLink(address: String) {
    // A link can be pasted in with the note, so only what opens a page, an address or a number is followed.
    val uri = address.toUri()
    if (uri.scheme?.lowercase() !in listOf("http", "https", "mailto", "tel")) return
    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        // Nothing on this phone opens it.
    }
}
