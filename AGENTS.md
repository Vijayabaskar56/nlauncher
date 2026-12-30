# NLauncher

A search-first Android launcher: a full Home-screen replacement where typing is the main way to
reach anything. Kotlin and Jetpack Compose. The launcher is the `app` module; `sdk` is the shared
library every app in the NLauncher ecosystem builds against.

The launcher is the hub of a planned family of on-device apps for Nothing phones (Notes, Music,
Files, Clock, Dialer, Messages and more), and it will host user-installed JS extensions.
[docs/ECOSYSTEM.md](docs/ECOSYSTEM.md) holds that vision, its principles and the target layout.
Read it before changing `sdk`, adding a sibling app or working on extensions.
[docs/FUTURE.md](docs/FUTURE.md) holds the later roadmap: sibling apps, the plugin SDK and the
extension store.

Use the shared components in `:ui` for anything a screen repeats; add what is missing to the kit
instead of the screen.

## Gate

Agents run the gate, and every other Gradle build, through `scripts/gate.sh` (it takes the same
tasks and flags as `./gradlew`; with no task it runs the three below). Parallel workers each starting
a full Gradle overloaded the machine, so it takes the shared lock `/tmp/nlauncher-gradle.lock`, runs
with `--max-workers=2` and a 2.5 GB heap, and stops the Gradle daemons on exit unless another
Gradle build is still running.

Run before calling a change done:

```sh
scripts/gate.sh   # ./gradlew :sdk:testDebugUnitTest :ui:testDebugUnitTest :notes:testReleaseUnitTest :app:testDebugUnitTest :app:assembleDebug :ui:catalog:assembleDebug, under the lock
```

`:app:testDebugUnitTest` also verifies the Roborazzi screenshot baselines committed under
`app/src/test/screenshots/v2/` and fails on any changed pixel. After an intended UI change,
re-record them with `scripts/gate.sh :app:recordRoborazziDebug` and commit the updated
PNGs with the code.

- Unit tests run compiled code, not HotSwan's interpreter: `app/src/test/AndroidManifest.xml`
  removes HotSwan's startup initializer from the manifest Robolectric loads. Don't add HotSwan
  `exclude(...)` entries to make a test pass.
- `ForbiddenApisTest` fails the gate on `Unsafe`, `allocateInstance` and private-field reflection
  in any source set. A test that needs an Android type builds a real one under Robolectric.

## Running on a device

- Install by serial, on the emulator: `adb -s <emulator serial> install -r app/build/outputs/apk/debug/app-debug.apk`.
  `installDebug` and the `connected*` tasks install on every attached device, including the
  owner's personal phone.
- The debug build's id is `com.vijayabaskar.nlauncher.debug`. It has a launcher icon, so open it
  like any app to check a UI change.
- To check Home-button behaviour, make it the Home app, then hand the role back when done; the
  emulator is shared with other projects:

  ```sh
  adb -s <serial> shell cmd package set-home-activity com.vijayabaskar.nlauncher.debug/com.vijayabaskar.nlauncher.LauncherActivity
  adb -s <serial> shell cmd package set-home-activity com.google.android.apps.nexuslauncher/.NexusLauncherActivity
  ```

### Device lock

- One session drives a device at a time. A project hook (`scripts/guard-device.sh`) takes
  `/tmp/nlauncher-device-<serial>.lock` for your session on `adb -s <serial> install|uninstall`,
  `adb -s <serial> shell input|am|cmd|pm`, an e2e run (it targets `emulator-5554`) and
  `scripts/merge-check.sh <serial>`. It blocks those while another session used the device in the
  last 20 minutes. Reads (screencap, dumpsys, logcat, getprop) are never blocked, and a changing
  `adb` call with no `-s` is refused.
- `scripts/device.sh status` shows who holds what; `release <serial>` frees a device when you are
  done; `steal <serial>` takes one from a session that is gone or finished.
- The hook does not see T3 `device_open` sessions or agent-device calls. Never `device_open` the e2e
  emulator while an e2e run or another worker is using it: the run fails with "owned by session".
- `emulator-5554` names an emulator on more than one machine. Local `adb` only ever reaches the
  Mac's emulators; a brief for another host's emulator means running there, not local `adb -s`.

## Staging build

`scripts/gate.sh :app:assembleStaging` builds `app/build/outputs/apk/staging/app-staging.apk`:
release R8 minification and resource shrinking, not debuggable, no HotSwan interpreter, signed with
the debug key under the debug application id `com.vijayabaskar.nlauncher.debug`, so it installs
over an existing debug build and keeps its data. Use it for daily use and performance/feel checks
on a phone; install by serial with
`adb -s <serial> install -r app/build/outputs/apk/staging/app-staging.apk` (never `installStaging`
or `installDebug` on a machine with the owner's phone attached).

Never measure jank or frame times on the emulator: it renders on a software GPU and drops most
frames whatever the code does. Measure the staging build on a phone.

## Release build

`scripts/release.sh` builds the signed release APK on the owner's Mac. [docs/RELEASE.md](docs/RELEASE.md)
says where the key lives and how to release. Never commit the key or its password: the repo is public.

## Merge check

An orchestrator runs `scripts/merge-check.sh <emulator serial>` after every merge into an
integration branch, before any worker branches from that head. It runs the gate, installs the debug
APK by serial, starts the launcher, fails if the crash buffer names our package or the activity is
not resumed, and prints the path of a Home screenshot; look at it. Merge 552abd9 passed the gate
and still crashed every launch, and workers had to cherry-pick the fix. The script refuses any
serial without an `emulator-` prefix.

## End-to-end tests

`e2e/` holds UI tests written with the `e2e` framework (`@e2e-dev/mobile`, built on
agent-device). They drive the installed debug app on the emulator and need no login or model.

```sh
scripts/gate.sh :app:assembleDebug
adb -s <emulator serial> install -r app/build/outputs/apk/debug/app-debug.apk
cd e2e && npm ci
npx e2e run tests/search.e2e.ts      # one file
E2E_FULL=1 npx e2e run               # the whole suite, once, at the end
```

- The engine installs nothing, so build and install the APK by serial first; a run tests
  whatever build is on the emulator.
- The search and hide tests look for "DotMatrix", a fixture app with no code. Install it once per
  emulator: `e2e/fixtures/install.sh <emulator serial>`.
- The whole suite takes about 30 minutes on the Mac emulator (measured 2026-12-23). While working, run only the file you are changing, or
  one test with `npx e2e run tests/<file> --grep "<test name>"`. Run the whole suite once, when
  the work is otherwise done, to catch what the change broke elsewhere.
- After a whole-suite run with failures, rerun only the files that failed, by name, until each
  one passes. The last report already lists them, so never rerun the whole suite to find out what
  still fails. One exception: when most files failed from one shared cause (a helper, the build,
  the device), fix it, pass one file, then run the whole suite once more. After that run the rule
  above applies again, with no second exception. A failed per-merge or single-file run never
  turns into a whole-suite run; fix it and rerun those same files.
- After each merge into an integration branch: the gate, then `tests/smoke.e2e.ts` and
  `tests/home.e2e.ts`, then at most three files for the flow that merge changed. Merge several
  small branches before one such run. Never the whole suite per merge: "changed" runs grew to 10–12
  of the 19 files, 20–30 minutes each. The whole suite runs once, at the end, before the final report.
- `scripts/guard-e2e-full.sh` enforces this. It judges only segments that start a run (`npx e2e run`,
  `e2e run`, or `npm test` in `e2e/`), and blocks one that names no test file or more than three,
  unless that segment carries `E2E_FULL=1`. Its cases are in `scripts/guard-e2e-full.test.sh`.
- `e2e.config.ts` pins the engine to `emulator-5554`. Without a `device`, it pools every booted
  Android device, including a phone attached over adb. Keep the pin, and check `npx e2e doctor`
  lists only the emulator before a run. Raw `adb` calls in tests go through `emulatorShell()` in
  `tests/helpers.ts`, which carries `-s`.
- The config points agent-device at its own state dir, `~/.agent-device-e2e`. Other tools on the
  machine run an older agent-device in `~/.agent-device`, and a version mismatch makes the client
  try to replace their daemon. Run any `npx agent-device` command in `e2e/` with
  `AGENT_DEVICE_STATE_DIR=~/.agent-device-e2e`.
- Each test starts with `app.clearState()`, which wipes the launcher's favourites, tags, hidden
  apps and usage history on the emulator. The app then opens on Home: `startHome()` in
  `tests/helpers.ts` waits there, and `startFresh()` also taps "Open search".
- The emulator runs agent-device's headless test keyboard, which draws no nodes, so
  `device.isKeyboardShown()` is false even while it is up. Check the keyboard with `imeShown()`,
  which reads `dumpsys input_method`.
- Write locators from the tree in a failing test's `.e2e/results/*/trace.md`. It differs from
  TalkBack's names: a result row is an unnamed button holding two texts, such as `Chrome` and
  `App`, so find rows with `getByText(label)`.
- The shortcuts test takes the Home role and hands it back to the Pixel launcher in `afterEach`.
- A run reuses the agent-device daemon under `~/.agent-device-e2e`, even one started from another
  checkout. If that checkout is gone (a deleted worktree), every test fails with "Android snapshot
  helper is unavailable". Stop the daemon whose command line points at the missing path
  (`ps -axo pid,command | grep agent-device/dist/src/internal/daemon`) and run again.
- The backup tests drive Android's file picker (DocumentsUI), which is another app. Wait for each
  picker screen to settle before tapping; its drawer and list overlap while they move.

## Model tests (tear)

`tear/` plays random actions against the plain-Kotlin rules, compiled straight from `app`'s sources, and
shrinks a failure to its shortest steps with a replay token. `tear/search` types, pastes, deletes
and picks among oddly named apps, contacts, files and events: no keystroke may throw, hang or
highlight outside a name. `tear/home-grid` does the same for Home's grid. Run the matching model
after changing `search/`, `commands/`, `homegrid/` or a `*Rules.kt` it lists in its `build.gradle.kts`:

```sh
export TEAR_HOME=~/work/references/tear                                        # the default misses from a worktree
scripts/gate.sh -p tear/search :installDist -Ptear.android=false               # build under the lock
cd tear && npm ci && npx tear test --host search/build/install/search/bin/search --runs 1000 --max-steps 12
```

It runs on the JVM, whose regular expressions differ from Android's: there `\d` also matches other
scripts' digits. Write `[0-9]`; `ForbiddenApisTest` checks.

## Hot reload

Compose HotSwan pushes a saved edit into the running debug app and keeps its state. Use it as the
loop for UI work; the gate still decides when a change is done.

```sh
hotswan run --device <emulator serial> --module :app      # build, install, launch
hotswan reload --device <emulator serial> --module :app   # after each edit; `hotswan watch` reloads on every save
```

- Pass `--device` and `--module` on every command. `run` installs through `installDebug`, and
  `--device` is what pins it to one serial. There are two app modules (the launcher and the kit's
  catalog), so HotSwan refuses to guess.
- The launcher does not hot-reload the shared kit in `ui/`: it builds against the kit's release
  build (see Code layout). A kit edit reloaded into the launcher still reports `APPLIED` but
  changes nothing on screen; `hotswan run --module :app` picks it up. To work on the kit, run the
  catalog app instead, and an edit to any file under `ui/src/main` reloads there:
  `hotswan run --device <emulator serial> --module :ui:catalog`, then
  `hotswan reload --device <emulator serial> --module :ui:catalog`.
- A reload landed only when it reports `APPLIED` (exit 0). On `RESTART_REQUIRED` (exit 4), run
  `hotswan run` again.
- `search/`, `icons/`, `commands/`, `localsearch/`, `contacts/`, `calendar/`, `files/`, `plugins/` and `weather/` are excluded from HotSwan in `app/build.gradle.kts`, because
  its interpreter made them far too slow. A reload does not pick up an edit there; run
  `hotswan run`.
- Each reload writes before, after and diff screenshots under `.hotswan/runs/`; read `compare.png`
  to see what the edit changed.
- Rendered icons are cached on disk under the app's `cache/icons` and `cache/picker-icons`, keyed
  by the installed APK. A reload that changes how icons are drawn keeps the old files, so clear
  them and restart the app:
  `adb -s <serial> shell run-as com.vijayabaskar.nlauncher.debug rm -r cache/icons cache/picker-icons cache/icon-pickers`.
- `android preview` renders blank under HotSwan. To see a composable without a device, write a
  Roborazzi test (see `BuiltinWidgetScreenshotTest`).
- Animation keeps motion interruptible, reads animated values in the draw phase, and uses springs
  for anything a finger drives.

## Editing and commits

- Edit Kotlin with the Edit tool, not python or sed splices. After any scripted edit, compile
  right away (`scripts/gate.sh :app:compileDebugKotlin`).
- Every commit builds: a worker or a bisect may start from any of them.
- Open pull requests against `dev`, never `main`; `main` is the release branch.

## Code layout

- Source roots are `<module>/src/main/kotlin/com/vijayabaskar/nlauncher/` and
  `<module>/src/test/kotlin/com/vijayabaskar/nlauncher/` for `app`, `sdk` and `ui`. There is no
  `java/` source root. Below, a bare `ui/…` package path (`ui/home/`, `ui/tags/`) means the
  launcher's `com.vijayabaskar.nlauncher.ui` package in `app`; the kit module is written `:ui`.
- `sdk/` (package `com.vijayabaskar.nlauncher.sdk`) is the ecosystem contract: the signature
  permission, the plugin discovery action and the AIDL interfaces under `sdk/src/main/aidl/`.
  Sibling apps install separately and must keep working with an older launcher, so only append
  AIDL methods and raise `Ecosystem.API_VERSION` when the contract changes. Launcher-only code
  stays in `app`.
- `:ui` (the top-level `ui/` folder, R class `com.vijayabaskar.nlauncher.uikit.R`) is the shared Compose kit:
  the `theme` package (tokens, palettes, fonts, motion, `NLauncherTheme`) and
  `ui.components` (the v2 components and their samples). It keeps those package names, so the
  launcher's `ui` package sits beside it. The kit takes a plain `ThemeSpec` and never reads
  settings; the launcher maps its `ThemeSettings` to one in `app/…/theme/LauncherThemeSettings.kt`.
  Its unit tests run in `:ui`; its Roborazzi baselines stay in `app`.
- Every glyph the launcher, Settings and Notes draw comes from `V2Glyphs` in `:ui`: Lucide's icons at one 1.5
  stroke, no fills. Add a missing one there from Lucide, never in a screen; `GlyphSetTest` checks. The
  `*Glyphs.kt` files in `app` and `notes` only say which one stands for what. `glyphs-light.png` and
  `glyphs-dark.png` show the whole set.
- The launcher depends on `:ui`'s release build, pinned by an attribute on the dependency in
  `app/build.gradle.kts`. HotSwan instruments a debug library module from the app, and its
  desktop-JVM interpreter then passes a null receiver into kit methods (`PaletteColors.copy`,
  `V2Glyphs`) and fails launcher unit tests. `ui/catalog` (`:ui:catalog`) is a gallery app on the
  kit's debug build, for hot-reloading kit work: a Live page of working components and a Reference
  page of the sample boards. Add a new component to `LiveSamples.kt`. To judge motion on a phone,
  build `:ui:catalog:assembleStaging` (R8, no HotSwan).
- The ecosystem permission is named per signing key: `sdk`'s build types set the
  `nlEcosystemPermission` placeholder (debug and staging share the debug name), and each app's build
  type picks the `sdk` build type of the same name. Two apps that declare one permission name with
  different keys cannot both install. `EcosystemPermissionTest` checks the debug name.
- `notes/` (the top-level folder, `:notes`) is Notes, a tear-off pad. It is a library inside the
  launcher, not an app of its own (moved in on 2026-12-25): the launcher's Notes widget is the pad
  itself at widget size (`WidgetPad.kt`, hosted by `ui/home/builtin/NotesWidget.kt`), and
  `NotesActivity` is the same pad full screen, in its own task with its own launcher icon. Each has
  a `NotesViewModel` on the one `NoteStore`, and `follow()` keeps them in step. The notes file is in
  `noBackupFilesDir/notes/`, outside cloud backup. Its tests run on its release build
  (`:notes:testReleaseUnitTest`, re-record with `:notes:recordRoborazziRelease`), because HotSwan
  rewrites its debug build from the launcher and the rewritten code fails on a desktop JVM; the
  launcher uses the release build too, so a Notes edit needs `hotswan run`, not a reload. A
  note is one page; its corner or a sideways drag turns it, a pull on the strip tears it off into a pile that
  never expires, and Back shows All notes as a rack of cards. `pad/` holds the folds, thresholds, order and
  stack as plain Kotlin, and `text/` the Markdown document and its edits; change either test-first. `NoteField`
  is the one live editor, and the page under it is a drawn `NotePreview`. `NotesViewModel` hands every edit to
  the field at once, or the next key lands in old text. Notes are Markdown in one JSON file in DataStore.
  Its screenshots, in `notes/src/test/screenshots/`, are named after the states of the board the look was
  picked from. The launcher's
  `plugins/` package finds, binds and searches the sibling apps; a sibling that fails costs only its own
  rows. No sibling app exists now; the launcher's own notes are searched first, straight from the store. Notes are private: never log, store, tag or remember a note's text or title.
- A surface that Back closes follows the swipe through `V2BackCard` in `:ui`: `V2BackCardHandler` takes the
  swipe, `v2BackCard` draws the surface as a card under the finger and `v2BackBeneath` the page behind it,
  dimmed and blurred. The numbers are plain Kotlin in `V2BackRules.kt`; change them test-first. Overlays blur
  what is behind them with `V2BackdropCover`, composed beside the layer that blurs, never inside it; a sheet
  in its own window over Settings gets this from `SettingsSheet`.
- `apps/` reads installed apps and their shortcuts from `LauncherApps`. `search/` ranks results
  and holds the usage history's rules. `usage/` stores that history. `settingsearch/` lists the
  settings pages search can open. `commands/` works out what a query asks for besides a search
  of the phone: a sum, a unit conversion, a web search or a link. `system/` copies an answer and
  opens a link, and opens the notification shade. `ui/` holds the Compose screens and view model.
- The list shows `LauncherResult`s (an app, a shortcut, a setting or a command) in
  `ResultSection`s. The view model turns apps, shortcuts and settings into `SearchCandidate`s and
  `search()` ranks them together. Commands are not searched: `commandsFor()` works them out from
  the query, an answer goes above the matches and web rows below, and they are never remembered
  as picks.
- Every settings row is a `SettingsRow` (or `NavigationRow`, `SwitchRow`, `ChoiceRow`, `SliderRow`) and
  names a `RowAbout`: the sentence or two "What is this?" shows when the row is held. Write it with the
  row, in `strings_setting_about.xml`, saying what changes and where; `RowAboutTest` fails a page that
  draws a bare `V2SettingsRow`. "Copy link" makes `nlauncher://settings/…` links (`SettingsLink`) from
  the catalogue's slugs, so a shipped slug never changes.
- While typing, `typedCards()` in `ui/ResultCardRules.kt` lays the sections out as one card per kind,
  always in `CardKind`'s order from the field upward; `ui/ResultCards.kt` draws them. A row's swipes are
  `rowSwipes()` in `ui/RowSwipeRules.kt`, lit or not, and its hold menu offers the same actions. The lit row has a
  plate and no icon: the field's button alone shows what Enter does. The one line over the
  field is `ui/FieldLineRules.kt`. The letter dial is `V2EdgeDial` in `:ui`. Change a rule test-first.
- `MANAGE_EXTERNAL_STORAGE` finds documents and reads the wallpaper for "Glass widgets". Only a tap asks for it:
  on the row under the Files filter, or on the one under that switch in Settings.
  Google Play restricts it: the manifest entry says what to remove for a Play build.
- `ui/tags/` holds tags, favourites and hiding by result key: `TagRules.kt` (plain Kotlin, JVM tests),
  the snapshots of marked contacts and files (`SavedResults.kt`), and the tag manager screen. Old
  app-keyed fields migrate in `settings/TagMigration.kt`.
- `ui/ResultNames.kt` holds the user's own names for shortcuts, settings pages, contacts and files
  (`resultNames`, by result key). A result keeps its own name and its `customName` apart: draw `title`,
  store `ownTitle`. An app's name, icon and "Shortcuts in Search" switch are its `AppOverride`.
- Nothing catches an exception in the flows that build Search's lists, so each part of a list is built
  inside `SearchParts.run` (`search/SearchParts.kt`): a part that throws loses its own results, and the
  launcher stays open. Debug builds and tests still stop on it. Put new list work inside a part,
  never behind a trailing `Flow.catch`, which ends the flow. It cannot cover drawing: give every
  lazy list unique keys, and every row a layout test for its missing parts.
- `search/` and `commands/` are plain Kotlin with no Android imports, so they run in JVM unit
  tests under `app/src/test`. Write the test first when changing how results rank or what a
  command answers.

### Home screen

- The launcher opens on Home, not Search. `LauncherViewModel` holds which surface shows
  (`Surface.Home` or `Surface.Search`); `LauncherActivity` swaps them, with Settings above either.
  Search opens from Home's "Open search" button or a configured swipe, with the keyboard up, and
  Back or the Home button returns to Home.
- Home is a fixed grid on a `HorizontalPager` (up to 8 pages): app tiles, folders of 1×1 or 2×2
  and widgets with spans, plus a dock, where a folder is always 1×1. `ui/home/` draws it and handles
  drag, edge flips, folders and the resize frame, which widgets and folders share. The page dots show
  only while the pages move and 600 ms after. While the media card is on, page 0 keeps one row for it, `HomeSettings.mediaRow`: row 1 when a
  clock was set up at the top, else row 0. No item takes that row; the card moves only when the widget
  right above it is resized.
- A folder opens out of its tile: `FolderMotion` (`ui/home/FolderMotion.kt`) is one number from 0 (the
  tile) to 1 (the card), and the plate, icons, scrim and blur all read it while drawing. The card is
  laid out at rest from the first frame, so its apps answer a tap at once. A gesture drives it with
  `seek()`: `FolderBackHandler` holds it part of the way to its tile under a Back swipe, not `V2BackCard`.
- A 2×2 folder's tile shows a 3×3 grid: `FolderSlots.kt` (plain Kotlin, JVM tests) says which apps
  show and whether the last slot is the more mark; exactly nine apps fill all nine slots with no
  mark. Each visible icon in a 2×2 tile launches its app directly from its own slot (origin rect and
  accessibility label), while the plate between icons, the more mark and a 1×1 folder's icons open
  the folder. Long press still drags the folder.
- The clock is a built-in widget, drawn straight on the wallpaper with no plate. It was a fixed header
  row: `HomeSettings.normalized()` turns a stored `showClock = true` (also the default, so a new install
  gets one) into a full-width widget at the top of page 0 and stores `showClock = false`, once. Never
  write `showClock = true` again, or a removed clock comes back.
- Home's plates follow the app theme and its loose text follows the wallpaper: `NLauncherHomeTheme`
  provides both, and on-wallpaper ink is `LauncherTheme.homeInk`, never `colors.text`. The clock
  faces live in `ui/home/clock/` and lay out from their measured size;
  their time layout and dot geometry are plain Kotlin with JVM tests.
- The built-in widgets and the media card sit on `WallpaperPlate` (`:ui`): the theme's plate, or frosted glass
  while "Glass widgets" is on and the wallpaper can be read. `ui/home/WallpaperGlassReader.kt` reads it; a live
  wallpaper, the phone's default one or no access keeps the plain plate. Read colours inside the plate.
- Home's status bar can be hidden. Lay out Home, Search and pages that open over Home with
  `restingSystemBars()` (`ui/RestingSystemBars.kt`), never `WindowInsets.systemBars`, or they jump as it
  hides and returns.
- `homegrid/` holds the grid's rules as plain Kotlin with JVM tests: placement, moves, spill to a
  later page, dock seeding from favourites and the migration from the old widget list. Nothing the
  user placed is dropped; an item with no room stays unplaced so the next read retries it. The
  drop and drag rules in `ui/home/*Rules.kt` are plain Kotlin too. Change a rule test-first.
- The live previews on Settings' Home screen and Appearance pages (`ui/settings/LivePreviews.kt`, rules in
  `HomePreviewRules.kt`) draw Home's own parts, `HomeTileFace`, the clock faces and `measureHomeFrame()`, inside the
  kit's `V2HomePreview`. A new setting on either page has to show in its preview; a slider tells it of a drag
  through `SliderRow`'s `onValueChange`. Their shots are `LivePreviewScreenshotTest`.
- `settings/HomeSettings.kt` stores Home: the switches, the grid layout, the tiles, the placed
  widgets (one flat list with page, cell and span) and what each gesture does. `SettingsJson.kt`
  salvages it entry by entry, so one bad tile, widget or gesture does not lose the rest.
- `ui/home/builtin/` draws the built-in widgets (Music, Calendar, Favourites, Notes, and the Clock's and Weather's slots);
  their spans are `homegrid/BuiltinWidgetSpecs.kt`. They are `PlacedWidget`s with negative ids,
  placed and resized by the same grid rules as app widgets, and never reach the widget host. Each
  widget's content composable takes plain state, so `BuiltinWidgetScreenshotTest` renders it.
- `widgets/` hosts third-party app widgets. `WidgetHost` belongs to the activity and keeps one
  view per widget id; nothing outside the activity holds a widget view. At start,
  `WidgetReconciler` frees host ids that are not stored and rebinds or drops stored ids the
  system no longer knows.
- `weather/` holds the weather widget's data as plain Kotlin with JVM tests: MET Norway's forecast,
  symbols, the report, units, refresh timing, the widget's state and the city search. Its Android
  parts are `DeviceLocator` and `ui/home/builtin/WeatherService.kt`. The widget is
  `ui/home/builtin/WeatherWidget.kt`; its Roborazzi sheets are `WeatherWidgetScreenshotTest`.
- `notifications/` holds the listener service behind badges and the media card. It works only
  after the user grants notification access. It keeps the package, the profile and a count:
  never log, store or send a notification's title or text.
- A gesture can lock the screen, show recent apps or open the power menu through
  `system/LockScreenService`, an accessibility service the user turns on. It exists for those global
  actions only: keep it asking for no events and no window content.
- `HomeGestureRecognizer` in `ui/home/HomeGestureRules.kt` decides every Home swipe, two-finger swipe
  and pinch from raw samples; its numbers are in `HomeGestureTuning`. Test a change with recorded-style
  paths in `HomeGestureRecognizerTest` (slow, slanted, short), not only clean injected swipes.
- The rules are plain Kotlin with JVM tests: `WidgetRules`, `WidgetCatalog`, `WidgetReconciler`,
  `BadgeRules`, `MediaRules` and `HomeGestureRules`. Change a rule test-first.
- On the emulator, a test grants what a user would be asked for, and takes it back after:

  ```sh
  adb -s <serial> shell appwidget grantbind --package com.vijayabaskar.nlauncher.debug --user 0
  adb -s <serial> shell cmd notification allow_listener com.vijayabaskar.nlauncher.debug/com.vijayabaskar.nlauncher.notifications.LauncherNotificationListener
  adb -s <serial> shell cmd notification disallow_listener com.vijayabaskar.nlauncher.debug/com.vijayabaskar.nlauncher.notifications.LauncherNotificationListener
  ```

### Backup

- `backup/` saves and restores the settings document as one JSON file through the system file
  picker. `BackupFile` (plain Kotlin, JVM tests) wraps the settings in a marked envelope with a
  format version, and refuses any file without it: the settings reader turns `{}` into defaults,
  so an unmarked file would wipe every setting on import.
- Bump `BACKUP_FORMAT_VERSION` only when the envelope changes. A new settings field needs no bump;
  older builds ignore unknown keys.
- A confirmed restore reconciles the imported widgets against the host before it writes, so
  widgets that can come back show at once and the rest are counted. `BackupController` belongs to
  the activity, like `WidgetAdder`.
- The weather widget keeps its last forecast in `noBackupFilesDir/weather/`, outside the cloud
  backup. A city chosen for it is a setting and is backed up.
- Android's own backup covers `files/datastore/` only (`res/xml/backup_rules.xml` and
  `data_extraction_rules.xml`). Keep any new file outside that folder unless it should go to the
  user's cloud backup.
- Settings go to the cloud backup and into exported backup files, so a stored result (a favourite,
  a tag, a hidden row) holds its key and a display name only: never a phone number, an email
  address or message text. `SavedResultsTest.noNumberAddressOrUriBeyondTheKeyIsEverWritten`
  checks the snapshots; extend it when you store a new kind.

## Versions

- AGP, Kotlin and the Gradle wrapper move together. Check AGP's release notes for the Gradle and
  Kotlin versions it supports before bumping any one of them.
- HotSwan's Gradle plugin (`hotswan` in the version catalog) and the `hotswan` CLI must be the same
  version. To bump, change the catalog and reinstall the CLI:
  `curl -fsSL https://hotswan.dev/install.sh | sh -s -- --version <version>`.
- The Compose BOM sets the minimum `compileSdk` (37.1 today). If a build asks for a platform that
  is missing, install it with `android sdk install platforms/android-<version>`.
