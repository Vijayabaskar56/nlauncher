package com.vijayabaskar.nlauncher.ui

import android.Manifest
import android.content.Context
import android.content.res.Resources
import android.database.ContentObserver
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.text.format.DateFormat
import android.util.Log
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.calendar.CalendarSource
import com.vijayabaskar.nlauncher.calendar.eventTimeLabel
import com.vijayabaskar.nlauncher.contacts.Contact
import com.vijayabaskar.nlauncher.contacts.ContactIndex
import com.vijayabaskar.nlauncher.contacts.ContactPhone
import com.vijayabaskar.nlauncher.contacts.ContactSource
import com.vijayabaskar.nlauncher.contacts.lookupUri
import com.vijayabaskar.nlauncher.contacts.rankContacts
import com.vijayabaskar.nlauncher.files.FileSource
import com.vijayabaskar.nlauncher.files.LocalFile
import com.vijayabaskar.nlauncher.files.contentUri
import com.vijayabaskar.nlauncher.files.fileDateLabel
import com.vijayabaskar.nlauncher.files.formatFileSize
import com.vijayabaskar.nlauncher.files.isPicture
import com.vijayabaskar.nlauncher.localsearch.ContextPermissionChecker
import com.vijayabaskar.nlauncher.localsearch.RelativeDayWords
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.ResultCaps
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.SearchProvider
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.search
import com.vijayabaskar.nlauncher.ui.tags.MarkedItemLookup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

// The contacts, calendar and files sources as search providers: each reads with its source, ranks
// with its own rules and hands back rows in that order.

/** Every match: the sources read and rank them all anyway, so counting them costs nothing; only the rows shown are made. */
private const val ALL_MATCHES = Int.MAX_VALUE

/** The first [cap] of these matches, best first, as rows, with how many there are in all. */
private fun <T> List<T>.rankedRows(cap: Int, toRow: (T) -> LauncherResult): ProviderOutput.Ranked<LauncherResult> =
    ProviderOutput.Ranked(take(cap).map(toRow), total = size)

private const val TAG = "LocalSearch"

/**
 * Contacts from an in-memory [ContactIndex], read once and again only when the address book
 * changes, so a keystroke never reads the contacts provider. The index starts watching the
 * provider after its first read, which needs the permission; [close] stops watching.
 */
internal class ContactsSearchProvider(context: Context) : SearchProvider<LauncherResult>, MarkedItemLookup, AutoCloseable {
    override val id = SearchProviderId.Contacts

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val permissions = ContextPermissionChecker(appContext)
    private val source = ContactSource(appContext.contentResolver, permissions)
    private val observing = AtomicBoolean(false)
    private val index = ContactIndex(scope) { source.readAll()?.also { observeChanges() } }
    private val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) = index.invalidate()
    }

    init {
        // Read ahead when access is already granted, so the first search does not wait on it.
        if (permissions.isGranted(Manifest.permission.READ_CONTACTS)) scope.launch { index.contacts() }
    }

    override suspend fun search(query: String): ProviderOutput<LauncherResult> = search(query, ResultCaps.Mixed)

    override suspend fun search(query: String, caps: ResultCaps): ProviderOutput<LauncherResult> {
        val contacts = index.contacts()
        return withContext(Dispatchers.Default) {
            rankContacts(contacts, query, ALL_MATCHES).rankedRows(caps.contacts) { contact ->
                ContactResult(contact.toItem(appContext.resources), titleHighlights(contact.displayName, query))
            }
        }
    }

    override suspend fun lookUp(keys: List<ResultKey>): List<ProviderResult> {
        val wanted = keys.mapTo(HashSet()) { key -> key.value }
        return index.contacts().filter { contact -> contact.lookupKey in wanted }.map { contact -> ContactResult(contact.toItem(appContext.resources)) }
    }

    private fun observeChanges() {
        if (!observing.compareAndSet(false, true)) return
        try {
            appContext.contentResolver.registerContentObserver(ContactsContract.AUTHORITY_URI, true, observer)
        } catch (refused: SecurityException) {
            // Only reached after a read succeeded, so only if access was taken back in between.
            Log.w(TAG, "Contacts observer refused: ${refused.javaClass.name}")
            observing.set(false)
        }
    }

    override fun close() {
        if (observing.getAndSet(false)) appContext.contentResolver.unregisterContentObserver(observer)
        scope.cancel()
    }
}

/** Events around today, read for each query; the calendar provider prefilters by title. */
internal class CalendarSearchProvider(context: Context) : SearchProvider<LauncherResult>, MarkedItemLookup {
    override val id = SearchProviderId.Calendar

    private val appContext = context.applicationContext
    private val source = CalendarSource(appContext.contentResolver, ContextPermissionChecker(appContext))

    override suspend fun search(query: String): ProviderOutput<LauncherResult> = search(query, ResultCaps.Mixed)

    override suspend fun search(query: String, caps: ResultCaps): ProviderOutput<LauncherResult> {
        val events = source.search(query, ALL_MATCHES)
        val labels = DetailLabels.of(appContext)
        val now = Instant.now()
        return events.rankedRows(caps.events) { event -> EventResult(event.toItem(labels, now), titleHighlights(event.title, query)) }
    }

    override suspend fun lookUp(keys: List<ResultKey>): List<ProviderResult> {
        val occurrences = keys.mapNotNull { key -> eventOccurrenceOf(key.value) }
        val labels = DetailLabels.of(appContext)
        val now = Instant.now()
        return source.occurrences(occurrences).map { event -> EventResult(event.toItem(labels, now)) }
    }
}

/** Files MediaStore indexes, read for each query; only what the user allowed. Pictures come apart from other files. */
internal class FilesSearchProvider(context: Context) : SearchProvider<LauncherResult>, MarkedItemLookup {
    override val id = SearchProviderId.Files

    private val appContext = context.applicationContext
    private val source = FileSource(appContext.contentResolver, ContextPermissionChecker(appContext))

    override suspend fun search(query: String): ProviderOutput<LauncherResult> = search(query, ResultCaps.Mixed)

    override suspend fun search(query: String, caps: ResultCaps): ProviderOutput<LauncherResult> {
        val (pictures, others) = source.search(query, ALL_MATCHES).partition { file -> file.kind.isPicture }
        val labels = DetailLabels.of(appContext)
        val now = Instant.now()
        val toRow = { file: LocalFile -> FileResult(file.toItem(labels, now), titleHighlights(file.name, query)) }
        return ProviderOutput.Split(listOf(pictures.rankedRows(caps.photos, toRow), others.rankedRows(caps.files, toRow)))
    }

    override suspend fun lookUp(keys: List<ResultKey>): List<ProviderResult> {
        // Keyed by MediaStore id; each row keeps the URI it was marked by, so it matches its key.
        val markedUris = keys.mapNotNull { key -> key.value.substringAfterLast('/').toLongOrNull()?.let { id -> id to key.value } }.toMap()
        val labels = DetailLabels.of(appContext)
        val now = Instant.now()
        return source.byIds(markedUris.keys).mapNotNull { file ->
            val uri = markedUris[file.id] ?: return@mapNotNull null
            FileResult(file.toItem(labels, now).copy(contentUri = uri))
        }
    }
}

/** The event id and begin an event's key value holds, `<eventId>@<beginMs>`; see [EventResult.key]. */
private fun eventOccurrenceOf(keyValue: String): Pair<Long, Long>? {
    val eventId = keyValue.substringBefore('@').toLongOrNull() ?: return null
    val beginMs = keyValue.substringAfter('@', missingDelimiterValue = "").toLongOrNull() ?: return null
    return eventId to beginMs
}

/**
 * What a row's second line is written with, read on each search, so a change of language or
 * clock format shows on the next keystroke.
 */
private class DetailLabels(
    val locale: Locale,
    val zone: ZoneId,
    val is24Hour: Boolean,
    val days: RelativeDayWords,
    val sizeUnits: List<String>,
    val pairFormat: (String, String) -> String,
) {
    companion object {
        fun of(context: Context): DetailLabels {
            val resources = context.resources
            return DetailLabels(
                locale = resources.configuration.locales[0],
                zone = Clock.systemDefaultZone().zone,
                is24Hour = DateFormat.is24HourFormat(context),
                days = RelativeDayWords(
                    today = resources.getString(R.string.relative_day_today),
                    tomorrow = resources.getString(R.string.relative_day_tomorrow),
                    yesterday = resources.getString(R.string.relative_day_yesterday),
                ),
                sizeUnits = SIZE_UNITS.map(resources::getString),
                pairFormat = { first, second -> resources.getString(R.string.provider_detail_pair, first, second) },
            )
        }

        private val SIZE_UNITS = listOf(
            R.string.file_size_unit_bytes,
            R.string.file_size_unit_kilobytes,
            R.string.file_size_unit_megabytes,
            R.string.file_size_unit_gigabytes,
            R.string.file_size_unit_terabytes,
        )
    }
}

internal fun Contact.toItem(resources: Resources): ContactItem {
    val numbers = phonesPrimaryFirst.map { phone -> ContactNumber(phone.number, phone.typeName(resources)) }
    return ContactItem(
        lookupKey = lookupKey,
        lookupUri = lookupUri.toString(),
        name = displayName,
        phones = numbers.map(ContactNumber::number),
        emails = emails,
        photoUri = photoThumbnailUri,
        numbers = numbers,
        hasDefaultNumber = hasDefaultPhone,
    )
}

/** The number's type as the contacts app names it, or the user's own word for it; null when it has neither. */
private fun ContactPhone.typeName(resources: Resources): String? {
    val written = label?.trim().orEmpty()
    // A custom type with no word would come back as the word "Custom", which tells nobody anything.
    if (type == null || (type == Phone.TYPE_CUSTOM && written.isEmpty())) return null
    return Phone.getTypeLabel(resources, type, written).toString()
}

private fun CalendarEvent.toItem(labels: DetailLabels, now: Instant): EventItem {
    val time = eventTimeLabel(this, now, labels.zone, labels.locale, labels.is24Hour, labels.days)
    return EventItem(
        eventId = eventId,
        title = title,
        beginMs = begin.toEpochMilli(),
        endMs = end.toEpochMilli(),
        allDay = isAllDay,
        detail = location?.let { place -> labels.pairFormat(time, place) } ?: time,
        colorArgb = color,
        place = location,
    )
}

private fun LocalFile.toItem(labels: DetailLabels, now: Instant): FileItem {
    val size = sizeBytes?.let { bytes -> formatFileSize(bytes, labels.locale, labels.sizeUnits) }
    val date = modified?.let { changed -> fileDateLabel(changed, now, labels.zone, labels.locale, labels.is24Hour, labels.days) }
    return FileItem(
        contentUri = contentUri.toString(),
        name = name,
        mimeType = mimeType,
        detail = if (size != null && date != null) labels.pairFormat(size, date) else size ?: date,
        kind = kind,
        sizeLabel = size,
        dateLabel = date,
        durationMs = durationMs,
    )
}

/**
 * Where [query] shows in [title], marked the way app rows are. The source's own rules decided the
 * row is a match; this only finds what to mark, so a row found by a number or a place has none.
 */
private fun titleHighlights(title: String, query: String): List<IntRange> =
    search(listOf(SearchCandidate(Unit, id = "", label = title)), query, UsageHistory(), nowMs = 0L)
        .firstOrNull()?.labelHighlights.orEmpty()
