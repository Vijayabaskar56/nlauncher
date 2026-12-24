package com.vijayabaskar.nlauncher.notes

import android.content.Context
import android.content.pm.ShortcutManager
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import java.util.concurrent.ConcurrentHashMap

/** The notes that were added to the Home screen. */
internal class HomeShortcuts(private val context: Context) {
    /** Asks the Home app to pin [note]. The shortcut goes through the same guarded door as the launcher's search. */
    fun add(note: Note) {
        seen += note.id
        ShortcutManagerCompat.requestPinShortcut(context, shortcut(note.id, label(note)), null)
    }

    /** What a shortcut to [note] says. Null when it must not open: the note is in Recently deleted. */
    fun label(note: Note): String? =
        if (note.deletedAt != null) null else note.title.ifEmpty { context.getString(R.string.note_picture_only) }.take(MAX_LABEL)

    /**
     * Brings what is pinned in line with [labels], by note id. Android keeps a pinned shortcut until the user
     * takes it away, so a deleted note's stops working and no longer says its title.
     */
    fun update(labels: Map<String, String?>) {
        seen += labels.keys
        for (pinned in context.getSystemService(ShortcutManager::class.java)?.pinnedShortcuts.orEmpty()) {
            // One that was never there was in Recently deleted before, or its file could not be read.
            if (pinned.id !in seen) continue
            // One that is gone was emptied, or deleted for good.
            val label = labels[pinned.id]
            when {
                label == null -> if (pinned.isEnabled) {
                    ShortcutManagerCompat.updateShortcuts(context, listOf(shortcut(pinned.id, null)))
                    ShortcutManagerCompat.disableShortcuts(context, listOf(pinned.id), context.getString(R.string.note_missing))
                }
                !pinned.isEnabled || pinned.shortLabel.toString() != label -> {
                    val shortcut = shortcut(pinned.id, label)
                    ShortcutManagerCompat.enableShortcuts(context, listOf(shortcut))
                    ShortcutManagerCompat.updateShortcuts(context, listOf(shortcut))
                }
            }
        }
    }

    private fun shortcut(id: String, label: String?): ShortcutInfoCompat = ShortcutInfoCompat.Builder(context, id)
        .setShortLabel(label ?: context.getString(R.string.shortcut_deleted))
        .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
        .setIntent(Ecosystem.openItemIntent(context.packageName, id).setClassName(context.packageName, NotesActivity.ECOSYSTEM_ENTRY))
        .build()

    private companion object {
        const val MAX_LABEL = 40

        /** Every note there has been since the process started. Notes are pinned on one thread and followed on another. */
        val seen: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }
}
