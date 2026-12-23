package com.vijayabaskar.nlauncher.tear

import dev.tear.host.Choice
import dev.tear.host.GenDesc
import dev.tear.host.HostCtx
import dev.tear.host.Sent
import dev.tear.host.TearHostApp
import dev.tear.host.TearTest
import dev.tear.host.World
import dev.tear.host.assertCond
import dev.tear.host.g
import dev.tear.host.json.JsonObject
import dev.tear.host.json.JsonValue
import dev.tear.host.json.asString
import dev.tear.host.json.jsonInt
import dev.tear.host.json.jsonStr
import dev.tear.host.wire.TestInfo

/** What people half-type: the signs, digits and words the query rules look for. */
private val PIECES = listOf(
    "+", "-", "*", "/", "^", "%", "=", "(", ")", ".", ",", ":", "@", "#", "$", "&", "?", "!", "'", "\"", "\\", "_", "~", "[", "]", "{", "}", "<", ">", "|",
    " ", "0", "1", "9", "12", "2026", "1e9", "a", "m", "e", "to", "in", "at", "pm", "km", "usd", "eur", "tomorrow", "feb", "30", "http://", "www.", ".com",
    "\u2192", "\u20AC", "\u00F7", "\u00D7", "\u2212", "\u221A", "\u00DF", "\u0130", "\uFB01", "\u0663", "\u0905", "\u4E2D", "\uD83D\uDE00",
) + NAMED_PIECES.keys

private val PIECE = g.element(PIECES.map(::jsonStr))
private val NAME = g.frequency(2 to PIECE, 2 to g.string(0, 12), 1 to g.asciiPrintable(0, 8))

private fun op(name: String, vararg fields: Pair<String, GenDesc>): GenDesc =
    g.objectOf("op" to g.constant(name), *fields)

/**
 * Search driven the way a thumb does it: signs and half words typed one after another, deleted,
 * pasted over and picked from, among apps, contacts, files and events with any name at all. No
 * keystroke may throw, hang or point outside a name, and a thing is always found by its own name.
 */
class SearchTest : TearTest<Unit> {
    override fun info(): TestInfo = TestInfo(
        id = "search",
        description = "No keystroke stops search",
        maxSteps = 12,
        hosts = listOf("search"),
    )

    override fun hosts(): Map<String, (HostCtx) -> TearHostApp> = mapOf("search" to { _ -> SearchHost() })

    override fun state() = Unit

    override fun choices(w: World<Unit>): List<Choice> = listOf(
        Choice.generated("type", op("type", "piece" to PIECE), 12),
        Choice.generated("typeMany", op("typeMany", "piece" to PIECE, "times" to g.element(jsonInt(10), jsonInt(300), jsonInt(5_000))), 1),
        Choice.generated("paste", op("paste", "text" to g.string(0, 60)), 2),
        Choice.generated("backspace", op("backspace"), 2),
        Choice.generated("clear", op("clear")),
        Choice.generated("open", op("open", "row" to g.int(0, 3)), 2),
        Choice.generated("addApp", op("addApp", "name" to NAME), 2),
        Choice.generated("addContact", op("addContact", "name" to NAME, "number" to NAME), 2),
        Choice.generated("addFile", op("addFile", "name" to NAME), 2),
        Choice.generated("addEvent", op("addEvent", "name" to NAME)),
    )

    override fun act(w: World<Unit>, action: JsonValue) {
        w.send("search", action)
    }

    override fun reply(w: World<Unit>, sent: Sent, reply: JsonValue) {
        val r = reply as JsonObject
        fun field(name: String) = r[name]?.asString.orEmpty()
        assertCond(field("crash").isEmpty(), "no-keystroke-throws", field("crash"))
        assertCond(field("slow").isEmpty(), "no-keystroke-hangs", "over a second of work in ${field("slow")}")
        assertCond(field("broken").isEmpty(), "results-fit-their-names", field("broken"))
    }

    override fun check(w: World<Unit>) = Unit
}
