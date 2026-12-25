package com.vijayabaskar.nlauncher.notes

import com.vijayabaskar.nlauncher.notes.text.toMarkdown
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteRulesTest {
    private fun note(text: String, id: String = text, editedAt: Long = 0) = Note(id, text, editedAt)

    private fun found(query: String, vararg texts: String, limit: Int = 10) =
        searchNotes(texts.map { text -> note(text) }, query, limit).map { match -> match.note.text }

    @Test
    fun titleAndSnippetAreTheFirstLinesWithWordsAndNoMarks() {
        val note = note("\n![](images/a.jpg)\n## **Shopping**\n\n- [ ] Milk\nEggs")

        assertEquals("Shopping", note.title)
        assertEquals("Milk", note.snippet)
        assertNull(note("Milk").snippet)
    }

    @Test
    fun aNoteOfOnlySpacesAndMarksIsBlankButAPictureIsNot() {
        for (blank in listOf("", " \n", "- [ ] ", "# \n- ")) assertTrue(blank, note(blank).isBlank)
        for (kept in listOf("a", "- [ ] a", "😀", "![](images/a.jpg)", "?")) assertFalse(kept, note(kept).isBlank)
    }

    @Test
    fun editsReplaceAndRemoveNotesNewestFirst() {
        val notes = listOf(note("a", editedAt = 3), note("b", editedAt = 2), note("c", editedAt = 1))

        val edited = notes.withEdits(mapOf("a" to null, "c" to note("c!", "c", 9), "d" to note(" ", "d", 10)))

        assertEquals(listOf("c!", "b"), edited.map(Note::text))
    }

    @Test
    fun searchReadsTheWordsAndNotTheMarks() {
        assertEquals(listOf("a **bo**ld word"), found("bold", "a **bo**ld word", "bo ld"))
        assertEquals(emptyList<String>(), found("**", "**bold**"))
        assertEquals(listOf("Crème brûlée"), found("BRULEE creme", "Crème brûlée", "creme"))
        assertEquals(listOf("milk", "Trip\nmilk"), found("milk", "Trip\nmilk", "milk"))
        assertEquals(emptyList<String>(), found(" ", "milk"))
        assertEquals(1, found("a", "a", "a b", limit = 1).size)
        assertEquals("pack milk", searchNotes(listOf(note("Trip\ntickets\n- [ ] pack milk")), "milk", 1).single().snippet)
    }

    @Test
    fun fileNamesHoldNoSignsAFileSystemRefuses() {
        assertEquals("a b c", exportName("a/b:c?", "Note"))
        assertEquals("Note", exportName(" /.. ", "Note"))
        assertEquals(60, exportName("x".repeat(200), "Note").length)
    }

    @Test
    fun notesFromBeforeMarkdownKeepEveryLetterAndTick() {
        val old = "Shop\n[ ] Milk\n[x] Eggs\nC:\\dir and \\* sign\n  [ ] not a box"

        val migrated = note(migratedText(old))

        assertEquals("Shop\nMilk\nEggs\nC:\\dir and \\* sign\n  [ ] not a box", migrated.doc.text)
        assertEquals("Shop\n- [ ] Milk\n- [x] Eggs", migrated.doc.toMarkdown().lines().take(3).joinToString("\n"))
    }

    @Test
    fun aDeletedNoteNeedsTwoStartsADayApartToGo() {
        val day = TimeUnit.DAYS.toMillis(1)
        val deleted = note("a").copy(deletedAt = 5 * day)

        assertEquals(deleted, deleted.atStart(35 * day - 1))
        val due = deleted.atStart(35 * day)!!
        assertEquals(35 * day, due.dueSince)
        assertEquals(due, due.atStart(36 * day - 1))
        assertNull(due.atStart(36 * day))
        // The clock was wrong once, and is right again.
        assertEquals(deleted, due.atStart(6 * day))
        assertEquals(note("a"), note("a").atStart(Long.MAX_VALUE))
        assertEquals(note("a").copy(tornAt = 0), note("a").copy(tornAt = 0).atStart(Long.MAX_VALUE))
    }

    @Test
    fun aNotePutBackIsAsBeforeItWasTaken() {
        assertEquals(note("a"), note("a").copy(tornAt = 1, deletedAt = 2, dueSince = 3).onPad())
        assertEquals(listOf(true, false, false), listOf(note("a"), note("a").copy(tornAt = 1), note("a").copy(deletedAt = 1)).map(Note::isOnPad))
    }

    @Test
    fun daysLeftCountDownFromThirtyToOne() {
        val day = TimeUnit.DAYS.toMillis(1)
        assertEquals(listOf(30, 30, 29, 1, 1), listOf(-day, 0, day, 29 * day, 90 * day).map { ago -> daysLeft(0, ago) })
    }

    @Test
    fun agesAreToldAsPeopleSayThem() {
        val zone = ZoneId.of("Europe/Amsterdam")
        // A Wednesday, just after midnight.
        val now = LocalDateTime.of(2026, 3, 18, 0, 30).atZone(zone)
        val told = listOf(-1L, 0, 1, 2, 6, 7, 29, 30, 364, 365, 800).map { days -> ageOf(now.minusDays(days).toInstant().toEpochMilli(), now.toInstant().toEpochMilli(), zone) }

        assertEquals(
            listOf(
                AgeUnit.Today to 0, AgeUnit.Today to 0, AgeUnit.Yesterday to 1, AgeUnit.Weekday to 2, AgeUnit.Weekday to 6, AgeUnit.Weeks to 1,
                AgeUnit.Weeks to 4, AgeUnit.Months to 1, AgeUnit.Months to 12, AgeUnit.Years to 1, AgeUnit.Years to 2,
            ),
            told.map { age -> age.unit to age.count },
        )
        assertEquals(DayOfWeek.MONDAY, told[3].day)
        // An hour ago can be yesterday.
        assertEquals(AgeUnit.Yesterday, ageOf(now.minusHours(1).toInstant().toEpochMilli(), now.toInstant().toEpochMilli(), zone).unit)
    }

    @Test
    fun aCardSaysTheLineThatMatches() {
        val note = note("# Trip\n- [x] Book the train\n\n**Pack**\nAsk the hotel whether they keep bags after noon")

        assertEquals("Book the train · Pack · Ask the hotel whether they keep bags after noon", note.peek(""))
        assertEquals("Book the train", note.peek("Train"))
        val far = note.peek("noon")
        assertTrue(far, far.startsWith("…") && far.endsWith("after noon"))
        assertEquals("the line with most of the words", "Ask the hotel whether they keep bags after noon", note.peek("the hotel").removePrefix("…"))
    }

    @Test
    fun everyWordThatIsSearchedForIsLit() {
        fun lit(text: String, query: String) = matchesIn(text, query).map(text::substring)

        assertEquals(listOf("noon"), lit("after noon", " NOON tea"))
        assertEquals(emptyList<String>(), lit("noon", " "))
        assertEquals(listOf("Café", "crème", "café"), lit("Café, crème, café", "creme CAFE"))
        assertEquals("they may overlap", listOf("noonday"), lit("noonday", "noon onday"))
    }
}
