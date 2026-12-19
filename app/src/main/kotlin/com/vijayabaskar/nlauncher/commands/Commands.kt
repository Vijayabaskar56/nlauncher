package com.vijayabaskar.nlauncher.commands

/**
 * Something a query asks for besides a thing on the phone: a sum, a unit or currency conversion,
 * a web search or a link. Each kind is worked out from the typed text alone by one function in this package.
 * Plain Kotlin with no Android imports, so it runs in JVM unit tests; nothing here uses the network:
 * a currency conversion reads rates fetched elsewhere.
 */
sealed interface Command

/** A sum worked out from the query. Null from [calculate] when the query is not one. */
data class Calculation(
    /** The sum as understood, tidied for display, such as `12 × 4`. */
    val expression: String,
    /** The result as plain text, such as `48`. This is what the user copies. */
    val answer: String,
) : Command

/** An amount in one unit expressed in another. Null from [convertUnits] when the query is not one. */
data class Conversion(
    /** The amount as understood, such as `5 km`. */
    val amount: String,
    /** The converted amount with its unit, such as `3.10686 mi`. This is what the user copies. */
    val answer: String,
) : Command

/** A search of the web for [terms]. Nothing is sent until the user opens [url]. */
data class WebSearch(
    /** The site that will be searched, such as `Google`. */
    val engineName: String,
    /** What will be searched for, without the prefix that chose the engine. */
    val terms: String,
    val url: String,
) : Command

/** A web address the user typed. */
data class OpenLink(
    /** The full address to open, with its scheme. */
    val url: String,
    /** The address as shown in the list, without its scheme. */
    val display: String,
) : Command

/** The commands a query asks for, placed where the list shows them. */
data class QueryCommands(
    /** Shown above everything the search found. Null when the query is neither a sum nor a conversion. */
    val answer: Command?,
    /** Shown below everything the search found: a typed address first, then the web search. */
    val web: List<Command>,
)

/**
 * Every command [query] asks for, searching the web with [defaultEngine] when the query names
 * none of the built-in or [customEngines]. A currency conversion needs [rates], and a bare amount
 * converts to [defaultCurrency]; a sum or a unit conversion wins over it. A blank query asks for none.
 */
fun commandsFor(
    query: String,
    defaultEngine: SearchEngine = SearchEngine.Google,
    rates: ExchangeRates? = null,
    defaultCurrency: String = FALLBACK_CURRENCY,
    customEngines: List<CustomEngine> = emptyList(),
): QueryCommands = QueryCommands(
    answer = calculate(query) ?: convertUnits(query) ?: convertCurrency(query, rates, defaultCurrency),
    web = listOfNotNull(linkIn(query), webSearch(query, defaultEngine, customEngines)),
)
