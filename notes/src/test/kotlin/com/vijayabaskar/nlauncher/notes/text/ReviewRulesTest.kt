package com.vijayabaskar.nlauncher.notes.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRulesTest {
    private fun editor(markdown: String, start: Int, end: Int = start) = EditorState(readMarkdown(markdown), start, end)

    private fun EditorState.type(text: String): EditorState = text.fold(this) { state, letter ->
        state.typed(state.start, state.end, letter.toString()).let { it.shortcut() ?: it }
    }

    private fun roundTrips(doc: NoteDoc) =
        assertEquals(doc.toMarkdown(), doc.lines.map(NoteLine::withMarksOnWords), readMarkdown(doc.toMarkdown()).lines)

    @Test
    fun blankItemTextSurvivesStorage() {
        for (markdown in listOf("- ", "1. ", "- [ ] ", "# ", "> ")) {
            roundTrips(readMarkdown(markdown))
        }
    }

    @Test
    fun replacingAnEmojiWithItsNeighbourKeepsThePairTogether() {
        val bold = editor("**😀**", 0, 2).typed(0, 2, "😁")
        assertEquals(1, bold.doc.lines[0].pieces().size)
        roundTrips(bold.doc)
    }

    @Test
    fun aShortcutInsideALinkKeepsTheLink() {
        val state = editor("[x**bold*](https://a.b)", 7).type("*")
        assertTrue(state.doc.toMarkdown(), state.doc.lines[0].styles.all { it.link == "https://a.b" })
    }

    @Test
    fun typingAListMarkBeforeExistingWordsKeepsThem() {
        val state = editor("words", 0).type("- ")
        assertEquals("- words", state.doc.toMarkdown())
    }

    @Test
    fun aDashAndSpaceTypedInTheMiddleOfALineChangesNothing() {
        assertEquals("a - b", editor("", 0).type("a - b").doc.lines.single().text)
    }

    @Test
    fun aDunderTypedInsideBackticksStaysInTheCode() {
        assertEquals("`__name__`", editor("", 0).type("`__name__`").doc.toMarkdown())
    }

    @Test
    fun underscoresTypedInAnAddressStay() {
        assertEquals("https://a.b/_x_", editor("", 0).type("https://a.b/_x_").doc.lines.single().text)
    }

    @Test
    fun aListItemHoldingALineSeparatorStaysAListItem() {
        for (kind in listOf(LineKind.Bullet, LineKind.Task(false), LineKind.Numbered(1), LineKind.Heading(1))) {
            roundTrips(NoteDoc(listOf(NoteLine("a\u2028b", kind))))
        }
    }

    @Test
    fun typingBetweenNestedItemsKeepsWhatIsStored() {
        roundTrips(editor("- a\n\n    - b", 2).type("x").doc)
    }

    @Test
    fun theItemAfterTheLargestNumberStaysAnItem() {
        roundTrips(editor("999999999. a", 1).typed(1, 1, "\n").doc)
    }

    @Test
    fun aKeyboardCommittingAWordWithItsEnterCarriesTheListOn() {
        assertEquals("- ab\n- ", editor("- a", 1).typed(1, 1, "b\n").doc.toMarkdown())
    }

    @Test
    fun findDoesNotMatchAnotherHangulSyllable() {
        assertEquals(emptyList<IntRange>(), findMatches("\uAC70", "\uAC00"))
    }

    @Test
    fun pastedLinesAreSearchedAsOne() {
        assertEquals("milk eggs bread", "milk\neggs\r\n\nbread".onOneLine())
    }

    @Test
    fun longLinesAreQuick() {
        val slow = mutableListOf<String>()
        fun timed(name: String, work: () -> Unit) {
            val started = System.nanoTime()
            val result = runCatching(work)
            val took = (System.nanoTime() - started) / 1_000_000
            println("$name ${took}ms ${result.exceptionOrNull()}")
            if (took > 500 || result.isFailure) slow += "$name ${took}ms ${result.exceptionOrNull()?.javaClass}"
        }
        for ((name, text) in listOf(
            "words" to "word ".repeat(10_000), "stars" to "* a ".repeat(12_500), "signs" to "a*".repeat(25_000),
            "open bracket" to "[" + "a](".repeat(16_000), "underline" to "<u>" + "a".repeat(50_000) + "</u>",
            "parens" to "[a](" + "a".repeat(50_000),
        )) {
            val state = EditorState(NoteDoc(listOf(NoteLine(text))), text.length)
            timed("$name shortcut") { state.shortcut() }
            timed("$name write") { state.doc.toMarkdown() }
            timed("$name find") { findMatches(text, "a") }
        }
        val many = EditorState(NoteDoc(List(2_500) { NoteLine("some words here xx", LineKind.Numbered(it + 1)) }), 10)
        timed("type in long list") { many.typed(10, 10, "q").doc.toMarkdown() }
        timed("enter in long list") { many.typed(18, 18, "\n").doc.toMarkdown() }
        timed("indent all") { many.select(0, many.doc.text.length).indented() }
        assertTrue(slow.toString(), slow.isEmpty())
    }

    @Test
    fun aKeyboardEditNeverThrowsOnAnyRange() {
        val doc = readMarkdown("a\n![](images/p.jpg)\n- b\n```\nc\n```\n![](images/p.jpg)")
        val failures = mutableListOf<String>()
        for (from in 0..doc.text.length) for (to in from..doc.text.length) for (text in listOf("", "x", "\n", "x\ny", "- ")) {
            val result = runCatching {
                val state = EditorState(doc, from, to).typed(from, to, text)
                roundTrips(state.doc)
                assertTrue("caret ${state.start}", state.start in 0..state.doc.text.length)
                assertTrue("image", state.doc.lines.all { (it.kind is LineKind.Image) == (it.text == IMAGE_CHARACTER) })
            }
            result.exceptionOrNull()?.let { failures += "$from..$to ${text.replace("\n", "\\n")}: ${it.message}" }
        }
        assertTrue(failures.take(10).joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun wholeLinesKeepWhatTheyAreWhereverTheyGo() {
        val lines = Fragment.ofSelection(editor("a\n# b\n- c", 0, 4))
        assertEquals("1. x\na\n# b\n2. y", editor("1. x\n2. y", 2).pasted(2, 2, lines).doc.toMarkdown())
        // The line after them in the note they came from has no say.
        val one = Fragment.ofSelection(editor("a\n# b", 0, 2))
        assertEquals("a\n- y", editor("- y", 0).pasted(0, 0, one).doc.toMarkdown())
    }

    @Test
    fun aCutListGoesBackWithEveryDepth() {
        val before = editor("- a\n    - b\n        - c", 0, 2)
        val left = before.typed(0, 2, "")
        val cut = Fragment.ofSelection(before).cutFrom(before, left.doc)

        assertEquals(EditorState(before.doc, 2), left.pasted(0, 0, cut))
        // With the note changed since, it is pasted like any other lines.
        val changed = left.typed(1, 1, "x")
        assertEquals("- a\n- bx\n    - c", changed.pasted(0, 0, cut).doc.toMarkdown())
    }

    @Test
    fun enterNeverChangesANumberAboveTheCaret() {
        val list = "1. a\n5. b\n9. c"
        assertEquals("$list\n10. ", editor(list, 5).typed(5, 5, "\n").doc.toMarkdown())
        assertEquals("1. a\n5. b\n6. \n7. c", editor(list, 3).typed(3, 3, "\n").doc.toMarkdown())
        assertEquals("1. a\n5. b\n9. c\n10. d", editor("1. a\n5. b\n9. cd", 5).typed(5, 5, "\n").doc.toMarkdown())
    }

    @Test
    fun aBlankLineBetweenItemsTypedInAndClearedKeepsWhatIsStored() {
        val typed = editor("- a\n\n    - b", 2).type("x")
        roundTrips(typed.doc)
        roundTrips(typed.typed(2, 3, "").doc)
        roundTrips(editor("- a\nx\n- b", 2, 3).typed(2, 3, " ").doc)
    }

    @Test
    fun shortcutsStillWorkAfterCodeAndAddresses() {
        assertEquals("`a` **b**", editor("", 0).type("`a` **b**").doc.toMarkdown())
        val typed = editor("", 0).type("https://a.b/_x_ _c_").doc
        assertEquals("https://a.b/_x_ c", typed.text)
        assertEquals(listOf(16), typed.lines.single().styles.indices.filter { Mark.Italic in typed.lines.single().styles[it].marks })
        roundTrips(typed)
        assertEquals("[a](https://a.b/_x_)", editor("", 0).type("[a](https://a.b/_x_)").doc.toMarkdown())
        assertEquals("**https://a.b**", editor("", 0).type("**https://a.b**").doc.toMarkdown())
    }

    @Test
    fun everyUnicodeLineBreakStaysInsideItsLine() {
        for (sign in listOf("\u2028", "\u2029", "\u0085")) for (kind in listOf(LineKind.Text, LineKind.Quote, LineKind.Bullet, LineKind.Task(true), LineKind.Heading(2))) {
            roundTrips(NoteDoc(listOf(NoteLine("a${sign}b", kind), NoteLine("c"))))
        }
    }

    @Test
    fun aLongAddressAndALineOfBracketsAreQuick() {
        val address = "https://a.b/" + "x".repeat(50_000)
        val started = System.nanoTime()
        assertEquals(address, linkAddress(address))
        assertEquals("[a]($address)", editor("", 0).let { it.typed(0, 0, "[a]($address") }.type(")").doc.toMarkdown())
        val brackets = NoteDoc(listOf(NoteLine("[".repeat(50_000))))
        assertEquals(brackets, readMarkdown(brackets.toMarkdown()))
        assertTrue((System.nanoTime() - started) / 1_000_000 < 2_000)
    }

    @Test
    fun joinedEmojiAndRightToLeftTextKeepEveryLetter() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        val hebrew = "\u05E9\u05DC\u05D5\u05DD"
        for (words in listOf(family, "$family$family", hebrew, "$hebrew $family abc")) {
            val typed = editor("", 0).type("**$words** x")
            assertEquals("**$words** x", typed.doc.toMarkdown())
            roundTrips(typed.doc)
            roundTrips(editor("- $words", words.length).typed(words.length, words.length, "\n").doc)
            assertEquals(listOf(0 until words.length), findMatches(words, words))
        }
    }

    @Test
    fun findIgnoresAccentsAndKeepsItsPlace() {
        assertEquals(listOf(2..4), findMatches("a \u00C9t\u00E9", "ete"))
        assertEquals(listOf(1..1), findMatches("\uAC70\uAC00", "\uAC00"))
    }
}
