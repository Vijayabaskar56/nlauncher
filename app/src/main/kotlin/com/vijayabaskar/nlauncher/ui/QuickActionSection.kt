package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.CustomEngine
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.classifyQuery
import com.vijayabaskar.nlauncher.commands.quickActionsFor
import com.vijayabaskar.nlauncher.commands.webSearch
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import java.time.LocalDate
import java.time.ZoneId

/** What a query's quick actions depend on besides the query: the user's settings, and the day and place now. */
internal data class QuickActionContext(
    /** The kinds the user offers, in their order; empty while quick actions are off. */
    val order: List<QuickActionKind>,
    val engine: SearchEngine,
    val customEngines: List<CustomEngine>,
    val today: LocalDate,
    val zone: ZoneId,
    val dayFirst: Boolean,
)

/**
 * The quick actions [query] offers, as the section Search draws as pills by the field. Null when
 * it offers none. Its first row may take Enter (see `QuickActionResult.takesEnter`); the others
 * never do, so Enter passes on to the next section.
 */
internal fun quickActionSection(query: String, context: QuickActionContext): ResultSection? {
    if (context.order.isEmpty()) return null
    val kind = classifyQuery(query, context.today, context.dayFirst) ?: return null
    val search = webSearch(query, context.engine, context.customEngines)
    val offered = quickActionsFor(query, kind, context.order, search, context.zone)
    if (offered.isEmpty()) return null
    return ResultSection(
        ResultSectionKind.QuickActions,
        offered.map { offer -> QuickActionResult(offer.action, offer.display, takesEnter = offer.takesEnter) },
    )
}

/** The quick-action kinds these settings offer, in the user's order; none while quick actions are switched off. */
internal fun LauncherSettings.offeredQuickActionKinds(): List<QuickActionKind> =
    if (!isProviderEnabled(SearchProviderId.QuickActions)) {
        emptyList()
    } else {
        effectiveQuickActions().filter { entry -> entry.enabled }.map { entry -> entry.kind }
    }

/** The user's switched-on web engines, as the web search reads them. */
internal fun LauncherSettings.customSearchEngines(): List<CustomEngine> =
    webEngines.filter { engine -> engine.enabled }.map { engine -> CustomEngine(engine.name, engine.urlTemplate, engine.prefix) }
