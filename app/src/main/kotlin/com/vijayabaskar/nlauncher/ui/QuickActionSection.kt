package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.CustomEngine
import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.SearchableApp
import com.vijayabaskar.nlauncher.apps.ProfileKind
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
    /** The apps the user added to search inside that are still installed, in their order. */
    val searchApps: List<SearchableApp> = emptyList(),
    val customActions: List<CustomIntentAction> = emptyList(),
    /** The package of the sibling app that takes a new note; null while none is installed. */
    val noteTaker: String? = null,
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
    val offered = quickActionsFor(query, kind, context.order, search, context.zone, context.searchApps, context.customActions, context.noteTaker)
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

/**
 * The apps these settings search inside, named as the app list names them, in the user's order.
 * An app no longer installed in the personal profile is left out until it comes back.
 */
internal fun LauncherSettings.searchableApps(installed: List<InstalledApp>): List<SearchableApp> {
    if (searchInApps.isEmpty()) return emptyList()
    val byPackage = installed.filter { app -> app.profile == ProfileKind.Personal }.associateBy { app -> app.component.packageName }
    return searchInApps.mapNotNull { packageName -> byPackage[packageName]?.let { app -> SearchableApp(packageName, app.label) } }
}
