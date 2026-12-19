package com.vijayabaskar.nlauncher.v2

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.commandsFor
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.settings.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.QuickActionContext
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.quickActionSection
import java.time.LocalDate
import java.time.ZoneOffset

// Search with the quick-action pills above the field, built by the real rules from a typed query.

private val quickActionContext = QuickActionContext(
    order = defaultQuickActionOrder,
    engine = SearchEngine.Google,
    customEngines = emptyList(),
    today = LocalDate.of(2026, 12, 20),
    zone = ZoneOffset.UTC,
    dayFirst = true,
)

/** The sections the view model builds for [query] when no app matches it: answer, quick actions, web. */
internal fun quickActionQuerySections(query: String, extra: List<ResultSection> = emptyList()): List<ResultSection> {
    val commands = commandsFor(query)
    return listOfNotNull(
        commands.answer?.let { answer -> ResultSection(ResultSectionKind.Answer, listOf(CommandResult(answer))) },
        quickActionSection(query, quickActionContext),
        ResultSection(ResultSectionKind.Web, commands.web.map(::CommandResult)),
    ) + extra
}

private val noIcons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })

@Composable
internal fun QuickActionSearch(query: String, sections: List<ResultSection> = quickActionQuerySections(query), imeInset: Int = 230) {
    // Search is a launcher surface, drawn dark in either theme.
    NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) {
        LauncherScreen(
            query = query,
            sections = sections,
            onQueryChange = {},
            onLaunch = {},
            icons = noIcons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            statusBarInset = 36.dp,
            navigationBarInset = 26.dp,
            imeInset = imeInset.dp,
        )
    }
}
