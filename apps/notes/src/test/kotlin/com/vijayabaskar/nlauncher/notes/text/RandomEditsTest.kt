package com.vijayabaskar.nlauncher.notes.text

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Random edits from fixed seeds: whatever is done to a note, it is well formed and survives being stored. */
class RandomEditsTest {
    @Test
    fun everyEditedNoteReadsBackAsItWasWritten() {
        repeat(3_000) { seed ->
            val random = Random(seed)
            var state = EditorState(NoteDoc.Empty)
            val done = mutableListOf<String>()
            repeat(40) {
                val before = state
                val (name, change) = edits.random(random)
                done += name
                state = change(state, random)
                check(state, "seed $seed: $done\nfrom ${before.doc.toMarkdown()}\nto ${state.doc.toMarkdown()}")
            }
        }
    }

    @Test
    fun textInAnyShapeIsReadWithoutLoss() {
        repeat(20_000) { seed ->
            val random = Random(seed)
            val source = List(random.nextInt(1, 12)) { scraps.random(random) }.joinToString("")
            val doc = readMarkdown(source)
            val written = doc.toMarkdown()
            assertEquals("seed $seed: $source", doc.lines.map(NoteLine::withMarksOnWords), readMarkdown(written).lines)
            // Every letter is still there; only signs may be written another way, or go when they mark nothing.
            val letters = { text: String -> text.replace(Regex("""\\?</?u\\?>"""), "").filter(Char::isLetterOrDigit) }
            assertEquals("seed $seed", letters(source), letters(written))
        }
    }

    private fun check(state: EditorState, what: String) {
        val doc = state.doc
        val stored = readMarkdown(doc.toMarkdown())
        val expected = doc.lines.map(NoteLine::withMarksOnWords)
        expected.zip(stored.lines).firstOrNull { (line, read) -> line != read }?.let { (line, read) -> assertEquals(what, "$line", "$read") }
        assertEquals(what, expected, stored.lines)
        assertTrue(what, state.start in 0..state.end && state.end <= doc.text.length)
        assertTrue(what, doc.lines.all { line -> '\n' !in line.text && (line.kind is LineKind.Image) == (line.text == IMAGE_CHARACTER) })
        assertEquals(what, doc.text, doc.lines.joinToString("\n", transform = NoteLine::text))
    }

    private val scraps = listOf(
        "a", "b c", " ", "  ", "\n", "\n", "*", "**", "***", "_", "__", "~~", "==", "`", "``", "```", "\\", "<u>", "</u>", "[", "](x.y)", "]", "(", ")",
        "- ", "- [ ] ", "- [x] ", "1. ", "# ", "> ", "    ", "\t", "!", "![](images/p.jpg)", "\n- ", "\n    - ", "\n1. ", "\n```\n", "é", "😀",
    )

    private val edits: List<Pair<String, (EditorState, Random) -> EditorState>> = listOf(
        "type" to { state, random -> state.typed(state.start, state.end, scraps.filter { it != "\\" }.random(random)) },
        "letter" to { state, random ->
            state.typed(state.start, state.end, "ab *_-#1.[]x`> \n".random(random).toString()).let { it.shortcut() ?: it }
        },
        "enter" to { state, _ -> state.typed(state.start, state.end, "\n") },
        "select" to { state, random -> state.select(random.nextInt(state.doc.text.length + 1), random.nextInt(state.doc.text.length + 1)) },
        "caret" to { state, random -> random.nextInt(state.doc.text.length + 1).let { state.select(it, it) } },
        "delete" to { state, random -> state.typed(state.start, (state.end + random.nextInt(4)).coerceAtMost(state.doc.text.length), "") },
        "backspace" to { state, _ -> state.withoutLineMark() ?: state.typed((state.start - 1).coerceAtLeast(0), state.end, "") },
        "paste" to { state, random -> state.pasted(state.start, state.end, List(5) { scraps.random(random) }.joinToString("")) },
        "mark" to { state, random -> state.toggled(Mark.entries.random(random)) },
        "kind" to { state, random ->
            state.toggledKind(
                listOf(LineKind.Bullet, LineKind.Numbered(1), LineKind.Task(false), LineKind.Quote, LineKind.Code(), LineKind.Heading(2)).random(random),
            )
        },
        "indent" to { state, _ -> state.indented() },
        "outdent" to { state, _ -> state.outdented() },
        "move" to { state, random ->
            val words = { shown: EditorState -> shown.doc.lines.map { it.text }.sorted() }
            state.moved(random.nextInt(state.doc.lines.size), random.nextInt(state.doc.lines.size + 1)).also { assertEquals(words(state), words(it)) }
        },
        "tick" to { state, random -> state.ticked(random.nextInt(state.doc.lines.size)) },
        "link" to { state, _ -> state.withLink("https://a.b") },
        "unlink" to { state, _ -> state.withLink(null) },
        "picture" to { state, _ -> state.withImage("images/p.jpg") },
    )
}
