package com.vijayabaskar.nlauncher.notes.text

import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewFuzzTest {
    private fun broken(line: NoteLine): Boolean {
        val doc = NoteDoc(listOf(line))
        return readMarkdown(doc.toMarkdown()).lines != listOf(line.withMarksOnWords())
    }

    private fun shrink(start: NoteLine): NoteLine {
        var line = start
        while (true) {
            val smaller = sequence {
                for (i in line.text.indices) yield(line.copy(text = line.text.removeRange(i, i + 1), styles = line.styles.filterIndexed { at, _ -> at != i }))
                for (i in line.text.indices) {
                    val style = line.styles[i]
                    for (mark in style.marks) yield(line.copy(styles = line.styles.toMutableList().also { it[i] = style.copy(marks = style.marks - mark) }))
                    if (style.link != null) yield(line.copy(styles = line.styles.map { it.copy(link = null) }))
                }
            }.firstOrNull(::broken) ?: return line
            line = smaller
        }
    }

    @Test
    fun anyStyledLineReadsBack() {
        val found = linkedMapOf<String, String>()
        repeat(60_000) { seed ->
            val random = Random(seed)
            val alphabet = listOf("a", "b", " ", "*", "_", "~", "=", "`", "<u>", "</u>", "\\", "[", "]", "(", ")", "#", "-", ".", "!", "1", ">", "\t")
            val text = List(random.nextInt(1, 7)) { alphabet.random(random) }.joinToString("")
            val styles = mutableListOf<Style>()
            while (styles.size < text.length) {
                val style = Style(Mark.entries.filter { random.nextInt(5) == 0 }.toSet(), if (random.nextInt(8) == 0) "https://a.b" else null)
                repeat(minOf(random.nextInt(1, 4), text.length - styles.size)) { styles += style }
            }
            val kind = listOf(LineKind.Text, LineKind.Bullet, LineKind.Quote, LineKind.Heading(1), LineKind.Task(false), LineKind.Numbered(1)).random(random)
            val line = NoteLine(text, kind, styles = styles)
            if (broken(line)) {
                val small = shrink(line)
                val key = small.styles.map { it.marks to (it.link != null) }.toString() + small.kind + small.text
                val doc = NoteDoc(listOf(small))
                found.getOrPut(key) {
                    "${small.kind} ${small.pieces().map { it.first to "${it.second.marks}${it.second.link?.let { "@" } ?: ""}" }} -> ${doc.toMarkdown()} -> " +
                        readMarkdown(doc.toMarkdown()).lines.map { l -> "${l.kind} ${l.pieces().map { it.first to "${it.second.marks}${it.second.link?.let { "@" } ?: ""}" }}" }
                }
            }
        }
        val worst = found.values.sortedBy { it.length }
        assertTrue("${worst.size} shapes\n" + worst.take(40).joinToString("\n"), worst.isEmpty())
    }

    @Test
    fun pathologicalSourcesAreQuick() {
        val slow = mutableListOf<String>()
        for ((name, source) in listOf(
            "brackets" to "[".repeat(50_000), "backticks" to "` `` ".repeat(10_000), "stars" to "*a ".repeat(16_000),
            "deep" to (0 until 300).joinToString("\n") { " ".repeat(it * 4) + "- a" }, "parens" to "[a](" + "(".repeat(50_000),
            "url" to "[a](https://a.b/" + "x".repeat(50_000) + ")",
        )) {
            val started = System.nanoTime()
            val result = runCatching { readMarkdown(source).toMarkdown() }
            val took = (System.nanoTime() - started) / 1_000_000
            println("$name ${took}ms ${result.exceptionOrNull()}")
            if (took > 1000 || result.isFailure) slow += "$name ${took}ms ${result.exceptionOrNull()?.javaClass}"
        }
        assertTrue(slow.toString(), slow.isEmpty())
    }
}
