package com.vijayabaskar.nlauncher.notes

import com.vijayabaskar.nlauncher.notes.text.LineKind
import com.vijayabaskar.nlauncher.notes.text.NoteDoc
import com.vijayabaskar.nlauncher.notes.text.NoteLine
import com.vijayabaskar.nlauncher.notes.text.findMatches
import com.vijayabaskar.nlauncher.notes.text.readMarkdown
import com.vijayabaskar.nlauncher.notes.text.toMarkdown
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable

/**
 * One note, stored as Markdown. With [tornAt] it was torn off the pad, and is kept until it is put back or
 * deleted. With [deletedAt] it waits in Recently deleted, and [dueSince] is the first start that found its time
 * there up. Times are in milliseconds.
 */
@Serializable
data class Note(
    val id: String,
    val text: String,
    val editedAt: Long,
    val openedAt: Long = editedAt,
    val pinned: Boolean = false,
    val deletedAt: Long? = null,
    val tornAt: Long? = null,
    val dueSince: Long? = null,
) {
    /** Whether it is one of the pad's pages: not torn off and not deleted. */
    val isOnPad: Boolean get() = tornAt == null && deletedAt == null

    /** Read once, when something asks for it. */
    internal val doc: NoteDoc by lazy(LazyThreadSafetyMode.PUBLICATION) { readMarkdown(text) }
}

/** The first line that says something. Empty for a note that is only a picture. */
val Note.title: String get() = doc.title

internal val NoteDoc.title: String get() = wordLines().firstOrNull().orEmpty()

/** The next line that says something. */
val Note.snippet: String? get() = doc.wordLines().drop(1).firstOrNull()

/** A note that says nothing is never stored. */
val Note.isBlank: Boolean
    get() = text.none(Char::isLetterOrDigit) && doc.images.isEmpty() && doc.wordLines().none()

private fun NoteDoc.wordLines(): Sequence<String> =
    lines.asSequence().filterNot { line -> line.kind is LineKind.Image }.map(NoteLine::text).map(String::trim).filter(String::isNotEmpty)

/** These notes with [edits] applied, newest edit first. An edit is a note's new state, or null when it is gone for good. */
fun List<Note>.withEdits(edits: Map<String, Note?>): List<Note> =
    (filterNot { note -> note.id in edits } + edits.values.filterNotNull().filterNot(Note::isBlank))
        .sortedByDescending(Note::editedAt)

data class NoteMatch(val note: Note, val snippet: String?)

/**
 * The [limit] best of [notes] (newest first) holding every word of [query], in any order and ignoring
 * case and accents. Notes whose title holds them all come first.
 */
fun searchNotes(notes: List<Note>, query: String, limit: Int): List<NoteMatch> {
    val words = query.words()
    if (words.isEmpty()) return emptyList()
    val (byTitle, byText) = notes
        .filter { note -> note.doc.text.folded().let { text -> words.all(text::contains) } }
        .partition { note -> note.title.folded().let { title -> words.all(title::contains) } }
    return (byTitle + byText).take(limit).map { note ->
        val matched = note.doc.wordLines().drop(1).firstOrNull { line -> line.folded().let { folded -> words.any(folded::contains) } }
        NoteMatch(note, matched ?: note.snippet)
    }
}

/** Whether [label] holds every word of [query]. An empty query matches all. */
internal fun matchesWords(label: String, query: String): Boolean = label.folded().let { folded -> query.words().all(folded::contains) }

private fun String.words(): List<String> = folded().split(' ', '\n', '\t').filter(String::isNotEmpty)

private val CombiningMarks = Regex("\\p{Mn}+")

private fun String.folded(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(CombiningMarks, "").lowercase(Locale.ROOT)

/** Back on the pad, from Torn off or Recently deleted. */
fun Note.onPad(): Note = copy(tornAt = null, deletedAt = null, dueSince = null)

const val TRASH_DAYS = 30

private val Day = TimeUnit.DAYS.toMillis(1)

/**
 * What becomes of a note as the app starts: itself, or null when it goes for good. That takes two starts, a
 * day or more apart, that both find its [TRASH_DAYS] up, so a clock that was wrong once erases nothing.
 */
fun Note.atStart(now: Long): Note? {
    val isDue = deletedAt != null && now - deletedAt >= TRASH_DAYS * Day
    return when {
        !isDue -> if (dueSince == null) this else copy(dueSince = null)
        dueSince == null || dueSince > now -> copy(dueSince = now)
        now - dueSince >= Day -> null
        else -> this
    }
}

/** How many of its [TRASH_DAYS] a note deleted at [deletedAt] has left. */
fun daysLeft(deletedAt: Long, now: Long): Int = (TRASH_DAYS - (now - deletedAt) / Day).coerceIn(1, TRASH_DAYS.toLong()).toInt()

enum class AgeUnit { Today, Yesterday, Weekday, Weeks, Months, Years }

/** How long ago something was, as people say it: "yesterday", "on Monday", "5 months ago". */
data class Age(val unit: AgeUnit, val count: Int, val day: DayOfWeek)

fun ageOf(then: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Age {
    val date = Instant.ofEpochMilli(then).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(date, Instant.ofEpochMilli(now).atZone(zone).toLocalDate()).toInt()
    val (unit, count) = when {
        days < 1 -> AgeUnit.Today to 0
        days == 1 -> AgeUnit.Yesterday to 1
        days < 7 -> AgeUnit.Weekday to days
        days < 30 -> AgeUnit.Weeks to days / 7
        days < 365 -> AgeUnit.Months to days / 30
        else -> AgeUnit.Years to days / 365
    }
    return Age(unit, count, date.dayOfWeek)
}

/** Where the words of [query] are in [text], for lighting them: in order and apart, whatever the case and accents. */
fun matchesIn(text: String, query: String): List<IntRange> {
    val lit = mutableListOf<IntRange>()
    for (match in query.words().flatMap { word -> findMatches(text, word) }.sortedBy(IntRange::first)) {
        val last = lit.lastOrNull()
        if (last != null && match.first <= last.last) lit[lit.lastIndex] = last.first..maxOf(last.last, match.last) else lit += match
    }
    return lit
}

/** [text] from just before its first match with [query], when that is so far in that it would be cut off. */
fun nearMatch(text: String, query: String): String {
    val at = matchesIn(text, query).firstOrNull()?.first ?: return text
    return if (at <= NEAR) text else "…" + text.substring(text.lastIndexOf(' ', at - 8) + 1)
}

private const val NEAR = 22

/** What a card says under its title: the line that holds most words of [query], or else the note's words in a row. */
fun Note.peek(query: String): String {
    val lines = doc.wordLines().drop(1)
    val wanted = query.words()
    fun matched(line: String): Int = line.folded().let { folded -> wanted.count(folded::contains) }
    val best = if (wanted.isEmpty()) null else lines.maxByOrNull(::matched)?.takeIf { line -> matched(line) > 0 }
    if (best != null) return nearMatch(best, query).take(MAX_PEEK)
    val words = StringBuilder()
    for (line in lines) {
        if (words.isNotEmpty()) words.append(" · ")
        words.append(line)
        if (words.length > MAX_PEEK) break
    }
    return words.take(MAX_PEEK).toString()
}

/** More than a card has room for. */
private const val MAX_PEEK = 400

private val ImagePath = Regex("images/[A-Za-z0-9._-]+")

/** Every picture this note may show. A path that is only written out counts too, so none is removed by mistake. */
val Note.imagePaths: Set<String> get() = ImagePath.findAll(text).mapTo(mutableSetOf(), MatchResult::value)

/** The note's title as a file name, without the signs that file systems refuse. */
fun exportName(title: String, fallback: String): String =
    title.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), " ").trim(' ', '.').take(60).trim().ifEmpty { fallback }

/**
 * A note from before Markdown, as Markdown. Every sign showed as it was typed then, but for the two checkbox marks,
 * so each line is plain words and the writer escapes what would now be read as more.
 */
internal fun migratedText(text: String): String = NoteDoc(
    text.replace("\r\n", "\n").replace('\r', '\n').split('\n').map { line ->
        when {
            line.startsWith("[ ] ") -> NoteLine(line.drop(4), LineKind.Task(done = false))
            line.startsWith("[x] ") -> NoteLine(line.drop(4), LineKind.Task(done = true))
            else -> NoteLine(line)
        }
    },
).toMarkdown()
