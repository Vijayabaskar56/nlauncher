package com.vijayabaskar.nlauncher.ui

import android.content.ComponentName
import android.os.Process
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.files.FileKind
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.RequiredAccess
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.settings.ThemeSettings
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.ThemeMode
import com.vijayabaskar.nlauncher.theme.V2Surface
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Draws Search and All apps with whatever a phone can hold: contacts with no number, files with no
 * date, names in any script, the same row in two sections. A list that throws while it draws closes
 * the launcher and nothing can catch it, so odd rows have to be drawn here first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-mdpi")
class RandomListsTest {
    @get:Rule
    val rule = createComposeRule()

    private val icons = RowIcons(cached = { _, _ -> null }, lastShown = { null }, load = { _, _ -> null })
    private val names = listOf(
        "", " ", "Uber", "Über", "Zoom", "Żabka", "1Password", "~tilde", "🔥", "\uD83D", "\u0301", "ß", "İstanbul", "日本", "العربية", "\u202Eabc",
        "a", "Maya", "line\nbreak", "long name ".repeat(400),
    )

    private inner class Shapes(seed: Int) {
        val random = Random(seed)
        fun name() = names.random(random)
        fun <T> maybe(make: () -> T): T? = if (random.nextBoolean()) make() else null
        fun <T> some(max: Int, make: () -> T): List<T> = List(random.nextInt(max + 1)) { make() }

        /** A small range, so the same id turns up twice. */
        fun id() = random.nextInt(12)

        fun app() = InstalledApp(ComponentName("com.example.a${id()}", "Main"), Process.myUserHandle(), 0, name())

        fun result(): LauncherResult = when (random.nextInt(8)) {
            0, 1 -> AppResult(app())
            2 -> ShortcutResult(AppShortcut("com.example.a${id()}", "s${id()}", Process.myUserHandle(), 0, name(), null), maybe(::app))
            3 -> {
                val phones = some(3) { "+44 20 7946 0${100 + id()}" }
                ContactResult(
                    ContactItem(
                        lookupKey = "k${id()}",
                        lookupUri = "content://contacts/${id()}",
                        name = name(),
                        phones = phones,
                        emails = some(2) { "maya@example.com" },
                        photoUri = maybe { "content://contacts/photo" },
                        numbers = maybe { phones.map { phone -> ContactNumber(phone, maybe(::name)) } }.orEmpty(),
                        hasDefaultNumber = random.nextBoolean(),
                    ),
                )
            }
            4 -> EventResult(EventItem(id().toLong(), name(), 0, maybe { 3_600_000L } ?: 0, random.nextBoolean(), maybe(::name), maybe { 0 }, maybe(::name)))
            5 -> FileResult(
                FileItem(
                    "content://media/${id()}", name(), maybe { "audio/mpeg" }, maybe(::name), FileKind.entries.random(random),
                    maybe { "3 MB" }, maybe { "Yesterday" }, maybe { random.nextLong(-1, 10_000_000) },
                ),
            )
            6 -> ArticleResult(ArticleItem(name(), maybe(::name), "https://example.com/${id()}", maybe { "https://example.com/i.png" }, name(), maybe(::name)))
            else -> WebsiteResult(WebsiteItem("https://example.com/${id()}", name(), maybe(::name), maybe { "https://example.com/i.png" }))
        }

        /** Sections as the view model hands them over: in order, no empty one, no result twice in one. */
        fun sections(typed: Boolean): List<ResultSection> = ResultSectionKind.entries
            .filter { kind -> (kind in BrowseKinds) != typed && kind != ResultSectionKind.QuickActions && random.nextInt(3) > 0 }
            .map { kind ->
                val rows: List<LauncherResult> = when (kind) {
                    ResultSectionKind.Applications -> some(20) { AppResult(app()) }
                    ResultSectionKind.Answer -> listOf(CommandResult(Calculation(name(), name())))
                    ResultSectionKind.Web -> listOf(CommandResult(WebSearch(name(), name(), "https://example.com")))
                    ResultSectionKind.Contacts -> some(4, ::result) + listOfNotNull(maybe { AccessResult(listOf(RequiredAccess.entries.random(random))) })
                    ResultSectionKind.Photos -> some(6) { FileResult(FileItem("content://media/${id()}", name(), kind = FileKind.Image)) }
                    else -> some(8, ::result)
                }
                ResultSection(kind, rows.distinctBy(LauncherResult::id), random.nextBoolean(), rows.size + random.nextInt(3))
            }
            .filter { section -> section.results.isNotEmpty() }
    }

    private fun assertUnique(seed: Int, what: String, keys: List<Any>) =
        assertEquals("$what, seed $seed: repeated keys", emptySet<Any>(), keys.groupingBy { key -> key }.eachCount().filterValues { count -> count > 1 }.keys)

    @Test
    fun noListRepeatsAKey() {
        for (seed in 1..3_000) {
            val shapes = Shapes(seed)
            assertUnique(seed, "matches", typedCards(shapes.sections(typed = true)).map(CardEntry::key))
            val columns = shapes.maybe { 1 + shapes.random.nextInt(6) }
            assertUnique(seed, "browse", browseEntries(shapes.sections(typed = false), gridColumns = columns).map(BrowseEntry::key))
        }
    }

    /** Draws [content] for each seed in turn, in one composition, so rows are also reused for unlike rows. */
    private fun drawEach(seeds: IntRange, content: @Composable (Int) -> Unit) {
        var seed by mutableStateOf(seeds.first)
        rule.setContent {
            NLauncherTheme(ThemeSettings(mode = ThemeMode.Dark), surface = V2Surface.Launcher) { content(seed) }
        }
        for (next in seeds) {
            try {
                rule.runOnUiThread { seed = next }
                rule.waitForIdle()
            } catch (error: Throwable) {
                throw AssertionError("drawing seed $next failed: $error", error)
            }
        }
    }

    @Test
    fun searchDrawsAnyRows() = drawEach(1..150) { seed ->
        val shapes = Shapes(seed)
        val typed = seed % 3 != 0
        val query = if (typed) "q$seed" else ""
        LauncherScreen(
            query = query,
            sections = shapes.sections(typed),
            sectionsQuery = query,
            onQueryChange = {},
            onLaunch = { _, _ -> },
            icons = icons,
            iconStyleKey = 0,
            onOpenSettings = {},
            onShowActions = {},
            onClose = {},
            focusReady = false,
            statusBarInset = 0.dp,
            navigationBarInset = 0.dp,
            imeInset = 0.dp,
            appsLayout = AllAppsLayout.entries.random(shapes.random),
        )
    }

    @Test
    fun allAppsDrawsAnyNames() = drawEach(1..80) { seed ->
        val shapes = Shapes(seed)
        AllAppsScreenV2(
            apps = shapes.some(24) { AppResult(shapes.app()) }.distinctBy(LauncherResult::id),
            tags = emptyList(),
            appTags = emptyMap(),
            icons = icons,
            iconStyleKey = 0,
            badgeCount = { 0 },
            onLaunch = { _, _ -> },
            onShowActions = {},
            onEditTags = {},
            layout = AllAppsLayout.entries.random(shapes.random),
        )
    }
}
