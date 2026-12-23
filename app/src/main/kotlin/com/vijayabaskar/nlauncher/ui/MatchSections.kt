package com.vijayabaskar.nlauncher.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.vijayabaskar.nlauncher.commands.ExchangeRates
import com.vijayabaskar.nlauncher.commands.QueryCommands
import com.vijayabaskar.nlauncher.commands.commandsFor
import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.SearchMatch
import com.vijayabaskar.nlauncher.search.SearchParts
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.savedBelowFirstNamedApp
import com.vijayabaskar.nlauncher.search.search

private const val TAG = "SearchParts"

/**
 * Debug builds stop on a fault, so it gets fixed; the others log it and carry on. The log names the
 * part, the error's type and the code it came from, never its message, which can hold what was typed.
 */
internal fun searchPartsFor(context: Context): SearchParts =
    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
        SearchParts.Loud
    } else {
        SearchParts { part, fault ->
            Log.e(TAG, "$part failed: ${fault.javaClass.name}\n" + fault.stackTrace.take(LOGGED_FRAMES).joinToString("\n"))
        }
    }

private const val LOGGED_FRAMES = 12

/**
 * What a typed [query] finds without asking a provider: an answer, the matching apps, shortcuts and
 * settings, what the query can be handed to, and the web. Each is worked out apart in [parts], so
 * one that fails leaves the others. If ranking itself fails, names holding the query still show.
 */
internal fun matchSections(
    candidates: List<SearchCandidate<LauncherResult>>,
    history: UsageHistory,
    query: String,
    nowMs: Long,
    rates: ExchangeRates?,
    defaultCurrency: String,
    quickActions: QuickActionContext,
    parts: SearchParts,
): List<ResultSection> {
    val matches = parts.run("matches", { plainMatches(candidates, query) }) {
        savedBelowFirstNamedApp(
            search(candidates, query, history, nowMs),
            isApp = { row -> row is AppResult },
            isSaved = { row -> row is ProviderResult },
        )
    }
    val commands = parts.run("commands", { QueryCommands(answer = null, web = emptyList()) }) {
        commandsFor(query, quickActions.engine, rates, defaultCurrency, quickActions.customEngines)
    }
    return listOfNotNull(
        ResultSection(ResultSectionKind.Answer, listOfNotNull(commands.answer).map(::CommandResult)),
        ResultSection(ResultSectionKind.Results, matches.map { match -> match.item.withHighlights(match.labelHighlights) }),
        parts.run("quick actions", { null }) { quickActionSection(query, quickActions) },
        ResultSection(ResultSectionKind.Web, commands.web.map(::CommandResult)),
    ).filter { section -> section.results.isNotEmpty() }
}

private fun plainMatches(candidates: List<SearchCandidate<LauncherResult>>, query: String): List<SearchMatch<LauncherResult>> =
    candidates
        .filter { candidate -> candidate.label.contains(query.trim(), ignoreCase = true) }
        .map { candidate -> SearchMatch(candidate.item, labelHighlights = emptyList()) }
