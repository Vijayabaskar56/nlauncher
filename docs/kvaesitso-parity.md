# Kvaesitso parity

This list compares NLauncher with Kvaesitso, feature by feature, and ranks the gaps for implementation.
The goal is every Kvaesitso feature, drawn in NLauncher's own monochrome, dot-matrix style.
Paths below are under `app/src/main/kotlin/com/vijayabaskar/nlauncher/` unless they start with `app/`.

Kvaesitso (`~/work/references/Kvaesitso`) is GPL-3.0. It is a read-only reference: read it to learn
which features exist and which Android APIs and permissions they need, then write NLauncher's code
fresh. Copy none of its code, strings or docs.

Priorities: P0 is core search-launcher value the owner asked for. P1 is strong daily value. P2 is
polish. P3 is niche, needs an account, server or API key, or depends on a third-party app.

NLauncher's manifest has no `INTERNET` permission today. Every online feature (Wikipedia, websites,
currency rates, weather, places) needs it, plus `ACCESS_NETWORK_STATE` to skip requests offline.

## User-reported bugs

From three voice notes. The third had video (frames 1–12 show NLauncher, 13–16 Kvaesitso). The
emulator repro status is filled in once it is done. Phase 2 fixes these before any parity batch,
broken features first.

### Emulator repro (Phase 1)

Reproduced on a clean emulator:
- The page dots sit at the left edge.
- The edit-dock labels are clipped.
- A long-press on a hosted widget does nothing, so resize can't be reached.
- The lifted tile becomes a heavy white disc and leaves a stale copy behind.
- The remove badge is detached from its item, and removal is instant.
- Swipe-down closes a sheet only from its handle or scrim, and never closes Search, All apps or the search menu.
- The app sheet is translucent and square-cornered.
- The Gestures rows share one icon.
- The gesture picker has no scrim.
- No contacts appear in search.

Not reproduced on a clean emulator, so still under investigation:
- H: settings, hide and tags all worked end to end.
- K: two widgets were added in a row with no block.
- A: every gesture fired 3 of 3 times.
- B: drag worked within a page, to the dock and across pages.
- G: no clock effect; the grain is the wallpaper.

The owner's video (note 3, 1:12–2:18) does show B failing on the phone. A dragged widget vanished from the page, and swipe-up opened Search in the middle of the drag. So gesture arbitration is the lead.

### Broken or flaky (first)

| # | Issue | Evidence |
|---|---|---|
| H | Settings changes, hidden apps and tags are flaky or broken end to end | notes 2, 3 |
| K | Adding a second widget gets stuck or blocks something | note 2 |
| B, 3.2 | Drag and move on Home work only sometimes; long-press and drag fight the page swiper and swipe gestures | notes 2, 3 |
| A | Home gestures (swipe up and down, double-tap) often don't fire | note 2 |
| 6, E | Sheets, overlays and Search don't close with a swipe down | notes 1, 2 |
| 2 | Widget resize fails or is hard to find, on Home and in a second place | note 1 |
| 4 | Removing an item breaks the layout, and the remove icon looks poor | note 1 |
| 3.7 | The search results animation is linear and flaky | note 3, frames 10–11 |

### Look and feel (after the parity foundations)

| # | Issue | Evidence |
|---|---|---|
| 1, B | The Home page-indicator dots sit at the far left above the Search pill; centre them | note 3, frame 6 |
| 3.3, G | Remove the red wallpaper tint and glow on Home, and the "fuse" effect on the clock; redesign the clock (it also clips at the left edge) | note 3, frames 4–6 |
| 3.4 | The long-press menu should anchor near the item, like the OS popup, not float as glass pills over the list | note 3, frames 6, 11 |
| 3.5 | The search page has too much padding around the field and buttons, and an odd button variant; tighten it after Kvaesitso's layout | note 3, frames 3, 13–16 |
| 3.6 | Rework the "Suggested" and adjustment row; let the user resize search-page widgets | note 3, frame 9 |
| 3 | The selection highlight on long-press or drag is too heavy | note 1 |
| C | Replace the ring or outline drop indicator with a better one | note 2 |
| 7 | Straight edges should be curved | note 1 |
| D | Use real blur behind sheets, settings and folders (RenderEffect, API 31+), with a scrim fallback | note 2 |
| F | Replace linear easing with springs and emphasized curves everywhere | notes 2, 3 |
| I, 10, 3.1 | Settings should look like Nothing OS: grouped cards, a distinct icon per row, a dot-matrix display header, chevrons, a blurred background | notes 1–3, frames 1–2 |
| J | Redesign the add-widget flow | note 2 |
| 5 | "I don't want the drawer, but this one is fine" | note 1 |

### Parity the owner called out by name

Tags (high), a grid or list choice for the app list, hiding apps, filter chips (Favourites,
Actions, People) with Personal and Private profile tabs (frame 14), widgets on the search page
(frame 16: weather, clock, notes), and contacts in search. These are in the tables below.

Reference screenshots of Nothing OS settings and the owner's Kvaesitso setup, taken from the
owner's phone, are under `docs/reference/`.

### Home, drawer, folder and blur reference: Nothing Launcher (note 4)

Frames in `docs/reference/nothing-launcher/`. Kvaesitso stays the reference for search and
features; Nothing Launcher is the reference for how Home, the drawer, folders and blur look and
move. Write our own code and draw our own assets.

- Home: circular monochrome icon tiles, large dot-matrix widgets (analog clock, weather blob),
  a pill widget, and a folder drawn as a rounded square of small glyphs, opened in place. A dock
  sits above a search pill.
- The drawer opens with search focused. The app grid shows only after a swipe.
- Moving items is smooth, and several items can be picked up and moved together. The owner
  wants multi-select move.
- Folders and widget detail open over a strong blur of Home (`rec-0m57s.png`) and close with an
  ✕ button and a swipe.
- Edit mode zooms the page out into a rounded card with a "Remove" pill on top
  (`rec-0m72s.png`). Adopt this.
- The owner does NOT want Nothing's long-press sheet with widget suggestions. Design our own
  menu, anchored near the item.

## Search providers

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Apps | Yes | Have: `apps/AppRepository.kt`, `search/Search.kt` | `LauncherApps` | - | Fuzzy and folded-text match in `search/TextMatch.kt`, `search/FoldedText.kt`. |
| App shortcuts | Yes, with a block list | Have: `apps/ShortcutRepository.kt` | `LauncherApps.getShortcuts` (default launcher) | - | No per-app block list or on/off switch. |
| Contacts | Yes; tap can call | Missing | `ContactsContract`, `READ_CONTACTS` (runtime) | P0 | Row actions: call, message, email, open contact. |
| Calendar events | Yes, with excluded calendars | Missing | `CalendarContract.Instances`, `READ_CALENDAR` (runtime) | P0 | Search the next and recent weeks; let the user exclude calendars. |
| Tasks (Tasks.org) | Yes | Missing | Tasks.org content provider, `org.tasks.permission.READ_TASKS` | P3 | Only for users of one third-party app. |
| Local files | Yes | Missing | `MediaStore.Files`; `READ_MEDIA_*` (13+) or `MANAGE_EXTERNAL_STORAGE` for all files | P0 | MediaStore covers media and downloads; documents outside it need all-files access, which Play restricts. |
| Cloud files (Nextcloud, ownCloud) | Yes, through account login | Missing | `INTERNET`, server login, WebDAV search | P3 | Needs a user server and stored credentials. |
| Wikipedia | Yes, optional images, custom wiki URL | Missing; only a web-search row: `commands/WebQuery.kt` | `INTERNET`; MediaWiki REST API (no key) | P0 | Online, so behind the online filter. Show summary and lead image. |
| Websites | Yes: a query that is a site shows its preview | Partial: a link row opens it, `commands/Commands.kt` `OpenLink` | `INTERNET`; fetch page title, description, icon | P0 | Preview card for a typed domain. |
| Web search actions | Yes, user-defined engines, import from a site | Partial: fixed engine list, `commands/WebQuery.kt` `SearchEngine` | `Intent.ACTION_VIEW` | P0 | Add user-defined templates, reorder, per-engine icon. |
| Calculator | Yes | Have: `commands/Calculator.kt` | none | - | |
| Unit converter | Yes, many dimensions | Have: `commands/UnitConversion.kt` | none | - | Already covers length, mass, temperature, volume, area, speed, time, data, energy. |
| Currency conversion | Yes, daily ECB rates | Missing | `INTERNET`; ECB daily rates feed (no key), cached | P0 | Cache rates on disk; convert offline from the last fetch. |
| Places / locations | Yes, OpenStreetMap Overpass, map preview | Removed 2026-12-22 (Overpass fair use; see the status section) | `INTERNET`, `ACCESS_COARSE_LOCATION`/`FINE`; Overpass API, map tiles | P1 | Results near the user; open in a maps app with a `geo:` URI. |
| Settings pages | No | Have: `settingsearch/` | `Settings.ACTION_*` intents | - | NLauncher-only. |
| Plugin providers (files, contacts, calendar, places, weather) | Yes, plugin SDK | Missing | Exported `ContentProvider` contract and a permission | P3 | A public API other apps must implement; large surface. |

## Search actions (quick actions)

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Call a typed number | Yes | Have: `commands/QuickActions.kt` | `ACTION_DIAL` (no permission) or `ACTION_CALL` + `CALL_PHONE` | P0 | Prefer dial, which needs no permission. |
| Message a typed number | Yes | Have: `commands/QuickActions.kt` | `ACTION_SENDTO` `smsto:` | P0 | |
| Email a typed address | Yes | Have: `commands/QuickActions.kt` | `ACTION_SENDTO` `mailto:` | P0 | |
| Add a typed number or address to contacts | Yes | Have: `commands/QuickActions.kt` | `ContactsContract.Intents.Insert.ACTION` | P0 | |
| Set an alarm for a typed time | Yes | Have: `commands/QueryClassifier.kt` | `AlarmClock.ACTION_SET_ALARM`, `SET_ALARM` | P0 | Parse `16:30`, `4:30 pm`. |
| Start a timer for a typed span | Yes | Have: `commands/QueryClassifier.kt` | `AlarmClock.ACTION_SET_TIMER`, `SET_ALARM` | P0 | Parse `10 min`, `30 s`. |
| Schedule an event for a typed date | Yes | Have: `commands/QueryClassifier.kt` | `CalendarContract` `ACTION_INSERT` | P0 | Locale-aware date parsing. |
| Open a typed URL | Yes | Have: `commands/Commands.kt` `OpenLink` | `ACTION_VIEW` | - | |
| Search inside an app | Yes, experimental | Missing | `ACTION_SEARCH` to a chosen package | P1 | |
| Custom intent action | Yes | Missing | Arbitrary `Intent` built from user fields | P2 | Power-user feature. |
| Share the query | Yes | Have: `commands/QuickActions.kt` | `ACTION_SEND` chooser | P1 | |
| Lock private space | Yes | Missing | `UserManager.requestQuietModeEnabled` (Android 15+) | P1 | Ships with private-space support. |
| Manage, reorder and toggle actions | Yes | Have: `ui/settings/QuickActionsPage.kt` | none | P0 | A settings page for all actions above. |

## Search behaviour, filters and ranking

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Usage-based ranking | Yes, with a weight setting | Have: `search/UsageHistory.kt`, `usage/UsageRepository.kt` | none | - | Kvaesitso lets the user set how strongly usage counts; NLauncher has on/off only. |
| Type filters (apps, contacts, files, ...) | Yes, filter menu and bar above keyboard | Missing | none | P1 | Needs the new providers first. |
| Online results filter, off by default | Yes | Missing | none | P0 | Privacy gate for every online provider; part of the foundation batch. |
| Default filter set and customisable filter bar | Yes | Missing | none | P1 | |
| Show hidden items in search | Yes, as a filter | Partial: hidden apps page, `ui/settings/HiddenAppsPage.kt` | none | P1 | |
| Launch top result on Enter | Yes | Have: `ui/LauncherScreen.kt` passes `onGo` to launch the top target | none | - | Kvaesitso makes it a setting. |
| Open keyboard on search | Yes, a setting | Have: `searchOpensKeyboard`, Settings → Search | `WindowInsetsController` / IME | P2 | Add the setting. |
| Search bar at bottom, fixed, reversed results | Yes | Missing | none | P2 | Layout options for one-handed use. |
| Per-provider enable switches | Yes | Missing | none | P0 | Part of the foundation batch. |
| Assist intent (long-press Home opens search) | Yes, `ACTION_ASSIST` | Missing | `android.intent.action.ASSIST` intent filter | P1 | Manifest change only, plus open on Search. |
| Transliteration for non-Latin labels | Yes, a locale setting | Partial: `search/FoldedText.kt` folds accents | `android.icu.text.Transliterator` | P2 | |

## Tags, favourites and hidden items

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Tags on apps | Yes | Have: `ui/TagEditor.kt`, `settings/LauncherSettings.kt` `appTags` | none | - | |
| Tags on any result (shortcut, contact, file, event, setting) | Yes | Missing; tags key on app id only | none | P0 | Move to tags keyed by a result key, with a migration from `appTags`. |
| Tags searchable as keywords | Yes | Have: aliases in `search/Search.kt` | none | - | |
| Tags pinned into favourites, open a tag's items | Yes | Partial: tags screen in `LauncherActivity.kt` (`SearchPanel.Tags`) | none | P0 | Pin a tag chip; tapping it lists its items. |
| Tag manager: rename, delete, assign by drag | Yes | Partial: per-app editor only | none | P0 | |
| Favourites (pinned items) | Yes, any result type | Partial: apps only, `favoriteApps` | none | P0 | Allow shortcuts, contacts, files and more. |
| Frequently used row in favourites | Yes | Partial: Recent and Suggested sections, `ui/LauncherResult.kt` | none | P2 | |
| Hide apps | Yes | Have: `hiddenApps`, `ui/settings/HiddenAppsPage.kt` | none | - | |
| Hide any result type | Yes | Missing | none | P1 | Goes with the result-key change in the tags batch. |

## Per-item customisation and icons

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Rename an app | Yes, both names searchable | Have: `ui/AppCustomizeSheet.kt`, `AppOverride.label` | none | - | Check the original name still matches. |
| Pick an icon from any installed pack | Yes, with search | Have: `ui/AppCustomizeSheet.kt`, `icons/PackIndex.kt` | Icon pack `appfilter.xml` | - | |
| Customise non-app results | Yes | Missing | none | P2 | After result keys exist. |
| Icon packs | Yes | Have: `icons/IconPackParser.kt`, `icons/PackStore.kt` | Icon pack intents in manifest | - | |
| Themed (monochrome) icons | Yes, backported, themed packs | Have: `icons/IconPainter.kt`, themed pack grayscale map | `AdaptiveIconDrawable.getMonochrome` (13+) | - | |
| Generated themed icon for apps without monochrome | Yes | Have: `icons/GlyphExtraction.kt`, `icons/IconArtwork.kt` | Bitmap processing | P2 | Fits the monochrome style well. |
| Force themed icons | Yes | Have: "Themed icons for every app" (`forceThemedIcons`) | none | P2 | |
| Make legacy icons adaptive | Yes, several modes | Have: white plate for every shape with padding (`legacyIconInset`); one mode only | none | P2 | |
| Icon shapes | Yes, many | Have: `icons/IconShapes.kt` (5 shapes) | none | P3 | Add more only if wanted. |
| Text and placeholder icons | Yes | Missing | none | P3 | |
| Live calendar and clock icons | Yes | Have: `icons/LiveIconRules.kt`, `icons/IconArtwork.kt`, plus pack calendar icons | none | P2 | |

## Home screen, widgets and clock

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Third-party app widgets | Yes | Have: `widgets/WidgetHost.kt`, `widgets/WidgetAdder.kt` | `AppWidgetHost`, `BIND_APPWIDGET` | - | |
| Widget resize | Yes | Have: app and built-in widgets share `ui/home/WidgetItems.kt` `WidgetResizeOverlay`; built-ins keep their kind's spans (`homegrid/BuiltinWidgetSpecs.kt`) | `AppWidgetHostView.updateAppWidgetSize` | P0 | Built-in widgets must share it. Check against user bug reports. |
| Widget panel | Yes: up to four scrolling widget screens, each opened by a gesture, with an edit button | Missing; widgets live on the Home grid pages | none | P1 | Could be a page outside the grid holding a column of widgets. |
| Widget configure and reconfigure | Yes | Partial: configure on add, `widgets/WidgetAdder.kt` | `AppWidgetHost.startAppWidgetConfigureActivityForResult` | P1 | Reconfigure from the widget menu. |
| Weather widget | Yes, compact mode, several providers | Have: `weather/`, `ui/home/builtin/WeatherWidget.kt` | `INTERNET`, `ACCESS_COARSE_LOCATION`; MET Norway API (no key, needs User-Agent) | P0 | Device or chosen city; see Weather (Batch 6). |
| Music widget | Yes, player chooser, app allow list | Have: `ui/home/builtin/MusicWidget.kt`, beside the page-0 media card; no allow list yet | `MediaSessionManager`, notification access | P0 | Make it a placeable, resizable widget; add allow list. |
| Calendar widget | Yes, next 7 days, hide all-day | Have: `ui/home/builtin/CalendarWidget.kt`, next 7 days; no all-day switch yet | `CalendarContract.Instances`, `READ_CALENDAR` | P0 | Shares the calendar reader with search. |
| Favourites widget | Yes | Have: `ui/home/builtin/FavoritesWidget.kt` | none | P0 | Uses the favourites list. |
| Notes widget | Yes, Markdown, file linking, export | Missing | Storage Access Framework for linking | P1 | Start with plain notes; linking later. |
| Clock styles | Yes, several faces and a compact layout | Partial: one clock, `ui/home/HomeClock.kt` | none | P1 | Dot-matrix faces fit the style. |
| Clock parts: date, alarm, battery, media, favourites | Yes | Partial: date only | `AlarmManager.getNextAlarmClock`, battery broadcast | P1 | |
| At a glance (Smartspacer) | Yes, through Smartspacer | Missing | Smartspacer SDK permission | P3 | Third-party app dependency. |
| Dock | Yes, rows | Have: `ui/home/Dock.kt` | none | - | |
| Folders | Not found in its UI code | Have: `ui/home/FolderOverlay.kt` | none | - | NLauncher-only. |
| Pin shortcuts from other apps | Yes, `CONFIRM_PIN_SHORTCUT` | Missing | `LauncherApps.PinItemRequest`, intent filter | P1 | Lets apps add shortcuts and widgets to Home. |
| Feed page (Discover, Neo-Feed) | Yes, through bridge apps | Missing | Launcher overlay AIDL, unofficial | P3 | Google feed needs an unofficial bridge app. |

## Gestures and system actions

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Swipe down, swipe up, double tap, long press | Yes | Have: `settings/HomeSettings.kt` `HomeGesture`, `ui/home/HomeGestures.kt` | none | - | |
| Swipe left and right, Home button press | Yes | Have: `HomeGesture.EdgeSwipeLeft`/`Right` (last and first page), `HomeButton`, `ui/home/HomeGestureRules.kt` | none | - | Also swipes from a screen edge, two-finger swipes and pinch in (Batch 7). |
| Actions: notifications, quick settings, lock screen, search, settings | Yes | Have: `GestureAction`, `system/LockScreenService.kt` | Accessibility `GLOBAL_ACTION_*` for lock | - | |
| Actions: power menu, recents | Yes | Have: `system/LockScreenService.kt` | `GLOBAL_ACTION_POWER_DIALOG`, `GLOBAL_ACTION_RECENTS` | - | The service still asks for no events or window content. |
| Action: launch an app or result | Yes | Have: `GestureAction.LaunchResult`, apps and shortcuts | none | - | Other result kinds are not offered. |
| Action: open a widget screen | Yes | Missing | none | P1 | Comes with the widget panel. |
| Quick settings | Kvaesitso has no tile (`TileService` not found); it only has a gesture that opens the quick settings panel | Have the gesture: `GestureAction.QuickSettings` | `TileService`, `BIND_QUICK_SETTINGS_TILE` | P0 | The owner asked for "quick settings"; which feature that means is unconfirmed. Proposal, not parity: a tile that opens NLauncher search from anywhere. |

## Appearance

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Colour schemes, custom and system | Yes, Material 3 key colours | Have: `theme/Palettes.kt`, `ui/settings/PaletteEditorPage.kt`, `theme/LauncherTheme.kt` dynamic colour | `dynamicColorScheme` (12+) | - | |
| Fonts | Yes, typography presets | Partial: `theme/LauncherFonts.kt`, `FontChoice` (3) | none | P3 | |
| Wallpaper blur and dim | Yes | Partial: blur, `theme/WallpaperBlurEffect.kt` | `FLAG_BLUR_BEHIND` (12+) | P3 | Dim missing. |
| Surface opacity, corner radius, borders | Yes | Partial: opacity and radius in `ThemeSettings` | none | P3 | |
| Hide status and navigation bars | Yes | Missing | `WindowInsetsControllerCompat` | P2 | |
| Charging animation | Yes | Missing | Battery broadcast | P3 | |
| Grid columns, icon size, labels | Yes | Have: `HomeLayout`, `AllAppsLayout` | none | - | |

## Badges and notifications

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Notification badges | Yes | Have: `notifications/BadgeRules.kt`, `ui/home/IconBadge.kt` | Notification listener | - | |
| Work profile badge | Yes | Have: `apps/ShortcutRepository.kt` | `UserManager` | - | |
| Suspended app, shortcut and hidden badges | Yes | Partial: suspended apps (`icons/SuspendedBadge.kt`) | `LauncherApps` `isPackageSuspended` | P2 | |

## Profiles, backup and the rest

| Feature | Kvaesitso | NLauncher today | Android API / permission needed | Priority | Notes |
|---|---|---|---|---|---|
| Work profile apps | Yes, optional separate section | Partial: apps listed per profile, `apps/InstalledApp.kt` | `LauncherApps`, `UserManager` | P1 | Add the separate section and a pause switch. |
| Private space | Yes | Missing | `ACCESS_HIDDEN_PROFILES` (Android 15+), `LauncherUserInfo` | P1 | Show, lock and unlock the private space. |
| Backup and restore | Yes | Have: `backup/` | Storage Access Framework | - | |
| Plugins | Yes, plugin SDK | Missing | Exported provider contract | P3 | See search providers. |
| Breezy Weather integration | Yes, broadcast from that app | Missing | Broadcast receiver | P3 | Third-party app dependency. |
| OpenWeatherMap provider | Yes | Missing | API key | P3 | Needs a user API key; MET Norway covers the default. |
| Crash reporter, logs | Yes | Missing | none | P3 | |
| Accessibility | Material components | Have: work in `ui/components/V2Semantics.kt` | TalkBack | - | Keep auditing. |

## Batches

Shared files are `ui/LauncherResult.kt`, `ui/LauncherViewModel.kt`, `LauncherActivity.kt`,
`settings/LauncherSettings.kt`, `settings/SettingsJson.kt`, `settings/HomeSettings.kt`,
`ui/settings/SearchSection.kt`, `system/SystemActions.kt`, `app/src/main/AndroidManifest.xml` and
`app/src/main/res/values/strings.xml`. Batch 1 makes every structural change to them: all
permissions and manifest entries, every setting field, and one registration list per kind. Later
workers own new files only. Each later batch ends with one integration step, done by one worker
after the others merge, that adds its entries to the registration lists and its strings. Batches
run in series on the shared files; inside a batch the workers run in parallel. Write rule tests
first, as `AGENTS.md` asks.

1. **Foundation (P0, 1 worker, first).**
   - A plain-Kotlin `search/SearchProvider.kt` interface and a provider list in
     `ui/LauncherViewModel.kt` that later batches append to.
   - Result kinds in `ui/LauncherResult.kt` and `ResultSectionKind` for contacts, events, files,
     articles, websites, places and quick actions.
   - A stable result key in `search/ResultKey.kt` for tags, favourites and hiding.
   - A runtime-permission flow in `system/Permissions.kt` with an in-context ask row.
   - Intent helpers in `system/SystemActions.kt` for dial, message, email, insert contact, alarm,
     timer, insert event, share and `geo:` URIs, used by batches 2, 4 and 11.
   - Every new setting field with defaults in `settings/LauncherSettings.kt`,
     `settings/HomeSettings.kt` and `settings/SettingsJson.kt`: per-provider switches, online
     filter (off by default), user web engines, result-keyed tags and favourites, quick action
     list, built-in widget kind on `PlacedWidget`, new gesture slots and actions.
   - Manifest: `INTERNET`, `ACCESS_NETWORK_STATE`, `READ_CONTACTS`, `READ_CALENDAR`,
     `READ_MEDIA_IMAGES`/`VIDEO`/`AUDIO` (13+) and `READ_EXTERNAL_STORAGE` (below 13),
     `ACCESS_COARSE_LOCATION`, `SET_ALARM`, `ACCESS_HIDDEN_PROFILES`, the `TileService`, the
     `ASSIST` and `CONFIRM_PIN_SHORTCUT` filters. Request each only when its feature is used.
2. **Local providers (P0, 3 workers).** Contacts in a new `contacts/` package; calendar events
   in a new `calendar/` package (excluded calendars); files in a new `files/` package (MediaStore,
   open through a content URI). One worker per package.
3. **Online providers (P0, 2 workers).** Wikipedia and website previews in a new `online/`
   package (shared HTTP client, timeouts, disk cache, behind the online filter). Currency rates
   in `online/rates/` with the conversion in a new `commands/Currency.kt`.
4. **Search actions (P0, 2 workers).** Classifier and actions in new `commands/QueryClassifier.kt`
   and `commands/QuickActions.kt`. User web engines in `commands/WebQuery.kt` plus a management
   page in a new `ui/settings/QuickActionsPage.kt`.
5. **Tags and favourites parity (P0, 2 workers).** Migration of `appTags` and `favoriteApps` to
   result keys in a new `settings/TagMigration.kt` (worker 1). Tag manager, pinned tag chips,
   any-type favourites and hide-any-result in `ui/TagEditor.kt` and a new `ui/tags/` package
   (worker 2).
6. **Built-in widgets (P0, 3 workers; calendar widget after batch 2).** Placement and resize of
   launcher-drawn widgets in `homegrid/` and `ui/home/WidgetItems.kt` (worker 1). Weather data
   in a new `weather/` package (MET Norway, location, cache) with its widget (worker 2). Music,
   calendar and favourites widgets in a new `ui/home/builtin/` package, reusing
   `notifications/MediaTracker.kt` and `calendar/` (worker 3). Verify resize against bug reports.
7. **Quick settings tile and gestures (P0 tile, P1 rest, 2 workers).** Tile in a new
   `system/SearchTileService.kt` (worker 1). Gesture slots and actions in
   `ui/home/HomeGestureRules.kt`, `ui/home/HomeGestures.kt`, `system/LockScreenService.kt` and
   `ui/settings/GesturesSection.kt` (worker 2).
8. **Filters and search layout (P1, 2 workers).** Type filters and default filters in a new
   `search/Filters.kt`; filter bar and bottom search bar in `ui/components/` and `ui/SearchV2.kt`.
9. **Profiles and pinning (P1, 2 workers).** Private space and a separate work section in
   `apps/` and a new `ui/settings/ProfilesPage.kt`. Pin requests in a new `pinning/` package.
10. **Clock, notes and widget panel (P1, 3 workers).** Clock faces and parts in a new
    `ui/home/clock/` package replacing `ui/home/HomeClock.kt`. Notes in a new `notes/` package and
    `ui/home/builtin/NotesWidget.kt`. Widget panel in a new `ui/widgetpanel/` package.
11. **Places (P1, 1 worker).** Overpass search near the user in `online/places/`. Built, then removed by
    the owner on 2026-12-22.
12. **Icon and appearance polish (P2, 2 workers).** Generated and forced themed icons, legacy
    icon modes and a live clock icon in `icons/`. Customise non-app results, suspended badges,
    hide system bars and a keyboard-open setting in `ui/`.
13. **Future, with the ecosystem SDK and plugins (P3, not part of parity).** Cloud files, plugin SDK, Smartspacer,
    Tasks.org, feed, Breezy Weather, OpenWeatherMap, text icons, more shapes and fonts, charging
    animation, wallpaper dim.

## Decisions

### Theme retune (owner feedback, note 5)

The owner finds our colours "too dark, too black, too grey" next to Nothing Home and Settings. Retune
every design token in `theme/` (colours, radii, spacing, type scale, dot font, icon sizes, elevation and blur,
toggles, chips and buttons) to match Nothing OS, sampled from real screencaps. Do this before the Settings and
Home restyle.

First samples, from the dark-mode captures in `docs/reference/nothing-os/` (540 px wide, flat areas only):

| Surface | Nothing OS | Ours today |
|---|---|---|
| Settings page background | `#000000` | `#000000` |
| Settings card | `#1B1B1B` | tile `#141414` |
| Quick settings tile, off | `#1F1F1F` / `#303030` | tile-2 `#212121` |
| Active / on state | `#FFFFFF` (white thumb and fill, no red) | accent `#EB2A32` |
| Home folder and widget plates | translucent dark over the wallpaper, about `#1E1515` on red | glass `#FFFFFF` at 11% |

Full-resolution samples (1260 x 2800, 3 px/dp) and where the tokens landed. Greys move a step off
the sample only where the sample misses 4.5:1 on a surface text is drawn on.

| Token | Nothing OS dark / light | Ours dark / light |
|---|---|---|
| bg | `#000000` / `#F1F1F1` | same |
| tile (card, QS tile, search pill) | `#1B1B1B` / `#FCFCFC` | same |
| tile-2 (plate on a card) | `#303030` / `#F1F1F1`-`#E2E2E2` | `#303030` / `#EAEAEA` |
| text | `#F1F1F1` / `#1B1B1B` | same |
| text-2 (subtitle, section label) | `#919191` / `#777777` | `#999999` / `#666666` |
| divider | 1 dp cut of the page ground; vertical `#474747` / `#C6C6C6` | 1 dp cut; line `#FFFFFF` 19% / `#000000` 22% |
| switch on | track `#F2F2F2`, thumb `#121212` / track `#1C1C1C`, thumb `#FCFCFC` | inverse track, on-inverse thumb |
| switch off | track `#929292`, same thumb | `controlOff` `#929292` |
| Home icon circle | opaque `#1E1515` | glass `#1B1B1B` at 88% |
| accent | red only for destructive and error | `#F33A42` / `#C4141B`; badges, rail and mono icons off red |

Geometry: group corners 16 dp, QS tiles and Home plates about 18, margin 12, 14 between groups,
rows 52 dp (73 with a subtitle), search pill 56, switch 40 x 28 with a 24 dp thumb. Type: row titles
cap 13 dp (18 sp), subtitles and section labels cap 10 dp (14 sp), dot titles cap 25 dp on the main
page and 22 dp on subpages. Nothing's Home follows light mode (white circles); ours stays dark.

### Batch 1, foundation

- Apps, shortcuts and settings stay on the one `search()` call in `ui/LauncherViewModel.kt`. They are ranked against each other in one tested call, and splitting them into providers would change that ranking. Only the new kinds go through `search/SearchProvider.kt`.
- The provider list is `providerRegistry` in `ui/SearchProviders.kt`, not a list inside the view model. A batch adds its provider in one line, and Settings lists providers without the view model. It is empty for now, so neither Search nor Settings offers a source with nothing behind it.
- Provider sections come after the app matches, in the order Answer, Results, QuickActions, Contacts, Events, Files, Places, Articles, Websites, Web (`ResultSectionKind`). Enter still opens the top app, and an access row is never the Enter target.
- While a provider searches a new query, its answer to the previous query stays, so sections do not blink on each keystroke. Online answers are narrower since the search merge: see "Search merge: lazy lists and stale online rows" below. A provider that fails, times out or is no longer asked loses its section. Online providers wait for a 300 ms pause in typing and time out after 4 s; local providers time out after 1.5 s.
- One `onlineResults` switch, off by default, gates every online provider. Each online provider's own switch defaults on, so turning online results on enables them all, and the user can turn single ones off. Their rows dim while the gate is off.
- Provider switches are stored as overrides only, like gestures (`withProviderEnabled`), so a later change of default reaches users who never touched the switch.
- `ResultKey` is stored as `"1:<kind>:<value>"`. The value is the rest of the string, so it may contain `:`. An app's value is `InstalledApp.id` unchanged, so usage history and app marks line up. Settings keep keys as text, so a key written by a newer build survives a round trip.
- `resultTags`, `favoriteResults` and `hiddenResults` sit beside `appTags`, `favoriteApps` and `hiddenApps`; batch 5 migrates the app fields. `hiddenResults` already filters provider rows.
- A built-in widget's kind is stored in `PlacedWidget.provider` as `nlauncher:builtin:<kind>`, with a negative id the launcher picks (`nextBuiltinId`). The placed-widget format does not change, and Home keeps keying every item by id. `reconcileWidgets` skips built-ins. An older build that restores a backup with built-ins drops them, because its reconciler sees a provider that is not installed.
- The new gesture slots are `EdgeSwipeLeft` and `EdgeSwipeRight`, not `SwipeLeft` and `SwipeRight`. Old builds stored gestures under those names, and those values must stay dropped. The new slots (with `HomeButton`) and actions (`PowerMenu`, `Recents`, `LaunchResult`, `WidgetPanel`) are stored but hidden from Home and Settings (`readyGestures`, `readyGestureActions`) until batch 7 makes them run.
- Access is asked for only when the user taps the access row in Search or the Allow pill in Settings; Enter never asks, and passes to the next section. Once Android stops showing its dialog (it asked the launcher to explain once, and no longer does), the tap opens the app's settings page instead; a dialog dismissed without an answer is shown again. That flag lives in `shared_prefs/access_rationale_seen`, which the backup rules leave out on purpose: it describes this device.
- A provider row's picture (a contact photo, a site icon) is loaded square and cropped to the round plate by the row, not the loader.
- Files access counts as granted when any of `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` or `READ_MEDIA_AUDIO` is granted, or on Android 14 and later `READ_MEDIA_VISUAL_USER_SELECTED` (partial photo access), which the wiring step asks for with the others.
- The manifest follows the batch 1 task list. It leaves out `ACCESS_HIDDEN_PROFILES`, the `TileService`, `ASSIST` and pin-shortcut entries, which their batches add. The alarm permission is `com.android.alarm.permission.SET_ALARM`. The intent helpers start the intent and catch `ActivityNotFoundException`, so no `<queries>` entries are needed.
- `res/xml/backup_rules.xml` and `data_extraction_rules.xml` are unchanged: every new setting lives in the DataStore document under `files/datastore/`.
- `quickActions` stores the user's order. Kinds the user never ordered are appended on read (`effectiveQuickActions`), so a new kind reaches existing users. Quick-action rows are never remembered as picks.
- User web engines use the existing `{terms}` placeholder. An engine without it, a name or an id is dropped when settings are read.
- A long press on a provider row offers only Open for now (`ActionTargetKind.Found`). Tags, favourites and hiding arrive with batch 5.
- Currency results go in the Answer section, and a calculator answer wins over them.
- Website rows use the browser glyph, so they do not sit as a second globe beside the web search row.

### Tags and favourites (Batch 5)

- `settings/TagMigration.kt` moves `appTags` and `favoriteApps` into `resultTags` and `favoriteResults` and empties the old fields, so it runs once in effect and a removed favourite cannot come back. The repository migrates on every read and on both sides of every write, so an older settings file or backup migrates on read and restores migrated. `hiddenApps` stays: Home reads it. Other kinds hide by key in `hiddenResults`.
- An export copies the apps' tags and favourites back into `appTags` and `favoriteApps`, so a build from before this batch still restores them; it cannot show other kinds anyway. Import drops an old-field entry a result-keyed one already holds, so this build reads its own export back unchanged and counts nothing twice. `BACKUP_FORMAT_VERSION` stays 1: the envelope is unchanged.
- `tagList` holds the user's tags in order with a pinned flag, so a tag can exist with nothing tagged. Tags found only on items come from before the list (such as those migrated from `appTags`) and read as pinned. A tag made now, in the manager or typed on an item, enters the list unpinned.
- `savedResults` keeps only the name of each tagged, starred or hidden contact, event, file, article, site or place, for a placeholder row. The settings file goes to the cloud backup and to exported backups, so numbers, addresses, a file's folder and URIs beyond the key are never stored. A contact named only by its number or address saves no name; its placeholder names its kind. A file holding the old fields is written again without them on first read (`LauncherSettings.holdsOldSnapshots`, cleared by `TagMigration`). Snapshots nothing marks are dropped on write.
- Marked contacts, events and files are read live by key (`MarkedItemLookup` on each local provider) while their provider is on and has access, when the marks or provider states change and each time Search or the tag manager opens. Articles and sites are rebuilt from their key and name. A marked item that cannot be read shows as a muted placeholder in the tag manager, where it can still be removed; on the Search screen (favourites, tag chips) it drops out.
- A tag match scores like a user alias: just under the same class of name match, so "work" lists an app named Work… first, then everything tagged work, then names with a word starting "work". Tags on settings count in full, apart from the setting's hint keywords.
- Tagged contacts and files are found by their tags among the matches, from their live rows only, so a provider that is off or lacks access contributes nothing; the provider's own row for the same key is dropped. A saved item never ranks above the first app whose name the query matches (`savedBelowFirstNamedApp`), so a pick or frecency lift on a contact cannot take Enter from that app.
- The tag manager is drawn as a settings page in the app theme. ⋯ → Tags opens it as the Search surface's Tags panel, and Back returns to Search. Settings → Tags opens it over Settings, which stays composed beneath, and Back returns to the Settings page it left.
- Add items searches like the Search field, on its own query: apps, shortcuts and settings ranked by `search()`, then what the ready providers find. With nothing typed it lists the apps. A picked row is tagged by its key.
- Favourites reorder with move up and down in the manager; the favourites list on the empty Search screen has no drag.
- The empty Search screen shows the chips row only while a tag is pinned, so a launcher with no tags looks as before.
- Decision (pinned tags): migrated tags stay pinned, so nobody loses a chip they had. The chip row is one line that scrolls sideways with a fade at an edge that has more, and never wraps, so many pinned tags cost no extra height. A new tag starts unpinned, with Show on Search one tap away on its page.

### Process rules from the owner

- A UI change is done only when its screenshot looks right on the emulator and on the owner's phone: readable,
  with clear contrast and hierarchy, no overlap, good spacing. Correct tokens alone don't prove it.
- Every sheet, dialog and popup has an opaque surface. Blur sits over a near-opaque fill, never over raw content.
- Per batch: run the unit-test gate, then only the e2e files that cover the change. Run the full suite once, at the end.
- Use Claude models only: Opus for UI, design judgment, debugging and review, Sonnet for device driving.

### Test devices and locks

Each device has one driver at a time. The orchestrator assigns and releases them.

| Device | Host / serial | Use | Holder now |
|---|---|---|---|
| Mac emulator (Slim_Pixel) | `local` / `emulator-5554` | e2e suite (pinned), batch e2e files | orchestrator: batch e2e files |
| Owner's phone (Nothing A024) | `local` / `<phone serial>` | feel, motion, blur, theme; Nothing references | free |
| vijay emulator (a client AVD) | `b06178b6-…` / `emulator-5554` | manual on-device checks of merged builds | search typing/jank worker |

The vijay emulator belongs to a client. Touch only `com.vijayabaskar.nlauncher.debug` there, and hand the Home role back
if taken. Don't boot more emulators on vijay. Stop using it if System UI hangs or QEMU crashes.

### Local providers (Batch 2)

- Shared code for the three sources lives in a new `localsearch/` package: field matching, a `PermissionChecker` fun interface, and `queryOrNull`, which cancels the provider query through a `CancellationSignal` when the caller is cancelled. Any provider failure, including a revoked permission, reads as no results and logs only the exception class.
- Matching reuses `search/FoldedText.kt` folding, with three classes: prefix of the whole field, then every word at a word start, then contained.
- Calendar and files prefilter in SQL with `LIKE` on the longest typed word, and the Kotlin rules decide. `LIKE` ignores only ASCII case, so a title or file name that differs from the query in accents ("cafe" and "Café") is not found.
- Contacts: `ContactSource.readAll` reads every name, nickname, number and email row of `ContactsContract.Data` with no SQL filter, and the rules match them. That finds accented names and formatted numbers, and keeps every number on a result. `ContactIndex` keeps the result in memory: the first search reads it, in the provider's own scope so a keystroke or the 1.5 s timeout never cancels the read, and a `ContentObserver` on `ContactsContract.AUTHORITY_URI` reads it again 2 s after changes stop. A failed read is not kept. The observer is registered after the first successful read (registering needs the permission) and released when the view model is cleared. Its cost on a large address book is not yet measured on a device.
- Contacts ranking: match class first. On equal class, name beats nickname, which beats number, which beats email; then alphabetical. Emails match only on the part before the `@`.
- Contact numbers: a query of digits and phone formatting matches numbers by their digits once it has 3 or more digits. A number saved twice is deduped by the digits of its normalized form. The primary number is the user's default, then a primary, then a mobile, then the first.
- Calendar: `CalendarContract.Instances` from 7 days back to 90 days ahead, at most 500 instances, only visible calendars, with excluded calendar ids applied in SQL and again in the rules.
- Calendar ranking: a title match beats a location or description match. Then upcoming events, nearest first (an event under way counts as now), come before past events, most recent first. A recurring event shows once, as its nearest instance.
- All-day events are read in UTC, as the provider stores them, and compared with today in the user's zone. One that is still running is labelled "Today".
- Event labels: "Today 14:00", "Tomorrow", "Mon 3 Mar 10:00", with the year added outside this year. The day words are passed in, so the wiring step can take them from `strings.xml`.
- Files: `MediaStore.Files` on the external volume, newest first, at most 300 rows scanned per query. Folders (no mime type) and hidden files (a leading dot) are left out.
- File matching: a prefix or word start only, no contained matches. A more recent change breaks ties.
- File permissions on Android 13 and later: each `READ_MEDIA_*` permission adds its own type. On 14 and later, `READ_MEDIA_VISUAL_USER_SELECTED` counts as photos and videos, and MediaStore limits the query to the user's picks.
- File permissions below Android 13: `READ_EXTERNAL_STORAGE` covers all media, and below Android 10 also other apps' downloads and documents. From Android 10, scoped storage hides those without all-files access, which we do not ask for.
- A file opens through its media collection's URI (images, video, audio), or the generic files URI for other types.
- Sizes use decimal units with one decimal below ten ("532 kB", "1.2 MB"), as Android's settings do. File dates read "Today 09:05", "Yesterday 18:00", "3 Feb" or "3 Dec 2024".

### Local providers wired (Batch 2 integration)

- The three providers live in `ui/LocalSearchProviders.kt` and hand back `ProviderOutput.Ranked`, in their own rules' order, at most 5 rows each. `Candidates` would re-match on the title only and drop contacts found by number or email. Titles are highlighted where the query matches them.
- Event rows read "Sat 21 Dec 19:30 · Dishoom", file rows "1.2 MB · Today 09:05". Day words, size units and the separator come from `strings_providers.xml`, read on each search; the units are symbols, so they take no plural.
- A contact row is swiped right to call and left to message (right to email a contact with no number); its long press offers Open, Call, Message and Email where the contact has them, Call and Message once per number. Both run a `QuickActionResult`, so they are never remembered as picks. The first number is the contact's default; with several numbers and no default, a swipe asks which in the row itself.
- Photo and video rows show the system thumbnail (`ContentResolver.loadThumbnail`, Android 10+); contact rows show the photo thumbnail. Both are cached in memory, 4 MB each.
- There is no excluded-calendars setting yet, so every visible calendar is searched.
- An event's key is `<eventId>@<beginMs>`, one per occurrence, so a weekly meeting's pick history starts over each week.

### QA queue from device checks

Phase 2 checks on the vijay emulator (`/tmp/nl-verify-p2/`): 13 of 14 checks pass. Open items:
- Folders: a pull down doesn't close an open folder, and there is no ✕ button (the follow-ups worker has this).
- Home chrome text on the wallpaper can't be read. Give these an opaque dark backing:
  - the Undo pill ("Removed X · Undo"), which also overlaps the "EDITING HOME" label
  - the drag Remove and App info pills, which sit on top of the clock
  - the resize frame's handles and its Done pill, which also covers the widget's corner
- The Search header shows "1 MATCHES · BEST …": wrong plural, and it truncates.
- Home screen settings: the "Grid 4 × 5" row duplicates the Columns and Rows pickers below it, and the group labels are faint.
- The cleared Search list and All apps have low-contrast subtitles on the light scrim.
- The folder tile is bigger than the app tiles.
- Swipe down on the Search field itself needs a long fling, because there is little room below it.

### Orchestrator taste calls (owner asleep)

- Light Home: Home chrome follows the app theme, as Nothing's does. In light mode the icon circles, folder and
  widget plates, dock and search pill use the light tile tokens; dark mode keeps today's look. The Search overlay
  follows the theme as well. Queued for the next look batch.
- Files search stays on MediaStore. It finds media and downloads, and doesn't ask for all-files access, which
  Play restricts. Documents outside MediaStore are a known gap.
- Contacts are indexed once, then refreshed through a ContentObserver, not read on every keystroke.
- Nothing's widget-suggestion long-press sheet is not copied. Our compact anchored popup stays.

### Search actions (Batch 4)

- `commands/QueryClassifier.kt` reads a query as one of: link (`linkIn`), email, coordinates, time, duration, day, phone number, or text. It checks in that order, so a date, a time, a sum or a decimal is never read as a phone number.
  - Phone: 5 to 15 digits with spaces, dashes, brackets, a leading `+`, or two or more dots.
  - Time: `7am`, `7:30 pm`, `16:30`. Without am or pm it needs a colon, so `7.30` is text.
  - Duration: `10 min`, `1h30`, `1 hr 30 min`, up to a day, optionally with `timer` before or after it.
  - Day: `today`, `tomorrow`, full weekday names (not `sun`, `sat` or `wed`), `24 dec`, `March 3rd`, `2027-01-05`, `24/12`. Slash dates read day first except in month-first countries (`readsDayFirst`). The words around a day become the event title (`dinner tomorrow`).
  - Coordinates: two decimals, latitude then longitude, optionally prefixed `geo:`.
- What each kind offers:
  - Number: Call, Message, Add to contacts, Share.
  - Email: Email, Add to contacts, Share.
  - Link: Open link, Share.
  - Time: Set alarm. Duration: Start timer. Place: Show on map, Share.
  - Day: an all-day event on that day, Search web, Share.
  - Text: New event titled with the text, Search web, Show on map, Share.
- `SearchWeb` and `OpenLink` were added at the end of `QuickActionKind`. The default pill order is `defaultQuickActionOrder`, not the enum order; `effectiveQuickActions` appends kinds the user never ordered in that order.
- Enter: only the first pill of a number with 7 or more digits, an email, a time, a duration or a place takes Enter (`QuickActionResult.takesEnter`), and only when no answer or app match comes first. A 5- or 6-digit number (a zip, an order number) shows its pills but leaves Enter on the web search. `10m` and `5 s` do take Enter: unit conversion needs a connector (`10 m in ft`), so they answer nothing else. Text, links and days never take Enter from a pill, so the existing web-search and link Enter rules hold.
- The pills sit right above the search field, outside the scrolling list (`SearchSurfaceV2`'s `aboveField`). The `QuickActions` section is never drawn as rows. The Enter pill is filled, like the top hit.
- A pill's accessible name is its action alone ("Call"), because the Enter button already reads "Call 5550142". When the target is a pill, the Enter button shows only the verb, so a long number does not crowd out the typed text.
- User web engines: the editor takes `%s` and stores the existing `{terms}` placeholder, so the Batch 1 format is unchanged. Only `http`/`https` templates with a valid host are accepted. A user prefix beats a built-in one (`g`, `yt`). Two of the user's engines cannot share a prefix. A user engine cannot yet be the default; the default stays the built-in picker, whose labels the e2e tests use.
- The Quick actions page (Settings → Search → Quick actions, the bolt glyph) has a switch for all pills (the `QuickActions` provider switch), a switch and up/down arrows per action, and add, edit, delete and reorder for engines. TalkBack gets the moves as custom actions.
- Access row: one row, "Find contacts, events and files", lists only the sources still waiting and asks for all of them in one request; Android shows the dialogs one after another. A source refused for good never stops the others. App settings open only when no dialog can show.
  - It shows only while no app name starts with the query, a stateless rule (`hasStrongAppMatch`). A "first few queries" limit would need a stored counter.
  - Its ✕ sets `searchAccessRow = false`; Settings → Search → "Offer access in Search" turns it back on.
  - It sits in the first waiting provider's section, with no section label over it.

### Online providers (Batch 3)

- Every online source goes through one `online/http/OnlineHttpClient` on `HttpURLConnection`, with no new dependency. Connect timeout 3 s, read timeout 5 s, and 10 s in total across redirects. It sends `NLauncher/<versionName>` as the User-Agent and nothing about the user, asks for gzip and unpacks it itself, and sends no cookies.
- Any failure reads as no result: offline, a timeout, a status outside 2xx, a refused permission, or a body the request rejects. Only a status code or an exception class is logged, never an address, since an address holds the query.
- The client asks `NetworkState` before each request and sends nothing offline. When the check itself throws, as it does without `ACCESS_NETWORK_STATE`, it tries the request.
- Redirects: at most 5, `http` and `https` only, and never from `https` down to `http`. A response whose body is not read (an error or a redirect) is disconnected at once. Disk reads, writes and body checks run on the IO dispatcher, never the caller's thread.
- Caches: a 1 MB in-memory LRU, and a 2 MB disk cache under `cacheDir/online` with SHA-256 file names. Each read sets its own TTL. A TTL never deletes a disk entry, because the last good body is the offline answer. The byte cap is part of the cache key.
- Only the exchange rates go to disk. Wikipedia results and website heads stay in memory, so a query never reaches the disk.
- Wikipedia: one MediaWiki action API request (`/w/api.php`, `generator=search` with `extracts`, `pageimages`, `description` and `info`), which needs no key. It returns each article's title, short description, a 2-sentence plain intro, a 240 px lead image and the page address. This departs from the plan's "REST API". The REST search (`/w/rest.php/v1/search/page`) returns only a match snippet and a 60 px image, so it would need a second request per article for the summary and lead image the parity table asks for.
- The wiki is the device language's Wikipedia, or a custom `https` base URL with MediaWiki's default `/w/api.php` layout. On a wiki without the TextExtracts and PageImages extensions, the intro and image are empty. Queries under 3 characters send nothing. Up to 10 results, a 15-minute memory TTL and a 256 KB cap.
- Websites: only an `https` address that `linkIn` detects. Plain `http`, `localhost`, IP literals and `.local`/`.lan`/`.internal`/`.home.arpa` names are never fetched, so a keystroke never reaches a device on the user's network. A typed name that resolves to a private address is not caught.
- Website previews read the first 64 KB of the page head, held for 30 minutes in memory. Title and description prefer Open Graph, then `<title>` and `description`, then Twitter cards. The image is `og:image`, then `twitter:image`. The icon is the largest bitmap icon link, SVG skipped, else `/favicon.ico`. A page with neither title nor description shows no preview.
- Debounce online lookups in the caller, about 300 ms after the last keystroke, and cancel the previous lookup. A partial domain such as `example.co` is a real host, so without a debounce each keystroke fetches a different site.
- Online sources are excluded from HotSwan, like `search/` and `commands/`.
- Currency rates: the ECB daily reference feed (no key), parsed as plain Kotlin. The network is asked at most every 12 hours. The feed is kept on disk, and offline or on a failure the last feed is used however old. A 2xx body that is not a feed, such as a captive portal page, is rejected and never replaces the good one.
- Currency conversion (`commands/Currency.kt`) reads `10 usd to eur`, `€20 in inr`, `20€ in inr`, `eur 20 to inr`, `100 jpy` (to the locale's currency), `usd eur` (one unit) and `10 usd eur`, with unit conversion's connectors. It answers only when both currencies have a rate, so ordinary three-letter words are never read as codes.
- Ambiguous symbols follow the default currency: `$` and "dollar" mean the default when that is a dollar currency, otherwise USD. `¥` means CNY only for a CNY default, otherwise JPY. `kr` needs a Nordic default. `ft` is left out, because `10 ft` means feet.
- Answers round to the currency's own decimals (`java.util.Currency`), so JPY has none. A result that would round to zero keeps 2 significant digits. Each answer carries the rate to 6 significant digits and the rate date, which the UI should show.
- `CurrencyConversion` is a `Command` of its own, so its answer card can show the rate and its date.
- Out of scope for Batch 3: decimal commas (`10,50 €`), amounts with suffixes (`10k`), multi-word currency names (`us dollar`), currencies the ECB does not publish, cryptocurrencies, and resolving a site's own manifest icon.
### Device QA fixes

- Edit mode: only the remove badge or a drop on Remove takes an item off Home. The badge's touch
  area is centred on the 24 dp badge and sized from the item: up to 36 dp, always 4 dp short of
  the item's centre, and on the smallest items the badge moves out over the corner. The old 48 dp
  box started at the item's corner and reached past the centre of a 64 dp app circle and an 82 dp
  folder, so a tap on the item removed it.
- Edit chrome over the wallpaper is two-toned: the resize handles, the resize Done pill and the
  remove badge each carry a ring in the page colour, so one tone stands out on any wallpaper.
  Done sits above the widget, below it when there is no room, and stays on screen.
- A 1x1 folder on Home is drawn at the app circle's size, with the group corner, so it stays a
  rounded square and lines up with the apps beside it.
- The resize Done pill above a widget may cover the bottom of the tile in the row above. It is
  the frame's only control while resizing, so that overlap is accepted.
- Search's results header: the count comes from a plurals resource and is never cut. "Best at
  the bottom" shows only while the whole row fits; the title gives way last.
- Home screen settings: the "Grid 4 × 5" row is gone. Columns, Rows, Icon size and App labels
  share the Layout group. The group labels already use the secondary-text token; how faint they
  look is the token value.
- Settings → Widgets: each placed widget shows its size and its row and column, so two widgets
  from one app are told apart.
- Settings, its pages and Search's panel switches use the springs Search opens and closes on
  (`backdropSpring` in, `sheetExitSpring` out, `contentSlideSpring` for slides), and snap under
  reduced motion.
- A pull that starts on Search directly, not through a list, closes after half the room below the
  finger, at least 32 dp and never more than the usual fifth of the screen. The fling speed is
  the same 700 dp/s as every other pull.

### Online providers wired into Search

- Wikipedia and website previews are registered providers, so the provider runner already debounces them (300 ms), cancels the previous lookup and drops a failed or offline one without a row. They run only while online results and their own switch are on.
- Wikipedia shows at most 2 articles (`WIKIPEDIA_ROWS`): each row has a title, the kind and short description, and two lines of the intro, so more would push the apps off the first screen. The lead image fills the row's round plate.
- A website preview is a glass card: icon, "Website · host", a two-line title and a two-line description. A preview with no title is named by its site name, then its description; one that names nothing has no row.
- Article images and site icons load through one `OnlinePictureLoader`: only while online results are on, only from public `https` addresses (`isFetchableWebUrl`, the same check typed addresses pass, since a page picks its own icon), held in memory only.
- One `OnlineServices` per process holds the shared HTTP client and the rates source, so the providers, the picture loader and the view model share its caches.
- Currency answers come from `commandsFor`, after a sum and a unit conversion, so either wins over a currency. The rates are used only while the Currency switch is on and online results are on; rates still in memory after the switch goes off are not used.
- Currency keeps its own switch, listed in the online card after the providers (`commandSourceIds`), as every online source has one. It runs no search of its own, so it is not in `providerRegistry`.
- The rates refresh each time Search shows with currency on, and when currency is turned on while Search shows; never per keystroke. Offline, the refresh loads the last feed kept on disk.
- The answer card shows the unit rate and date ("1 USD = 0.93423 EUR · ECB rate, 19 Dec", with the year outside this year). Rates more than 5 days old also say "· 9 days old": the ECB publishes on TARGET working days only, and Maundy Thursday's rates on Easter Tuesday morning, 5 days, are the oldest that are still current.
- The custom wiki is a `wikipediaUrl` setting, blank for the device language's Wikipedia, edited in a dialog under the Wikipedia switch. It must be a plain `https` address; a bare host gets `https://`, and a wrong address is pointed out on Save, not while typing. A custom wiki is named by its host on the row.
- The online results switch says what it sends: "Sends your search to Wikipedia, and a site address you type to that site". The currency feed sends nothing the user typed.
- The search pill's Enter label is capped at 160 dp with an ellipsis, so a long site title no longer pushes the query and the Enter button out of the pill.
- The Search overlay draws the same in light and dark for now (the light Home taste call above), so the online rows' light screenshots match the dark ones. Superseded 2026-12-22: Search follows the theme (see the status section).
- The currency e2e test turns online results on through Settings and fetches the real ECB feed; it skips itself when the emulator has no validated internet. Seeding rates through a debug-only path would mean writing the disk cache's binary format from adb, which is not worth it for one test.
### Home chrome and clock (Nothing family)

- Home has two ink axes. Plates (icon circles, folders, widget plates, the dock, the search pill,
  menus, the edit bar and the Undo pill) and the ink on them follow the app theme through
  `NLauncherHomeTheme`: white with dark glyphs in light mode, today's dark glass in dark mode.
  Ink drawn straight on the wallpaper (the clock, labels, page dots, edit frames, drop previews)
  follows the wallpaper through `LauncherTheme.homeInk`. Search follows the app theme through
  `NLauncherSearchTheme`, on the Launcher surface.
- The wallpaper's tone comes from `WallpaperColors`: the system's `HINT_SUPPORTS_DARK_TEXT` or
  `HINT_SUPPORTS_DARK_THEME` verdict on Android 12 and later; with neither, the primary colour's
  luminance above 0.3; with no colours, dark. While Home shows, the status and navigation bar
  icons follow the same tone. It reads only the colours the
  system publishes, so it needs no permission; the wallpaper bitmap behind the clock and dock is
  not sampled, because reading it needs storage access.
- The edit bar and the Undo pill are opaque tiles. (Round 2 moved the Undo pill off the clock;
  see "Home QA polish (round 2)".)
- The clock has three faces, chosen in Settings → Home screen (`HomeSettings.clockFace`, default
  Dot): Dot draws its own 5 × 7 round-dot digits on a Canvas (no Doto text, so nothing overhangs
  and clips), Analog a plate with a sixty-dot ring and dot-row hands beside the day and date, and
  Minimal a large Space Grotesk Light time. Each fits the header row's height (`cellHeight`), so
  it never reaches the tiles below. A next-alarm line (`showNextAlarm`, default on) sits beside
  the date: the time within a day, the weekday and time later.
- Home carries no red: the folder's cursor and Done follow the text ink, and the search pill's
  mark has a grey centre on Home (`V2AskPill.markCentre`). Red stays for destructive and error
  states.

### Profiles, pinning and the Search tile (Batch 9, tile from Batch 7)

- Identity needed no migration. App ids are `<component>@<userSerial>` and shortcut ids `shortcut:<package>/<id>@<userSerial>` (`shortcutTileId`), so the same package in two profiles already has its own key, tags, favourite, hidden flag, history and Home tile. Tests pin this.
- `InstalledApp.profile` and `AppShortcut.profile` say which kind of profile (`ProfileKind`: personal, work, private). `LauncherViewModel.profiles` is the flow of profiles with their state for the filters batch.
- A locked private space's apps and shortcuts are dropped from the view model's app and shortcut lists, so Home, Search, recents and suggestions lose them. Nothing about them is pruned: their tags, favourites, history and tiles come back on unlock. Until the profiles are first read, private apps stay hidden. A paused work profile's apps stay listed; opening one asks Android to resume work apps.
- Profile state is re-read on the managed-profile, profile-accessible and (Android 15+) profile-available broadcasts, and the app list re-reads with it, because no `LauncherApps` callback reports a private space unlocking. Locked means quiet mode on or the user not unlocked.
- On Android 16 a private space that hides its entry point while locked has no row on the Profiles page while locked.
- Show in search is stored as the kinds turned off (`profilesHiddenFromSearch`). It leaves a kind's apps and shortcuts out of results, recents, suggestions and the All apps list; favourites, Home and tags still show them. Personal is always searchable.
- A locked private space's widgets stay out of the widget picker. Locking and unlocking run off the main thread.
- Work and private apps carry NLauncher's own monochrome badge (`icons/ProfileBadge`), a disc in the theme's themed-icon colours with a briefcase or a padlock, instead of the system's coloured briefcase. Their result rows read "Work app" and "Private app". The icon disk cache's `RENDER_VERSION` went to 2 so no icon keeps the old badge.
- A pinned shortcut is a `TileKind.App` tile whose `appId` is its shortcut id. The grid, move and remove rules work on it unchanged, and an older build keeps the tile without drawing it. It never joins or forms a folder (`HomeGrid.droppingOnTile`), because folders draw their members from the app list, and its drag bar and TalkBack actions offer no App info or Uninstall. Home draws and opens it through `LocalHomeShortcuts`, from the shortcuts pinned to NLauncher (`FLAG_MATCH_PINNED`).
- Pin requests are confirmed inside `LauncherActivity`, because the widget host belongs to it. The sheet offers Add to Home and Cancel; leaving it any other way refuses the request. Room is checked before a request is accepted, so an app is never told yes for something that has nowhere to go. A pinned widget binds through `WidgetAdder`'s usual path, then the request is accepted with the bound id; no configure screen opens, since the requesting app configures its own widget.
- The Search tile opens Search with the keyboard up, after unlocking when the phone is locked. On Android 13+ Settings → Search offers a one-tap prompt to add it; older phones are told to drag it in.

### QA queue, round 2 (phone checks on 4dcbec3 and dc8f5bb)

Passed on the phone:
- Home redesign on a dark red wallpaper, with all three clock faces readable and unclipped.
- A shortcut pinned from Chrome: the sheet is opaque and rounded, the tile lands on Home, and Remove works.
- Profiles page: it showed the private space as locked, and no private apps appeared in the app list.
- Currency answer, website card, and a tag found by its chip.

Open:
- Online rows from an older query stay on screen ("clock" still showed the "Currency pair" article). The Search integration worker has this.
- The "Private app" badge hasn't been checked with the private space unlocked; that needs the owner.

### Home QA polish (round 2)

- Edit mode dims the clock to 90%, not 40%, and keeps its date and alarm line on every face. The
  "Editing Home · drag to move" heading moved out of the clock into the margin the 0.88 zoom
  leaves above the card (`HomeEditHeading`), so it shows on every page.
- Home's notices use our own pill, not a system toast: `HomeNotices`, owned by the activity, feeds
  the pill the Undo message uses (`HomeMessagePill`), and Undo wins the slot while it is open. It
  carries the pin results ("Added to Home", "No room on Home", "The app withdrew its request") and
  Home's own failures (app info, uninstall, no room for a widget). Over Search or Settings, where
  Home's pill is out of sight, the same messages stay toasts. Toasts from `SystemActions` and
  `LauncherViewModel` (shade unavailable, app unavailable) are unchanged: both are shared with
  Search.
- The message pill, Undo included, is centred on the page dots in and out of edit mode, so it
  never covers the clock, its date, the editing heading or the dock's search pill. The trade-off,
  over the top placement of 657ac5b: for its few seconds it overlaps about 16 dp of the grid's last
  row and of the dock's top edge.
- The pin sheet sat at the activity root with no backdrop, so it drew only the glass scrim, which
  left the white clock a half-dimmed grey. The activity now wraps Home, Search and Settings in one
  `V2BackdropLayer`, so the sheet blurs and dims what it opens over like any sheet over Search
  (about 70% dark in the dark theme). Its question is a small mono label and the item name leads
  in `titleStrong`.
- The Dot face's date line already used the secondary ink (`ink2`); its thin 11 sp mono strokes
  read grey. It is medium weight now, and the bell beside it has a halo.
- Mixed wallpapers: Home still picks one ink from `WallpaperColors`. Per-region colours
  (`addOnColorsChangedListener` with regions, `getWallpaperColors` for a rect) are hidden API, not
  in the public `android.jar` (checked against 37.1), so a third-party launcher cannot use them;
  the wallpaper bitmap needs storage permission. Instead `HomeInk.halo` (it replaced `shadow`) is a
  tight glow of the opposite tone, 2 dp, 60% black or 65% white, under every loose text, each lit
  clock dot (a radial disc 0.24 pitch past the dot) and the bell. It is invisible on the tone the
  ink was picked for and outlines the ink on the other. Screenshot fixtures have two mixed
  wallpapers (`MixedWallpaper`) and a 3x clock sheet (`HomeClockScreenshotTest`).
- The "Private app" badge hasn't been checked with the private space unlocked; that needs the owner.
### Weather (Batch 6)

- The source is MET Norway's Locationforecast 2.0 `compact`, which needs no key. Requests go through
  the shared client's new `getConditional`, which skips both caches and returns a 304 as an answer.
  Only MET and Nominatim requests add the project's address to the User-Agent
  (`NLauncher/<version> (+https://github.com/Vijayabaskar56/nlauncher)`), as their terms ask; every
  other request still sends the bare `NLauncher/<version>`.
- Coordinates are rounded to two decimals (a cell about 1 km across, `WeatherCell`) before they reach
  an address, the disk or the state. The cell is the forecast's key, so moving inside it sends nothing.
- Refresh timing: the next request waits for `Expires` minus the server's `Date`, so a wrong phone
  clock does no harm. The wait is held between 30 minutes and 6 hours, and is 30 minutes when the
  headers are missing. After the wait the request is conditional (`If-Modified-Since`), and a 304
  keeps the stored body. After a failure the widget waits 5 minutes before trying again by itself;
  Try again goes at once.
- The last forecast is one file, `noBackupFilesDir/weather/forecast.json`. It holds the body as MET
  sent it, parsed again on read. It never goes to the cloud backup, and cache trimming cannot take
  it. Offline it is shown with its age ("3 h ago") once a refresh has failed and it is 30 minutes
  old, or once it is 3 hours old. "Now" is the forecast step under way, so an old copy still reads
  from the right hour. A copy for another place is never shown.
- Days are the user's local days after today. Each gets its high and low from the steps' temperatures,
  because `compact` carries no 6-hour minimum or maximum, and the 6-hour outlook nearest midday. A
  day with fewer than 2 steps (the forecast's ragged end) is dropped. Today's high and low cover the
  rest of today.
- Symbols map by rule, tested against MET's published list of 41 codes and their variants: thunder,
  then sleet or snow, then rain, then fog, clear, fair and partly cloudy by day or night. An unknown
  code reads as cloud. Sleet uses the snow glyph. Polar twilight counts as day.
- Location: `ACCESS_COARSE_LOCATION` through the platform `LocationManager`, with no Play Services.
  The widget takes the newest last-known fix across enabled providers. When that fix is over 2 hours
  old, it asks for one fresh fix (`getCurrentLocation`, or `requestSingleUpdate` below Android 11) at
  most every 30 minutes, with a 15 s timeout. The device's location is never stored.
- Manual place: a city found through OpenStreetMap Nominatim (`featureType=settlement`, up to 5
  matches, one request per tap on Search, never per keystroke). Typed coordinates
  (`48.86, 2.35`, `geo:` too) are used as they are and send nothing. Nominatim needs online results;
  coordinates do not. The chosen place is a setting, rounded to two decimals and named
  "Town, Country". Like every setting, it goes to the cloud backup and into exported backups.
- Gate: `HomeSettings.weather.enabled` (on by default, like each online source's own switch) and
  `onlineResults`. While either is off, nothing is fetched and the widget shows its off state, not
  stored data. The rows live in Settings → Home screen → Weather (switch, location, city, units) and
  dim while online results are off. Weather is not a `SearchProviderId`, because it searches nothing.
- Units: Auto follows the locale's own `mu` choice (Android 14 regional preferences), else CLDR's
  weather regions for °F (BS, BZ, KY, PR, PW, US). °C and °F override it. Whole degrees, halves away
  from zero, with a true minus sign.
- The widget draws its own plate in the app theme (`colors.tile`, ink `colors.text`), with no red.
  Up to 2 cells wide it is the round blob: glyph, temperature in dot digits at the glyph's own dot
  pitch, and the condition word (dropped below a 120 dp circle). One row high and 3 or more wide, it
  is a strip. At 2 rows it adds today's high and low and the next 4 to 6 hours (about one per column).
  At 3 or more rows, or at 2 rows when a tall cell leaves room (a 4-row grid), it adds 3 days.
  Sizes come from the plate (`weatherFullSizes`): the hour glyphs grow with the height, and the
  header glyph takes the height left, capped by the width the temperature and condition need. The 9 dot glyphs (sun, moon, part sun, part moon, cloud, rain,
  snow, storm, fog) are this launcher's own, on a 15 × 11 grid.
- Credits, as the data licences ask: Settings → Home screen → Weather ends with "Forecasts from MET
  Norway (CC BY 4.0). Town search © OpenStreetMap contributors.", and the city dialog credits OSM
  under its results.
- A fresh install shows "Weather is off" until online results are turned on in Settings → Search.
- `weather/` is excluded from HotSwan like `online/`, so the forecast parse is not interpreted.
- A tap opens an app that declares `android.intent.category.APP_WEATHER`. Without one, it opens MET's
  own page for the cell on yr.no (`https://www.yr.no/en/forecast/daily-table/<lat>,<lon>`). No
  `<queries>` entry is needed.
### Search merge: lazy lists and stale online rows

- The typed and browse lists are keyed `LazyColumn`s built from `typedEntries` and `browseEntries`
  (`ui/SearchListRules.kt`). Every row kind goes through them: the tag chips and a chosen tag's
  items lead the browse list; the access row sits under a gap, not a section label; quick actions
  stay pills above the field and never become rows. The sliding highlight plate is gone: a result
  row paints its own top-hit plate, and article and website rows get one from `ProductionResultRow`.
- Overrides the Batch 1 note that an answer stays until replaced. An online answer (articles,
  websites) shows only while the query extends the one it was fetched for (`extendsQuery`: the
  same text typed further, ignoring case and surrounding spaces). Cut back, changed or cleared, it
  goes at once. The phone showed a "Currency pair" article above the matches for "clock".
- The runner reports the query each answer was found for (`ProviderAnswers.answeredFor`), and
  `providerSections` decides against the query the list was built for, so the list and the
  providers can never disagree for a frame. A local ranked answer (contacts, events, files) to an
  earlier query still shows until its provider answers, a few milliseconds; candidates are
  re-matched, so they always fit.
- A section holding a ranked answer to an earlier query (`ResultSection.heldOver`) is never the
  Enter target or the top hit; Enter passes to the next section, such as the web search.
- A typed address takes Enter as "open the link". A Wikipedia article or a website card never wins Enter
  over a link the query names, so "http/3" or "github.com" opens the site, not an article about it
  (orchestrator call; done in Batch 8, see below).

### Built-in widgets (Batch 6)

- A built-in kind declares its minimum, default and largest span in `homegrid/BuiltinWidgetSpecs.kt`
  (plain Kotlin, JVM tests). Every minimum fits the smallest page: 3 columns, and page 0 of a 4-row
  grid below the clock and media rows. Music 2×1 / 4×2 / 6×3, Calendar 2×2 / 4×2 / 6×5,
  Favourites 2×1 / 4×1 / 6×4, Weather 2×1 / 2×2 / 6×4 (its widget lays itself out from a blob to a strip with days). Notes is stored but not offered; a placed
  Notes widget, or a kind from a newer build, draws "Needs a newer NLauncher" and can be moved,
  resized within the grid and removed.
- Built-ins go through the same grid rules and gestures as app widgets. `HomeGrid.addingBuiltin`
  takes the default span where it fits, shrinks toward the minimum on each page before trying the
  next, and opens a new page at the default when none has room. `resizingWidget` clamps a built-in
  to its kind's spans. A built-in's id means nothing outside the launcher, so Undo brings one back
  under a new id when another built-in took its id meanwhile (`restoringWidget`).
- `WidgetHost` ignores negative ids at every entry point, so a built-in never reaches
  `AppWidgetHost` or `AppWidgetManager`. The drag, menu and removal code is unchanged apart from a
  label lookup and the lifted copy's bitmap, which a built-in records itself when a long press arms it.
- Each widget picks its layout from its measured size, never its span count, so it reads on the 3-
  and the 6-column grid alike. Under 140 dp tall it is one row; under 150 dp wide it keeps only the
  words, or only an icon-and-Allow button. Nothing inside a widget scrolls, so no swipe meant for
  Home or the pager is taken.
- The page-0 media card stays. The Music widget is a placeable, resizable alternative. Superseding
  the card would change `headerRows` and re-lay page 0 under every user's items; anyone who prefers
  the widget turns the card off in Settings → Home screen.
- Music without notification access opens the system's access page: that access is a special
  setting, not a runtime permission, so `rememberAccessRequester` cannot ask for it. Calendar
  without access uses the same Allow flow as Search. The progress line is worked out from the
  session's last position and speed (`notifications/MediaProgress.kt`) and moves once a second only
  while a track plays.
- The calendar widget lists the next 7 days, read again every 5 minutes and when Home resumes.
  Event colours are not drawn: monochrome, and no red outside errors.
- The Favourites widget shows any kind of result in the tag manager's order, hidden ones left out,
  as many as fit at a readable size. The marked items are looked up only while a Favourites
  widget is composed.
- Backup: a built-in stores only its kind and cells in `PlacedWidget`, inside the DataStore document
  under `files/datastore/`. That is no personal data, so it stays in the cloud backup and the backup
  rules are unchanged; a restore never counts a built-in as lost.
- Picker redesign (owner: the add flow "feels weird"): one opaque sheet that closes with a pull
  down. Page chips under the title replace the page dialog; the page Home showed is chosen, page 1
  from Settings. Built-in widgets come first as cards with a live preview, a line on what each shows,
  its size and a plus; one tap adds it. App widgets follow, folded under each app (one open at a
  time) so the list stays short, each as the same card with the provider's preview. A preview draws
  but never takes a touch: the card is one button. Music and Calendar previews show invented
  content; Favourites shows the user's own; Weather draws its own widget.
- Built-in widget and picker strings live in `res/values/strings_builtin_widgets.xml`, not the
  shared `strings.xml`.

### Gestures (Batch 7)

- Slots: `EdgeSwipeLeft` and `EdgeSwipeRight` stay the swipes on the last and first page, as Batch 1 named them.
  Swipes that start at a screen edge are new slots, `SwipeFromLeftEdge` and `SwipeFromRightEdge`, beside
  `TwoFingerSwipeUp`, `TwoFingerSwipeDown` and `PinchIn`. New actions: `OpenSearchKeyboardHidden`, `TagManager`
  and `WidgetPicker`. `WidgetPanel` stays stored and hidden until the widget panel exists.
- One plain-Kotlin `HomeGestureRecognizer` in `ui/home/HomeGestureRules.kt` reads every Home touch from raw
  samples. Every slop, lean, distance and velocity is in `HomeGestureTuning`. `HomeGestures.kt` only feeds it
  pointer events and consumes once it owns a touch. Until then it consumes nothing, so tiles, widgets and the
  pager keep their touches.
- A sideways swipe is taken only where the pager has no page that way and a page-end slot is set. Otherwise
  it is left to the pager. A swipe from an edge (within 32 dp, inward, under 40° from horizontal) beats the
  pager while that slot is set.
- Under gesture navigation the side edges belong to Back. While an edge slot is set, Home excludes a band
  32 dp wide and at most 200 dp tall (Android's per-edge limit), centred on the page. Outside that band the
  system's Back still wins, so the row's hint says "mid-height". The bands are dropped while anything covers
  Home (Search, Settings, a folder, a menu, a sheet), so Back works at the edges there. Swipes from an edge
  are not taken on the dock.
- A second finger landing on a tile still reaches a pinch or two-finger swipe: only a consumed move, not a
  consumed down, hands the touch to a child. `HomeGesturesPagerTest` checks this and the pager arbitration
  in a real three-page pager.
- Two fingers: the second finger down takes over any undecided or unfired swipe. A swipe-up already following
  Search ends as a cancel. The spread closing to 70% fires a pinch. The midpoint moving 56 dp, with the spread
  within 30%, fires a two-finger swipe.
- Decision (Home button): the Home button opens Search by default, as some launchers do, so a second press
  always does something. It fires only for a `CATEGORY_HOME` intent, with Home already in front and no Search,
  Settings, folder, widget picker, pin sheet or action panel over it. Home must also rest on page 0, with no
  menu, edit mode, resize frame or drag. A press that only brings Home back, resets the page or closes
  something never fires it.
- Reliability (owner reports A and E): direction used to be decided at the first sample past slop with a
  strict 45°, so a thumb's slanted start went to the pager and was lost. A vertical swipe may now lean 50°
  while something wants the touch sideways, and 68° when nothing does, such as on the only page. Swipes fire
  at 56 dp, down from 72. A short flick of 24 dp or more at 400 dp/s fires on release. The swipe-up follow
  commits at 15% of the height (a third before) or 500 dp/s (900 before). Swipes that start on the dock count
  too. Tests in `HomeGestureRecognizerTest` replay slow, slanted, curved, wobbly, short and stop-before-lift
  paths.
- Recents and the power menu run through the existing accessibility service (`GLOBAL_ACTION_RECENTS`,
  `GLOBAL_ACTION_POWER_DIALOG`). Neither needs a capability flag, so the service config is unchanged: no
  events, no window content. It is now labelled "NLauncher gesture actions", and its description names all
  three. Without access, each of the three opens Settings → Gestures, whose access row says how to turn it on.
- The picker greys out what the phone cannot run, with the reason. Today that is only Lock the screen below
  Android 9. Actions that need the service stay selectable and say so.
- "Open an app or shortcut" offers the apps Search shows and their shortcuts. The pick is stored in
  `gestureTargets` by `ResultKey`. Choosing another action drops it. A target since uninstalled shows a toast
  when the gesture runs.
- "Open search, keyboard hidden" holds the field's focus request until the next ordinary open. The field
  still takes focus on a tap.
- Settings → Gestures groups the slots as Swipes, Taps and buttons, and Two fingers. Each row reads
  "action · where to make it". That is the cheap "Try it" hint; there is no practice pad. The picker and the
  app chooser are `V2BottomSheet`s in their own dialog window, so they cover the page and close with a pull
  down.


### Search typing performance (phone, 120 Hz)

- Typing on a fresh install, after the per-keystroke fixes: 41–47% janky frames, p90 32–46 ms (was 44–48%, p90 44–65 ms).
  Compiled with `speed-profile`: 18–32% janky, p50 10–12 ms. At 120 Hz the frame deadline is about 8 ms.
- What is left is the results frame: composing 4–5 new rows and about 13 text measures. Next lever: lighter result rows.
- Lighter rows (later round): a result row is one layer and one pointer handler (was four layers and two
  handlers), keeps its result when only the highlights change so it skips recomposing, and lays out in one
  node (`SearchResultRowBody`). Rows and the A–Z rail share one cached `TextMeasurer`
  (`LocalV2TextLayouts`), so repeated kinds, the separator, rail letters and titles seen a keystroke ago
  cost a lookup. Each text keeps its own semantics node for TalkBack and UI tests. Roborazzi shots are
  pixel-identical. Text-node measures fell from 172–193 per typing run to 47–58 per open, type and clear
  run (the cache's own misses are not traced).
- Measuring on the phone: `cmd package compile` does not stop a running app, so force-stop it before
  measuring a compiled build, or the old process keeps running JIT code.
- The hand-written baseline profile had class rules only, which compile no method. It now marks the Search
  and Home packages' methods hot. In the profile-only state (install, one launch, compile) that showed no
  clear change in typing.
- Still over budget: the first-letter frame (browse list swapped for matches) and the clear frame (browse
  list composed again, 25–38 ms), plus results frames of 7–13 ms.
- ContentCapture (Compose semantics sync) costs about 2 ms per frame. It stays on, because opting out hides launcher
  content from system features. Decided 2026-12-22: the owner turned it off (see the status section).
### Filters and search layout (Batch 8)

- `search/Filters.kt` (plain Kotlin) holds ten kinds (`ResultFilter`): apps, shortcuts, contacts, events,
  files, settings, Wikipedia, websites, places and actions (answers, quick actions, web search and link
  rows). The default filters are stored as the kinds turned off (`searchFiltersOff`), so a kind added later
  shows for everyone who never changed them. Defaults that leave nothing on show everything.
- A session (`SearchFilters`) starts at the defaults and returns to them each time Search opens or closes.
  From the defaults, a kind's chip shows that kind alone ("Apps only"). After that each tap adds or removes
  its kind, and removing the last one returns to the defaults. A chip reads as chosen only once the session
  is narrowed, so at the defaults no chip is filled. The Online chip does the same for every online kind
  the defaults show.
- Filters only narrow. The Online chip shows only while online results are on and cannot turn them on, so
  the privacy gate stays in Settings.
- Rows are filtered one by one, not by section: the matches mix apps, settings and tagged contacts, and
  favourites hold any kind. Filtering happens inside the view model's `sections` flow, so Enter and the top
  hit never pick a row the filters hide. A provider whose kind is filtered out is never asked, so "Apps
  only" sends nothing to the web, and the access row reads it as off.
- "Hidden items" in the filter sheet shows hidden apps and results until Search closes: a Hidden section leads the browse view, and
  typed matches include them. It has its own candidate flow, so the tag picker never sees hidden items, and
  a locked private space's apps are never among them.
- Layout: the pill keeps its place above the keyboard. While nothing is typed it carries the filter
  button and ⋯, and a dot marks the filter while kinds are off or hidden items show. While typing, the
  pill has room only for the query and Enter, so one 48 dp line stands between the list and the pill
  (`SearchFieldLine`): the query's quick actions, with a funnel at the end that swaps them for the filter
  chips until the next keystroke, or the chips alone, with the funnel opening the sheet. The filter sheet is the
  shared opaque `V2BottomSheet` and closes with a pull down, Back or a tap outside. The keyboard comes back
  after it only if it was up before.
- Enter: an online card (article or website preview) never takes Enter while the list holds a web row.
  "http/3" names no host (`linkIn` returns null), so the rule is wider than links: Enter goes to the link
  when the query is one, otherwise to the web search. Apps, matches and answers still come first; with only
  online kinds shown, the card takes Enter.
- Grid or list is the existing `allAppsLayout`, now shared by Search's browse view and All apps, with a
  ⋯ toggle. `appGridColumns` (4–6, default 5) sets Search's grid; All apps keeps its 4 columns. In the grid, every browse section except Suggested is
  drawn as lines of icon tiles (`BrowseEntry.GridRow`), keyed by section and first item. The A–Z rail jumps
  to the line holding the letter's first app.
- Profile tabs show over the app list, in place of its label, when Search lists more than one kind of
  profile. `profileTabs` mirrors the Profiles page: no tab for a kind left out of Search, or for a private
  space that hides itself while locked. A locked private space or paused work profile shows a note with
  Unlock or Resume, which calls `setProfileLocked`; Android may ask for the screen lock.
- Default filters are a card of chips on Settings → Search, not a page of their own. The last kind still on
  cannot be turned off there.
- Accepted (orchestrator): Wikipedia and website cards never take Enter while a link or web-search row is listed. "github.com"
  opens the site through its link row. "http/3" names no host, so it runs a web search. Online cards take Enter only when
  filters hide the web rows.

### Test policy (owner, overnight)

- After each merge: run the gate, then the smoke files (`smoke`, `home`), then only the one to three e2e files for the flow that merge changed.
  Merge several small branches before one such run. The whole suite runs once, at the end, before the final report.
- e2e checks flows and data safety (launch, search, tags, hide, backup, widget persistence, settings). It doesn't judge
  gestures, motion or feel: injected input is too clean. Gesture e2e is a single smoke check (swipe up opens Search).
  Feel is judged on the owner's phone with gfxinfo, recordings and screenshots. Rules are covered by JVM tests.
- The currency test depends on the live ECB feed, so a failure there means "network", not a regression.
- Owner: skip Batch 10's remaining widget work, the Notes widget and widgets on the Search page (Kvaesitso frame 16).
  On 2026-12-22 the owner dropped it altogether.
### Places (Batch 11)

- Source: the public Overpass API (`overpass-api.de`), not Nominatim. Nominatim's usage policy forbids
  auto-complete search outright ("you must not implement such a service on the client side"), and Search
  asks on a typing pause. Its 1 request a second is also a cap for the whole app, across every user.
  Overpass's policy asks for under 10,000 requests and 1 GB a day per user, and answers a 429 when busy.
  Its fair-use page also names "an app for more than just OSM mappers relying on the public instances" as
  a problem. If the user base grows, move to a hosted instance; the address is one constant
  (`OVERPASS_INTERPRETER_URL`).
- Policy compliance in `online/places/PlacesSource.kt`: the project address in the User-Agent (as MET and
  Nominatim get it), one request at a time and at most one a second (`RequestSpacing`), the same search in
  the same cell answered from memory for 30 minutes (`PlacesCache`, 32 entries), a server `[timeout:5]`,
  a 256 KB cap, and a 500 ms typing pause (other online sources wait 300 ms). Queries under 3 letters send
  nothing. Nothing goes to disk, so a typed name stays off it.
- What leaves the phone: the typed name and the user's cell, rounded to two decimals (about 1 km) before
  it reaches an address (`PlaceOrigin.rounded`). The query looks for elements whose `name` holds the
  text, ignoring case, in two rings: 1 km and 5 km around the cell, each capped at 25 nodes and 25 areas.
  Overpass cuts an answer at a count before any order by distance, so one 5 km ask in a city could miss
  the nearest place. Nodes are printed with `out body` (`out tags` drops their coordinates), and ways and
  relations with `out tags center`. Roads, routes and boundaries are left out, but bus stops stay.
  Any character but a letter, a digit or a space becomes `.` in the pattern, so a quote or bracket can
  never reach the query.
- An answer with a `remark` (a server timeout or memory limit) is a failure and is not cached, since it
  may be partial. A place mapped twice (a shop and its building, under 50 m apart) shows once.
- Rows: at most 3, nearest first. Each shows the name (in the user's language when mapped), the kind
  from its main OSM tag (English OSM words, such as "Cafe" or "Station"), and a distance. Distances are
  measured from the cell's centre, so they read as approximate ("~300 m", "~1.4 km"). Metres come in
  hundreds. Miles are used in the US, UK, Liberia and Myanmar.
- Location: coarse only, through the existing access row and `DeviceLocator`. A search waits at most
  1.5 s for a fix, and a slower fix serves the next search. A cell is reused for 5 minutes, in memory.
- A place's key is `osm:<type>/<id>@<lat>,<lon>`, the place's own position, so a starred or tagged place
  is rebuilt from its key and name (`rowFromKey`) without asking Overpass again.
- Not yet run against the live server: on 20 Dec `overpass-api.de` answered 502 "at capacity" or timed
  out on every try for several minutes, and a second public instance answered a server error. The query
  shape follows the Overpass QL reference. Check a real search on a device before relying on it, and
  expect the public server to fail at busy times; a failure shows no Places section.
- Tap shows the place in the maps app (`geo:`). Long press adds Directions and Share. Directions sends
  `google.navigation:q=`, which Google Maps and several other apps read; with none installed it shows the
  point instead. Share sends the name and an openstreetmap.org link.
- A place never takes Enter while a web row is listed, like articles and website cards: it arrives after
  a network round trip, so Enter must not jump to it (`OnlineCardKinds` in `ui/SearchListRules.kt`).
- No map tiles or map preview: they would add a tile source with its own usage policy, and weight to
  every row. The maps app shows the map.
- Credit: the Places switch says "© OpenStreetMap contributors". The online results switch now also says
  it sends the search and the user's area to OpenStreetMap.
- `online.places` is excluded from HotSwan like the rest of `online/`.

### Icon and appearance polish (Batch 12)

- Themed icons for every app (`forceThemedIcons`), under Monochrome icons, works only while that switch is
  on, and its row dims until then. An app with no monochrome layer gets a glyph made from its own icon
  (`icons/GlyphExtraction.kt`, plain Kotlin with JVM tests). Ink is what stands out from what lies behind
  it: each foreground pixel against the background layer under it, then against the drawing's own edge
  colour (a foreground or legacy icon that paints its own plate), then the silhouette (a bare logo). The
  first that covers between 1.2% and 50% of the icon wins. The mark is found at the icon's own size (144
  to 288 px), so it is never scaled up and soft on a phone's Home. Pixels under 30% alpha (shadows, glows) are
  never ink, the mask is sharpened so it reads as one tone, and where two clearly different colours meet
  inside the mark a thin seam keeps them apart, so a multicolour logo does not merge into a blob. The
  glyph is drawn at 54% of the icon (44% for a solid shape) on our plate, in the theme's themed-icon
  colours. An icon with no findable mark gets the app's initial. Icon packs that are not themed packs get
  the same treatment for their drawables.
- Live icons (`liveIcons`, on by default): the clock app shows the time (dot ticks, two hands) and the
  calendar app shows the weekday over the day in the dot font. The clock and calendar apps are the stock
  Google, AOSP and Samsung ones plus the system's default handler for showing alarms and for the
  calendar category. The user's chosen icon and an icon pack's entry win over a live icon. Live icons
  use the themed colours with monochrome icons on, else a white face with black ink.
- A live icon is never written to the disk cache. Each bitmap carries its expiry (the next minute, or
  the next local midnight; `LiveIconExpiry`), and `AsyncIcon` asks for a new one then, only while it is
  composed and the launcher is resumed. Pack calendar icons now refresh at midnight the same way.
  Nothing else ticks, and no reload key changes.
- Legacy (non-adaptive) icons: an app's own legacy icon sits on a white plate for every shape, System
  included (the device mask, fitted as for a circle), with "Icon padding" from 0 to 30% in steps of 5.
  The default 0 keeps today's look for non-System shapes. Icon pack drawables and pack treatments are
  drawn as before.
- Suspended apps (paused by Digital Wellbeing or an admin) are drawn greyed at 60% with a pause badge at
  the bottom-start corner, the profile badge's family at the other corner. The app list re-reads on
  `onPackagesSuspended` and `onPackagesUnsuspended`. Disabled apps are not badged: `LauncherApps` does not
  list them at all, so there is nothing to draw.
- The icon disk key now holds `forceThemedIcons`, `liveIcons`, `legacyIconInset` and the suspended state,
  and `RENDER_VERSION` is 3, so no old file shows after an update.
- Keyboard opens with Search (`searchOpensKeyboard`, on by default) is a switch on Settings → Search.
  Off, every way into Search (Home, gestures, the Search tile) opens with the field unfocused, and the
  keyboard is not brought back after the filter sheet.
- Skipped: Hide status bar on Home. It changes Home's insets (the clock and page 0's top rows move up),
  which needs a device to check, and this batch had none. It stays P2 in the table.

## Status for the owner's review (paused)

Paused at the owner's request after the last four workers finished. The parity work is merged into `main`
(as of 2026-12-22).

- Done: Phase 2 bug fixes; Batches 1–9 and 12 (Batch 11, Places, was built and later removed); theme retune; Home redesign and two polish rounds; Search lazy lists,
  ranking, blur and two performance rounds.
- Last checks: the gate passes. In the final smoke run, 4 Home tests failed on e2e engine errors ("Invalid daemon response",
  "helper could not launch"); the app itself launched and drew Home correctly on the same emulator. The full suite has
  not run yet.
- Open:
  - Typing is still over budget at 120 Hz. Round of 2026-12-22 (Nothing Phone 3, speed-profile, main-thread time of
    each keystroke's heaviest frame, `framestats` SyncQueued − HandleInputStart; scripts were in `/tmp/nlperf-ae05`):
    - Clear frame: the browse list stays composed while a query lists matches, hidden and out of touch and
      semantics (`keptHidden`). Median 17.9 → 12.4 ms.
    - First-letter frame: the filter chip line stays composed while nothing is typed, hidden with no height.
      Median 13.6 → 11.5 ms.
    - Results frames while typing: p50 about 6 ms, p90 12–14 ms.
    - The GPU idles at 264 MHz about 200 ms after the last frame, so the first frame after a pause takes
      12–14 ms on the GPU even with under 1 ms of main-thread work; a blinking cursor alone gives 50–70% janky
      frames. Typing-suite janky % has that floor (28–50% between rounds of one build), so judge typing by
      main-thread time per keystroke instead.
    - Content capture off: no measurable change in janky %.
    - Next round, if wanted: keep the matches list composed so the first letter reuses its rows, give the A–Z
      rail its own layer, and drop `BoxWithConstraints` around the lazy list in `SearchSurfaceV2`.
- Done 2026-12-22, the gaps that fell through the batches:
  - Search inside an app: Settings → Quick actions → Search in apps lists installed apps with a default-category,
    exported `ACTION_SEARCH` activity (personal profile; `apps/SearchActivities.kt`). Each added app adds a
    "Search in <App>" pill that sends `ACTION_SEARCH` + `SearchManager.QUERY` to that package. None by default;
    they never take Enter. Apps whose search needs a data type (Contacts) or lacks the default category (Chrome)
    are not offered. The slim emulator has YouTube disabled: `pm enable` it to test, `pm disable-user` after.
  - Custom intent actions: Settings → Quick actions → Custom actions takes a label, an intent action (VIEW by
    default), a data address with `{query}` (URL-encoded, `%20` for spaces) and an optional package
    (`commands/CustomIntentAction.kt`). Validated on save; any scheme but `file:`. Only templates are stored,
    bad entries are skipped on read, and backups carry them. Pills never take Enter.
  - Assist intent: long-press Home opens Search with the keyboard up once NLauncher is picked under Default apps →
    Digital assistant app; it is routed like the Search tile (`system/LaunchIntents.kt`).
  - Transliteration, automatic: app and shortcut labels in other scripts get Latin spellings through ICU
    (`Russian-Latin/BGN; Greek-Latin/UNGEGN; Any-Latin; Latin-ASCII`), worked out once per label off the candidate
    path (`apps/LabelTransliterator.kt`, `search/LatinSpelling.kt`), Android 10 and later. No locale chain: kanji
    read as pinyin, Hebrew and Arabic as consonants. Contacts and settings pages are not transliterated. A query
    typed in the first moment after a cold start may miss, before the spellings arrive.
  - Wallpaper dim: Appearance → Panel → Dim wallpaper, 0–80%, a black layer under Home and Search
    (`ui/home/WallpaperDim.kt`). Home's ink turns light once the dim makes a light wallpaper read dark
    (`wallpaperToneFor` with the dim, sRGB blending as Compose draws it).
  - A late answer or card (currency rates, a Wikipedia article, a site's card) re-anchors the typed list to the
    field, so it shows whole above the search bar, but only while the list still rests there; a list the user
    scrolled is left where it is (`TypedQueryList`).
- Fixed 2026-12-22: Search crashed on any query that listed a contact with no number or email (such as "gp"):
  the row passed a trailing slot that drew nothing, and the one-node row layout read a child that did not exist.
  Came in with 2847c18; `ContactRowLayoutTest` covers it.
- Done 2026-12-22: Search follows the app theme. `NLauncherSearchTheme` keeps the Launcher surface (glass rows over
  the blurred wallpaper) in light or dark. In light mode a near-opaque light veil (`v2-search-veil`) sits over the
  wallpaper so section titles read on any wallpaper; dark mode is unchanged. Themed icons warm up in the matching mode.
- Checked: the "Private app" badge, by the owner on a phone with the private space unlocked (2026-12-22).
- Dropped by the owner (2026-12-22): Batch 10's remaining widget work (Notes widget, widgets on the Search page).
  It is not planned.
- Future: Batch 13 (cloud files, plugin SDK, Smartspacer and the rest) waits for the ecosystem SDK and plugin
  work in [ECOSYSTEM.md](ECOSYSTEM.md); it is not part of parity.
- ContentCapture is off since 2026-12-22, by the owner's choice (`LauncherApplication`), to win back about 2 ms per frame.
- Places search (Batch 11) was removed on 2026-12-22, because the public Overpass server discourages app
  use. Saved place favourites and tags survive as unreadable keys. To bring it back, start from the commit
  that removed it and swap in a server that allows app traffic.
