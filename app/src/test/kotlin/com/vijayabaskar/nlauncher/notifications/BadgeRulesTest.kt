package com.vijayabaskar.nlauncher.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val CHAT = "com.example.chat"
private const val MAIL = "com.example.mail"
private const val PERSONAL = 0L
private const val WORK = 10L

private fun record(
    packageName: String = CHAT,
    userSerial: Long = PERSONAL,
    groupKey: String? = null,
    isGroupSummary: Boolean = false,
    isOngoing: Boolean = false,
    isForegroundService: Boolean = false,
    number: Int = 0,
    channelShowsBadge: Boolean = true,
) = NotificationRecord(
    packageName = packageName,
    userSerial = userSerial,
    groupKey = groupKey,
    isGroupSummary = isGroupSummary,
    isOngoing = isOngoing,
    isForegroundService = isForegroundService,
    number = number,
    channelShowsBadge = channelShowsBadge,
)

class BadgeRulesTest {
    @Test
    fun `no notifications give no badges`() {
        assertEquals(emptyMap<NotifyingApp, Int>(), badgeCounts(emptyList()))
    }

    @Test
    fun `each notification counts one per app`() {
        val counts = badgeCounts(listOf(record(), record(), record(packageName = MAIL)))

        assertEquals(mapOf(NotifyingApp(CHAT, PERSONAL) to 2, NotifyingApp(MAIL, PERSONAL) to 1), counts)
    }

    @Test
    fun `a notification's number counts in place of one`() {
        val counts = badgeCounts(listOf(record(number = 5), record(number = 0)))

        assertEquals(mapOf(NotifyingApp(CHAT, PERSONAL) to 6), counts)
    }

    @Test
    fun `a negative number counts as one`() {
        assertEquals(mapOf(NotifyingApp(CHAT, PERSONAL) to 1), badgeCounts(listOf(record(number = -3))))
    }

    @Test
    fun `the same app in two profiles has two badges`() {
        val counts = badgeCounts(listOf(record(userSerial = PERSONAL), record(userSerial = WORK), record(userSerial = WORK)))

        assertEquals(mapOf(NotifyingApp(CHAT, PERSONAL) to 1, NotifyingApp(CHAT, WORK) to 2), counts)
    }

    @Test
    fun `ongoing and foreground service notifications are skipped`() {
        val counts = badgeCounts(listOf(record(isOngoing = true), record(isForegroundService = true)))

        assertEquals(emptyMap<NotifyingApp, Int>(), counts)
    }

    @Test
    fun `a channel that turns badges off is respected`() {
        val counts = badgeCounts(listOf(record(channelShowsBadge = false), record()))

        assertEquals(mapOf(NotifyingApp(CHAT, PERSONAL) to 1), counts)
    }

    @Test
    fun `a group summary is skipped while its group has children`() {
        val counts = badgeCounts(
            listOf(
                record(groupKey = "inbox", isGroupSummary = true, number = 3),
                record(groupKey = "inbox"),
                record(groupKey = "inbox"),
            ),
        )

        assertEquals(mapOf(NotifyingApp(CHAT, PERSONAL) to 2), counts)
    }

    @Test
    fun `a summary is skipped even when its children are not counted`() {
        val counts = badgeCounts(
            listOf(
                record(groupKey = "sync", isGroupSummary = true),
                record(groupKey = "sync", isOngoing = true),
            ),
        )

        assertEquals(emptyMap<NotifyingApp, Int>(), counts)
    }

    @Test
    fun `a summary alone in its group counts`() {
        val counts = badgeCounts(listOf(record(groupKey = "inbox", isGroupSummary = true, number = 2)))

        assertEquals(mapOf(NotifyingApp(CHAT, PERSONAL) to 2), counts)
    }

    @Test
    fun `children of another app or profile do not hide a summary`() {
        val counts = badgeCounts(
            listOf(
                record(groupKey = "inbox", isGroupSummary = true),
                record(packageName = MAIL, groupKey = "inbox"),
                record(userSerial = WORK, groupKey = "inbox"),
            ),
        )

        assertEquals(
            mapOf(NotifyingApp(CHAT, PERSONAL) to 1, NotifyingApp(MAIL, PERSONAL) to 1, NotifyingApp(CHAT, WORK) to 1),
            counts,
        )
    }

    @Test
    fun `a badge label is the count up to the cap`() {
        assertNull(badgeLabel(0))
        assertNull(badgeLabel(-1))
        assertEquals("1", badgeLabel(1))
        assertEquals("9", badgeLabel(9))
        assertEquals("9+", badgeLabel(10))
        assertEquals("9+", badgeLabel(250))
    }
}
