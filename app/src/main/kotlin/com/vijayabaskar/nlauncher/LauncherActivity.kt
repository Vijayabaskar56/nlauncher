package com.vijayabaskar.nlauncher

import com.vijayabaskar.nlauncher.calendar.CalendarSource
import com.vijayabaskar.nlauncher.localsearch.ContextPermissionChecker
import com.vijayabaskar.nlauncher.ui.SheetAnswer
import com.vijayabaskar.nlauncher.ui.components.V2BackCardHandler
import com.vijayabaskar.nlauncher.ui.components.rememberV2BackCard
import com.vijayabaskar.nlauncher.ui.components.v2BackBeneath
import com.vijayabaskar.nlauncher.ui.components.v2BackCard
import com.vijayabaskar.nlauncher.ui.isHiddenBy
import com.vijayabaskar.nlauncher.ui.home.builtin.BuiltinWidgetEnvironment
import com.vijayabaskar.nlauncher.ui.home.builtin.CalendarAgendaSource
import com.vijayabaskar.nlauncher.ui.home.builtin.FavoritesSource
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalBuiltinWidgets
import com.vijayabaskar.nlauncher.ui.home.builtin.LocalWidgetLanding
import com.vijayabaskar.nlauncher.ui.home.builtin.NotesSource
import com.vijayabaskar.nlauncher.ui.home.builtin.WidgetLanding
import com.vijayabaskar.nlauncher.ui.home.builtin.addBuiltinWidget
import com.vijayabaskar.nlauncher.ui.home.builtin.builtinWidgetLabel
import com.vijayabaskar.nlauncher.ui.SettingRowGlyphs
import android.content.Intent
import com.vijayabaskar.nlauncher.pinning.PinRequests
import com.vijayabaskar.nlauncher.notes.NoteStore
import com.vijayabaskar.nlauncher.notes.NotesActivity
import com.vijayabaskar.nlauncher.notes.NotesViewModel
import com.vijayabaskar.nlauncher.system.FrameHints
import com.vijayabaskar.nlauncher.system.LaunchPurpose
import com.vijayabaskar.nlauncher.system.launchPurpose
import com.vijayabaskar.nlauncher.ui.home.HomeShortcuts
import com.vijayabaskar.nlauncher.ui.home.LocalHomeShortcuts
import com.vijayabaskar.nlauncher.ui.touchedBeneath
import com.vijayabaskar.nlauncher.ui.settings.ProfilesUi
import android.os.Bundle
import android.os.PowerManager
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.vijayabaskar.nlauncher.apps.ProfileKind
import com.vijayabaskar.nlauncher.apps.launchOrigin
import com.vijayabaskar.nlauncher.settings.AllAppsLayout
import com.vijayabaskar.nlauncher.ui.SearchFilterActions
import com.vijayabaskar.nlauncher.ui.profileTabs
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineStart
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.backup.BackupController
import com.vijayabaskar.nlauncher.icons.IconStyle
import com.vijayabaskar.nlauncher.icons.iconStyleFor
import com.vijayabaskar.nlauncher.notifications.NotificationState
import com.vijayabaskar.nlauncher.notifications.NotifyingApp
import com.vijayabaskar.nlauncher.settings.AppOverride
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settingsearch.LauncherSettingsSection
import com.vijayabaskar.nlauncher.settingsearch.SettingsLink
import com.vijayabaskar.nlauncher.theme.LauncherColors
import com.vijayabaskar.nlauncher.theme.LauncherTheme
import com.vijayabaskar.nlauncher.theme.NLauncherHomeTheme
import com.vijayabaskar.nlauncher.theme.NLauncherSearchTheme
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.V2Motion
import com.vijayabaskar.nlauncher.theme.SystemBarsEffect
import com.vijayabaskar.nlauncher.theme.V2Spacing
import com.vijayabaskar.nlauncher.theme.V2Surface
import com.vijayabaskar.nlauncher.theme.WallpaperBlurEffect
import com.vijayabaskar.nlauncher.ui.LocalV2SearchPresence
import com.vijayabaskar.nlauncher.theme.V2BackdropLayer
import com.vijayabaskar.nlauncher.theme.backdropBlur
import com.vijayabaskar.nlauncher.theme.rememberV2BackdropState
import com.vijayabaskar.nlauncher.theme.LocalV2Backdrop
import com.vijayabaskar.nlauncher.theme.LocalWallpaperGlass
import com.vijayabaskar.nlauncher.theme.searchBackdropBlurDp
import com.vijayabaskar.nlauncher.ui.AllAppsScreenV2
import com.vijayabaskar.nlauncher.ui.AppCustomizeSheet
import com.vijayabaskar.nlauncher.ui.AppResult
import com.vijayabaskar.nlauncher.ui.LauncherResult
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.LauncherViewModel
import com.vijayabaskar.nlauncher.ui.LocalAudioPreview
import com.vijayabaskar.nlauncher.ui.listsFile
import com.vijayabaskar.nlauncher.ui.rememberAudioPreview
import com.vijayabaskar.nlauncher.ui.rememberSharePhotosAsk
import com.vijayabaskar.nlauncher.ui.LocalResultRowActions
import com.vijayabaskar.nlauncher.ui.LocalRowFavorites
import com.vijayabaskar.nlauncher.ui.ResultAction
import com.vijayabaskar.nlauncher.ui.ResultActionPanel
import com.vijayabaskar.nlauncher.ui.ResultRenameSheet
import com.vijayabaskar.nlauncher.ui.ResultRowActions
import com.vijayabaskar.nlauncher.ui.RowFavorites
import com.vijayabaskar.nlauncher.ui.resultRowActions
import com.vijayabaskar.nlauncher.ui.RowIcons
import com.vijayabaskar.nlauncher.ui.rememberSheetKeyboard
import com.vijayabaskar.nlauncher.system.SystemActions
import com.vijayabaskar.nlauncher.ui.SearchNotices
import com.vijayabaskar.nlauncher.ui.SearchPanel
import com.vijayabaskar.nlauncher.ui.Surface
import com.vijayabaskar.nlauncher.ui.V2SearchNavState
import com.vijayabaskar.nlauncher.ui.V2SearchSurfaceStack
import com.vijayabaskar.nlauncher.ui.appIsOnHome
import com.vijayabaskar.nlauncher.ui.resultKey
import com.vijayabaskar.nlauncher.ui.tags.TagManagerContent
import com.vijayabaskar.nlauncher.ui.tags.TagManagerScreen
import com.vijayabaskar.nlauncher.ui.tags.appTagsById
import com.vijayabaskar.nlauncher.ui.tags.effectiveTags
import com.vijayabaskar.nlauncher.ui.tags.taggedKeys
import com.vijayabaskar.nlauncher.ui.tags.isFavorite
import com.vijayabaskar.nlauncher.ui.tags.isHidden
import com.vijayabaskar.nlauncher.ui.tags.kindLabelOf
import com.vijayabaskar.nlauncher.ui.tags.tagsOf
import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.ui.components.V2Glyphs
import com.vijayabaskar.nlauncher.ui.components.V2OverflowAction
import com.vijayabaskar.nlauncher.ui.components.rememberAnimationsDisabled
import com.vijayabaskar.nlauncher.ui.gridIconSizeDp
import com.vijayabaskar.nlauncher.ui.home.HomeIcons
import com.vijayabaskar.nlauncher.ui.home.HomeNotices
import com.vijayabaskar.nlauncher.ui.home.HomeScreen
import com.vijayabaskar.nlauncher.ui.home.LocalHomeLanding
import com.vijayabaskar.nlauncher.homegrid.HomeItemKey
import com.vijayabaskar.nlauncher.ui.home.HideStatusBarEffect
import com.vijayabaskar.nlauncher.ui.home.HomeSystemBarsEffect
import com.vijayabaskar.nlauncher.ui.home.WallpaperDimLayer
import com.vijayabaskar.nlauncher.ui.home.rememberWallpaperGlass
import com.vijayabaskar.nlauncher.ui.home.rememberWallpaperLook
import com.vijayabaskar.nlauncher.ui.home.rememberWallpaperTone
import com.vijayabaskar.nlauncher.ui.home.activeGestureActions
import com.vijayabaskar.nlauncher.ui.settings.HiddenApps
import com.vijayabaskar.nlauncher.ui.settings.HiddenResult
import com.vijayabaskar.nlauncher.ui.ResultIcon
import com.vijayabaskar.nlauncher.ui.settings.SettingsOverlayPage
import com.vijayabaskar.nlauncher.ui.components.v2FocusCoveredBy
import com.vijayabaskar.nlauncher.ui.components.v2ModalFocus
import com.vijayabaskar.nlauncher.ui.settings.HomePreviewSource
import com.vijayabaskar.nlauncher.ui.settings.SettingsScreen
import com.vijayabaskar.nlauncher.ui.settings.GestureAppChoices
import com.vijayabaskar.nlauncher.ui.settings.SearchAppChoices
import com.vijayabaskar.nlauncher.ui.settings.WidgetPickerSheet
import com.vijayabaskar.nlauncher.widgets.LocalWidgetAdder
import com.vijayabaskar.nlauncher.widgets.LocalWidgetHost
import com.vijayabaskar.nlauncher.widgets.WidgetAdder
import com.vijayabaskar.nlauncher.widgets.WidgetPlacement
import com.vijayabaskar.nlauncher.widgets.WidgetHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class LauncherActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    /** Built in onCreate: the host needs the activity's context, which a field initialiser runs before. */
    private lateinit var widgetHost: WidgetHost
    private lateinit var widgetAdder: WidgetAdder
    private lateinit var backupController: BackupController
    private lateinit var pinRequests: PinRequests
    private val homeNotices = HomeNotices()

    /** Guards the swipe coroutine against a Home press or close landing mid-gesture. */
    private var swipeGeneration = 0
    private var swipeJob: Job? = null
    private var swipeInProgress = false
    private var swipeCancelled = false

    /** Takes Search off the screen in the same call; see [V2SearchNavState.cutToHome]. */
    private var cutToHome: (() -> Unit)? = null

    /** Whether the keyboard was up when something else came to the front; see [forgetKeyboardBack]. */
    private var leftWithKeyboardUp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = WidgetHost(this)
        // A new widget takes a free spot on the grid through HomeGrid; with no room its id is freed.
        val widgetPlacement = WidgetPlacement(
            currentHome = { viewModel.settings.value?.home },
            updateHome = { transform -> viewModel.updateSettings { current -> current.copy(home = transform(current.home)) } },
            onNoRoom = { notifyOnHome(R.string.action_add_to_home_no_room) },
        )
        widgetAdder = WidgetAdder(this, widgetHost, widgetPlacement)
        backupController = BackupController(this, viewModel, widgetHost, widgetAdder)
        pinRequests = PinRequests(
            activity = this,
            widgetAdder = widgetAdder,
            currentHome = widgetPlacement.currentHome,
            updateHome = widgetPlacement.updateHome,
            currentPage = { viewModel.homePage },
            onShortcutPinned = viewModel::refreshShortcuts,
            notify = ::notifyOnHome,
        )
        reconcileWidgets()
        widgetHost.onProvidersChanged = { reconcileWidgets() }
        // A recreated activity has already acted on its intent; only a fresh start reads it.
        if (savedInstanceState == null) handleStartIntent(intent)
        enableEdgeToEdge()
        setContent {
            // Until the stored settings are read only the wallpaper shows, never the wrong theme.
            val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return@setContent
            FrameHints(activity = this, active = viewModel.surface == Surface.Search)
            CompositionLocalProvider(
                LocalWidgetHost provides widgetHost,
                LocalWidgetAdder provides widgetAdder,
            ) {
                NLauncherTheme(settings.theme) {
                    // The built-in widgets read the theme's icon style, so they are provided inside it.
                    CompositionLocalProvider(LocalBuiltinWidgets provides rememberBuiltinWidgets(viewModel, settings)) {
                    SystemBarsEffect()
                    // The root theme is a Page, which follows the mode as Home and Search do.
                    val appearanceIsDark = LauncherTheme.colors.isDark
                    SideEffect { viewModel.setAppearanceDark(appearanceIsDark) }
                    val density = LocalDensity.current
                    val rowIconSizePx = with(density) { V2Spacing.leadingPlate.roundToPx() }
                    val gridIconSizePx = with(density) { gridIconSizeDp(settings.home).dp.roundToPx() }
                    LaunchedEffect(Unit) {
                        withFrameNanos { }
                        viewModel.warmSearch(rowIconSizePx, gridIconSizePx)
                    }
                    val focusManager = LocalFocusManager.current
                    val scope = rememberCoroutineScope()
                    val disabled = rememberAnimationsDisabled()
                    val searchNav = remember {
                        V2SearchNavState(
                            initialSearch = viewModel.surface == Surface.Search,
                            canType = { viewModel.surface == Surface.Search && !viewModel.isSettingsOpen },
                        )
                    }
                    DisposableEffect(searchNav, scope) {
                        cutToHome = { scope.launch(start = CoroutineStart.UNDISPATCHED) { searchNav.cutToHome() } }
                        onDispose { cutToHome = null }
                    }
                    val settingsPresence = remember {
                        Animatable(if (viewModel.isSettingsOpen) 1f else 0f)
                    }
                    val settingsBack = rememberV2BackCard()
                    val tagManagerBack = rememberV2BackCard()
                    var settingsComposed by remember { mutableStateOf(viewModel.isSettingsOpen) }
                    var settingsAtRoot by remember { mutableStateOf(true) }

                    LaunchedEffect(viewModel.surface, viewModel.isSettingsOpen) {
                        if (viewModel.surface == Surface.Home || viewModel.isSettingsOpen) focusManager.clearFocus()
                    }
                    // Looks again after a cut to Home: Search may have closed and been asked for in one frame.
                    LaunchedEffect(viewModel.surface, searchNav.homeCuts) {
                        if (viewModel.surface == Surface.Search) {
                            searchNav.open(animationsDisabled = disabled)
                        } else {
                            searchNav.close(animationsDisabled = disabled)
                        }
                    }
                    LaunchedEffect(viewModel.isSettingsOpen) {
                        settingsAtRoot = true
                        if (viewModel.isSettingsOpen) {
                            settingsComposed = true
                            launch { settingsBack.settleBack() }
                            settingsPresence.animateTo(1f, if (disabled) snap() else V2Motion.settle())
                        } else {
                            // Swiped away, Settings goes on to the side from where the finger let it go.
                            if (settingsBack.isActive && !disabled) {
                                settingsBack.leave()
                                settingsPresence.snapTo(0f)
                            } else {
                                settingsPresence.animateTo(0f, if (disabled) snap() else V2Motion.fast())
                            }
                            settingsComposed = false
                            settingsBack.reset()
                        }
                    }
                    // Predictive back from Search drags the return: progress drives the same
                    // Home/Search layers the swipe-up gesture does, and cancelling springs back.
                    PredictiveBackHandler(
                        enabled = viewModel.surface == Surface.Search &&
                            viewModel.searchPanel == SearchPanel.Search &&
                            !viewModel.isSettingsOpen,
                    ) { backProgress ->
                        var completed = false
                        try {
                            backProgress.collect { event ->
                                searchNav.follow((1f - event.progress).coerceIn(0f, 1f))
                            }
                            completed = true
                        } finally {
                            if (completed) {
                                focusManager.clearFocus()
                                searchNav.leave()
                                viewModel.closeSearch()
                            } else if (viewModel.surface == Surface.Search) {
                                // Not when the Home button ended the gesture: that has cut to Home.
                                scope.launch { searchNav.open(disabled) }
                            }
                        }
                    }
                    // Back at the Home root is a no-op rather than finishing the Home activity.
                    BackHandler(enabled = viewModel.surface == Surface.Home && !viewModel.isSettingsOpen) { }

                    // A Back swipe from the Settings root holds the whole of Settings as a card over
                    // Home or Search. Not returned when the Home button ended it: Settings is on its way out then.
                    V2BackCardHandler(
                        card = settingsBack,
                        enabled = viewModel.isSettingsOpen && settingsAtRoot,
                        canReturn = { viewModel.isSettingsOpen },
                        onBack = viewModel::closeSettings,
                    )

                    // Everything a pin request's sheet opens over: Home, Search or Settings. It blurs
                    // and dims while the sheet is up, as a surface does under Search's sheets.
                    val pinBackdrop = rememberV2BackdropState()
                    val settingsFocus = remember { FocusRequester() }
                    Box(modifier = Modifier.fillMaxSize()) {
                        V2BackdropLayer(state = pinBackdrop, modifier = Modifier.fillMaxSize()) {
                        WallpaperDimLayer(settings.theme.wallpaperDimPercent)
                            V2SearchSurfaceStack(
                                state = searchNav,
                                fromTop = viewModel.searchFromTop,
                                // Under Settings, neither a screen reader nor a keyboard reaches it.
                                modifier = Modifier
                                    .fillMaxSize()
                                    .v2BackBeneath(settingsBack)
                                    .then(if (viewModel.isSettingsOpen) Modifier.clearAndSetSemantics {} else Modifier)
                                    .v2FocusCoveredBy(settingsFocus.takeIf { settingsComposed && viewModel.isSettingsOpen }),
                                onPullDismiss = viewModel::closeSearch,
                                home = {
                                    NLauncherHomeTheme(settings.theme, rememberWallpaperTone(settings.theme.wallpaperDimPercent)) {
                                        // Search and Settings set the bars for themselves while they show.
                                        if (viewModel.surface == Surface.Home && !viewModel.isSettingsOpen) {
                                            HomeSystemBarsEffect()
                                        }
                                        val wallpaperGlass = rememberWallpaperGlass(settings.home.glassWidgets, settings.theme.wallpaperDimPercent)
                                        CompositionLocalProvider(LocalWallpaperGlass provides wallpaperGlass) {
                                        HomeSurface(
                                            viewModel = viewModel,
                                            settings = settings,
                                            notices = homeNotices,
                                            hidesStatusBar = settings.home.hideStatusBar && viewModel.surface == Surface.Home &&
                                                !viewModel.isSettingsOpen && !pinRequests.isOpen,
                                            onSwipeUpFollow = { progress ->
                                                if (!swipeCancelled && viewModel.surface == Surface.Home) {
                                                    val generation = swipeGeneration
                                                    swipeInProgress = true
                                                    searchNav.prepareFollow()
                                                    swipeJob?.cancel()
                                                    swipeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                        if (generation == swipeGeneration) searchNav.snapProgress(progress)
                                                    }
                                                }
                                            },
                                            onSwipeUpRelease = { commit, speed ->
                                                val cancelled = swipeCancelled
                                                swipeCancelled = false
                                                swipeInProgress = false
                                                swipeJob?.cancel()
                                                swipeJob = null
                                                if (cancelled) {
                                                    // A Home press already dismissed this gesture.
                                                } else if (commit) {
                                                    if (viewModel.surface == Surface.Home) {
                                                        searchNav.letGo(speed)
                                                        viewModel.openSearch()
                                                    }
                                                } else {
                                                    searchNav.letGo(speed)
                                                    val generation = swipeGeneration
                                                    swipeJob = scope.launch {
                                                        if (generation == swipeGeneration) searchNav.close(disabled)
                                                    }
                                                }
                                            },
                                        )
                                        }
                                    }
                                },
                                search = {
                                    NLauncherSearchTheme(settings.theme) {
                                        if (!viewModel.isSettingsOpen) {
                                            WallpaperBlurEffect(
                                                radiusDp = searchBackdropBlurDp(settings.theme.wallpaperBlurDp),
                                                presence = LocalV2SearchPresence.current,
                                            )
                                            SystemBarsEffect()
                                        }
                                        Launcher(viewModel, settings, searchNav)
                                    }
                                },
                            )
                        if (settingsComposed) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (viewModel.isSettingsOpen) Modifier else Modifier.touchedBeneath())
                                    .graphicsLayer {
                                        val presence = settingsPresence.value.coerceIn(0f, 1f)
                                        alpha = presence
                                        translationY = (1f - presence) * V2Motion.slide.toPx()
                                    }
                                    .v2BackCard(settingsBack)
                                    .focusRequester(settingsFocus)
                                    .v2ModalFocus(open = viewModel.isSettingsOpen, onlyFromKeys = true),
                            ) {
                                val iconPacks by viewModel.iconPacks.collectAsStateWithLifecycle()
                                val homeShortcuts = rememberHomeShortcuts(viewModel)
                                key(viewModel.settingsSession) {
                                    CompositionLocalProvider(LocalHomeShortcuts provides homeShortcuts) {
                                    SettingsScreen(
                                        modifier = Modifier.v2BackBeneath(tagManagerBack),
                                        settings = settings,
                                        iconPacks = iconPacks,
                                        initialSection = viewModel.settingsSection,
                                        onSettingsChange = viewModel::updateSettings,
                                        onClearUsageHistory = viewModel::clearUsageHistory,
                                        onBack = viewModel::closeSettings,
                                        hiddenApps = rememberHiddenApps(viewModel, settings),
                                        backup = backupController.ui(),
                                        onSearchSettings = viewModel::openSearchFromSettings,
                                        onOpenHome = viewModel::openHomeFromSettings,
                                        onOpenAllApps = viewModel::openAllAppsFromSettings,
                                        onOpenWallpaper = viewModel::openWallpaper,
                                        onOpenTags = viewModel::openTagsFromSettings,
                                        onAtRootChanged = { atRoot -> settingsAtRoot = atRoot },
                                        profiles = rememberProfilesUi(viewModel),
                                        gestureApps = rememberGestureAppChoices(viewModel, settings),
                                        searchApps = rememberSearchAppChoices(viewModel, settings),
                                        homePreview = rememberHomePreview(viewModel, settings),
                                    )
                                    }
                                }
                                // Over Settings, which stays composed beneath it, so Back lands on the page it left.
                                SettingsOverlayPage(
                                    visible = viewModel.isTagManagerOverSettings,
                                    onBack = viewModel::closeTagManagerOverSettings,
                                    card = tagManagerBack,
                                ) {
                                    TagManagerPanel(viewModel, settings, onBack = viewModel::closeTagManagerOverSettings)
                                }
                            }
                        }
                        }
                        CompositionLocalProvider(LocalV2Backdrop provides pinBackdrop) {
                            NLauncherTheme(settings.theme, surface = V2Surface.Page) {
                                pinRequests.Sheet()
                            }
                        }
                    }
                }
                }
            }
        }
    }

    /**
     * Once per activity, against the first stored settings: an unread list would look empty and
     * free every widget. Not in onStart, which also runs on return from the bind prompt and the
     * configure screen; the add in progress is left out besides.
     */
    private fun reconcileWidgets() {
        lifecycleScope.launch {
            val stored = try {
                withTimeoutOrNull(WidgetReconcileTimeoutMs) {
                    viewModel.settings.filterNotNull().first()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                null
            }?.home?.widgets ?: return@launch
            // The reconcile writes its own outcome under its lock; applying it twice is not safe.
            try {
                widgetHost.reconcile(stored, widgetAdder.pendingIds)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                return@launch
            }
        }
    }

    private companion object {
        /** Gives up binding stored widgets rather than waiting forever for settings that never arrive. */
        const val WidgetReconcileTimeoutMs = 5_000L
    }

    @Deprecated("The widget configure screen can only report here; see WidgetAdder.")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!widgetAdder.onActivityResult(requestCode, resultCode)) super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onStart() {
        super.onStart()
        widgetHost.startListening()
        viewModel.refreshIconDay()
        viewModel.refreshShortcuts()
    }

    /**
     * Says [message] in Home's own pill while Home shows; over Search or Settings, where that pill
     * is out of sight, in a system toast.
     */
    private fun notifyOnHome(@StringRes message: Int) {
        if (viewModel.surface == Surface.Home && !viewModel.isSettingsOpen) {
            homeNotices.show(getString(message))
        } else {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    /** The tile and pin requests can start the launcher; a plain start opens on Home as before. */
    private fun handleStartIntent(intent: Intent?) {
        when (launchPurpose(intent?.action)) {
            LaunchPurpose.Home -> Unit
            LaunchPurpose.OpenSearch -> viewModel.openSearch()
            LaunchPurpose.ConfirmPin -> intent?.let(pinRequests::offer)
            LaunchPurpose.OpenSettings -> openSettingsLink(intent)
        }
    }

    /** Opens the part of Settings a copied link names, or its top for one this build does not know. */
    private fun openSettingsLink(intent: Intent?) {
        // Also takes away a tag manager left open over Settings.
        viewModel.closeSettings()
        viewModel.openSettings(SettingsLink.sectionOf(intent?.dataString))
    }

    // Home pressed while the launcher is already in front arrives here, not in onCreate, and so
    // do the Search tile and pin requests while the launcher runs.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        when (launchPurpose(intent.action)) {
            LaunchPurpose.Home -> onHomeIntent(intent)
            LaunchPurpose.OpenSearch -> {
                cancelSwipe()
                pinRequests.dismiss()
                viewModel.dismissActions()
                viewModel.closeSettings()
                viewModel.openSearch()
            }
            LaunchPurpose.ConfirmPin -> pinRequests.offer(intent)
            LaunchPurpose.OpenSettings -> {
                cancelSwipe()
                pinRequests.dismiss()
                viewModel.dismissActions()
                openSettingsLink(intent)
            }
        }
    }

    private fun onHomeIntent(intent: Intent) {
        cancelSwipe()
        cutToHome?.invoke()
        pinRequests.dismiss()
        val wasShowingHome = hasWindowFocus() && (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0
        // Only the Home button itself, never an icon launch, and only over bare Home.
        val homeButtonOnHome = wasShowingHome && intent.hasCategory(Intent.CATEGORY_HOME) && !viewModel.isSettingsOpen &&
            !pinRequests.isOpen && viewModel.actionTarget == null
        if (wasShowingHome) viewModel.onHomeButtonInsideLauncher()
        viewModel.clearQuery()
        viewModel.dismissActions()
        viewModel.stopCustomizing()
        viewModel.closeSettings()
        backupController.cancelPending()
        viewModel.onHomePressed(wasShowingHome, homeButtonOnHome)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onHomeReturned()
    }

    override fun onPause() {
        super.onPause()
        val insets = ViewCompat.getRootWindowInsets(window.decorView)
        leftWithKeyboardUp = insets?.isVisible(WindowInsetsCompat.Type.ime()) == true
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) viewModel.onHomeWindowFocusGained()
        if (!hasFocus || !leftWithKeyboardUp) return
        leftWithKeyboardUp = false
        // Search is still open after a permission prompt, say, and so is its keyboard; a launch closed both.
        if (viewModel.surface == Surface.Home) window.decorView.post(::forgetKeyboardBack)
    }

    /**
     * Takes Back from a keyboard that is gone. One left open by a launch closes while the opened app
     * has it, and tells that app, not this one, that it no longer wants Back; the next Back swipe here
     * would then do nothing. Android drops what the keyboard asked for once the focused view leaves the
     * window, so this gives the focus to an empty view and removes it.
     */
    private fun forgetKeyboardBack() {
        val root = window.decorView as? ViewGroup ?: return
        val empty = View(this).apply { isFocusableInTouchMode = true }
        root.addView(empty, 0, 0)
        empty.requestFocus()
        // Once Android has taken note of it, which it posts too.
        empty.post { root.removeView(empty) }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onHomeStopped()
        widgetHost.stopListening()
        val power = getSystemService(PowerManager::class.java)
        if (!isChangingConfigurations && (power == null || power.isInteractive) && !isInMultiWindowMode) {
            cancelSwipe()
            // Here, not as an effect of the next line: no frame comes until the launcher is back.
            cutToHome?.invoke()
            viewModel.closeSearch()
            viewModel.onOpenFolder(null)
        }
    }

    /** Takes the surface from any swipe still driving it, and ignores the rest of that swipe. */
    private fun cancelSwipe() {
        swipeGeneration++
        swipeCancelled = swipeInProgress || swipeCancelled
        swipeInProgress = false
        swipeJob?.cancel()
        swipeJob = null
    }

    override fun onDestroy() {
        super.onDestroy()
        widgetHost.destroy()
    }
}

/** A recomposition scope of its own: what [content] reads, such as each keystroke, recomposes only [content]. */
@Composable
private fun RecomposedAlone(content: @Composable () -> Unit) = content()

/** Everything that changes an icon's pixels. Rows reload their icons when it changes. */
private data class IconReloadKey(
    val style: IconStyle,
    val appOverrides: Map<String, AppOverride>,
    val appListGeneration: Int,
    val iconDay: Long,
)

/** How icons are drawn under the current settings and theme; see [iconStyleFor] for [onCard]. */
@Composable
private fun rememberIconStyle(settings: LauncherSettings, onCard: Boolean): IconStyle {
    val colors = LauncherTheme.colors
    return remember(settings.icons, colors, onCard) { iconStyleFor(settings.icons, colors, onCard) }
}

private fun LauncherViewModel.rowIcons(style: IconStyle, onCard: RowIcons? = null) = RowIcons(
    cached = { result, sizePx -> cachedRowIcon(result, sizePx, style) },
    lastShown = ::lastShownRowIcon,
    load = { result, sizePx -> loadRowIcon(result, sizePx, style) },
    onCard = onCard,
)

private fun LauncherViewModel.homeIcons(style: IconStyle, onCard: HomeIcons? = null) = HomeIcons(
    cached = { app, sizePx -> cachedIcon(app, sizePx, style) },
    lastShown = ::lastShownIcon,
    load = { app, sizePx -> loadIcon(app, sizePx, style) },
    onCard = onCard,
)

/** The shortcuts pinned to Home. */
@Composable
private fun rememberHomeShortcuts(viewModel: LauncherViewModel): HomeShortcuts {
    val pinnedShortcuts by viewModel.homeShortcuts.collectAsStateWithLifecycle()
    val view = LocalView.current
    val animationsDisabled = rememberAnimationsDisabled()
    return remember(pinnedShortcuts, viewModel, view, animationsDisabled) {
        HomeShortcuts(
            byId = pinnedShortcuts,
            launch = { shortcut, icon ->
                viewModel.launchShortcut(
                    shortcut,
                    icon?.roundToIntRect()?.toAndroidRect()?.let { launchOrigin(view, it, animationsDisabled) },
                )
            },
            load = viewModel::loadShortcutIcon,
            cached = viewModel::cachedShortcutIcon,
        )
    }
}

/** The user's own apps, icons and wallpaper colours, for the live previews in Settings. */
@Composable
private fun rememberHomePreview(viewModel: LauncherViewModel, settings: LauncherSettings): HomePreviewSource {
    val apps by viewModel.homeApps.collectAsStateWithLifecycle()
    val wallpaper = rememberWallpaperLook()
    val iconStyleKey = listOf(settings.icons, settings.appOverrides, viewModel.appListGeneration, viewModel.iconDay)
    return remember(viewModel, apps, settings.hiddenApps, iconStyleKey, wallpaper) {
        fun iconsFor(colors: LauncherColors): HomeIcons {
            val onCard = viewModel.homeIcons(iconStyleFor(settings.icons, colors, onCard = true))
            return viewModel.homeIcons(iconStyleFor(settings.icons, colors, onCard = false), onCard)
        }
        HomePreviewSource(apps, settings.hiddenApps, ::iconsFor, iconStyleKey, wallpaper)
    }
}

/** The profiles and their lock and pause action, for Settings → Profiles. */
@Composable
private fun rememberProfilesUi(viewModel: LauncherViewModel): ProfilesUi {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    return remember(profiles, viewModel) { ProfilesUi(profiles = profiles, onSetLocked = viewModel::setProfileLocked) }
}

/** The apps and shortcuts a gesture can open, for Settings → Gestures. */
@Composable
private fun rememberGestureAppChoices(viewModel: LauncherViewModel, settings: LauncherSettings): GestureAppChoices {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val iconStyle = rememberIconStyle(settings, onCard = true)
    return remember(apps, shortcuts, iconStyle) {
        GestureAppChoices(
            apps = apps,
            shortcuts = shortcuts,
            loadAppIcon = { app, sizePx -> viewModel.loadIcon(app, sizePx, iconStyle) },
            cachedAppIcon = { app, sizePx -> viewModel.cachedIcon(app, sizePx, iconStyle) },
            loadShortcutIcon = viewModel::loadShortcutIcon,
            cachedShortcutIcon = viewModel::cachedShortcutIcon,
        )
    }
}

/** The apps Settings → Quick actions can search inside, with their icons. */
@Composable
private fun rememberSearchAppChoices(viewModel: LauncherViewModel, settings: LauncherSettings): SearchAppChoices {
    val allApps by viewModel.allApps.collectAsStateWithLifecycle()
    val iconStyle = rememberIconStyle(settings, onCard = true)
    return remember(allApps, iconStyle) {
        SearchAppChoices(
            installed = allApps,
            loadSearchable = viewModel::searchableApps,
            loadIcon = { app, sizePx -> viewModel.loadIcon(app, sizePx, iconStyle) },
            cachedIcon = { app, sizePx -> viewModel.cachedIcon(app, sizePx, iconStyle) },
        )
    }
}

/** What the user hid that is still there, with what the settings page needs to draw and unhide it. */
@Composable
private fun rememberHiddenApps(viewModel: LauncherViewModel, settings: LauncherSettings): HiddenApps {
    val allApps by viewModel.allApps.collectAsStateWithLifecycle()
    val lookup by viewModel.markedResults.collectAsStateWithLifecycle()
    val iconStyle = rememberIconStyle(settings, onCard = true)
    val resources = LocalContext.current.resources
    val rowIcons = remember(viewModel, iconStyle) {
        viewModel.rowIcons(iconStyle)
    }
    return remember(allApps, settings.hiddenApps, settings.hiddenResults, lookup, iconStyle, rowIcons) {
        HiddenApps(
            apps = allApps.filter { app -> app.id in settings.hiddenApps },
            loadIcon = { app, sizePx -> viewModel.loadIcon(app, sizePx, iconStyle) },
            cachedIcon = { app, sizePx -> viewModel.cachedIcon(app, sizePx, iconStyle) },
            onUnhide = { app -> viewModel.setHidden(ResultKey(ResultKind.App, app.id), isHidden = false) },
            others = settings.hiddenResults.mapNotNull { serialized ->
                val key = ResultKey.parse(serialized) ?: return@mapNotNull null
                val row = lookup.resolve(serialized)
                // A contact named only by its number saves no name; it is listed by its kind so it can be unhidden.
                val label = row?.title ?: lookup.savedTitle(serialized) ?: resources.getString(kindLabelOf(key.kind))
                HiddenResult(key = key, label = label, result = row)
            },
            onUnhideResult = { hidden -> viewModel.setHidden(hidden.key, isHidden = false) },
            resultIcon = { hidden ->
                hidden.result?.let { row -> ResultIcon(result = row, size = V2Spacing.leadingPlate, icons = rowIcons, iconStyleKey = iconStyle) }
            },
        )
    }
}

/**
 * What the built-in widgets read: the favourites as rows with their icons, and the calendar. The
 * favourites are looked up only while a Favourites widget is composed and reads [FavoritesSource.rows].
 */
@Composable
private fun rememberBuiltinWidgets(viewModel: LauncherViewModel, settings: LauncherSettings): BuiltinWidgetEnvironment {
    val context = LocalContext.current
    val view = LocalView.current
    val animationsDisabled = rememberAnimationsDisabled()
    val iconStyle = rememberIconStyle(settings, onCard = true)
    val currentSettings by rememberUpdatedState(settings)
    return remember(viewModel, iconStyle, context, view, animationsDisabled) {
        val calendarSource = CalendarSource(context.contentResolver, ContextPermissionChecker(context))
        val systemActions = SystemActions(context)
        BuiltinWidgetEnvironment(
            notes = (context as? ComponentActivity)?.let { activity ->
                NotesSource(
                    // The activity's, so the pad keeps its place across a rotation. Made by the first Notes widget.
                    viewModel = {
                        ViewModelProvider(activity, viewModelFactory { initializer { NotesViewModel(NoteStore.getInstance(activity.applicationContext)) } })[NotesViewModel::class.java]
                    },
                    onOpen = { id ->
                        if (id == null) {
                            activity.startActivity(Intent(activity, NotesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } else {
                            systemActions.openNote(activity.packageName, id)
                        }
                    },
                )
            },
            favorites = FavoritesSource(
                rows = {
                    val lookup by viewModel.markedResults.collectAsStateWithLifecycle()
                    val marks = currentSettings
                    remember(lookup, marks.favoriteResults, marks.hiddenApps, marks.hiddenResults) {
                        lookup.resolveAll(marks.favoriteResults).filterNot { row -> row.isHiddenBy(marks.hiddenApps, marks.hiddenResults) }
                    }
                },
                icons = viewModel.rowIcons(iconStyle),
                iconStyleKey = iconStyle,
                onLaunch = { result, icon ->
                    viewModel.launch(
                        result,
                        origin = icon?.roundToIntRect()?.toAndroidRect()?.let { launchOrigin(view, it, animationsDisabled) },
                    )
                },
            ),
            calendar = CalendarAgendaSource(
                upcoming = { calendarSource.upcoming(days = CALENDAR_WIDGET_DAYS, limit = CALENDAR_WIDGET_READ_LIMIT) },
                onOpen = { event -> systemActions.openEvent(event.eventId, event.begin.toEpochMilli(), event.end.toEpochMilli()) },
                showsAllDay = { currentSettings.home.showAllDayEvents },
            ),
        )
    }
}

/** The calendar widget's week, and enough instances to fill its tallest span after past ones drop. */
private const val CALENDAR_WIDGET_DAYS = 7L
private const val CALENDAR_WIDGET_READ_LIMIT = 200

/** The badge for a row: its app's notifications. Shortcuts, settings and commands carry none. */
private fun Map<NotifyingApp, Int>.countFor(result: LauncherResult): Int {
    val app = (result as? AppResult)?.app ?: return 0
    return this[NotifyingApp(app.component.packageName, app.userSerial)] ?: 0
}

@Composable
private fun HomeSurface(
    viewModel: LauncherViewModel,
    settings: LauncherSettings,
    notices: HomeNotices,
    hidesStatusBar: Boolean,
    onSwipeUpFollow: (Float) -> Unit = {},
    onSwipeUpRelease: (commit: Boolean, speed: Float) -> Unit = { _, _ -> },
) {
    val iconStyle = rememberIconStyle(settings, onCard = false)
    val cardIconStyle = rememberIconStyle(settings, onCard = true)
    val iconReloadKey = remember(iconStyle, settings.appOverrides, viewModel.appListGeneration, viewModel.iconDay) {
        IconReloadKey(
            style = iconStyle,
            appOverrides = settings.appOverrides,
            appListGeneration = viewModel.appListGeneration,
            iconDay = viewModel.iconDay,
        )
    }
    val icons = remember(viewModel, iconStyle, cardIconStyle) { viewModel.homeIcons(iconStyle, onCard = viewModel.homeIcons(cardIconStyle)) }
    val apps by viewModel.homeApps.collectAsStateWithLifecycle()
    // Collected as a State but read only inside the badge leaves, so a badge change never
    // recomposes HomeScreen. Off means no collection at all.
    val badges = if (settings.home.showBadges) {
        NotificationState.badges.collectAsStateWithLifecycle()
    } else {
        null
    }
    val host = LocalWidgetHost.current
    val adder = LocalWidgetAdder.current
    val context = LocalContext.current
    val view = LocalView.current
    val animationsDisabled = rememberAnimationsDisabled()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val homeShortcuts = rememberHomeShortcuts(viewModel)
    var pickerPage by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(viewModel.homeResets) { pickerPage = null }
    if (hidesStatusBar && pickerPage == null) HideStatusBarEffect()
    val homeBackdrop = rememberV2BackdropState()
    val widgetLanding = remember { WidgetLanding() }

    CompositionLocalProvider(
        LocalHomeShortcuts provides homeShortcuts,
        LocalWidgetLanding provides widgetLanding,
        LocalHomeLanding provides viewModel.homeLanding,
    ) {
    HomeScreen(
        home = settings.home,
        apps = apps,
        hiddenApps = settings.hiddenApps,
        icons = icons,
        iconStyleKey = iconReloadKey,
        badgeCount = { app ->
            badges?.value?.get(NotifyingApp(app.component.packageName, app.userSerial)) ?: 0
        },
        initialPage = viewModel.homePage,
        resets = viewModel.homeResets,
        resetToFirstPage = viewModel.homeResetToFirstPage,
        openFolderId = viewModel.openFolderId,
        gestureActions = settings.home.activeGestureActions(Surface.Home),
        onGesture = { gesture, _ -> viewModel.onGesture(gesture) },
        onPageSettled = viewModel::onHomePageSettled,
        onOpenFolder = viewModel::onOpenFolder,
        onLaunch = { app, icon ->
            viewModel.launchApp(app, icon?.let { launchOrigin(view, it.roundToIntRect().toAndroidRect(), animationsDisabled) })
        },
        onLaunchFromFolder = { app, icon, folderId ->
            viewModel.launchApp(
                app,
                icon?.let { launchOrigin(view, it.roundToIntRect().toAndroidRect(), animationsDisabled) },
                landingIcon = HomeItemKey.Folder(folderId),
            )
        },
        onOpenSearch = viewModel::openSearch,
        onHomeChange = { transform -> viewModel.updateSettings { current -> current.copy(home = transform(current.home)) } },
        onAppInfo = { app ->
            if (!viewModel.openAppInfo(app)) {
                notices.show(context.getString(R.string.action_app_info_failed))
            }
        },
        onUninstall = { app ->
            if (!viewModel.uninstall(app)) {
                notices.show(context.getString(R.string.action_uninstall_failed))
            }
        },
        onAddWidget = { page -> pickerPage = page },
        onOpenSettings = { section -> viewModel.openSettings(section) },
        onDeleteWidget = { appWidgetId -> host?.deleteWidget(appWidgetId) },
        onOpenWallpaper = viewModel::openWallpaper,
        onOpenAllApps = {
            viewModel.openSearch()
            viewModel.openAllApps()
        },
        onOpenTags = {
            viewModel.openSearch()
            viewModel.openTags()
        },
        shortcutsFor = { app ->
            shortcuts.filter { shortcut -> shortcut.belongsTo(app) }
        },
        onLaunchShortcut = { shortcut, icon ->
            viewModel.launchShortcut(shortcut, icon?.let { launchOrigin(view, it.roundToIntRect().toAndroidRect(), animationsDisabled) })
        },
        onSwipeUpFollow = onSwipeUpFollow,
        onSwipeUpRelease = onSwipeUpRelease,
        homeButtonPresses = viewModel.homeButtonPresses,
        overlayOpen = pickerPage != null,
        backEnabled = !viewModel.isSettingsOpen && viewModel.surface == Surface.Home,
        notices = notices,
        modifier = Modifier.fillMaxSize().backdropBlur { homeBackdrop.fraction },
    )
    }

    val addWidgetPage = pickerPage
    if (addWidgetPage != null) {
        NLauncherTheme(settings.theme, surface = V2Surface.Page) {
            WidgetPickerSheet(
                host = host,
                pageCount = settings.home.pageCount,
                initialPage = addWidgetPage,
                columns = settings.home.layout.columns,
                onPick = { widget, page ->
                    // First, so refusing the add this one replaces does not cancel the new landing.
                    adder?.cancelPending()
                    widgetLanding.expect(settings.home.widgets)
                    adder?.add(widget, page, onRefused = widgetLanding::cancel)
                },
                onPickBuiltin = { kind, page ->
                    widgetLanding.expect(settings.home.widgets)
                    addBuiltinWidget(
                        kind = kind,
                        page = page,
                        updateHome = { transform -> viewModel.updateSettings { current -> current.copy(home = transform(current.home)) } },
                        onNoRoom = {
                            widgetLanding.cancel()
                            notices.show(context.getString(R.string.action_add_to_home_no_room))
                        },
                        onAlreadyThere = {
                            widgetLanding.cancel()
                            val name = context.getString(builtinWidgetLabel(kind))
                            notices.show(context.getString(R.string.action_add_to_home_already_named, name))
                        },
                    )
                },
                onDismiss = { pickerPage = null },
                backdrop = homeBackdrop,
            )
        }
    }
}

/**
 * The tag manager, over Search or over Settings. Back from its list calls [onBack], so it returns to
 * whichever opened it. It is a settings page: an opaque ground in the app's light or dark theme.
 */
@Composable
private fun TagManagerPanel(viewModel: LauncherViewModel, settings: LauncherSettings, onBack: () -> Unit) {
    val pickable by viewModel.pickResults.collectAsStateWithLifecycle()
    val lookup by viewModel.markedResults.collectAsStateWithLifecycle()
    val pickQuery = viewModel.pickQuery
    val iconStyle = rememberIconStyle(settings, onCard = true)
    val iconReloadKey = remember(iconStyle, settings.appOverrides, viewModel.appListGeneration, viewModel.iconDay) {
        IconReloadKey(
            style = iconStyle,
            appOverrides = settings.appOverrides,
            appListGeneration = viewModel.appListGeneration,
            iconDay = viewModel.iconDay,
        )
    }
    val rowIcons = remember(viewModel, iconStyle) {
        viewModel.rowIcons(iconStyle)
    }
    val content = remember(settings.tagList, settings.resultTags, settings.favoriteResults, lookup, pickable, pickQuery) {
        val tags = settings.effectiveTags()
        TagManagerContent(
            tags = tags,
            itemsByTag = tags.associate { entry -> entry.name to lookup.entries(settings.taggedKeys(entry.name)) },
            favorites = lookup.entries(settings.favoriteResults),
            pickable = pickable,
            pickQuery = pickQuery,
        )
    }
    NLauncherTheme(settings.theme, surface = V2Surface.Page) {
        TagManagerScreen(
            content = content,
            icons = rowIcons,
            iconStyleKey = iconReloadKey,
            onEdit = viewModel::updateSettings,
            onBack = onBack,
            onPickQueryChange = viewModel::onPickQueryChange,
        )
    }
}

@Composable
private fun Launcher(
    viewModel: LauncherViewModel,
    settings: LauncherSettings,
    searchNav: V2SearchNavState,
) {
    // Read only in the Search branch below, so new sections recompose that branch, not the panels and sheets.
    val shownState = viewModel.sections.collectAsStateWithLifecycle()
    val iconStyle = rememberIconStyle(settings, onCard = false)
    val cardIconStyle = rememberIconStyle(settings, onCard = true)
    val iconReloadKey = remember(iconStyle, settings.appOverrides, viewModel.appListGeneration, viewModel.iconDay) {
        IconReloadKey(
            style = iconStyle,
            appOverrides = settings.appOverrides,
            appListGeneration = viewModel.appListGeneration,
            iconDay = viewModel.iconDay,
        )
    }
    val rowIcons = remember(viewModel, iconStyle, cardIconStyle) { viewModel.rowIcons(iconStyle, onCard = viewModel.rowIcons(cardIconStyle)) }

    val badges by NotificationState.badges.collectAsStateWithLifecycle()
    val showBadges = settings.home.showBadges
    val badgeCount: (LauncherResult) -> Int = remember(badges, showBadges) {
        { result -> if (showBadges) badges.countFor(result) else 0 }
    }
    val sheetKeyboard = rememberSheetKeyboard(
        isSearchReady = { searchNav.focusReady },
        isCovered = { viewModel.isSettingsOpen },
    )
    val showActions: (LauncherResult) -> Unit = remember(viewModel, sheetKeyboard) {
        { result ->
            sheetKeyboard.onSheetOpening()
            viewModel.showActions(result)
        }
    }
    val searchNotices = remember { SearchNotices() }
    val allAppsNotices = remember { SearchNotices() }
    val fail: (Int) -> Unit = remember(viewModel, searchNotices, allAppsNotices) {
        { text ->
            val notices = if (viewModel.searchPanel == SearchPanel.AllApps) allAppsNotices else searchNotices
            notices.failed(text, viewModel.query)
        }
    }
    // Asked only while a sound plays, and outside composition, so new sections recompose nothing here.
    val audioPreview = rememberAudioPreview(
        isListed = { uri ->
            viewModel.surface == Surface.Search && viewModel.searchPanel == SearchPanel.Search &&
                !viewModel.isSettingsOpen && listsFile(shownState.value.sections, uri)
        },
        onFailed = { fail(R.string.audio_failed) },
    )
    // One instance each for the life of the screen, so no row recomposes for them.
    val currentSettings = rememberUpdatedState(settings)
    val rowFavorites = remember {
        RowFavorites { result -> result.resultKey?.let { key -> currentSettings.value.isFavorite(key.serialized) } == true }
    }
    val rowActions = remember(viewModel, searchNotices, allAppsNotices, fail) {
        resultRowActions(
            onQuickAction = { quickAction -> viewModel.launch(quickAction) },
            onSetFavorite = { result, adds ->
                viewModel.setFavorite(result, adds)
                val notices = if (viewModel.searchPanel == SearchPanel.AllApps) allAppsNotices else searchNotices
                notices.done(if (adds) R.string.action_favourite_added else R.string.action_favourite_removed, viewModel.query)
            },
            onAppInfo = { app -> if (!viewModel.openAppInfo(app)) fail(R.string.action_app_info_failed) },
            onOwnAction = { result, action -> viewModel.runOwnAction(result, action) { fail(R.string.system_action_unavailable) } },
        )
    }
    // The same actions from the hold menu, whose sheet has to know when one leaves Search.
    val menuActions = remember(viewModel, rowActions, sheetKeyboard) {
        ResultRowActions { result, action, number ->
            if (viewModel.surface == Surface.Search) {
                rowActions.run(result, action, number)
                // Copying stays here, so the keyboard comes back as after any other answer.
                if (action != ResultAction.CopyLink) sheetKeyboard.onLeavingSearch()
            }
        }
    }
    val sheetAnswer = remember { SheetAnswer() }
    val view = LocalView.current
    val animationsDisabled = rememberAnimationsDisabled()
    val launch:(LauncherResult, Rect?) -> Unit = remember(viewModel, fail, view, animationsDisabled) {
        { result, icon ->
            if (!sheetAnswer.isDoubleTap()) {
                viewModel.launch(
                    result,
                    origin = icon?.roundToIntRect()?.toAndroidRect()?.let { launchOrigin(view, it, animationsDisabled) },
                    onUnavailable = { fail(R.string.action_app_unavailable) },
                )
            }
        }
    }
    val settingsLabel = stringResource(R.string.launcher_settings)
    val allAppsLabel = stringResource(R.string.launcher_title_all_apps)
    val wallpaperLabel = stringResource(R.string.home_edit_wallpaper)
    val hiddenAppsLabel = stringResource(R.string.hidden_apps_title)
    val tagsLabel = stringResource(R.string.launcher_tags)
    val settingsAction = V2OverflowAction(settingsLabel, V2Glyphs.Settings) { viewModel.openSettings() }
    val allAppsAction = V2OverflowAction(allAppsLabel, V2Glyphs.Grid) { viewModel.openAllApps() }
    val wallpaperAction = V2OverflowAction(wallpaperLabel, V2Glyphs.Gallery) { viewModel.openWallpaper() }
    val hiddenAppsAction = V2OverflowAction(hiddenAppsLabel, SettingRowGlyphs.Hidden) {
        viewModel.openSettings(LauncherSettingsSection.Apps)
    }
    val tagsAction = V2OverflowAction(tagsLabel, V2Glyphs.Tag) { viewModel.openTags() }
    val allAppsOverflowActions = listOf(settingsAction, wallpaperAction, hiddenAppsAction, tagsAction)

    val scope = rememberCoroutineScope()
    val panelBack = rememberV2BackCard()
    V2BackCardHandler(
        card = panelBack,
        enabled = viewModel.searchPanel != SearchPanel.Search && !viewModel.isSettingsOpen,
    ) {
        viewModel.closeSearchPanel()
        // In the same call as the panel closing, so Search is in place on its first frame.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { panelBack.reset() }
    }
    Box(
        modifier = Modifier.fillMaxSize().v2BackCard(panelBack),
    ) {
        CompositionLocalProvider(LocalResultRowActions provides rowActions, LocalRowFavorites provides rowFavorites) {
        RecomposedAlone {
            when (viewModel.searchPanel) {
                SearchPanel.Search -> {
                    val tagShelf by viewModel.tagShelf.collectAsStateWithLifecycle()
                    val shown = shownState.value
                    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
                    val searchProfileTabs = remember(profiles, settings.profilesHiddenFromSearch) {
                        profileTabs(profiles, settings.profilesHiddenFromSearch)
                    }
                    val unlockProfile: (ProfileKind) -> Unit = remember(profiles, viewModel, fail) {
                        { kind ->
                            profiles.orEmpty().firstOrNull { profile -> profile.kind == kind && profile.isLocked }?.let { profile ->
                                viewModel.setProfileLocked(profile, locked = false) { fail(R.string.profiles_refused) }
                            }
                        }
                    }
                    val filterActions = remember(viewModel) {
                        SearchFilterActions(
                            onToggle = viewModel::toggleFilter,
                            onToggleOnline = viewModel::toggleOnlineFilter,
                            onShowHidden = viewModel::setHiddenShown,
                            onReset = viewModel::resetFilters,
                        )
                    }
                    CompositionLocalProvider(LocalAudioPreview provides audioPreview) {
                    LauncherScreen(
                    query = viewModel.query,
                    sections = shown.sections,
                    sectionsQuery = shown.query,
                    onQueryChange = viewModel::onQueryChange,
                    onLaunch = launch,
                    icons = rowIcons,
                    iconStyleKey = iconReloadKey,
                    onOpenSettings = { viewModel.openSettings() },
                    onShowActions = showActions,
                    onClose = viewModel::closeSearch,
                    badgeCount = badgeCount,
                    onOpenAllApps = viewModel::openAllApps,
                    onOpenWallpaper = viewModel::openWallpaper,
                    onOpenHiddenApps = { viewModel.openSettings(LauncherSettingsSection.Apps) },
                    onOpenTags = viewModel::openTags,
                    focusReady = searchNav.focusReady,
                    opensKeyboard = !viewModel.searchKeyboardHidden && settings.searchOpensKeyboard,
                    keyboardHeld = sheetKeyboard.holdsBack(isSheetOpen = viewModel.actionTarget != null || viewModel.customizing != null),
                    tagShelf = tagShelf,
                    onDismissAccessRow = { viewModel.updateSettings { current -> current.copy(searchAccessRow = false) } },
                    filters = viewModel.searchFilters,
                    filterActions = filterActions,
                    onlineAvailable = settings.onlineResults,
                    appsLayout = settings.allAppsLayout,
                    gridColumns = settings.appGridColumns,
                    onToggleAppsLayout = {
                        viewModel.updateSettings { current ->
                            current.copy(allAppsLayout = if (current.allAppsLayout == AllAppsLayout.Grid) AllAppsLayout.List else AllAppsLayout.Grid)
                        }
                    },
                    profileTabs = searchProfileTabs,
                    onUnlockProfile = unlockProfile,
                    notices = searchNotices,
                    onShareMorePhotos = rememberSharePhotosAsk(),
                )
                    }
                }
                SearchPanel.AllApps -> {
                    val apps by viewModel.apps.collectAsStateWithLifecycle()
                    val appTags = remember(settings.resultTags) { settings.appTagsById() }
                    val tags = remember(appTags) {
                        appTags.values.flatten().distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
                    }
                    val appResults = remember(apps) { apps.map(::AppResult) }
                    AllAppsScreenV2(
                        apps = appResults,
                        tags = tags,
                        appTags = appTags,
                        icons = rowIcons,
                        iconStyleKey = iconReloadKey,
                        badgeCount = badgeCount,
                        onLaunch = launch,
                        onShowActions = showActions,
                        onEditTags = viewModel::openTags,
                        onOpenSettings = { viewModel.openSettings() },
                        onOpenSearch = viewModel::closeSearchPanel,
                        layout = settings.allAppsLayout,
                        gridColumns = settings.appGridColumns,
                        overflowActions = allAppsOverflowActions,
                        notices = allAppsNotices,
                    )
                }
                SearchPanel.Tags -> TagManagerPanel(viewModel, settings, onBack = viewModel::closeSearchPanel)
            }
        }
        }
    }

    viewModel.actionTarget?.let { target ->
        val targetAppId = (target as? AppResult)?.app?.id
        val targetKey = target.resultKey?.serialized
        val notices = if (viewModel.searchPanel == SearchPanel.AllApps) allAppsNotices else searchNotices
        // Home pressed as the sheet closes takes Search away, and the action it was closing for with it.
        fun leaveFor(open: () -> Boolean) {
            if (viewModel.surface == Surface.Search && open()) sheetKeyboard.onLeavingSearch()
        }
        CompositionLocalProvider(LocalResultRowActions provides menuActions) {
        ResultActionPanel(
            result = target,
            isFavorite = targetKey != null && settings.isFavorite(targetKey),
            isHidden = target.resultKey?.let(settings::isHidden) == true,
            isOnHome = targetAppId != null && appIsOnHome(settings.home, targetAppId),
            tags = targetKey?.let(settings::tagsOf).orEmpty(),
            icons = rowIcons,
            iconStyleKey = iconReloadKey,
            onAnswer = sheetAnswer::given,
            onOpen = { result -> leaveFor { viewModel.launch(result, onUnavailable = { fail(R.string.action_app_unavailable) }) } },
            onSetFavorite = viewModel::setFavorite,
            onAddToHome = { app -> scope.launch { notices.addedToHome(viewModel.addToHome(app), viewModel.query) } },
            onSaveTags = viewModel::setTags,
            onCustomize = { result -> if (viewModel.surface == Surface.Search) viewModel.startCustomizing(result) },
            onSetHidden = { result, isHidden ->
                viewModel.setHidden(result, isHidden)
                if (isHidden) notices.hidden(result.title, viewModel.query) { viewModel.setHidden(result, isHidden = false) }
            },
            onAppInfo = { app -> leaveFor { viewModel.openAppInfo(app).also { opened -> if (!opened) fail(R.string.action_app_info_failed) } } },
            onUninstall = { app -> leaveFor { viewModel.uninstall(app).also { asked -> if (!asked) fail(R.string.action_uninstall_failed) } } },
            onDismiss = viewModel::dismissActions,
        )
        }
    }

    viewModel.customizing?.let { target ->
        if (target !is AppResult) {
            ResultRenameSheet(
                result = target,
                savedName = target.resultKey?.let { key -> settings.resultNames[key.serialized] },
                icons = rowIcons,
                iconStyleKey = iconReloadKey,
                onSave = { name -> viewModel.saveName(target, name) },
                onDismiss = viewModel::stopCustomizing,
            )
            return@let
        }
        val app = target.app
        val iconPacks by viewModel.iconPacks.collectAsStateWithLifecycle()
        val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
        AppCustomizeSheet(
            app = app,
            override = settings.appOverrides[app.id],
            hasShortcuts = shortcuts.any { shortcut -> shortcut.belongsTo(app) },
            iconPacks = iconPacks,
            preferredPack = settings.icons.iconPackPackage,
            loadAppIcon = { customizedApp, sizePx -> viewModel.loadOwnIcon(customizedApp, sizePx, iconStyle) },
            cachedAppIcon = { customizedApp, sizePx -> viewModel.cachedOwnIcon(customizedApp, sizePx, iconStyle) },
            packIcons = viewModel::packIcons,
            loadPackIcon = viewModel::loadPackIcon,
            cachedPackIcon = viewModel::cachedPackIcon,
            onSave = { override -> viewModel.saveOverride(app, override) },
            onDismiss = viewModel::stopCustomizing,
        )
    }
}
