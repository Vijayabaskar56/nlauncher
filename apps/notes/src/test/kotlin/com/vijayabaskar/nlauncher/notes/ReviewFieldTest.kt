package com.vijayabaskar.nlauncher.notes

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.vijayabaskar.nlauncher.notes.text.EditorState
import com.vijayabaskar.nlauncher.notes.text.Fragment
import com.vijayabaskar.nlauncher.notes.text.pasted
import com.vijayabaskar.nlauncher.notes.text.readMarkdown
import com.vijayabaskar.nlauncher.notes.text.select
import com.vijayabaskar.nlauncher.notes.text.shortcut
import com.vijayabaskar.nlauncher.notes.text.toMarkdown
import com.vijayabaskar.nlauncher.notes.text.typed
import com.vijayabaskar.nlauncher.notes.text.withoutLineMark
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The real sheet over the same rules the view model applies. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ReviewFieldTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val images = NotePictures(NoteImages(java.io.File(context.filesDir, "images")))
    private val look = NoteLook(
        text = -1, quiet = -2, faint = -3, plate = -4, marked = -5, inverse = -6, onInverse = -7,
        regular = Typeface.DEFAULT, medium = Typeface.DEFAULT, bold = Typeface.DEFAULT_BOLD, mono = Typeface.MONOSPACE,
        size = 18f, row = 28f, density = 1f, pageWidth = 400, missingPicture = "Missing",
    )

    private inner class Page(markdown: String) : NoteEditing {
        var state = EditorState(readMarkdown(markdown))
        val sheet = NoteField(context, this, images).also {
            it.setLook(look, "")
            it.show("1", state)
        }
        val connection: InputConnection get() = sheet.onCreateInputConnection(EditorInfo())!!

        override fun type(from: Int, to: Int, inserted: String): EditorState {
            val before = state.select(from, to).copy(typing = state.typing)
            val typed = before.typed(from, to, inserted)
            state = if (typed.doc == before.doc || inserted.isEmpty()) typed else typed.shortcut() ?: typed
            return state
        }

        override fun paste(from: Int, to: Int, fragment: Fragment) {
            state = state.pasted(from, to, fragment)
            sheet.show("1", state)
        }

        override fun select(start: Int, end: Int): EditorState = state.select(start, end).also { state = it }

        override fun backspaceAtLineStart(): Boolean {
            state = state.withoutLineMark() ?: return false
            sheet.show("1", state)
            return true
        }

        override fun indent(deeper: Boolean) = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun tick(line: Int) = Unit
        override fun openLink(link: NotesSheet.Link) = Unit
        override fun tooLong() = Unit

        fun selectAll(from: Int, to: Int) = sheet.setSelection(from, to)

        fun spans(of: NoteField = sheet): List<String> = of.text.getSpans(0, of.text.length, NoteSpan::class.java)
            .map { "${it.javaClass.simpleName} ${of.text.getSpanStart(it)}..${of.text.getSpanEnd(it)}" }
            .sorted()

        /** A sheet opened on the same note draws these. */
        fun freshSpans(): List<String> = NoteField(context, this, images).let {
            it.setLook(look, "")
            it.show("1", state)
            spans(it)
        }
    }

    private fun Page.margins(of: NoteField = sheet): List<Int> {
        of.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        of.layout(0, 0, 400, of.measuredHeight)
        return state.doc.lines.indices.map { of.layout.getParagraphLeft(of.layout.getLineForOffset(state.doc.startOf(it))) }
    }

    private fun Page.freshMargins(): List<Int> = margins(NoteField(context, this, images).also { it.setLook(look, ""); it.show("1", state) })

    @Test
    fun enterAtTheEndOfAnItemIsDrawnLikeAFreshPage() = pixels("- a", 1, 1, "\n")

    @Test
    fun enterAtTheEndOfABoldLineIsDrawnLikeAFreshPage() = pixels("**a**", 1, 1, "\n")

    @Test
    fun enterAtTheEndOfAnItemLeavesItsBullet() {
        val page = Page("- a")
        page.selectAll(1, 1)
        page.connection.commitText("\n", 1)

        assertEquals("- a\n- ", page.state.doc.toMarkdown())
        assertEquals(page.freshMargins(), page.margins())
        assertEquals(page.freshSpans(), page.spans())
    }

    @Test
    fun enterAtTheEndOfABoldLineLeavesItBold() {
        val page = Page("**a**")
        page.selectAll(1, 1)
        page.connection.commitText("\n", 1)

        assertEquals(page.freshSpans(), page.spans())
    }

    @Test
    fun theFieldsTextAndSelectionNeverLeaveTheNote() {
        val starts = listOf("a\n- b\n- b\n> c\n```\nd\nd\n```", "![](images/p.jpg)\n1. a\n    - b\n\n# h", "- [ ] x\n    - [ ] x\n**y** [z](u)")
        val bad = mutableListOf<String>()
        repeat(1_500) { seed ->
            val random = Random(seed)
            val start = starts.random(random)
            val page = Page(start)
            val done = mutableListOf<String>()
            val result = runCatching {
                repeat(10) {
                    val length = page.state.doc.text.length
                    val from = random.nextInt(length + 1)
                    val to = if (random.nextBoolean()) from else random.nextInt(from, length + 1)
                    page.selectAll(from, to)
                    val c = page.connection
                    when (random.nextInt(8)) {
                        0 -> c.commitText("\n", 1).also { done += "$from..$to enter" }
                        1 -> c.commitText("", 1).also { done += "$from..$to delete" }
                        2 -> "- * _`#1. ".random(random).toString().let { c.commitText(it, 1); done += "$from..$to type '$it'" }
                        3 -> c.deleteSurroundingText(1, 0).also { done += "$from..$to backspace" }
                        4 -> c.setComposingText("qq", 1).also { c.commitText("qr", 1); done += "$from..$to compose" }
                        5 -> c.deleteSurroundingText(0, 1).also { done += "$from..$to forward delete" }
                        6 -> {
                            page.sheet.onTextContextMenuItem(android.R.id.cut)
                            done += "$from..$to cut"
                        }
                        else -> {
                            page.sheet.onTextContextMenuItem(android.R.id.paste)
                            done += "$from..$to paste"
                        }
                    }
                    val doc = page.state.doc
                    check(page.sheet.text.toString() == doc.text + "\n") { "text '${page.sheet.text}' / '${doc.text}'" }
                    check(page.sheet.selectionEnd <= doc.text.length) { "selection" }
                    val read = readMarkdown(doc.toMarkdown())
                    check(read.text.trimEnd() == doc.text.trimEnd()) { "stored as ${doc.toMarkdown()}" }
                }
            }
            result.exceptionOrNull()?.let { bad += "${done.size} seed $seed ${start.replace("\n", "\\n")}: $done ${it.javaClass.simpleName} ${it.message}" }
        }
        assertTrue(bad.sortedBy { it.substringBefore(' ').toInt() }.take(5).joinToString("\n\n"), bad.isEmpty())
    }

    @Test
    fun cuttingAndPastingBackRestoresTheNote() {
        val bad = mutableListOf<String>()
        for (start in listOf("- a\n    - bc\n- d", "# a\nbc\n> d", "a\n1. bc\n2. d", "x **ab** y\n- [x] c [d](e)")) {
            val length = readMarkdown(start).text.length
            for (from in 0..length) for (to in from + 1..length) {
                val page = Page(start)
                val before = page.state.doc
                page.selectAll(from, to)
                page.sheet.onTextContextMenuItem(android.R.id.cut)
                page.sheet.onTextContextMenuItem(android.R.id.paste)
                if (page.state.doc != before) {
                    bad += "${start.replace("\n", "\\n")} $from..$to -> ${page.state.doc.toMarkdown().replace("\n", "\\n")}"
                }
            }
        }
        assertTrue("${bad.size}\n" + bad.take(30).joinToString("\n"), bad.isEmpty())
    }

    @Test
    fun deletingTheCodeBelowDoesNotLeaveItsPlateOnTheLineAbove() = pixels("a\n```\na\n```", 1, 3, "")

    @Test
    fun deletingTheHeadingBelowDoesNotLeaveItsSizeOnTheLineAbove() = pixels("a\n# a", 1, 3, "")

    private fun cutAndPasteBack(markdown: String, from: Int, to: Int): String {
        val page = Page(markdown)
        page.selectAll(from, to)
        page.sheet.onTextContextMenuItem(android.R.id.cut)
        page.sheet.onTextContextMenuItem(android.R.id.paste)
        return page.state.doc.toMarkdown()
    }

    @Test
    fun aPlainLineCutAndPastedBackStaysPlain() = assertEquals("a\n- b", cutAndPasteBack("a\n- b", 0, 2))

    @Test
    fun aHeadingCutAndPastedBackStaysAHeading() = assertEquals("# a\n> b", cutAndPasteBack("# a\n> b", 0, 2))

    @Test
    fun aNestedItemCutAndPastedBackStaysNested() = assertEquals("- a\n    - b", cutAndPasteBack("- a\n    - b", 1, 3))

    /** Tall enough for the whole note, as the field is in the app, so it never scrolls by itself. */
    private fun picture(view: NoteField): android.graphics.Bitmap {
        view.isCursorVisible = false
        view.layoutParams = android.view.ViewGroup.LayoutParams(400, 600)
        view.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, 400, 600)
        return android.graphics.Bitmap.createBitmap(400, 600, android.graphics.Bitmap.Config.ARGB_8888)
            .also { view.draw(android.graphics.Canvas(it)) }
    }

    private fun Page.looksFresh(): Boolean {
        val fresh = NoteField(context, this, images).also { it.setLook(look, ""); it.show("1", state) }
        sheet.setSelection(state.start, state.end)
        fresh.setSelection(state.start, state.end)
        return picture(sheet).sameAs(picture(fresh))
    }

    private fun pixels(markdown: String, from: Int, to: Int, typed: String) {
        val page = Page(markdown)
        picture(page.sheet)
        page.selectAll(from, to)
        page.connection.commitText(typed, 1)
        assertTrue("drawn differently from a fresh page of ${page.state.doc.toMarkdown()}", page.looksFresh())
    }

    @Test
    fun copyAndPasteInsideACodeBlockPastesTheSameCharacters() {
        val page = Page("```\n*p*;\n\n```")
        page.selectAll(0, 3)
        page.sheet.onTextContextMenuItem(android.R.id.copy)
        page.selectAll(5, 5)
        page.sheet.onTextContextMenuItem(android.R.id.paste)

        assertEquals("*p*;\n*p*", page.state.doc.text)
    }

    @Test
    fun copyingTwoCodeLinesAndPastingInTheBlockAddsNoFences() {
        val page = Page("```\na\nb\n\n```")
        page.selectAll(0, 3)
        page.sheet.onTextContextMenuItem(android.R.id.copy)
        page.selectAll(4, 4)
        page.sheet.onTextContextMenuItem(android.R.id.paste)

        assertEquals("a\nb\na\nb", page.state.doc.text)
    }

    @Test
    fun copyingABoldWordIntoACodeBlockPastesTheWord() {
        val page = Page("**hi**\n```\n\n```")
        page.selectAll(0, 2)
        page.sheet.onTextContextMenuItem(android.R.id.copy)
        page.selectAll(3, 3)
        page.sheet.onTextContextMenuItem(android.R.id.paste)

        assertEquals("hi\nhi", page.state.doc.text)
    }

    @Test
    fun randomEditsWithoutEnterDrawWhatAFreshFieldDraws() {
        val starts = listOf("a\n- b\n- b\n> c\n```\nd\nd\n```", "- a\n- a\n- a", "# t\n\n- [ ] x\n    - [ ] x\n**y**")
        var worst: String? = null
        var size = Int.MAX_VALUE
        repeat(600) { seed ->
            val random = Random(seed)
            val start = starts.random(random)
            val page = Page(start)
            picture(page.sheet)
            val done = mutableListOf<String>()
            for (step in 0 until 8) {
                val length = page.state.doc.text.length
                val from = random.nextInt(length + 1)
                val to = if (random.nextBoolean()) from else random.nextInt(from, length + 1)
                page.selectAll(from, to)
                when (random.nextInt(1, 5)) {
                    1 -> page.connection.commitText("", 1).also { done += "select $from..$to, delete" }
                    2 -> page.connection.commitText("z", 1).also { done += "select $from..$to, type z" }
                    3 -> page.connection.deleteSurroundingText(1, 0).also { done += "select $from..$to, backspace" }
                    else -> page.connection.setComposingText("qq", 1).also {
                        page.connection.finishComposingText()
                        done += "select $from..$to, compose qq"
                    }
                }
                if (!page.looksFresh()) {
                    if (done.size < size) {
                        size = done.size
                        worst = "seed $seed on ${start.replace("\n", "\\n")}: $done now ${page.state.doc.toMarkdown().replace("\n", "\\n")}"
                    }
                    break
                }
            }
        }
        assertTrue(worst.orEmpty(), worst == null)
    }
}
