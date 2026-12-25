package com.vijayabaskar.nlauncher.notes.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Notes are written in Markdown, with "|" for the caret or two for a selection. */
class EditorStateTest {
    private fun editor(marked: String): EditorState {
        val doc = readMarkdown(marked.replace("|", "\uE000"))
        val text = doc.text
        val start = text.indexOf('\uE000')
        val end = text.lastIndexOf('\uE000')
        val clean = NoteDoc(
            doc.lines.map { line ->
                val keep = line.text.indices.filter { line.text[it] != '\uE000' }
                line.copy(text = keep.map(line.text::get).joinToString(""), styles = keep.map(line.styles::get))
            },
        )
        return EditorState(clean, start, if (end == start) start else end - 1)
    }

    private fun EditorState.shown(): String {
        val lines = doc.lines.toMutableList()
        for (offset in listOf(end, start).distinct()) {
            val at = doc.lineAt(offset)
            val column = offset - doc.startOf(at)
            val line = lines[at]
            val style = Style.Plain
            lines[at] = line.copy(
                text = line.text.replaceRange(column, column, "|"),
                styles = line.styles.toMutableList().apply { add(column, style) },
            )
        }
        return NoteDoc(lines).toMarkdown()
    }

    /** Types letter by letter, as a keyboard without suggestions does. */
    private fun EditorState.type(text: String): EditorState = text.fold(this) { state, letter ->
        state.typed(state.start, state.end, letter.toString()).let { typed -> typed.shortcut() ?: typed }
    }

    private fun EditorState.backspace(): EditorState = withoutLineMark() ?: if (isCaret) typed(start - 1, start, "") else typed(start, end, "")

    @Test
    fun enterCarriesOnAListAndEndsItWhenEmpty() {
        assertEquals("- Milk\n- |", editor("- Milk|").type("\n").shown())
        assertEquals("- Milk\n\n|".replace("\n\n", "\n"), editor("- Milk|").type("\n\n").shown())
        assertEquals("- [x] Milk\n- [ ] Eggs|", editor("- [x] Milk|").type("\nEggs").shown())
        assertEquals("- [x] Mi\n- [ ] |lk", editor("- [x] Mi|lk").type("\n").shown())
        assertEquals("> a\n> b|", editor("> a|").type("\nb").shown())
        assertEquals("# a\nb|", editor("# a|").type("\nb").shown())
    }

    @Test
    fun enterBeforeTheFirstLetterPushesTheLineDown() {
        assertEquals("- [ ] \n- [x] |Milk", editor("- [x] |Milk").type("\n").shown())
        assertEquals("\n# |Title", editor("# |Title").type("\n").shown())
    }

    @Test
    fun enterOnAnEmptyNestedItemGoesOutOneLevelAtATime() {
        val nested = editor("- a\n    - b|").type("\n\n")
        assertEquals("- a\n    - b\n- |", nested.shown())
        assertEquals("- a\n    - b\n|", nested.type("\n").shown())
    }

    @Test
    fun numbersCountOnAroundAnEdit() {
        assertEquals("1. a\n2. x|\n3. b\n4. c", editor("1. a|\n2. b\n3. c").type("\nx").shown())
        assertEquals("1. |b\n2. c", editor("1. |a\n2. |b\n3. c").backspace().shown())
        assertEquals("5. a\n6. |", editor("5. a|").type("\n").shown())
        assertEquals("10. a!|\n12. b", editor("10. a|\n12. b").type("!").shown())
    }

    @Test
    fun backspaceBeforeTheFirstLetterTakesTheMark() {
        assertEquals("a\n|Milk", editor("a\n- [ ] |Milk").backspace().shown())
        assertEquals("a|Milk", editor("a\n- [ ] |Milk").backspace().backspace().shown())
        assertEquals("|Title", editor("## |Title").backspace().shown())
        assertNull(editor("a\n|b").withoutLineMark())
    }

    @Test
    fun deletingWholeLinesLeavesTheNextOneAsItWas() {
        assertEquals("- |c", editor("|a\nb\n- |c").backspace().shown())
        assertEquals("- |c", editor("\n- |c").let { it.typed(0, 1, "") }.shown())
    }

    @Test
    fun typedMarkdownTurnsIntoTheRealThing() {
        assertEquals("# Title|", editor("|").type("# Title").shown())
        assertEquals("- a\n- b|", editor("|").type("- a\nb").shown())
        assertEquals("- [ ] a|", editor("|").type("- [ ] a").shown())
        assertEquals("- [x] a|", editor("|").type("[x] a").shown())
        assertEquals("3. a\n4. |", editor("|").type("3. a\n").shown())
        assertEquals("> a|", editor("|").type("> a").shown())
        assertEquals("```kotlin\nval a\nb|\n```", editor("|").type("```kotlin\nval a\nb").shown())
        assertEquals("a **b** c|", editor("|").type("a **b** c").shown())
        assertEquals("*a* ~~b~~ ==c== `d` <u>e</u> ***f*** g|", editor("|").type("_a_ ~~b~~ ==c== `d` <u>e</u> ***f*** g").shown())
        assertEquals("[a](https://b.c) d|", editor("|").type("[a](https://b.c) d").shown())
    }

    @Test
    fun ordinarySignsAreLeftAlone() {
        for (text in listOf("5*6*7", "snake_case_x", "a==b==c", "2 * 3 * 4", "-5", "1.5 l", "** a **")) {
            assertEquals(text, editor("|").type(text).doc.lines.single().text)
            assertTrue(editor("|").type(text).doc.lines.single().styles.all { it == Style.Plain })
        }
    }

    @Test
    fun aKeyboardThatReplacesTheWholeWordKeepsItsLook() {
        var state = editor("|").toggled(Mark.Bold)
        for (word in listOf("h", "he", "hel", "help")) state = state.typed(0, state.doc.text.length, word)
        assertEquals("**help|**".replace("|**", "**|"), state.shown())

        assertEquals("a **the** b", editor("a **teh** b|").typed(2, 5, "the").doc.toMarkdown())
    }

    @Test
    fun aStyleCanBeSwitchedBeforeTyping() {
        val bold = editor("a |").toggled(Mark.Bold)
        assertEquals(setOf(Mark.Bold), bold.marks)
        assertEquals("a **b** c|", bold.type("b").toggled(Mark.Bold).type(" c").shown())
    }

    @Test
    fun aStyleGoesOnUntilTheWholeSelectionHasIt() {
        val some = editor("|a **b**|")
        assertEquals("**a b**", some.toggled(Mark.Bold).doc.toMarkdown())
        assertEquals("a b", some.toggled(Mark.Bold).toggled(Mark.Bold).doc.toMarkdown())
        assertEquals("- *a*\n- *b*", editor("- |a\n- b|").toggled(Mark.Italic).doc.toMarkdown())
    }

    @Test
    fun lineKindsSwitchForEverySelectedLine() {
        assertEquals("- [ ] a\n- [ ] b", editor("|a\nb|").toggledKind(LineKind.Task(false)).doc.toMarkdown())
        assertEquals("a\nb", editor("- |a\n- b|").toggledKind(LineKind.Bullet).doc.toMarkdown())
        assertEquals("1. a\n2. b\n3. c", editor("|a\nb\nc|").toggledKind(LineKind.Numbered(1)).doc.toMarkdown())
        assertEquals("```\nb\n```", editor("**|b**").toggledKind(LineKind.Code()).doc.toMarkdown())
        assertEquals("## |a", editor("# |a").toggledKind(LineKind.Heading(2)).shown())
    }

    @Test
    fun indentingTakesTheNestedItemsAlong() {
        val list = editor("- a\n- |b\n    - c\n- d")
        assertEquals("- a\n    - b\n        - c\n- d", list.indented().doc.toMarkdown())
        assertEquals(list, list.indented().outdented())
        assertEquals(editor("- |a\n- b"), editor("- |a\n- b").indented())
        assertEquals("1. a\n    1. b\n2. c", editor("1. a\n2. |b\n3. c").indented().doc.toMarkdown())
        assertEquals("1. a\n2. b\n3. c", editor("1. a\n    1. |b\n2. c").outdented().doc.toMarkdown())
    }

    @Test
    fun anItemMovesPastItsNeighbourWithItsChildren() {
        val state = editor("1. a\n    - a1\n2. b|\n    - b1\n    - b2\n3. c")
        val up = state.moved(2, state.doc.gapAbove(2)!!)
        assertEquals("1. b|\n    - b1\n    - b2\n2. a\n    - a1\n3. c", up.shown())
        val down = state.moved(2, state.doc.gapBelow(2)!!)
        assertEquals("1. a\n    - a1\n2. c\n3. b|\n    - b1\n    - b2", down.shown())
        assertNull(state.doc.gapAbove(0))
        assertNull(state.doc.gapBelow(5))
        assertNull(state.doc.gapAbove(1))
    }

    @Test
    fun aDroppedItemFitsWhereItLands() {
        val state = editor("- a\n    - b\n        - c\n- |d\n    - e")
        assertEquals("- a\n    - d|\n        - e\n    - b\n        - c".replace("d|", "|d"), state.moved(3, 1).shown())
        assertEquals("- d\n    - e\n- a\n    - b\n        - c", state.moved(3, 0).doc.toMarkdown())
        assertEquals("- a\n- b\n    - c\n- d\n    - e", editor("- a\n- d\n    - e\n- b|\n    - c").let { it.moved(3, 1) }.doc.toMarkdown())
        assertEquals(state, state.moved(3, 4))
        assertEquals("a\n- b", editor("- b|\na").moved(0, 2).doc.toMarkdown())
    }

    @Test
    fun aTickOnlyChangesItsTask() {
        assertEquals("- [x] a\n- [ ] b", editor("- [ ] a|\n- [ ] b").ticked(0).doc.toMarkdown())
        assertEquals("- [ ] a", editor("- [x] a|").ticked(0).doc.toMarkdown())
    }

    @Test
    fun aLinkIsPutOnChangedAndTakenAway() {
        assertEquals("a [b](https://c.d)", editor("a |b|").withLink("https://c.d").doc.toMarkdown())
        assertEquals("a [b c](https://x.y)", editor("a [b| c](https://c.d)").withLink("https://x.y").doc.toMarkdown())
        assertEquals("a b c", editor("a [b| c](https://c.d)").withLink(null).doc.toMarkdown())
        assertEquals("a [https://c.d](https://c.d) e|", editor("a |").withLink("https://c.d").type(" e").shown())
        assertEquals("https://a.b", linkAddress(" a.b "))
        assertEquals("mailto:a@b.c", linkAddress("a@b.c"))
        assertEquals("https://a.b/c%20%28d", linkAddress("https://a.b/c (d"))
        assertNull(linkAddress(" "))
    }

    @Test
    fun aPictureStandsOnALineOfItsOwn() {
        assertEquals("a\n![](images/p.jpg)\n|b", editor("a|\nb").withImage("images/p.jpg").shown())
        val alone = editor("|").withImage("images/p.jpg")
        assertEquals("![](images/p.jpg)\n|", alone.shown())

        val picture = EditorState(alone.doc, 1)
        assertEquals("![](images/p.jpg)\nx|\n", picture.type("x").shown())
        assertEquals("x|\n![](images/p.jpg)\n", EditorState(alone.doc, 0).type("x").shown())
        assertEquals("![](images/p.jpg)\n|\n", picture.type("\n").shown())
        assertEquals("|\n", picture.typed(0, 1, "").shown())
        assertEquals("a|\n![](images/p.jpg)", editor("a|\n![](images/p.jpg)").let { it.typed(1, 2, "") }.shown())
    }

    @Test
    fun pastedMarkdownIsRead() {
        assertEquals("- a\n    - b\n- c|", editor("|").pasted(0, 0, "- a\n    - b\n- c").shown())
        assertEquals("x **a** y|".replace(" y|", "| y"), editor("x | y").let { it.pasted(2, 2, "**a**") }.shown())
        assertEquals("- x a\n- b| y", editor("- x | y").let { it.pasted(2, 2, "a\n- b") }.shown())
        assertEquals("```\nx- a\n**b**|\n```", editor("```\nx|\n```").let { it.pasted(1, 1, "- a\n**b**") }.shown())
    }

    @Test
    fun undoGoesBackOneBurstOfTypingAtATime() {
        var state = editor("|")
        var history = EditHistory()
        fun type(letter: String, at: Long) {
            val next = state.typed(state.start, state.end, letter)
            history = history.typed(state, next, at)
            state = next
        }
        "one".forEachIndexed { index, letter -> type(letter.toString(), index * 100L) }
        "two".forEachIndexed { index, letter -> type(letter.toString(), 10_000 + index * 100L) }
        assertEquals("onetwo", state.doc.text)

        val (first, afterFirst) = history.undo(state)!!
        assertEquals("one", first.doc.text)
        val (second, afterSecond) = afterFirst.undo(first)!!
        assertEquals("", second.doc.text)
        assertNull(afterSecond.undo(second))
        assertEquals("one", afterSecond.redo(second)!!.first.doc.text)
        assertEquals(false, afterSecond.edited(second).canRedo)
    }

    @Test
    fun findIgnoresCaseAndAccents() {
        assertEquals(listOf(0..3, 5..8), findMatches("Café CAFE", "cafe"))
        assertEquals(listOf(0..1, 2..3), findMatches("aaaaa", "aa"))
        assertEquals(emptyList<IntRange>(), findMatches("a", " "))
        assertEquals(1, firstMatchFrom(listOf(0..3, 5..8), 4))
        assertEquals(0, firstMatchFrom(listOf(0..3, 5..8), 9))
    }
}
