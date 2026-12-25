package com.vijayabaskar.nlauncher.notes.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTest {
    private fun NoteLine.styled(): String = pieces().joinToString("|") { (text, style) ->
        text + style.marks.sorted().joinToString("") { mark -> mark.name.take(1) }.let { if (it.isEmpty()) "" else "/$it" } +
            style.link?.let { "@$it" }.orEmpty()
    }

    private fun read(markdown: String) = readMarkdown(markdown).lines.single().styled()

    @Test
    fun everyLineKindIsReadAndWrittenBack() {
        val markdown = """
            # One
            ## Two
            ### Three
            Plain words

            - Fruit
                - Apples
                    - [ ] Green
                    - [x] Red
            1. First
            2. Second
            > Said
            ![](images/a-10x20.jpg)
            ```kotlin
            val x = "**not bold**"

            ```
            ```
            plain
            ```
        """.trimIndent()

        val doc = readMarkdown(markdown)

        assertEquals(markdown, doc.toMarkdown())
        assertEquals(
            listOf(
                LineKind.Heading(1), LineKind.Heading(2), LineKind.Heading(3), LineKind.Text, LineKind.Text,
                LineKind.Bullet, LineKind.Bullet, LineKind.Task(false), LineKind.Task(true),
                LineKind.Numbered(1), LineKind.Numbered(2), LineKind.Quote, LineKind.Image("images/a-10x20.jpg"),
                LineKind.Code("kotlin"), LineKind.Code("kotlin"), LineKind.Code(),
            ),
            doc.lines.map(NoteLine::kind),
        )
        assertEquals(listOf(0, 1, 2, 2, 0, 0), doc.lines.subList(5, 11).map(NoteLine::level))
        assertEquals(setOf("images/a-10x20.jpg"), doc.images)
    }

    @Test
    fun marksAreReadOffTheWords() {
        assertEquals("a |b/B| c", read("a **b** c"))
        assertEquals("b/B", read("__b__"))
        assertEquals("i/I", read("*i*"))
        assertEquals("i/I", read("_i_"))
        assertEquals("x/BI", read("***x***"))
        assertEquals("a/B|b/BI|c/B", read("**a*b*c**"))
        assertEquals("s/S| |u/U| |h/H| |c/C", read("~~s~~ <u>u</u> ==h== `c`"))
        assertEquals("**c**/C", read("`**c**`"))
        assertEquals("the |site@https://a.b/c_(d)", read("the [site](https://a.b/c_(d))"))
        assertEquals("x/B@u|y@u", read("[**x**y](u)"))
    }

    @Test
    fun signsThatMarkNothingStayAsTheyAre() {
        for (text in listOf(
            "2 * 3 * 4", "a ** b", "snake_case_name", "a == b and c == d", "**open", "*", "``", "[x]", "[x] (y)", "C:\\dir\\file",
            "#tag", "####### deep", "-not a list", "1) one", "1.5 litres", "a > b", "| a | b |", "---", "~1~", "<b>x</b>", "5 < 6",
        )) {
            assertEquals(text, read(text))
            assertEquals(text, readMarkdown(text).toMarkdown())
        }
    }

    @Test
    fun plainWordsThatLookLikeMarkdownAreEscaped() {
        for (text in listOf("**a**", "```unclosed", "- a", "# a", "1. a", "> a", ">", "`a`", "[a](b)", "a \\* b", "  - a", "- [ ] a", "```", "![](images/a.jpg)", "<u>a</u>", "* a *b*")) {
            val doc = NoteDoc(listOf(NoteLine(text)))
            assertEquals(text, doc, readMarkdown(doc.toMarkdown()))
        }
        assertEquals("\\- a", NoteDoc(listOf(NoteLine("- a"))).toMarkdown())
        assertEquals("1\\. a", NoteDoc(listOf(NoteLine("1. a"))).toMarkdown())
    }

    @Test
    fun marksAreWrittenAroundWordsAndNotTheirSpaces() {
        val bold = Style(setOf(Mark.Bold))
        val line = NoteLine("a b c", styles = listOf(Style.Plain, bold, bold, bold, Style.Plain))

        assertEquals("a **b** c", NoteDoc(listOf(line)).toMarkdown())
    }

    @Test
    fun codeHoldingFencesAndBackticksComesBack() {
        val block = NoteDoc(listOf(NoteLine("```", LineKind.Code()), NoteLine("a", LineKind.Code())))
        assertEquals(block, readMarkdown(block.toMarkdown()))

        val code = NoteDoc(listOf(NoteLine("`a", styles = List(2) { Style(setOf(Mark.Code)) })))
        assertEquals("`` `a ``", code.toMarkdown())
        assertEquals(code, readMarkdown(code.toMarkdown()))
    }

    @Test
    fun listsIndentedInAnyWidthNestTheSame() {
        for (indent in listOf("  ", "   ", "    ", "\t")) {
            assertEquals(indent, listOf(0, 1, 2, 1, 0), readMarkdown("- a\n$indent- b\n$indent$indent- c\n$indent- d\n- e").lines.map(NoteLine::level))
        }
        assertEquals(listOf(0, 0, 1), readMarkdown("- a\n\n    - b").lines.map(NoteLine::level))
    }

    @Test
    fun aListKeepsTheNumbersItWasWrittenWith() {
        val markdown = "10. Downing Street\n12. Oxford Street"

        assertEquals(markdown, readMarkdown(markdown).toMarkdown())
    }

    @Test
    fun windowsLineEndsAreRead() = assertEquals(listOf("a", "b"), readMarkdown("a\r\nb").lines.map(NoteLine::text))

    @Test
    fun plainTextKeepsTheListMarksOnly() {
        val markdown = "# Trip\n- **Pack**\n    - [x] coat\n1. Go\n![](images/a.jpg)\nSee [site](https://a.b) or [https://c.d](https://c.d)"

        assertEquals("Trip\n• Pack\n  [x] coat\n1. Go\nSee site (https://a.b) or https://c.d", readMarkdown(markdown).toPlainText())
    }

    @Test
    fun htmlNestsListsAndEscapesText() {
        val markdown = "## A & B\n- one\n    1. two\n    2. **three**\n- [ ] four\n\n```\n<b>\nx\n```\n[l](https://a.b?c=\"d\")"

        assertEquals(
            "<h2>A &amp; B</h2><ul><li>one<ol><li>two</li><li><strong>three</strong></li></ol></li><li>☐ four</li></ul>" +
                "<pre><code>&lt;b&gt;\nx</code></pre><p><a href=\"https://a.b?c=&quot;d&quot;\">l</a></p>",
            readMarkdown(markdown).toHtml(),
        )
    }

    @Test
    fun aLongNoteIsQuickToRead() {
        val markdown = List(400) { "- [ ] some **bold** words and `code` in line $it" }.joinToString("\n")
        val started = System.nanoTime()

        assertEquals(markdown, readMarkdown(markdown).toMarkdown())
        assertTrue(System.nanoTime() - started < 2_000_000_000)
    }
}
