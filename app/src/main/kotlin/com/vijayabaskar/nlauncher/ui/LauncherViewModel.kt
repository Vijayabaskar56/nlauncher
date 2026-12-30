package com.vijayabaskar.nlauncher.ui

import android.app.Application
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vijayabaskar.nlauncher.apps.AppRepository
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.apps.LabelTransliterator
import com.vijayabaskar.nlauncher.apps.LaunchOrigin
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.ui.home.HomeLanding
import com.vijayabaskar.nlauncher.ui.home.LaunchLandingRules
import com.vijayabaskar.nlauncher.ui.components.animationsDisabled
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.ShortcutRepository
import com.vijayabaskar.nlauncher.commands.Calculation
import com.vijayabaskar.nlauncher.commands.Command
import com.vijayabaskar.nlauncher.commands.Conversion
import com.vijayabaskar.nlauncher.commands.CurrencyConversion
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.WebSearch
import com.vijayabaskar.nlauncher.commands.ExchangeRates
import com.vijayabaskar.nlauncher.commands.defaultCurrencyFor
import com.vijayabaskar.nlauncher.apps.LauncherProfile
import com.vijayabaskar.nlauncher.apps.ProfileRepository
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.apps.ProfileRules
import com.vijayabaskar.nlauncher.homegrid.HomeGrid
import com.vijayabaskar.nlauncher.homegrid.HomeResult
import com.vijayabaskar.nlauncher.icons.IconPack
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.icons.LauncherIconSource
import com.vijayabaskar.nlauncher.icons.iconStyleFor
import com.vijayabaskar.nlauncher.plugins.SiblingApps
import com.vijayabaskar.nlauncher.search.ProviderRequest
import com.vijayabaskar.nlauncher.search.ResultCaps
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.SearchCandidate
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.providerAnswers
import com.vijayabaskar.nlauncher.search.providerState
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.search.mostUsed
import com.vijayabaskar.nlauncher.search.recent
import com.vijayabaskar.nlauncher.search.recordingLaunch
import com.vijayabaskar.nlauncher.settings.AppListOrder
import com.vijayabaskar.nlauncher.settings.GestureAction
import com.vijayabaskar.nlauncher.settings.HomeGesture
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.DataStoreSettingsRepository
import com.vijayabaskar.nlauncher.settings.IconRef
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.TagEntry
import com.vijayabaskar.nlauncher.settings.SettingsRepository
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingDestination
import com.vijayabaskar.nlauncher.settingsearch.SettingTarget
import com.vijayabaskar.nlauncher.settingsearch.SettingsCatalog
import com.vijayabaskar.nlauncher.system.Permissions
import com.vijayabaskar.nlauncher.system.SystemActions
import com.vijayabaskar.nlauncher.system.attemptSystemCall
import com.vijayabaskar.nlauncher.system.systemCallOr
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.ui.tags.MarkedResults
import com.vijayabaskar.nlauncher.ui.tags.effectiveTags
import com.vijayabaskar.nlauncher.ui.tags.isMarkable
import com.vijayabaskar.nlauncher.ui.tags.MarkedItemLookup
import com.vijayabaskar.nlauncher.ui.tags.lookUpMarked
import com.vijayabaskar.nlauncher.ui.tags.pickerRows
import com.vijayabaskar.nlauncher.ui.tags.toSavedResult
import com.vijayabaskar.nlauncher.ui.tags.withFavorite
import com.vijayabaskar.nlauncher.ui.tags.withHidden
import com.vijayabaskar.nlauncher.ui.tags.withItemTags
import com.vijayabaskar.nlauncher.settings.paletteIdFor
import com.vijayabaskar.nlauncher.theme.resolvePalette
import com.vijayabaskar.nlauncher.theme.resolveTokens
import com.vijayabaskar.nlauncher.usage.DataStoreUsageRepository
import com.vijayabaskar.nlauncher.usage.UsageRepository
import com.vijayabaskar.nlauncher.widgets.WidgetLog
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.vijayabaskar.nlauncher.commands.CustomEngine
import com.vijayabaskar.nlauncher.commands.CustomIntentAction
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.commands.QuickActionKind
import com.vijayabaskar.nlauncher.commands.SearchableApp
import com.vijayabaskar.nlauncher.apps.SearchPlaces
import com.vijayabaskar.nlauncher.apps.searchActivityPackages
import com.vijayabaskar.nlauncher.apps.searchPlacesOn
import com.vijayabaskar.nlauncher.commands.readsDayFirst
import java.time.ZoneId

private const val STOP_SHARING_AFTER_MS = 5_000L

/** Icons the warm-up asks for at once. Matches the icon source's render threads, so a row's own load waits behind at most this many. */
private const val WARM_WORKERS = 4

/** More rows than the tallest phone shows at the most compact density. */
private const val FIRST_SCREEN_ROWS = 24
private const val FIRST_SCREEN_WAIT_MS = 250L

/** Rows in the Suggested section. */
private const val SUGGESTED_APPS = 4

/** Rows in the Recent section while nothing is typed. */
private const val RECENT_APPS = 4

/** Most-used ids read to fill Suggested; more than it shows, since shortcuts, settings and favourites are skipped. */
private const val MOST_USED_SCAN = 64

/** Recent ids read to fill Recent after favourites and missing apps are skipped. */
private const val RECENT_SCAN = 64

private const val APP_KIND_ORDER = 0
private const val SHORTCUT_KIND_ORDER = 1
private const val SETTING_KIND_ORDER = 2

/** Contacts, events and files found through their tags or the user's names come after the launcher's own kinds. */
private const val SAVED_KIND_ORDER = 3

/** The two top-level launcher surfaces. Settings opens over whichever one is showing. */
enum class Surface { Home, Search }

/** Which Search surface shows: the search list, the A-Z all-apps browser or the tags overview. */
enum class SearchPanel { Search, AllApps, Tags }

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val appRepository = AppRepository(application)
    private val settingsRepository: SettingsRepository = DataStoreSettingsRepository.getInstance(application)

    private val usageRepository: UsageRepository = DataStoreUsageRepository.getInstance(application)
    private val settingsCatalog = SettingsCatalog(application)
    private val systemActions = SystemActions(application)
    private val permissions = Permissions.getInstance(application)
    private val siblings = SiblingApps.getInstance(application).installed

    /** Every flow below that builds a list does it through this: an exception in one closes the launcher. */
    private val parts = searchPartsFor(application)

    /** Every source besides apps, shortcuts and settings; see `ui/SearchProviders.kt`. */
    private val providers = providerRegistry.map { registration -> registration.create(application) }
    private val resultImages = resultImageLoaders(application)
    private val exchangeRates = OnlineServices.get(application).rates

    // These listen for package changes until closed, so they live exactly as long as this view model.
    private val iconSource = LauncherIconSource(application)
    private val shortcutRepository = ShortcutRepository(application)
    private val profileRepository = ProfileRepository(application)

    /** Decides and plays Home's landing when an app opened from an icon closes back to it. */
    private val launchLandingRules = LaunchLandingRules()
    internal val homeLanding = HomeLanding()

    /** Counts app list reloads. An updated app can ship a new icon, so screens reload icons when it moves. */
    var appListGeneration by mutableIntStateOf(0)
        private set

    /** The day calendar icons were last drawn for. */
    var iconDay by mutableLongStateOf(LocalDate.now().toEpochDay())
        private set

    /**
     * Every profile with its state; null until first read. For the profile filters and the
     * Profiles page: an app's own profile is `InstalledApp.profile`.
     */
    val profiles: StateFlow<List<LauncherProfile>?> = profileRepository.profiles
        .map<List<LauncherProfile>, List<LauncherProfile>?> { profiles -> profiles }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), null)

    /**
     * Null until the repository delivers its first app list, even an empty one. A locked private
     * space's apps are left out here, so Home, Search, history and suggestions all lose them; what
     * the user stored about them stays.
     */
    private val installedApps: StateFlow<List<InstalledApp>?> = combine(
        appRepository.installedApps.onEach { appListGeneration++ },
        profiles,
    ) { apps, knownProfiles -> apps.filter { app -> ProfileRules.isShown(app.profile, app.userSerial, knownProfiles) } }
        .map<List<InstalledApp>, List<InstalledApp>?> { apps -> apps }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), null)

    /** Null until the stored settings are read, so the first frame is never drawn in the wrong theme. */
    val settings: StateFlow<LauncherSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val iconPacks: StateFlow<List<IconPack>> = iconSource.iconPacks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    /** Every app's published shortcuts, read while the launcher has the Home role; none from a locked private space. */
    val shortcuts: StateFlow<List<AppShortcut>> = combine(shortcutRepository.shortcuts, profiles) { all, knownProfiles ->
        all.filter { shortcut -> ProfileRules.isShown(shortcut.profile, shortcut.userSerial, knownProfiles) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    var query by mutableStateOf("")
        private set

    /** What this Search session shows; back to the default filters each time Search opens or closes. */
    var searchFilters by mutableStateOf(SearchFilters.fromDefaults(emptySet()))
        private set

    private val filters = snapshotFlow { searchFilters }

    private val showHidden = snapshotFlow { searchFilters.showHidden }.distinctUntilChanged()

    /** The surface showing under Settings. Starts on Home, with no search field or keyboard. */
    var surface by mutableStateOf(Surface.Home)
        private set

    /** True when the next Search opening slides down from the top; false rises from the bottom. */
    var searchFromTop by mutableStateOf(false)
        private set

    /** The Search surface showing: the results list, All apps or Tags. */
    var searchPanel by mutableStateOf(SearchPanel.Search)
        private set

    /** The page Home last settled on. */
    var homePage by mutableIntStateOf(0)
        private set

    /** The open folder's id; null while no folder overlay is showing. */
    var openFolderId by mutableStateOf<String?>(null)
        private set

    /** Bumped by every Home press; HomeScreen cancels drags and menus when it moves. */
    var homeResets by mutableIntStateOf(0)
        private set

    /** True when the last Home press arrived while Home was already on screen, so it also goes to page 0. */
    var homeResetToFirstPage by mutableStateOf(false)
        private set

    /**
     * Bumped by a Home button press that found Home showing with no Search, Settings or folder over
     * it. HomeScreen runs the Home button gesture when it also rests on page 0 with nothing open.
     */
    var homeButtonPresses by mutableIntStateOf(0)
        private set

    /** Search was opened by a gesture that leaves the keyboard down until the field is tapped. */
    var searchKeyboardHidden by mutableStateOf(false)
        private set

    var isSettingsOpen by mutableStateOf(false)
        private set

    /** True while the tag manager shows over Settings, opened from it; Back returns to Settings. */
    var isTagManagerOverSettings by mutableStateOf(false)
        private set

    /** The part of the settings screen to open at; null opens it at the top. */
    var settingsSection by mutableStateOf<LauncherSettingsSection?>(null)
        private set

    /** Bumped on every Settings open so a reopen always starts a fresh Settings session. */
    var settingsSession by mutableIntStateOf(0)
        private set

    /** The row whose actions are shown; null while the action panel is closed. */
    var actionTarget by mutableStateOf<LauncherResult?>(null)
        private set

    /** The app being customised or the result being renamed, under its own name rather than the user's. */
    var customizing by mutableStateOf<LauncherResult?>(null)
        private set

    private val appOverrides = settings
        .map { currentSettings -> currentSettings?.appOverrides.orEmpty() }
        .distinctUntilChanged()

    /** Every installed app, hidden ones included, carrying the label the user gave it. */
    val allApps: StateFlow<List<InstalledApp>> = combine(installedApps, appOverrides) { installed, overrides ->
        installed.orEmpty().withOverriddenLabels(overrides)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    private val hiddenApps = settings
        .map { currentSettings -> currentSettings?.hiddenApps.orEmpty() }
        .distinctUntilChanged()

    /** The profile kinds the user left out of Search. */
    private val profilesHiddenFromSearch = settings
        .map { currentSettings -> currentSettings?.profilesHiddenFromSearch.orEmpty() }
        .distinctUntilChanged()

    /** The apps the list and search show: every app the user has not hidden, outside profiles left out of Search. */
    val apps: StateFlow<List<InstalledApp>> = combine(allApps, hiddenApps, profilesHiddenFromSearch) { all, hidden, hiddenKinds ->
        all.filter { app -> app.id !in hidden && ProfileRules.isSearchable(app.profile, hiddenKinds) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    /**
     * Every installed app by id, hidden ones included, or null until the first app list arrives.
     * Home tells the two apart so tiles draw placeholders rather than dissolving at launch.
     */
    val homeApps: StateFlow<Map<String, InstalledApp>?> =
        combine(installedApps, appOverrides) { installed, overrides ->
            installed?.withOverriddenLabels(overrides)?.associateBy { app -> app.id }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), null)

    private val marks = settings
        .map { currentSettings ->
            val current = currentSettings ?: LauncherSettings()
            Marks(
                favorites = current.favoriteResults,
                tags = current.resultTags,
                hiddenResults = current.hiddenResults,
                saved = current.savedResults,
                tagList = current.effectiveTags(),
                names = current.resultNames,
                shortcutsOff = current.appOverrides.filterValues { override -> !override.shortcutsInSearch }.keys,
            )
        }
        .distinctUntilChanged()

    /** Where each registered provider stands, in registry order: off, waiting for online or access, or ready. */
    private val providerStates = combine(settings, permissions.granted) { currentSettings, granted ->
        val current = currentSettings ?: LauncherSettings()
        providers.associate { provider ->
            provider.id to providerState(provider.id, current.isProviderEnabled(provider.id), current.onlineResults, granted)
        }
    }.distinctUntilChanged()

    /** The providers that read marked items by key, by provider. */
    private val markedLookups: Map<SearchProviderId, MarkedItemLookup> =
        providers.mapNotNull { provider -> (provider as? MarkedItemLookup)?.let { lookup -> provider.id to lookup } }.toMap()

    /** Bumped when Search or the tag manager opens, so marked contacts and files are read again. */
    private val markedRefresh = MutableStateFlow(0)

    /**
     * The tagged, starred and hidden contacts, events and files as their providers read them now,
     * by key. Only providers that are on and have access are asked; the rest add nothing.
     */
    private val liveMarked: StateFlow<Map<String, ProviderResult>> =
        combine(marks.map { currentMarks -> currentMarks.keys }.distinctUntilChanged(), providerStates, markedRefresh) { keys, states, _ -> keys to states }
            .mapLatest { (keys, states) -> lookUpMarked(keys, states, markedLookups) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyMap())

    /** Turns tagged, starred and hidden keys back into rows, hidden apps included; see [MarkedResults]. */
    val markedResults: StateFlow<MarkedResults> = combine(allApps, shortcuts, marks, liveMarked) { all, shortcuts, currentMarks, live ->
        MarkedResults(all, shortcuts, settingsCatalog.destinations, currentMarks.saved, live, currentMarks.names)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), MarkedResults(emptyList(), emptyList(), emptyList(), emptyMap()))

    /** The pinned tags the empty Search screen shows as chips, each with the rows it filters to. */
    val tagShelf: StateFlow<TagShelf> = combine(markedResults, marks, hiddenApps) { lookup, currentMarks, hidden ->
        val pinned = currentMarks.tagList.filter(TagEntry::pinned).map(TagEntry::name)
        parts.run("tag shelf", ::TagShelf) {
            TagShelf(
                tags = pinned,
                items = pinned.associateWith { tag ->
                    lookup.resolveAll(currentMarks.taggedKeys(tag)).filterNot { row -> row.isHiddenBy(hidden, currentMarks.hiddenResults) }
                },
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), TagShelf())

    private val searchPreferences = combine(settings, allApps, siblings) { currentSettings, installed, siblingApps ->
        val current = currentSettings ?: LauncherSettings()
        SearchPreferences(
            engine = current.searchEngine,
            appListOrder = current.appListOrder,
            learnFromUsage = current.learnFromUsage,
            quickActionKinds = current.offeredQuickActionKinds(),
            customEngines = current.customSearchEngines(),
            searchApps = current.searchableApps(installed),
            customActions = current.customIntentActions,
            noteTaker = siblingApps.noteTaker,
        )
    }
        .distinctUntilChanged()

    private val resultNames = settings
        .map { currentSettings -> currentSettings?.resultNames.orEmpty() }
        .distinctUntilChanged()

    /** Null until the stored history is read, so the list is never built without it and then reordered. */
    private val usage: StateFlow<UsageHistory?> = usageRepository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), null)

    /**
     * The Latin spellings of app and shortcut labels, and of the names the user gave results, written
     * in another script, by label. Worked out apart from the candidates and empty until ready, so the
     * first list never waits for ICU to load its rules; the candidates are rebuilt once when the
     * spellings arrive. On a phone whose labels are all in Latin letters it stays empty and costs a
     * script check per label.
     */
    private val latinSpellings: StateFlow<Map<String, List<String>>> =
        combine(allApps, shortcuts, resultNames) { all, available, names ->
            all.map(InstalledApp::label) + available.map(AppShortcut::label) + names.values
        }
            .map { labels -> parts.run("Latin spellings", { emptyMap() }) { LabelTransliterator.latinSpellingsByLabel(labels) } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyMap())

    private val shortcutsAndSpellings = combine(shortcuts, latinSpellings) { available, spellings -> available to spellings }

    /**
     * Everything a query can find. Built when the apps, shortcuts, their spellings or tags change
     * and kept between keystrokes, so what a candidate works out about its label is worked out once.
     */
    private val candidates = combine(apps, shortcutsAndSpellings, marks, liveMarked, profilesHiddenFromSearch) { visibleApps, (available, spellings), currentMarks, live, hiddenKinds ->
        searchCandidates(visibleApps, available.filter { shortcut -> ProfileRules.isSearchable(shortcut.profile, hiddenKinds) }, currentMarks, live, spellings)
    }

    /**
     * What the Search field can find: [candidates], plus hidden apps and results while the eye shows
     * them. Apart from [candidates], so the eye never reaches the tag picker. A locked private
     * space's apps are not in [allApps], so the eye cannot show them.
     */
    private val searchFieldCandidates =
        combine(
            combine(allApps, hiddenApps, showHidden) { all, hidden, show -> Triple(all, hidden, show) },
            shortcutsAndSpellings,
            marks,
            liveMarked,
            profilesHiddenFromSearch,
        ) { (all, hidden, show), (available, spellings), currentMarks, live, hiddenKinds ->
            val searchable = all.filter { app -> (show || app.id !in hidden) && ProfileRules.isSearchable(app.profile, hiddenKinds) }
            val shownMarks = if (show) currentMarks.copy(hiddenResults = emptySet()) else currentMarks
            searchCandidates(searchable, available.filter { shortcut -> ProfileRules.isSearchable(shortcut.profile, hiddenKinds) }, shownMarks, live, spellings)
        }

    /** Every hidden app and result the eye shows on the browse view, hidden apps first. */
    private val hiddenRows =
        combine(allApps, hiddenApps, profilesHiddenFromSearch, marks, markedResults) { all, hidden, hiddenKinds, currentMarks, lookup ->
            val hiddenAppRows = all
                .filter { app -> app.id in hidden && ProfileRules.isSearchable(app.profile, hiddenKinds) }
                .map(::AppResult)
            parts.run("hidden rows", { hiddenAppRows }) {
                (hiddenAppRows + lookup.resolveAll(currentMarks.hiddenResults)).distinctBy(LauncherResult::id)
            }
        }

    /**
     * The shortcuts pinned to Home, by the tile id that names them; null until first read, so
     * their tiles wait rather than vanish at launch. None from a locked private space.
     */
    val homeShortcuts: StateFlow<Map<String, AppShortcut>?> = combine(shortcutRepository.pinnedShortcuts, profiles) { pinned, knownProfiles ->
        pinned
            .filter { shortcut -> ProfileRules.isShown(shortcut.profile, shortcut.userSerial, knownProfiles) }
            .associateBy(AppShortcut::id)
    }
        .map<Map<String, AppShortcut>, Map<String, AppShortcut>?> { byId -> byId }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), null)

    /** Whether currency conversions may use the ECB's rates: the currency switch, behind online results. */
    private val currencyReady = settings
        .map { currentSettings ->
            val current = currentSettings ?: LauncherSettings()
            val id = SearchProviderId.Currency
            providerState(id, current.isProviderEnabled(id), current.onlineResults, granted = emptySet()) == ProviderState.Ready
        }
        .distinctUntilChanged()

    /** The rates a conversion reads, or null while currency is off: rates still in memory are not used. */
    private val ratesInUse = combine(currencyReady, exchangeRates.rates) { ready, rates -> if (ready) rates else null }
        // Each refresh parses a new set; one day's rates never change, so the list rebuilds only for a new day.
        .distinctUntilChanged { old, new -> old?.date == new?.date }

    init {
        // New default filters from Settings start a new session, so Back to Search shows them.
        viewModelScope.launch {
            combine(settings.map { current -> current?.searchFiltersOff }.filterNotNull(), siblings.map { found -> found.hasNotes }, ::Pair)
                .distinctUntilChanged()
                .collect { resetFilters() }
        }
        // Once each time Search shows, not per keystroke; offline it loads the last rates kept on disk.
        viewModelScope.launch {
            combine(snapshotFlow { surface == Surface.Search }, currencyReady) { searching, ready -> searching && ready }
                .distinctUntilChanged()
                .filter { refreshNow -> refreshNow }
                .collect { attemptSystemCall { exchangeRates.refresh() } }
        }
    }

    /**
     * Favourites, recents, suggestions and every app: what a blank field shows. Built apart from
     * the query and kept, so clearing the field shows it at once instead of after a rebuild. Only
     * the first list waits for its first screen of icons; later ones have them in memory.
     */
    private val browseSections =
        combine(
            combine(apps, hiddenApps) { visibleApps, hidden -> visibleApps to hidden },
            combine(marks, markedResults) { currentMarks, lookup -> currentMarks to lookup },
            usage.filterNotNull(),
            searchPreferences,
        ) { (visibleApps, hidden), (currentMarks, lookup), history, preferences ->
            // This list is built as the launcher starts, so without its apps there would be no way in at all.
            parts.run("browse list", { listOf(ResultSection(ResultSectionKind.Applications, visibleApps.map(::AppResult))) }) {
                val historyInUse = effectiveUsage(history, preferences.learnFromUsage)
                val favorites = lookup.resolveAll(currentMarks.favorites).filterNot { row -> row.isHiddenBy(hidden, currentMarks.hiddenResults) }
                homeSections(visibleApps, favorites, historyInUse, preferences.appListOrder)
            }.also { home ->
                if (!firstScreenDrawn) firstScreenDrawn = drawFirstScreen(home)
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), null)

    /** [searchFieldCandidates] and each app's shortcuts among them, grouped once per change, never per keystroke. */
    private class Searchable(val candidates: List<SearchCandidate<LauncherResult>>) {
        val shortcutsOf: Map<String, List<ShortcutResult>> = shortcutsByApp(candidates.asSequence().map { candidate -> candidate.item })
    }

    /** What [baseSections] found, and the shortcuts a single matching app may add. */
    private class BaseSections(val query: String, val sections: List<ResultSection>, val shortcutsOf: Map<String, List<ShortcutResult>>)

    /** The browse list while nothing is typed, else the matching apps, shortcuts, settings and commands, with the query they answer. */
    private val baseSections =
        combine(
            browseSections.filterNotNull(),
            searchFieldCandidates.map(::Searchable),
            usage.filterNotNull(),
            combine(searchPreferences, snapshotFlow { query }, ratesInUse) { preferences, currentQuery, rates ->
                Triple(preferences, currentQuery, rates)
            },
            combine(showHidden, hiddenRows) { show, rows -> if (show) rows else emptyList() },
        ) { browse, searchable, history, preferencesQueryAndRates, shownHidden ->
            val (preferences, currentQuery, rates) = preferencesQueryAndRates
            if (currentQuery.isBlank()) {
                // The eye's hidden items lead the browse view, where the user looks after turning it on.
                val hiddenSection = listOf(ResultSection(ResultSectionKind.Hidden, shownHidden)).filter { section -> section.results.isNotEmpty() }
                BaseSections(currentQuery, hiddenSection + browse, searchable.shortcutsOf)
            } else {
                val historyInUse = effectiveUsage(history, preferences.learnFromUsage)
                BaseSections(currentQuery, matchSections(searchable.candidates, historyInUse, currentQuery, preferences, rates), searchable.shortcutsOf)
            }
        }

    /** What the ready providers found for the current query; a keystroke cancels searches still running. */
    private val providerFindings = providerAnswers(
        combine(
            snapshotFlow { query },
            providerStates,
            filters,
            // Notes installed or removed while a query shows asks that query again, as new photo access does.
            combine(permissions.readableFiles, siblings, ::Pair),
        ) { currentQuery, states, currentFilters, readable ->
            ProviderRequest(
                currentQuery,
                // A source filtered out is never asked, so "Apps only" sends nothing to the web.
                providers.filter { provider -> states[provider.id] == ProviderState.Ready && currentFilters.runs(provider.id) },
                caps = currentFilters.caps,
                readable = readable,
            )
        }.distinctUntilChanged(),
    )

    private val hiddenResults = settings
        .map { currentSettings -> currentSettings?.hiddenResults.orEmpty() }
        .distinctUntilChanged()

    private val accessRowAllowed = settings
        .map { currentSettings -> currentSettings?.searchAccessRow ?: true }
        .distinctUntilChanged()

    /**
     * Whether a maps app and the Play Store can take a search, for a query nothing on the phone
     * matches. Asked of the package manager again when the apps change, never per keystroke.
     */
    private val searchPlaces = installedApps.filterNotNull()
        .mapLatest { systemCallOr(SearchPlaces(hasMaps = false, hasPlayStore = false)) { searchPlacesOn(getApplication()) } }
        .flowOn(Dispatchers.IO)
        .onStart { emit(SearchPlaces(hasMaps = false, hasPlayStore = false)) }
        .distinctUntilChanged()

    private val playStoreName = application.getString(R.string.card_play_store)

    /**
     * The list, top to bottom: [baseSections], with what the providers found slotted in after the
     * matches, and the query it was built for. A provider's candidates are matched against that
     * same query; a ranked answer to an earlier query is held over or dropped as
     * `providerSections` decides, against this query rather than the runner's.
     */
    val sections: StateFlow<QuerySections> =
        combine(
            baseSections,
            providerFindings,
            combine(providerStates, searchPlaces) { states, places -> states to places },
            combine(usage.filterNotNull(), searchPreferences) { history, preferences -> effectiveUsage(history, preferences.learnFromUsage) },
            combine(hiddenResults, resultNames, accessRowAllowed, filters, ::RowSettings),
        ) { base, findings, (states, places), historyInUse, (hidden, names, accessRowOn, currentFilters) ->
            parts.run("sections", { QuerySections(base.query, base.sections) }) {
                // An app the user is plainly typing the name of keeps the access row out of the way.
                val showAccessRow = accessRowOn && !hasStrongAppMatch(base.sections, base.query)
                // A source filtered out reads as off, so the access row never asks for it either.
                val askedStates = states.mapValues { (id, state) -> if (currentFilters.runs(id)) state else ProviderState.Off }
                val extra = providerSections(
                    base.query,
                    askedStates,
                    findings.outputs,
                    historyInUse,
                    if (currentFilters.showHidden) emptySet() else hidden,
                    nowMs = System.currentTimeMillis(),
                    showAccessRow = showAccessRow,
                    answeredFor = findings.answeredFor,
                    caps = currentFilters.caps,
                    searchParts = parts,
                    names = names,
                )
                val shown = withAppShortcuts(
                    filteredSections(mergeProviderSections(base.sections, extra), currentFilters),
                    currentFilters,
                    base.shortcutsOf,
                )
                // An online source may answer much later, so only the phone's own are waited for.
                val isSettled = askedStates.all { (id, state) ->
                    id.online || state != ProviderState.Ready || findings.answeredFor[id] == base.query
                }
                QuerySections(
                    base.query,
                    withSearchElsewhere(shown, currentFilters, isSettled, webSearchIn(base.sections), searchPlaceActions(places, base.query, playStoreName)),
                )
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), QuerySections("", emptyList()))

    /** What the tag manager's Add items field holds; searched like the Search field, but apart from it. */
    var pickQuery by mutableStateOf("")
        private set

    /** What the ready providers found for [pickQuery]; runs only while Add items is showing. */
    private val pickFindings = providerAnswers(
        combine(snapshotFlow { pickQuery }, providerStates) { currentQuery, states ->
            ProviderRequest(currentQuery, providers.filter { provider -> states[provider.id] == ProviderState.Ready }, ResultCaps.Picker)
        }.distinctUntilChanged(),
    )

    /** What Add items offers for [pickQuery]: the visible apps while it is blank, else every kind it finds; see [pickerRows]. */
    val pickResults: StateFlow<List<LauncherResult>> =
        combine(
            combine(apps, candidates) { visibleApps, searchable -> visibleApps to searchable },
            pickFindings,
            providerStates,
            combine(usage.filterNotNull(), searchPreferences) { history, preferences -> effectiveUsage(history, preferences.learnFromUsage) },
            combine(snapshotFlow { pickQuery }, hiddenResults, resultNames) { currentQuery, hidden, names -> Triple(currentQuery, hidden, names) },
        ) { (visibleApps, searchable), findings, states, historyInUse, queryHiddenAndNames ->
            val (currentQuery, hidden, names) = queryHiddenAndNames
            val nowMs = System.currentTimeMillis()
            parts.run("picker rows", { emptyList() }) {
                val found = providerSections(
                    currentQuery, states, findings.outputs, historyInUse, hidden, nowMs,
                    answeredFor = findings.answeredFor,
                    caps = ResultCaps.Picker,
                    searchParts = parts,
                    names = names,
                )
                    .flatMap { section -> section.results }
                pickerRows(currentQuery, visibleApps.map(::AppResult), searchable, found, historyInUse, nowMs)
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MS), emptyList())

    fun onPickQueryChange(newQuery: String) {
        pickQuery = newQuery
    }

    /**
     * The icon each row showed last, in any style. A row whose icon must be drawn again (a new
     * style, a new day) shows this until the new one lands, instead of going blank.
     */
    private val shownIcons = ConcurrentHashMap<String, ImageBitmap>()

    /** The size and style rows last drew their icons at; null until the list first asks. */
    @Volatile
    private var rowIconRequest: RowIconRequest? = null

    private var searchOpened = false

    @Volatile
    private var firstScreenDrawn = false
    private var warmStarted = false
    private var warmSectionsJob: Job? = null
    private var iconWarmJob: Job? = null
    private var lastIconWarmKey: IconWarmKey? = null

    fun onQueryChange(newQuery: String) {
        query = newQuery
    }

    fun clearQuery() {
        query = ""
    }

    /** Shows Search, rising from the bottom. Called by the Home search button. */
    fun openSearch() {
        openSearch(fromTop = false)
    }

    private fun openSearch(fromTop: Boolean, keyboardHidden: Boolean = false) {
        markedRefresh.value++
        searchKeyboardHidden = keyboardHidden
        resetFilters()
        searchFromTop = fromTop
        searchPanel = SearchPanel.Search
        searchOpened = true
        warmSectionsJob?.cancel()
        warmSectionsJob = null
        surface = Surface.Search
    }

    /** Returns to Home and forgets what was typed. */
    fun closeSearch() {
        surface = Surface.Home
        searchPanel = SearchPanel.Search
        query = ""
        resetFilters()
        // Search goes with whatever sheet was still leaving over it, before that sheet could say it had left.
        dismissActions()
        stopCustomizing()
    }

    /** A tap on [filter]'s chip; see [SearchFilters.toggled]. */
    fun toggleFilter(filter: ResultFilter) {
        searchFilters = searchFilters.toggled(filter)
    }

    /** The Online chip; see [SearchFilters.toggledOnline]. It narrows only: it cannot turn online results on. */
    fun toggleOnlineFilter() {
        searchFilters = searchFilters.toggledOnline()
    }

    /** The eye: shows hidden apps and results until Search closes. */
    fun setHiddenShown(show: Boolean) {
        searchFilters = searchFilters.withHiddenShown(show)
    }

    /** Back to the default filters, as at the start of a session. */
    fun resetFilters() {
        searchFilters = SearchFilters.fromDefaults(settings.value?.searchFiltersOff.orEmpty(), siblings.value.hasNotes)
    }

    /** Opens the A-Z all-apps browser over the Search surface. */
    fun openAllApps() {
        searchPanel = SearchPanel.AllApps
    }

    /** Opens the tags overview over the Search surface. */
    fun openTags() {
        markedRefresh.value++
        pickQuery = ""
        searchPanel = SearchPanel.Tags
    }

    /** Leaves All apps or Tags for the search list. */
    fun closeSearchPanel() {
        searchPanel = SearchPanel.Search
    }

    /**
     * Whether Home and Search draw in dark mode: the theme mode, or the system's for System. Themed
     * icons take their colours from it, so the warm-up renders the same icons the screens ask for.
     */
    private val appearanceIsDark = MutableStateFlow(true)

    fun setAppearanceDark(isDark: Boolean) {
        appearanceIsDark.value = isDark
    }

    /** Starts the search chain once, after Home's first frame. */
    fun warmSearch() = warmSearch(rowIconSizePx = 0, gridIconSizePx = 0)

    /**
     * Warms what Home and Search need once Home's first frame is drawn: the dock and current page
     * at the grid's icon size first, then the rest of the grid, then the row-size icons. Warms
     * again, cancelling the previous warm-up, whenever the icon style, the icon sizes or the
     * installed app set change. The sections that back Search warm once. The icon style is
     * derived from the current settings on every emission, so palette changes never warm under
     * an old style; the sizes fall back to stored settings and densities computed here.
     */
    /** What the warm-up derives off the main thread before scheduling the icon loads. */
    private class IconWarmPlan(
        val iconStyle: IconStyle,
        val rowIconStyle: IconStyle,
        val gridSizePx: Int,
        val rowSizePx: Int,
        val key: IconWarmKey,
        val gridApps: List<InstalledApp>,
        val visibleApps: List<InstalledApp>,
    )

    fun warmSearch(rowIconSizePx: Int, gridIconSizePx: Int) {
        if (warmStarted) return
        warmStarted = true
        val context = getApplication<Application>()
        val density = context.resources.displayMetrics.density
        viewModelScope.launch {
            iconSource.trimDiskCache()
            combine(
                settings.filterNotNull(),
                installedApps.filterNotNull(),
                appearanceIsDark,
            ) { currentSettings, installed, isDark ->
                // Relabelling and sorting every app runs off the main thread; settings change on
                // every drag and Home edit, so this must not parse or sort on the UI thread.
                val theme = currentSettings.theme
                val palette = resolvePalette(
                    context = context,
                    paletteId = theme.paletteIdFor(isDark = isDark),
                    customPalettes = theme.customPalettes,
                    isDark = isDark,
                )
                val colors = resolveTokens(palette, theme, isDark = isDark, surface = V2Surface.Launcher).colors
                val iconStyle = iconStyleFor(currentSettings.icons, colors, onCard = false)
                val gridSizePx = (gridIconSizeDp(currentSettings.home) * density).roundToInt()
                    .takeIf { size -> size > 0 } ?: gridIconSizePx
                val rowSizePx = (V2Spacing.leadingPlate.value * density).roundToInt()
                    .takeIf { size -> size > 0 } ?: rowIconSizePx
                val apps = installed.withOverriddenLabels(currentSettings.appOverrides)
                val key = IconWarmKey(
                    style = iconStyle,
                    rowSizePx = rowSizePx,
                    gridSizePx = gridSizePx,
                    appIds = installed.mapTo(HashSet()) { app -> app.id },
                )
                val appsById = apps.associateBy { app -> app.id }
                IconWarmPlan(
                    iconStyle = iconStyle,
                    rowIconStyle = iconStyleFor(currentSettings.icons, colors, onCard = true),
                    gridSizePx = gridSizePx,
                    rowSizePx = rowSizePx,
                    key = key,
                    gridApps = homeWarmOrder(currentSettings.home, homePage).mapNotNull(appsById::get),
                    visibleApps = apps.filterNot { app -> app.id in currentSettings.hiddenApps },
                )
            }
                .flowOn(Dispatchers.Default)
                .collect { plan ->
                    if (plan.key == lastIconWarmKey) return@collect
                    lastIconWarmKey = plan.key
                    iconWarmJob?.cancel()
                    iconWarmJob = viewModelScope.launch {
                        warmInOrder(apps = plan.gridApps, sizePx = plan.gridSizePx, style = plan.iconStyle)
                        warmIcons(plan.visibleApps, plan.rowSizePx, plan.rowIconStyle)
                        startSectionsWarm()
                    }
                }
        }
    }

    private fun startSectionsWarm() {
        if (searchOpened || warmSectionsJob != null) return
        warmSectionsJob = viewModelScope.launch {
            sections.collect { }
        }
    }

    /** Draws [apps]' icons at [sizePx] in order, [WARM_WORKERS] at a time. */
    private suspend fun warmInOrder(apps: List<InstalledApp>, sizePx: Int, style: IconStyle) {
        if (apps.isEmpty()) return
        val next = AtomicInteger()
        coroutineScope {
            repeat(WARM_WORKERS) {
                launch {
                    while (true) {
                        val app = apps.getOrNull(next.getAndIncrement()) ?: break
                        loadIcon(app, sizePx, style)
                    }
                }
            }
        }
    }

    fun onHomePageSettled(page: Int) {
        homePage = page
    }

    fun onOpenFolder(folderId: String?) {
        openFolderId = folderId
    }

    /**
     * Home pressed: closes Search and any folder. When Home was already showing, it also resets
     * Home to page 0; a press that brings the launcher back from an app keeps the current page.
     */
    fun onHomePressed(resetToFirstPage: Boolean, homeButtonOnHome: Boolean = false) {
        if (homeButtonOnHome && surface == Surface.Home && openFolderId == null) homeButtonPresses++
        closeSearch()
        openFolderId = null
        homeResetToFirstPage = resetToFirstPage
        homeResets++
    }

    /** A Home button pressed inside the launcher (on Search or Settings) is not a return from an app. */
    fun onHomeButtonInsideLauncher() {
        launchLandingRules.onHomeButton()
    }

    /** The launcher went to the background, as it does when an app opens. */
    fun onHomeStopped() {
        launchLandingRules.onStop()
    }

    /**
     * Home has come back to the front (resume): lands from the icon of the app just opened, if one
     * was opened, Home is showing and motion is allowed.
     */
    fun onHomeReturned() {
        val landing = launchLandingRules.onHomeReturned(
            nowMs = SystemClock.uptimeMillis(),
            homeShowing = surface == Surface.Home && !isSettingsOpen && openFolderId == null,
            motionAllowed = !animationsDisabled(getApplication()),
        ) ?: return
        homeLanding.play(landing.icon)
    }

    /** Home's window regained focus; only lands when the launcher actually stopped since the launch. */
    fun onHomeWindowFocusGained() {
        val landing = launchLandingRules.onFocusGained(
            nowMs = SystemClock.uptimeMillis(),
            homeShowing = surface == Surface.Home && !isSettingsOpen && openFolderId == null,
            motionAllowed = !animationsDisabled(getApplication()),
        ) ?: return
        homeLanding.play(landing.icon)
    }

    /**
     * Opens [result] and remembers that the user picked it for what they typed. A command is run
     * and not remembered: it is worked out from the query, so there is nothing to rank next time.
     * True when something opened, so the user is on the way out. [onUnavailable] tells them the app
     * is not there; every other failure has been told by [SystemActions]. [origin] says where on the
     * screen the tapped icon is, so the app window grows out of it.
     */
    fun launch(
        result: LauncherResult,
        origin: LaunchOrigin? = null,
        onUnavailable: () -> Unit = ::toastUnavailable,
        landingIcon: HomeItemKey? = null,
    ): Boolean {
        val typed = query
        val launched = when (result) {
            is AppResult -> appRepository.launch(result.app, origin)
            is ShortcutResult -> shortcutRepository.launch(result.shortcut, origin)
            is SettingResult -> when (val target = result.setting.target) {
                is SettingTarget.System -> settingsCatalog.open(target)
                is SettingTarget.Launcher -> {
                    openSettings(target.section)
                    true
                }
            }
            is CommandResult -> return run(result.command)
            // The Search screen asks for access itself (rememberAccessRequester); there is nothing to open.
            is AccessResult -> return false
            is ProviderResult -> {
                // When nothing opened it, SystemActions has already told the user why.
                if (!systemActions.open(result)) return false
                if (!result.remembersPick) return true
                true
            }
        }
        if (!launched) {
            onUnavailable()
            return false
        }
        when (result) {
            is AppResult -> launchLandingRules.onLaunch(
                landingIcon ?: HomeItemKey.App(result.app.id),
                SystemClock.uptimeMillis(),
            )
            is ShortcutResult -> launchLandingRules.onLaunch(HomeItemKey.App(result.shortcut.id), SystemClock.uptimeMillis())
            else -> Unit
        }
        viewModelScope.launch {
            if (settings.value?.learnFromUsage != false) {
                usageRepository.update { history -> history.recordingLaunch(result.id, typed, System.currentTimeMillis()) }
            }
        }
        return true
    }

    /** For a launch from Home or a gesture, where no page is there to show a message on. */
    private fun toastUnavailable() {
        Toast.makeText(getApplication<Application>(), R.string.action_app_unavailable, Toast.LENGTH_SHORT).show()
    }

    /** Deletes every recorded launch and pick, leaving settings and backups as they are. */
    fun clearUsageHistory() {
        viewModelScope.launch { usageRepository.update { UsageHistory() } }
    }

    /** Whether [command] opened something; copying an answer leaves the user where they are. */
    private fun run(command: Command): Boolean {
        val answer = when (command) {
            is Calculation -> command.answer
            is Conversion -> command.answer
            is CurrencyConversion -> command.answer
            is WebSearch -> return systemActions.openLink(command.url)
            is OpenLink -> return systemActions.openLink(command.url)
        }
        systemActions.copy(answer)
        return false
    }

    /** Launches a home tile's app, tapped at [origin], and remembers the pick, as a search row does. */
    fun launchApp(app: InstalledApp, origin: LaunchOrigin? = null, landingIcon: HomeItemKey? = null) {
        launch(AppResult(app), origin, landingIcon = landingIcon)
    }

    /** Launches one of an app's shortcuts from its long-press menu, growing out of [origin] when known. */
    fun launchShortcut(shortcut: AppShortcut, origin: LaunchOrigin? = null) {
        val launched = shortcutRepository.launch(shortcut, origin)
        if (launched) launchLandingRules.onLaunch(HomeItemKey.App(shortcut.id), SystemClock.uptimeMillis())
    }

    /** A pinned shortcut's tile icon, badged for its profile like an app's. */
    suspend fun loadShortcutIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? = shortcutRepository.loadIcon(shortcut, sizePx)

    fun cachedShortcutIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? = shortcutRepository.cachedIcon(shortcut, sizePx)

    /**
     * Pauses or resumes a work profile, or locks or unlocks a private space. Off the main thread:
     * locking stops a whole user, which can take a while. [onRefused] runs when the system said no.
     */
    fun setProfileLocked(profile: LauncherProfile, locked: Boolean, onRefused: () -> Unit) {
        viewModelScope.launch {
            val accepted = withContext(Dispatchers.IO) { profileRepository.setLocked(profile, locked) }
            if (!accepted) onRefused()
        }
    }

    /** Opens the system's wallpaper picker from Home's edit bar. */
    fun openWallpaper() {
        systemActions.openWallpaper()
    }

    /** Runs what the user chose for [gesture]. */
    fun onGesture(gesture: HomeGesture) {
        val home = settings.value?.home ?: return
        val fromTop = gesture == HomeGesture.PullDown || gesture == HomeGesture.TwoFingerSwipeDown
        when (home.actionFor(gesture)) {
            GestureAction.Notifications -> systemActions.expandNotifications()
            GestureAction.QuickSettings -> systemActions.expandQuickSettings()
            GestureAction.LauncherSettings -> openSettings()
            // Without access these would do nothing; the Gestures page says how to turn it on.
            GestureAction.LockScreen -> if (!systemActions.lockScreen()) openSettings(LauncherSettingsSection.Gestures)
            GestureAction.Recents -> if (!systemActions.showRecents()) openSettings(LauncherSettingsSection.Gestures)
            GestureAction.PowerMenu -> if (!systemActions.showPowerMenu()) openSettings(LauncherSettingsSection.Gestures)
            GestureAction.OpenSearch -> openSearch(fromTop = fromTop)
            GestureAction.OpenSearchKeyboardHidden -> openSearch(fromTop = fromTop, keyboardHidden = true)
            GestureAction.TagManager -> {
                openSearch(fromTop = fromTop)
                openTags()
            }
            GestureAction.LaunchResult -> launchGestureTarget(home.gestureTargets[gesture])
            // The Home menu and the widget picker belong to the Home screen's own state.
            GestureAction.HomeMenu, GestureAction.WidgetPicker, GestureAction.None -> Unit
            // Stored already but not offered until the widget panel exists.
            GestureAction.WidgetPanel -> Unit
        }
    }

    /** Opens the app or shortcut a gesture names, or says it is gone. */
    private fun launchGestureTarget(serialized: String?) {
        val key = serialized?.let(ResultKey::parse)
        val launched = when (key?.kind) {
            ResultKind.App -> allApps.value.firstOrNull { app -> app.id == key.value }?.let { app ->
                launchApp(app)
                true
            }
            ResultKind.Shortcut -> shortcuts.value.firstOrNull { shortcut -> shortcut.id == key.value }?.let { shortcut ->
                launchShortcut(shortcut)
                true
            }
            else -> null
        }
        if (launched == null) toastUnavailable()
    }

    fun openSettings(section: LauncherSettingsSection? = null) {
        settingsSection = section
        settingsSession++
        isSettingsOpen = true
    }

    fun closeSettings() {
        isSettingsOpen = false
        isTagManagerOverSettings = false
        settingsSection = null
    }

    /** The Settings page's bottom pill: hands over to Search, which also finds settings pages. */
    fun openSearchFromSettings() {
        closeSettings()
        clearQuery()
        openSearch()
    }

    /** Leaves Settings for Home, forgetting what was typed. */
    fun openHomeFromSettings() {
        closeSettings()
        clearQuery()
        closeSearch()
    }

    /** Leaves Settings for the A-Z All apps screen. */
    fun openAllAppsFromSettings() {
        closeSettings()
        clearQuery()
        openSearch()
        openAllApps()
    }

    /** Opens the tag manager over Settings, which stays open beneath it so Back returns there. */
    fun openTagsFromSettings() {
        markedRefresh.value++
        pickQuery = ""
        isTagManagerOverSettings = true
    }

    fun closeTagManagerOverSettings() {
        isTagManagerOverSettings = false
    }

    /** Places [app] on Home at the current page, or says why it could not be. */
    suspend fun addToHome(app: InstalledApp): AddToHomeOutcome {
        var outcome = AddToHomeOutcome.NoRoom
        settingsRepository.update { current ->
            when (val result = HomeGrid.addingApp(current.home, app.id, preferredPage = homePage)) {
                is HomeResult.Placed -> {
                    outcome = AddToHomeOutcome.Added
                    current.copy(home = result.home)
                }
                is HomeResult.AlreadyThere -> {
                    outcome = AddToHomeOutcome.AlreadyThere
                    current
                }
                HomeResult.NoRoom -> {
                    outcome = AddToHomeOutcome.NoRoom
                    current
                }
            }
        }
        return outcome
    }

    fun showActions(result: LauncherResult) {
        actionTarget = result
    }

    fun dismissActions() {
        actionTarget = null
    }

    /** Call when the launcher comes to the front: the Home role, and with it the shortcuts, may have changed. */
    fun refreshShortcuts() {
        shortcutRepository.refresh()
    }

    /** Stars or unstars [result]; one search only finds while something is typed is saved so it can be drawn without. */
    fun setFavorite(result: LauncherResult, isFavorite: Boolean) {
        val key = result.resultKey?.takeIf { result.isMarkable } ?: return
        updateSettings { current -> current.withFavorite(key.serialized, isFavorite, result.toSavedResult()) }
    }

    fun setHidden(result: LauncherResult, isHidden: Boolean) {
        val key = result.resultKey?.takeIf { result.isMarkable } ?: return
        setHidden(key, isHidden, result.toSavedResult())
    }

    fun setHidden(key: ResultKey, isHidden: Boolean, saved: SavedResult? = null) {
        updateSettings { current -> current.withHidden(key, isHidden, saved) }
    }

    /** Stores the user's tags for [result]; an empty list removes them. */
    fun setTags(result: LauncherResult, tags: List<String>) {
        val key = result.resultKey?.takeIf { result.isMarkable } ?: return
        updateSettings { current -> current.withItemTags(key.serialized, tags, result.toSavedResult()) }
    }

    /** Runs one of [result]'s own actions (see [runOwnAction]); [onUnavailable] when nothing on the phone does it. */
    fun runOwnAction(result: LauncherResult, action: ResultAction, onUnavailable: () -> Unit) {
        // Undispatched up to the first wait: a share sheet should answer in the frame the finger lifts.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (!systemActions.runOwnAction(getApplication(), result, action)) onUnavailable()
        }
    }

    /** Opens the system's details page for [app]; false when the system refused. */
    fun openAppInfo(app: InstalledApp): Boolean = appRepository.openAppInfo(app)

    /** Asks the system to uninstall [app]; false when it could not be asked. */
    fun uninstall(app: InstalledApp): Boolean = appRepository.uninstall(app)

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        val origin = WidgetLog.callSite()
        viewModelScope.launch {
            settingsRepository.update { current ->
                transform(current).also { next -> WidgetLog.removalOrigin(current.home.widgets, next.home.widgets, origin) }
            }
        }
    }

    fun startCustomizing(result: LauncherResult) {
        customizing = when (result) {
            is AppResult -> installedApps.value.orEmpty().firstOrNull { installed -> installed.id == result.id }?.let(::AppResult) ?: result
            else -> result.withName(null)
        }
    }

    fun stopCustomizing() {
        customizing = null
    }

    /** Calls [result] by [name] everywhere, or by its own name again when that is null. */
    fun saveName(result: LauncherResult, name: String?) {
        val key = result.resultKey?.takeIf { result.canBeRenamed } ?: return
        updateSettings { current -> current.withResultName(key.serialized, name) }
    }

    fun saveOverride(app: InstalledApp, override: AppOverride?) {
        updateSettings { current ->
            val overrides = if (override == null) current.appOverrides - app.id else current.appOverrides + (app.id to override)
            current.copy(appOverrides = overrides)
        }
    }

    /** Call when the launcher comes back to the front, so a calendar icon never shows yesterday. */
    fun refreshIconDay() {
        iconDay = LocalDate.now().toEpochDay()
    }

    /** The icon a result row shows, with the user's replacement for [app] applied. */
    suspend fun loadIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.loadIcon(app, sizePx, style, replacementIcon(app))?.also { icon -> shownIcons[app.id] = icon }

    /** [loadIcon]'s result if it is in memory; cheap enough to call while composing. */
    fun cachedIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.cachedIcon(app, sizePx, style, replacementIcon(app))

    /** The icon [app]'s row showed last, in whatever style was current then. */
    fun lastShownIcon(app: InstalledApp): ImageBitmap? = shownIcons[app.id]

    /** The icon a row shows. A setting's row draws a glyph instead, so it has none. */
    suspend fun loadRowIcon(result: LauncherResult, sizePx: Int, style: IconStyle): ImageBitmap? = when (result) {
        is AppResult -> loadIcon(result.app, sizePx, style)
        is QuickActionResult -> searchedApp(result)?.let { app -> loadIcon(app, sizePx, style) }
        is ShortcutResult -> shortcutRepository.loadIcon(result.shortcut, sizePx)
        is ProviderResult -> resultImages[result.key.kind]?.load(result, sizePx)
        is SettingResult, is CommandResult, is AccessResult -> null
    }

    /** [loadRowIcon]'s result if it is in memory; cheap enough to call while composing. */
    fun cachedRowIcon(result: LauncherResult, sizePx: Int, style: IconStyle): ImageBitmap? = when (result) {
        is AppResult -> cachedIcon(result.app, sizePx, style)
        is QuickActionResult -> searchedApp(result)?.let { app -> cachedIcon(app, sizePx, style) }
        is ShortcutResult -> shortcutRepository.cachedIcon(result.shortcut, sizePx)
        is ProviderResult -> resultImages[result.key.kind]?.cached(result, sizePx)
        is SettingResult, is CommandResult, is AccessResult -> null
    }

    /** The app a search-in-app row searches, whose icon it shows; null for any other quick action. */
    private fun searchedApp(result: QuickActionResult): InstalledApp? {
        val packageName = (result.action as? QuickAction.SearchInApp)?.packageName ?: return null
        return allApps.value.firstOrNull { app -> app.profile == ProfileKind.Personal && app.component.packageName == packageName }
    }

    /**
     * The installed apps whose own search a quick action can open: an exported activity that takes
     * a search the way `startActivity` sends one, with the default category. Read off the main thread.
     */
    suspend fun searchableApps(): List<InstalledApp> {
        val packages = withContext(Dispatchers.IO) { systemCallOr(emptySet()) { searchActivityPackages(getApplication()) } }
        return allApps.value.filter { app -> app.profile == ProfileKind.Personal && app.component.packageName in packages }
            .distinctBy { app -> app.component.packageName }
            .sortedBy { app -> app.label.lowercase() }
    }

    /** What a row shows while its own icon loads. A shortcut borrows its app's icon, so its row is never blank. */
    fun lastShownRowIcon(result: LauncherResult): ImageBitmap? = when (result) {
        is AppResult -> lastShownIcon(result.app)
        is ShortcutResult -> result.app?.let(::lastShownIcon)
        is SettingResult, is CommandResult, is ProviderResult, is AccessResult -> null
    }

    /**
     * Draws every app's row icon ahead of time, in list order, so a row has its icon before it
     * scrolls into view. Then it lists the chosen pack's icons, so the icon picker opens at once.
     * Call it again whenever the apps or the style change; cancelling it leaves finished icons cached.
     */
    suspend fun warmIcons(apps: List<InstalledApp>, sizePx: Int, style: IconStyle) {
        rowIconRequest = RowIconRequest(sizePx, style)
        // Before the app list arrives there is nothing to draw, and listing the pack now would
        // compete with the first screen's icons for the pack's resources.
        if (apps.isEmpty()) return
        val ids = apps.mapTo(HashSet()) { app -> app.id }
        shownIcons.keys.retainAll(ids)
        // Favourites and suggestions sit above the alphabetical list, so their icons are drawn first.
        val leading = sections.value.sections.firstScreenApps().filter { app -> app.id in ids }
        val inListOrder = (leading + apps).distinctBy { app -> app.id }
        val next = AtomicInteger()
        coroutineScope {
            repeat(WARM_WORKERS) {
                launch {
                    while (true) {
                        val app = inListOrder.getOrNull(next.getAndIncrement()) ?: break
                        loadIcon(app, sizePx, style)
                    }
                }
            }
        }
        style.settings.iconPackPackage?.let { pack -> iconSource.packIcons(pack) }
    }

    /** The icon [app] has without the user's replacement, for the "use app icon" choice. */
    suspend fun loadOwnIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.loadIcon(app, sizePx, style)

    fun cachedOwnIcon(app: InstalledApp, sizePx: Int, style: IconStyle): ImageBitmap? =
        iconSource.cachedIcon(app, sizePx, style)

    suspend fun packIcons(packPackage: String): List<IconRef> = iconSource.packIcons(packPackage)

    suspend fun loadPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = iconSource.loadPackIcon(icon, sizePx)

    fun cachedPackIcon(icon: IconRef, sizePx: Int): ImageBitmap? = iconSource.cachedPackIcon(icon, sizePx)

    private fun replacementIcon(app: InstalledApp): IconRef? = settings.value?.appOverrides?.get(app.id)?.icon

    private fun homeSections(
        apps: List<InstalledApp>,
        favorites: List<LauncherResult>,
        history: UsageHistory,
        appListOrder: AppListOrder,
    ): List<ResultSection> {
        val nowMs = System.currentTimeMillis()
        val mostUsedIds = history.mostUsed(nowMs, maxOf(MOST_USED_SCAN, apps.size))
        // Favourites of every kind lead; homeGroups keeps starred apps out of Recent and Suggested.
        val groups = homeGroups(
            items = apps,
            idOf = InstalledApp::id,
            favoriteIds = favorites.filterIsInstance<AppResult>().map { result -> result.app.id },
            mostUsedIds = mostUsedIds,
            suggestedLimit = SUGGESTED_APPS,
            recentIds = history.recent(nowMs, RECENT_SCAN),
            recentLimit = RECENT_APPS,
        )
        val applications = orderApplications(
            items = apps,
            idOf = InstalledApp::id,
            labelOf = InstalledApp::label,
            mostUsedIds = mostUsedIds,
            order = appListOrder,
        )
        return listOf(
            ResultSection(ResultSectionKind.Favorites, favorites),
            ResultSection(ResultSectionKind.Recent, groups.recent.map(::AppResult)),
            ResultSection(ResultSectionKind.Suggested, groups.suggested.map(::AppResult)),
            ResultSection(ResultSectionKind.Applications, applications.map(::AppResult)),
        ).filter { section -> section.results.isNotEmpty() }
    }

    private fun searchCandidates(
        apps: List<InstalledApp>,
        shortcuts: List<AppShortcut>,
        marks: Marks,
        live: Map<String, ProviderResult>,
        latinSpellings: Map<String, List<String>>,
    ): List<SearchCandidate<LauncherResult>> = parts.run("candidates", { apps.map { app -> appSearchCandidate(app, emptyMap()) } }) {
        launcherCandidates(apps, shortcuts, settingsCatalog.destinations, marks, live, latinSpellings)
    }

    private fun matchSections(
        candidates: List<SearchCandidate<LauncherResult>>,
        history: UsageHistory,
        query: String,
        preferences: SearchPreferences,
        rates: ExchangeRates?,
    ): List<ResultSection> = matchSections(
        candidates,
        history,
        query,
        nowMs = System.currentTimeMillis(),
        rates,
        defaultCurrencyFor(Locale.getDefault()),
        QuickActionContext(
            order = preferences.quickActionKinds,
            engine = preferences.engine,
            customEngines = preferences.customEngines,
            today = LocalDate.now(),
            zone = ZoneId.systemDefault(),
            dayFirst = readsDayFirst(Locale.getDefault()),
            searchApps = preferences.searchApps,
            customActions = preferences.customActions,
            noteTaker = preferences.noteTaker,
        ),
        parts,
    )

    /**
     * Holds a new list back until its first screen of icons is in memory, for at most
     * [FIRST_SCREEN_WAIT_MS], so rows appear with their icons instead of filling in a moment later.
     * From the disk cache that takes a few frames; with nothing cached it gives up and shows the rows.
     * Returns false when the list has not asked for icons yet, so there was nothing to wait for.
     */
    private suspend fun drawFirstScreen(sections: List<ResultSection>): Boolean {
        val request = rowIconRequest ?: return false
        withTimeoutOrNull(FIRST_SCREEN_WAIT_MS) {
            coroutineScope {
                sections.firstScreenApps().forEach { app -> launch { loadIcon(app, request.sizePx, request.style) } }
            }
        }
        return true
    }

    private class RowIconRequest(val sizePx: Int, val style: IconStyle)

    /** Everything that decides which icons the warm-up draws and at what size. */
    private data class IconWarmKey(
        val style: IconStyle,
        val rowSizePx: Int,
        val gridSizePx: Int,
        val appIds: Set<String>,
    )


    /** The settings that shape Search: which engines, how the app list is ordered, whether usage counts and which quick actions show. */
    private data class SearchPreferences(
        val engine: SearchEngine,
        val appListOrder: AppListOrder,
        val learnFromUsage: Boolean,
        val quickActionKinds: List<QuickActionKind>,
        val customEngines: List<CustomEngine>,
        val searchApps: List<SearchableApp>,
        val customActions: List<CustomIntentAction>,
        val noteTaker: String?,
    )

    /** What settings and the filters say about the rows the list adds to the matches. */
    private data class RowSettings(
        val hidden: Set<String>,
        val names: Map<String, String>,
        val accessRowOn: Boolean,
        val filters: SearchFilters,
    )

    override fun onCleared() {
        iconSource.close()
        shortcutRepository.close()
        providers.filterIsInstance<AutoCloseable>().forEach(AutoCloseable::close)
    }
}

/** The apps in the rows a phone shows before any scrolling, top to bottom. */
private fun List<ResultSection>.firstScreenApps(): List<InstalledApp> =
    asSequence()
        .flatMap { section -> section.results }
        .filterIsInstance<AppResult>()
        .map { result -> result.app }
        .take(FIRST_SCREEN_ROWS)
        .toList()

private fun List<InstalledApp>.withOverriddenLabels(overrides: Map<String, AppOverride>): List<InstalledApp> {
    if (overrides.isEmpty()) return this
    return map { app -> overrides[app.id]?.label?.let { label -> app.copy(label = label) } ?: app }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app -> app.label })
}

/**
 * What search matches an app by: its label, the label in Latin letters when it is written in
 * another script, and its tags, so typing a tag finds it. [tags] is keyed by
 * `ResultKey.serialized`, as settings store it. [latinSpellings] come from [LabelTransliterator].
 */
internal fun appSearchCandidate(
    app: InstalledApp,
    tags: Map<String, List<String>>,
    latinSpellings: List<String> = emptyList(),
): SearchCandidate<LauncherResult> =
    SearchCandidate(
        item = AppResult(app),
        id = app.id,
        label = app.label,
        tags = tags[ResultKey(ResultKind.App, app.id).serialized].orEmpty(),
        kindOrder = APP_KIND_ORDER,
        latinSpellings = latinSpellings,
    )

/**
 * Everything a query can find without asking a provider: [apps], the [shortcuts] of those whose
 * shortcuts are not turned off, [settingPages], and the tagged or renamed contacts, events and files
 * as their providers read them now ([live]). A provider only searches its own fields, so these are
 * what a tag or the user's name finds; one whose provider is off or lacks access is not in [live].
 */
internal fun launcherCandidates(
    apps: List<InstalledApp>,
    shortcuts: List<AppShortcut>,
    settingPages: List<SettingDestination>,
    marks: Marks,
    live: Map<String, ProviderResult>,
    latinSpellings: Map<String, List<String>>,
): List<SearchCandidate<LauncherResult>> {
    fun candidate(row: LauncherResult, kindOrder: Int, keywords: List<String> = emptyList(), yieldsToNames: Boolean = false): SearchCandidate<LauncherResult>? {
        val key = row.resultKey?.serialized
        if (key in marks.hiddenResults) return null
        val named = row.named(marks.names)
        return SearchCandidate(
            item = named,
            id = row.id,
            label = named.title,
            aliases = keywords,
            kindOrder = kindOrder,
            aliasesAreHints = true,
            tags = marks.tags[key].orEmpty(),
            yieldsToNames = yieldsToNames,
            latinSpellings = setOf(named.title, row.title).flatMap { title -> latinSpellings[title].orEmpty() },
            originalLabel = row.title.takeIf { title -> title != named.title },
        )
    }

    val appsByPackage = apps.groupBy { app -> app.component.packageName to app.userSerial }
    val appCandidates = apps.map { app -> appSearchCandidate(app, marks.tags, latinSpellings[app.label].orEmpty()) }
    // A shortcut whose app is hidden or gone has no owner in the visible list, so it is left out too.
    val shortcutCandidates = shortcuts.mapNotNull { shortcut ->
        val owners = appsByPackage[shortcut.packageName to shortcut.userSerial] ?: return@mapNotNull null
        val owner = owners.firstOrNull { app -> app.component == shortcut.activity } ?: owners.first()
        if (owner.id in marks.shortcutsOff) null else candidate(ShortcutResult(shortcut, owner), SHORTCUT_KIND_ORDER)
    }
    val settingCandidates = settingPages.mapNotNull { setting ->
        candidate(SettingResult(setting), SETTING_KIND_ORDER, keywords = setting.keywords, yieldsToNames = true)
    }
    val savedCandidates = (marks.tags.keys + marks.names.keys).mapNotNull { key -> live[key]?.let { row -> candidate(row, SAVED_KIND_ORDER) } }
    return appCandidates + shortcutCandidates + settingCandidates + savedCandidates
}

/** What the user marked results with, read from settings as one value so the list rebuilds once per change. */
internal data class Marks(
    val favorites: List<String>,
    val tags: Map<String, List<String>>,
    val hiddenResults: Set<String>,
    val saved: Map<String, SavedResult>,
    val tagList: List<TagEntry>,
    /** The user's own names, by `ResultKey.serialized`. */
    val names: Map<String, String>,
    /** `InstalledApp.id`s whose shortcuts Search leaves out. */
    val shortcutsOff: Set<String>,
) {
    /** Every key the user marked: starred, tagged, hidden or renamed. */
    val keys: Set<String> get() = favorites.toSet() + tags.keys + hiddenResults + names.keys

    fun taggedKeys(tag: String): List<String> =
        tags.filterValues { values -> values.any { value -> value.equals(tag, ignoreCase = true) } }.keys.toList()
}

/** True when the user hid this row: an app by its id, anything else by its key. */
internal fun LauncherResult.isHiddenBy(hiddenApps: Set<String>, hiddenResults: Set<String>): Boolean = when (this) {
    is AppResult -> app.id in hiddenApps
    is CommandResult, is AccessResult -> false
    is ShortcutResult, is SettingResult, is ContactResult, is EventResult,
    is FileResult, is ArticleResult, is WebsiteResult, is NoteResult, is QuickActionResult ->
        resultKey?.serialized in hiddenResults
}

/** The pinned tags, in the user's order, and the rows each one filters the empty Search screen to. */
data class TagShelf(
    val tags: List<String> = emptyList(),
    val items: Map<String, List<LauncherResult>> = emptyMap(),
)
