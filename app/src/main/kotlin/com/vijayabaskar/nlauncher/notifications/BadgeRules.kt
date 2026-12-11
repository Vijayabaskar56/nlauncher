package com.vijayabaskar.nlauncher.notifications

/**
 * What badge counting needs from one notification, and nothing else: never its text. The listener
 * builds one per posted notification.
 */
data class NotificationRecord(
    val packageName: String,
    val userSerial: Long,
    /** The app's group for this notification, or null when it is not grouped. */
    val groupKey: String?,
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
 * - A group summary is skipped while its group has any other notification, counted or not, since
 *   it only repeats its children. A summary alone in its group stands for itself.
 * - Each counted notification adds its own `number` when the app set one, otherwise one.
 * Apps with nothing counted are absent.
 */
fun badgeCounts(records: Collection<NotificationRecord>): Map<NotifyingApp, Int> {
    val groupsWithChildren = records
        .filter { record -> !record.isGroupSummary && record.groupKey != null }
        .mapTo(HashSet()) { record -> GroupId(record.packageName, record.userSerial, record.groupKey) }

    val counts = HashMap<NotifyingApp, Int>()
    for (record in records) {
        val isShownElsewhere = record.isOngoing || record.isForegroundService
        val repeatsChildren = record.isGroupSummary &&
            GroupId(record.packageName, record.userSerial, record.groupKey) in groupsWithChildren
        if (isShownElsewhere || !record.channelShowsBadge || repeatsChildren) continue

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

private data class GroupId(val packageName: String, val userSerial: Long, val groupKey: String?)
