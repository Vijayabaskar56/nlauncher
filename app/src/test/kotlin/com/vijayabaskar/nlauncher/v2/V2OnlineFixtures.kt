package com.vijayabaskar.nlauncher.v2

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.search.providerState
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherSearchTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.ArticleResult
import com.vijayabaskar.nlauncher.ui.CommandResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.LocalPinnedNow
import com.vijayabaskar.nlauncher.ui.ResultSection
import com.vijayabaskar.nlauncher.ui.ResultSectionKind
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.WebsiteResult
import com.vijayabaskar.nlauncher.ui.components.V2GestureBar
import com.vijayabaskar.nlauncher.ui.components.V2StatusBar
import com.vijayabaskar.nlauncher.ui.settings.SearchSection
import com.vijayabaskar.nlauncher.ui.settings.SettingsSectionPage
import java.time.LocalDate
import java.time.ZoneId

// Search with the online rows (a currency answer, Wikipedia articles and a site preview) and the
// Search settings' online card, in both themes, for the online-providers screenshots.

private fun square(size: Int, draw: Canvas.() -> Unit): ImageBitmap =
    Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap -> Canvas(bitmap).draw() }.asImageBitmap()

/** A planet on a dark sky, so the round crop and the plate edge both show. */
private val leadImage = square(80) {
    drawColor(0xFF101828.toInt())
    drawCircle(40f, 40f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9C8F84.toInt() })
    drawCircle(32f, 32f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7A6E64.toInt() })
}

/** A favicon: a rounded orange square with a white bar. */
private val favicon = square(48) {
    drawRoundRect(4f, 4f, 44f, 44f, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF26B1D.toInt() })
    drawRect(14f, 21f, 34f, 27f, Paint().apply { color = 0xFFFFFFFF.toInt() })
}

private val appIcon = square(24) {
    drawCircle(12f, 12f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4285F4.toInt() })
}

private val mercuryApp = AppResult(
    InstalledApp(
        component = ComponentName("com.example.mercury", ".MainActivity"),
        user = UserHandle.getUserHandleForUid(0),
        userSerial = 0L,
        label = "Mercury Mail",
    ),
    titleHighlights = listOf(0..6),
)

private val planet = ArticleResult(
    ArticleItem(
        title = "Mercury (planet)",
        summary = "Mercury is the first planet from the Sun and the smallest in the Solar System. It is a rocky planet with a trace atmosphere.",
        url = "https://en.wikipedia.org/wiki/Mercury_(planet)",
        imageUrl = "https://upload.wikimedia.org/mercury.jpg",
        source = "Wikipedia",
        description = "First planet from the Sun",
    ),
)

/** No picture, no description and a long title: the worst case for the row. */
private val element = ArticleResult(
    ArticleItem(
        title = "Mercury poisoning and the history of hatters in nineteenth-century England",
        summary = "Mercury poisoning is a type of metal poisoning due to exposure to mercury.",
        url = "https://en.wikipedia.org/wiki/Mercury_poisoning",
        source = "Wikipedia",
    ),
)

private val site = WebsiteResult(
    WebsiteItem(
        url = "https://www.mercury.com/",
        title = "Mercury — banking for ambitious companies",
        description = "Mercury is a fintech company, not a bank. Banking services are provided through partner banks.",
        iconUrl = "https://www.mercury.com/favicon.ico",
    ),
)

private val web = CommandResult(WebSearch(engineName = "Google", terms = "mercury", url = "https://www.google.com/search?q=mercury"))

private val link = CommandResult(OpenLink(url = "https://mercury.com", display = "mercury.com"))
private val webForSite = CommandResult(WebSearch(engineName = "Google", terms = "mercury.com", url = "https://www.google.com/search?q=mercury.com"))

private val webForCurrency = CommandResult(WebSearch(engineName = "Google", terms = "10 usd to eur", url = "https://www.google.com/search?q=10+usd+to+eur"))

private val icons = RowIcons(
    cached = { result, _ ->
        when (result.id) {
            mercuryApp.id -> appIcon
            planet.id -> leadImage
            site.id -> favicon
            else -> null
        }
    },
    lastShown = { null },
    load = { _, _ -> null },
)

private fun conversion(rateDate: LocalDate) = CommandResult(
    CurrencyConversion(amount = "10 USD", answer = "9.34 EUR", rate = "1 USD = 0.93423 EUR", rateDate = rateDate),
)

@Composable
private fun OnlineSearch(dark: Boolean, query: String, sections: List<ResultSection>) {
    val mode = if (dark) ThemeMode.Dark else ThemeMode.Light
    CompositionLocalProvider(LocalPinnedNow provides FixtureNow) {
        // Search's own theme, as LauncherActivity gives it: a Launcher-surface NLauncherTheme is always dark.
        NLauncherSearchTheme(ThemeSettings(mode = mode)) {
            LauncherScreen(
                query = query,
                sections = sections,
                onQueryChange = {},
                onLaunch = { _, _ -> },
                icons = icons,
                iconStyleKey = 0,
                onOpenSettings = {},
                onShowActions = {},
                onClose = {},
                statusBarInset = 36.dp,
                navigationBarInset = 26.dp,
                imeInset = 0.dp,
            )
        }
    }
}

/** "mercury": an app, two Wikipedia articles (one without a picture) and the web search. */
@Composable
fun SearchWikipediaFixture(dark: Boolean) = OnlineSearch(
    dark = dark,
    query = "mercury",
    sections = listOf(
        ResultSection(ResultSectionKind.Results, listOf<LauncherResult>(mercuryApp)),
        ResultSection(ResultSectionKind.Articles, listOf(planet, element)),
        ResultSection(ResultSectionKind.Web, listOf(web)),
    ),
)

/** "mercury.com": the site's own preview card over the link and web rows. */
@Composable
fun SearchWebsiteFixture(dark: Boolean) = OnlineSearch(
    dark = dark,
    query = "mercury.com",
    sections = listOf(
        ResultSection(ResultSectionKind.Websites, listOf(site)),
        ResultSection(ResultSectionKind.Web, listOf(link, webForSite)),
    ),
)

/** "10 usd to eur" with yesterday's rates, or, with [staleDays], rates that many days old. */
@Composable
fun SearchCurrencyFixture(dark: Boolean, staleDays: Long = 1) = OnlineSearch(
    dark = dark,
    query = "10 usd to eur",
    sections = listOf(
        ResultSection(ResultSectionKind.Answer, listOf(conversion(FixtureNow.atZone(ZoneId.systemDefault()).toLocalDate().minusDays(staleDays)))),
        ResultSection(ResultSectionKind.Web, listOf(webForCurrency)),
    ),
)

/** Settings → Search with online results on, a custom wiki, and currency switched off. */
@Composable
fun SettingsSearchOnlineFixture(dark: Boolean, onlineResults: Boolean = true, wikipediaUrl: String = "https://wiki.example.org") {
    val mode = if (dark) ThemeMode.Dark else ThemeMode.Light
    val online = listOf(SearchProviderId.Wikipedia, SearchProviderId.Websites, SearchProviderId.Currency)
    val providers = online.map { id ->
        id to providerState(id, enabled = id != SearchProviderId.Currency, onlineResults = onlineResults, granted = emptySet<RequiredAccess>())
    }
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        Column(Modifier.fillMaxSize().background(LauncherTheme.colors.bg)) {
            V2StatusBar()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SettingsSectionPage(title = stringResource(R.string.settings_section_search), onBack = {}) {
                    SearchSection(
                        searchEngine = com.vijayabaskar.nlauncher.commands.SearchEngine.Google,
                        appListOrder = com.vijayabaskar.nlauncher.settings.AppListOrder.Alphabetical,
                        learnFromUsage = true,
                        onSearchEngineChange = {},
                        onAppListOrderChange = {},
                        onLearnFromUsageChange = {},
                        onClearUsageHistory = {},
                        showTitle = false,
                        providers = providers,
                        onlineResults = onlineResults,
                        wikipediaUrl = wikipediaUrl,
                    )
                }
            }
            V2GestureBar()
        }
    }
}

/** The wiki address dialog over Settings → Search. */
@Composable
fun WikiAddressDialogFixture(dark: Boolean, url: String) {
    SettingsSearchOnlineFixture(dark = dark)
    val mode = if (dark) ThemeMode.Dark else ThemeMode.Light
    NLauncherTheme(ThemeSettings(mode = mode), surface = V2Surface.Page) {
        com.vijayabaskar.nlauncher.ui.settings.WikiAddressDialog(url = url, onSave = {}, onDismiss = {})
    }
}

private val webForPlanet = CommandResult(WebSearch(engineName = "Google", terms = "mercury planet", url = "https://www.google.com/search?q=mercury+planet"))

/** "mercury planet": no app matches, so the web search is the Enter target, over the articles. */
@Composable
fun SearchArticleTopHitFixture(dark: Boolean) = OnlineSearch(
    dark = dark,
    query = "mercury planet",
    sections = listOf(
        ResultSection(ResultSectionKind.Articles, listOf(planet, element)),
        ResultSection(ResultSectionKind.Web, listOf(webForPlanet)),
    ),
)
