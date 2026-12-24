package com.vijayabaskar.nlauncher.notifications

import android.app.Notification
import android.content.ComponentName
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.vijayabaskar.nlauncher.settings.DataStoreSettingsRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The system binds this once the user grants notification access. It keeps a small record per
 * notification for badges, never the notification itself or its text, and runs the media
 * tracker, since that access is also what lets the launcher see other apps' media sessions.
 * Callbacks arrive on the main thread.
 */
class LauncherNotificationListener : NotificationListenerService() {
    private val records = HashMap<String, NotificationRecord>()
    private var mediaTracker: MediaTracker? = null
    private val userManager by lazy { getSystemService(UserManager::class.java) }

    override fun onListenerConnected() {
        records.clear()
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val ranking = runCatching { currentRanking }.getOrNull()
        active.forEach { notification -> records[notification.key] = notification.toRecord(ranking) }
        publishBadges()

        mediaTracker?.stop()
        mediaTracker = MediaTracker(
            context = this,
            listener = ComponentName(this, LauncherNotificationListener::class.java),
            ignoredPlayers = DataStoreSettingsRepository.getInstance(this).settings
                .map { settings -> settings.home.ignoredPlayers }
                .distinctUntilChanged(),
        ).also { tracker -> tracker.start() }
    }

    override fun onListenerDisconnected() = forgetEverything()

    override fun onDestroy() {
        forgetEverything()
        super.onDestroy()
    }

    override fun onNotificationPosted(notification: StatusBarNotification, rankingMap: RankingMap?) {
        records[notification.key] = notification.toRecord(rankingMap)
        publishBadges()
    }

    override fun onNotificationRemoved(notification: StatusBarNotification, rankingMap: RankingMap?) {
        records.remove(notification.key)
        publishBadges()
    }

    /** The user may have turned a channel's badge off. */
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) {
        if (rankingMap == null) return
        records.replaceAll { key, record -> record.copy(channelShowsBadge = rankingMap.showsBadge(key)) }
        publishBadges()
    }

    private fun publishBadges() = NotificationState.publishBadges(badgeCounts(records.values))

    private fun forgetEverything() {
        mediaTracker?.stop()
        mediaTracker = null
        records.clear()
        NotificationState.clear()
    }

    private fun StatusBarNotification.toRecord(rankingMap: RankingMap?): NotificationRecord {
        val flags = notification.flags
        return NotificationRecord(
            packageName = packageName,
            userSerial = userManager.getSerialNumberForUser(user),
            isGroupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0,
            isOngoing = flags and Notification.FLAG_ONGOING_EVENT != 0,
            isForegroundService = flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
            number = notification.number,
            channelShowsBadge = rankingMap?.showsBadge(key) ?: true,
        )
    }
}

/** Whether the notification's channel allows a badge; true when the ranking does not say. */
private fun NotificationListenerService.RankingMap.showsBadge(key: String): Boolean {
    val ranking = NotificationListenerService.Ranking()
    return if (getRanking(key, ranking)) ranking.canShowBadge() else true
}
