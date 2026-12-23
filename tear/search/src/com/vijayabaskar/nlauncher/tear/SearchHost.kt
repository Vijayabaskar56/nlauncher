package com.vijayabaskar.nlauncher.tear

import com.vijayabaskar.nlauncher.calendar.CalendarEvent
import com.vijayabaskar.nlauncher.calendar.rankEvents
import com.vijayabaskar.nlauncher.commands.ExchangeRates
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.classifyQuery
import com.vijayabaskar.nlauncher.commands.commandsFor
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.commands.quickActionsFor
import com.vijayabaskar.nlauncher.commands.webSearch
import com.vijayabaskar.nlauncher.contacts.Contact
import com.vijayabaskar.nlauncher.contacts.ContactPhone
import com.vijayabaskar.nlauncher.contacts.PhoneKind
import com.vijayabaskar.nlauncher.contacts.rankContacts
import com.vijayabaskar.nlauncher.files.LocalFile
import com.vijayabaskar.nlauncher.files.MediaCollection
import com.vijayabaskar.nlauncher.files.rankFiles
import com.vijayabaskar.nlauncher.localsearch.LocalQuery
import com.vijayabaskar.nlauncher.search.FoldedText
import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.SearchMatch
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.recordingLaunch
import com.vijayabaskar.nlauncher.search.search
import dev.tear.host.HostError
import dev.tear.host.TearHostApp
import dev.tear.host.json.JsonObject
import dev.tear.host.json.JsonValue
import dev.tear.host.json.asInt
import dev.tear.host.json.asString
import dev.tear.host.json.jsonInt
import dev.tear.host.json.jsonObj
import dev.tear.host.json.jsonStr
import java.lang.management.ManagementFactory
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Text tear's JSON cannot carry or a trace cannot show, by the name the model types it with. */
internal val NAMED_PIECES: Map<String, String> = mapOf(
    "<high surrogate>" to "\uD83D",
    "<low surrogate>" to "\uDE00",
    "<nbsp>" to "\u00A0",
    "<accent>" to "\u0301",
    "<joiner>" to "\u200D",
    "<right to left>" to "\u202E",
    "<newline>" to "\n",
    "<tab>" to "\t",
)

/** What a phone gives search a fresh keystroke: well under a frame's worth is normal, a second is a hang. */
private const val HANG_NANOS = 1_000_000_000L

/** No bigger than a coroutine worker's stack on Android, so recursion that would overflow there does here. */
private const val WORKER_STACK_BYTES = 512L * 1024

/**
 * Search as the app runs it on every keystroke: what is typed, the things it can find and what was
 * opened before. Each action changes one of them and then runs every rule search runs.
 */
class SearchHost : TearHostApp {
    private val today = LocalDate.of(2026, 12, 20)
    private val now = today.atStartOfDay(ZoneOffset.UTC).toInstant()
    private val rates = ExchangeRates(today, mapOf("USD" to BigDecimal("1.07"), "GBP" to BigDecimal("0.85"), "JPY" to BigDecimal("172.87")))

    private var query = ""
    private var history = UsageHistory()
    private var clock = 0L
    private val apps = mutableListOf(candidate("app0", "Maps"), candidate("app1", "Notes+"))
    private val contacts = mutableListOf<Contact>()
    private val files = mutableListOf<LocalFile>()
    private val events = mutableListOf<CalendarEvent>()

    val length: Int get() = query.length

    override fun act(action: JsonValue): JsonValue {
        val a = action as? JsonObject ?: throw HostError.defect("action is not an object")
        fun text(key: String) = (a[key]?.asString ?: throw HostError.defect("no $key")).let { name -> NAMED_PIECES[name] ?: name }
        when (val op = a["op"]?.asString) {
            "type" -> query += text("piece")
            "typeMany" -> query += text("piece").repeat(a["times"]?.asInt ?: 1)
            "paste" -> query = text("text")
            "backspace" -> query = query.dropLast(1)
            "clear" -> query = ""
            "addApp" -> apps += candidate("app${apps.size}", text("name"))
            "addContact" -> contacts += contact(contacts.size + 1L, text("name"), text("number"))
            "addFile" -> files += LocalFile(files.size + 1L, text("name"), null, null, null, MediaCollection.Other)
            "addEvent" -> events += event(events.size + 1L, text("name"))
            "open" -> {
                clock += 1_000
                val found = search(apps, query, history, clock)
                if (found.isNotEmpty()) history = history.recordingLaunch(found[(a["row"]?.asInt ?: 0) % found.size].item, query, clock)
            }
            else -> throw HostError.defect("unknown op $op")
        }
        return keystroke()
    }

    override fun observe(): JsonValue = jsonObj("typed" to jsonInt(query.length))

    /** One pass of everything a keystroke runs, on a stack as small as a worker's. */
    private fun keystroke(): JsonValue {
        var stage = ""
        var thrown: Throwable? = null
        var broken = ""
        var slowest = ""
        val threads = ManagementFactory.getThreadMXBean()
        fun <T> step(name: String, block: () -> T): T {
            stage = name
            val before = threads.currentThreadCpuTime
            return block().also { if (threads.currentThreadCpuTime - before > HANG_NANOS) slowest = name }
        }
        val worker = Thread(null, {
            try {
                step("commands") { commandsFor(query, rates = rates, defaultCurrency = "USD") }
                val kind = step("classify") { classifyQuery(query, today) }
                val web = step("web") { webSearch(query, SearchEngine.Google, emptyList()) }
                if (kind != null) step("quickActions") { quickActionsFor(query, kind, defaultQuickActionOrder, web, ZoneOffset.UTC) }
                val matches = step("apps") { search(apps, query, history, clock) }
                broken = brokenHighlight(matches).orEmpty()
                step("contacts") { rankContacts(contacts, query, limit = 5) }
                step("files") { rankFiles(files, query, limit = 5) }
                step("events") { rankEvents(events, query, now, ZoneOffset.UTC, limit = 5) }
                stage = "find by own name"
                if (broken.isEmpty()) broken = lostByName().orEmpty()
            } catch (error: Throwable) {
                thrown = error
            }
        }, "keystroke", WORKER_STACK_BYTES)
        worker.start()
        worker.join()
        return jsonObj(
            "crash" to jsonStr(thrown?.let { error -> "$stage: ${error.javaClass.simpleName}: ${error.message.orEmpty().filter { it.code in 32..126 }.take(120)} at ${where(error)}" }.orEmpty()),
            "slow" to jsonStr(slowest),
            "broken" to jsonStr(broken),
        )
    }

    /** A row draws its highlights as spans over the label, and a span outside it throws. */
    private fun brokenHighlight(matches: List<SearchMatch<String>>): String? {
        for (match in matches) {
            val label = apps.first { app -> app.id == match.item }.label
            val bad = match.labelHighlights.firstOrNull { range -> range.isEmpty() || range.first < 0 || range.last > label.lastIndex }
            if (bad != null) return "highlight $bad is outside a label of ${label.length}"
        }
        return null
    }

    /** Typing the whole name of a thing finds it. */
    private fun lostByName(): String? {
        apps.lastOrNull()?.takeIf { app -> hasLetters(app.label) }?.let { app ->
            if (search(apps, app.label, UsageHistory(), 0).none { it.item == app.id }) return "app not found by its name"
        }
        contacts.lastOrNull()?.takeIf { contact -> hasLetters(contact.displayName) }?.let { contact ->
            if (contact !in rankContacts(contacts, contact.displayName, limit = contacts.size)) return "contact not found by its name"
        }
        files.lastOrNull()?.takeIf { file -> hasLetters(file.name) && !file.name.startsWith('.') }?.let { file ->
            if (file !in rankFiles(files, file.name, limit = files.size)) return "file not found by its name"
        }
        return null
    }

    private fun hasLetters(name: String): Boolean = LocalQuery.of(name) != null && FoldedText.of(name).text.isNotBlank()

    private fun where(error: Throwable): String =
        error.stackTrace.firstOrNull { frame -> frame.className.startsWith("com.vijayabaskar") }?.let { frame -> "${frame.fileName}:${frame.lineNumber}" }.orEmpty()

    private fun candidate(id: String, label: String) = SearchCandidate(item = id, id = id, label = label)

    private fun contact(id: Long, name: String, number: String) = Contact(
        id = id,
        lookupKey = "contact$id",
        displayName = name,
        photoThumbnailUri = null,
        phones = if (number.isEmpty()) emptyList() else listOf(ContactPhone(number, PhoneKind.Mobile)),
        emails = emptyList(),
        nicknames = emptyList(),
    )

    private fun event(id: Long, title: String): CalendarEvent {
        val begin: Instant = now.plus(Duration.ofHours(id))
        return CalendarEvent(id, 1, title, null, null, begin, begin, isAllDay = false, color = null)
    }
}
