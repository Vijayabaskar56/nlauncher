package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.search
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.ProviderResult

/**
 * What the tag manager's Add items page offers. With nothing typed, [apps]; once something is,
 * what Search would find for [query]: the launcher's own matches from [candidates], ranked the
 * same way, then [providerRows] (contacts, events, files and the like). Only rows that can be
 * tagged, each once. A tagged contact among [candidates] is left to its provider's row,
 * unless the user renamed it: its provider does not know that name.
 */
internal fun pickerRows(
    query: String,
    apps: List<LauncherResult>,
    candidates: List<SearchCandidate<LauncherResult>>,
    providerRows: List<LauncherResult>,
    usage: UsageHistory,
    nowMs: Long,
): List<LauncherResult> {
    if (query.isBlank()) return apps
    val ownCandidates = candidates.filterNot { candidate -> candidate.item is ProviderResult && candidate.originalLabel == null }
    val matches = search(ownCandidates, query, usage, nowMs).map { match -> match.item }
    return (matches + providerRows).filter { row -> row.isMarkable }.distinctBy(LauncherResult::id)
}
