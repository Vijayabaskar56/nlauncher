package com.vijayabaskar.nlauncher.notifications

/**
 * What badge counting needs from one notification, and nothing else: never its text. The listener
 * builds one per posted notification.
 */
data class NotificationRecord(
    val packageName: String,
    val userSerial: Long,
    val isGroupSummary: Boolean,
    val isOngoing: Boolean,
    val isForegroundService: Boolean,
    /** The count the app put on the notification, such as unread messages; 0 when unset. */
    val number: Int,
    /** False when the user turned badges off for the notification's channel. */
    val channelShowsBadge: Boolean,
)

/** Counts above this read as "9+". */
const val MAX_BADGE_COUNT = 9

/**
 * The badge count of each app in each profile, as stock launchers count it:
 * - Ongoing and foreground-service notifications are skipped: music, navigation and downloads
 *   are not something waiting for the user.
 * - A notification whose channel turns badges off is skipped.
 * - A group summary is skipped: it repeats its children. It is skipped even when it looks alone,
 *   since the summary the system adds to bundle an app's ungrouped notifications names a group
 *   its children do not, and the bundle changes later without a new post.
 * - Each counted notification adds its own `number` when the app set one, otherwise one.
 * Apps with nothing counted are absent.
 */
fun badgeCounts(records: Collection<NotificationRecord>): Map<NotifyingApp, Int> {
    val counts = HashMap<NotifyingApp, Int>()
    for (record in records) {
        val isShownElsewhere = record.isOngoing || record.isForegroundService
        if (isShownElsewhere || !record.channelShowsBadge || record.isGroupSummary) continue

        val app = NotifyingApp(record.packageName, record.userSerial)
        counts[app] = (counts[app] ?: 0) + record.number.coerceAtLeast(1)
    }
    return counts
}

/** The text on a badge: the count, capped at "9+", or null for none. */
fun badgeLabel(count: Int): String? = when {
    count <= 0 -> null
    count > MAX_BADGE_COUNT -> "$MAX_BADGE_COUNT+"
    else -> count.toString()
}
