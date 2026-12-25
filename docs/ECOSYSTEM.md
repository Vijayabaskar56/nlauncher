# NLauncher ecosystem

## Vision

Nothing OS has its own launcher look but no core apps of its own. Users fall back to Google's.
NLauncher is meant to fill that gap. It is the hub of a family of apps built in the same design
language, and the apps work together on the phone.

The apps to build, and the Google app each one replaces:

| App | Replaces | Main shared store or role |
|---|---|---|
| Dialer / Phone & Contacts | Google Phone & Contacts | `ContactsContract`, `CallLog`; `ROLE_DIALER` |
| Messages / SMS | Google Messages | `Telephony.Sms` / `Mms`; `ROLE_SMS` |
| File Manager | Files by Google | MediaStore, Storage Access Framework, `MANAGE_EXTERNAL_STORAGE` |
| Clock, Alarms & Timers | Google Clock | `AlarmManager`, `AlarmClock` intents |
| Calculator | Google Calculator | none (the launcher's `commands/` already answers sums) |
| Calendar | Google Calendar | `CalendarContract` |
| Notes | Google Keep | its own ContentProvider |
| Browser & Email | Chrome & Gmail | its own storage |
| App Store, Music, Video players | Play Store, players | MediaStore, `MediaSession`; the extension registry |

Principles that every design decision here follows:

- **On-device only.** There are no accounts, no server and no cloud sync between the apps. They
  share data, features and events directly on the phone.
- **Android only, native hosts.** The launcher and every sibling app are Kotlin and Compose, for
  native speed. React Native and WebViews never run inside the launcher.
- **The launcher is the hub.** It finds the installed siblings, searches across all of them,
  shows their cards on Home, and is the only place third-party extensions run.
- **Extensions in JS, outside Play review.** Users install extensions, as in Raycast, from our
  own signed registry. They are TypeScript run by QuickJS in the launcher. They describe UI as
  data, and the native side renders it.
- **Shared stores first.** Use Android's system databases wherever they exist, so our apps and
  Google's see the same contacts, calendar and messages, and switching apps loses nothing.
- **Every app stands alone.** Each app is useful by itself, and when a sibling is missing it hides
  the feature or falls back to the Google app.

Order: build the launcher with **Notes** and **Music** first, because they show the ecosystem
best (unified search, a live Home card, media control). **Dialer** and **Messages** come last:
Play allows SMS and call-log permissions only to the default handler and reviews them with a
declaration form. **Files** needs `MANAGE_EXTERNAL_STORAGE`, which Play reviews too.

## Status

See [FUTURE.md](FUTURE.md) for the roadmap: the next sibling apps, the plugin SDK and the JS
extension store. This page describes where each part lives in this repo. The launcher (`app`), the
shared contract (`sdk`), the shared UI kit (`ui`) and Notes (`notes`) exist so far. Notes began as
the first sibling app and moved into the launcher on 2026-12-25 as a library: its pad is a Home
widget and a full screen. The contract it proved stays in `sdk` for the next sibling, and no
sibling app exists now. Add each other module when its
first real code arrives, not before.

## Target layout

```
nlauncher/
├─ app/                  the launcher (exists)
├─ sdk/                  the shared contract every app builds against (exists)
├─ notes/                :notes          the pad, a library in the launcher (exists)
├─ apps/
│  ├─ music/             :apps:music     (planned)
│  └─ …                  one Gradle module per app, each its own APK
├─ ui/                   :ui             shared Compose design system (exists, see below)
│  └─ catalog/           :ui:catalog     gallery app for hot-reloading kit work (exists)
└─ extensions/           TypeScript extension API and examples, an npm package (planned)
```

Every sibling app is a separate APK with its own application id under
`com.vijayabaskar.nlauncher.*`, signed with the **same key** as the launcher. They share code only
when they are built, through `:sdk` and `:ui`. On the phone they talk through the contract below.

## The contract in `:sdk`

| Piece | What it does |
|---|---|
| Signature permission (`nlEcosystemPermission`, set per build type in `sdk/build.gradle.kts`) | Granted only to apps signed with our key. Every exported service and provider requires it. |
| `Ecosystem.ACTION_PLUGIN` | The action of the plugin service each app exposes. The launcher finds siblings with `Ecosystem.installedPlugins()`. |
| `Ecosystem.installedPlugins()`, `noteTaker()` | The installed siblings signed with our key, and the one that takes a new note. |
| `INlPlugin.aidl` | The service interface: `apiVersion()`, then `search(query, limit)` (API 2) and `recent(limit)` (API 3), which the Notes widget reads. Cards come next. |
| `PluginItem.aidl`, `PluginSearch` | One found item: a kind (`note`), an id, a title and a one-line snippet. The caps in `PluginSearch` keep an answer far below binder's 1 MB; build items with `pluginItem()` and answer through `capped()`. |
| `Ecosystem.ACTION_OPEN_ITEM`, `ACTION_NEW_NOTE` | Activity intents the launcher starts itself, so Android's background-launch limits never apply: open an item by id, or start a note holding `EXTRA_TEXT`. The activity (or its alias) requires the permission. |
| `<queries>` for the action | Merged into every app, so each one can see its siblings on Android 11 and later. |

Rules:

- **Use Android's shared stores before inventing ours**: `ContactsContract`, `CallLog`,
  `Telephony`, `CalendarContract`, MediaStore, `MediaSession`. Sharing that data needs no contract at all.
- **Data** an app owns (notes) is shared through a ContentProvider guarded by the permission.
  **Features** (search notes, pick a file) go through AIDL. **Events** use broadcasts that require
  the permission.
- **Compatibility**: apps update separately. Only append AIDL methods, and check
  `apiVersion()` before calling one newer than the caller's SDK.
- **A broken sibling costs only its own rows.** The launcher binds once, asks off the main thread, waits a
  short time, and treats an old, slow, crashed or missing app as no results (`app/…/plugins/`).
- **What an app holds is private.** Never log, store or remember an item's title, its snippet or the query.
- **A missing sibling** is normal: hide the feature, or fall back to the Google app through a normal intent.
- **Permission names** differ per signing key (debug vs release); `:sdk`'s build types set them.

### Adding a sibling app

1. `include(":apps:<name>")` in `settings.gradle.kts`, `implementation(project(":sdk"))`, and
   `:ui` pinned to its release build as `app/build.gradle.kts` does (see "The shared UI kit").
2. Give it `debug`, `staging` and `release` build types (or `matchingFallbacks` to them), so it picks the matching `:sdk` permission name.
   A library's manifest placeholder does not reach the app's own manifest, so set `nlEcosystemPermission` in
   each build type too, and test the merged manifest (Notes did both while it was an app; see its
   `build.gradle.kts` and `ManifestTest` before 2026-12-25 in git).
3. Export a service with action `Ecosystem.ACTION_PLUGIN` and
   `android:permission="${nlEcosystemPermission}"` that returns an `INlPlugin.Stub`.
   Handle the open intent in an activity alias with the same permission.
4. Add its unit test task and its build to `scripts/gate.sh`.

## JS extensions (in the launcher)

Extensions run only inside the launcher, never in the sibling apps:

- A QuickJS runtime in a separate `:ext` process (a bound service), so a crashing extension
  cannot take down Home. Code lives in `app/…/extensions/` until it is big enough to become its own module.
- An extension returns JSON descriptions of UI (list items, a detail view, actions), and the
  launcher's Compose renders them. It never draws its own views and never builds intents.
- A `nl.*` host API, checked against the permissions in the extension's manifest. When an
  extension needs sibling data (`nl.notes.search()`), the launcher forwards the call over AIDL.
- Search integration: an `ExtensionSearchProvider` implementing `search/SearchProvider`.
  `SearchProviderId` is a stored enum, so add one `Extension` entry and key each extension by id.
- Bundles are signed (ed25519) by our own registry. Play allows interpreted JS with
  indirect API access, but no downloaded DEX or `.so` files.

## Widgets from extensions and prompts (draft, 2026-12-25)

Proposed, not built. It replaces "describe UI as JSON" for Home widgets only; Search results and
detail views keep the list, detail and action descriptors above.

A widget is a script that draws its own face from drawing pieces the launcher provides. The
launcher owns the surface, the theme, the storage and every permission. A person or an AI writes
the script; a widget made from a prompt is the same thing as one installed from the store.

- **The script.** One entry function, `render(props, env)`, run by QuickJS in the `:ext` process.
  `props` is the widget's own saved data. `env` holds the cells it spans, its size in dp, the
  theme mode and the text scale. It returns a tree of drawing pieces and never draws by itself.
- **Drawing pieces, not components.** Layout: stack, row, layer, spacer, scroll. Content: text,
  image, glyph. Drawing: rectangle, circle, arc, line, path and a canvas of those, so any shape or
  chart can be composed. Launcher pieces: dot matrix, dot figure and dot progress, the ones the
  built-in widgets use. The launcher's Compose draws the tree, so nothing is capped by Android's
  app-widget limits.
- **The plate is ours.** Every widget sits on the launcher's widget plate, so glass, corner radius
  and light or dark come with it. A script cannot draw outside its plate.
- **Theme by token.** Colours, fonts and spacing are named tokens (`ink`, `inkQuiet`, `accent`,
  `font.dot`, `font.reading`). A theme or glass change redraws the saved tree without running the
  script. A widget may use one colour of its own for its data, as the design rules allow.
- **A saved face.** The last tree is stored with the widget. Home draws it at once on a cold
  start and never waits for `:ext`. A new widget ships a first face in its bundle.
- **Taps are named actions.** A piece carries an action id and plain arguments. The launcher runs
  it: call back into the script, or open a launcher block. A script never builds an intent.
- **Blocks the launcher lends.** `nl.storage` (key and value, kept per widget id, bounded),
  `nl.fetch` (only hosts the manifest lists), `nl.editor.open` (the note editor on some text),
  `nl.search`, `nl.share`, `nl.timeline` (redraw at listed times, for clocks and countdowns) and
  device data such as calendar and location. Each needs a permission in the manifest.
- **Permissions belong to the launcher.** The manifest lists what the widget asks for, the person
  grants it once, and the launcher holds the Android permission. Removing the widget removes its
  storage and its grants.
- **The grid sets the size.** The manifest gives minimum, default and maximum cells, as
  `BuiltinWidgetSpecs` does. A placed widget keeps a string id (`ext:<id>`) in `provider`.
- **Errors by stage.** Load, run, render and tree check each fail with their own message, shown in
  the editor and handed back to the AI. On Home a broken widget keeps its saved face.
- **Trust tiers.** *Built-in*: Kotlin, in the launcher. *Store*: signed by the registry, any
  permission it declares. *Made here*: written by prompt on this phone, unsigned, with storage,
  timeline and listed hosts only until the person grants more.
- **Prompt to widget.** The launcher sends the prompt, this API's types and a screenshot of the
  last result to the agent backend the person chose, and gets a script back. Edits keep versions
  to go back to. The backend makes or changes a widget; it is never needed to draw one.
- **No WebView.** Widgets are not HTML. The rule in the vision stands.

**Notes is not built this way, and shows what the design above still lacks.** A first Notes widget
drawn from a face tree (a list of recent notes that opened the app on a tap) was built and replaced
on the same day, 2026-12-25: the owner wanted the pad itself on Home, written on in place, with its
page turn and tear. So Notes moved into the launcher and its widget is the real `Pad` composable in
Kotlin (`notes/.../WidgetPad.kt`). A script widget cannot do that yet: the drawing tree has no text
field and no gesture that follows the finger. Add both before promising that a prompt can make a
widget like Notes. Nothing of the face tree is in the repo; Weather or Calendar is the first one to
draw with it when QuickJS arrives.

Open: whether an agent backend fits "on-device only" (proposed: opt-in, the person's own, used
only to make a widget, with widget data staying on the phone); and whether Remote Compose could
carry the drawing tree, once its player runs on our minimum Android version.

## The shared UI kit: `:ui`

The sibling apps should look like the launcher, so they all build against `:ui`:

- **What it holds:** the `theme` package (tokens, palettes, fonts, motion, `NLauncherTheme`) and
  `ui.components` (the v2 components, plus samples under `ui.components.samples`).
- **Plain values in:** `NLauncherTheme` takes a `ThemeSpec` (mode, dark and light palettes,
  density, font, text scale, corner radius, panel opacity) and never reads storage. Each app maps
  its own settings to one; the launcher does it in `app/…/theme/LauncherThemeSettings.kt`.
- **Release build only in apps:** an app depends on `:ui`'s release build, pinned by a
  `BuildTypeAttr` on the dependency. HotSwan instruments a debug library module from the app, and
  its desktop-JVM interpreter then breaks the app's unit tests on kit calls.
- **Hot reload for kit work:** `:ui:catalog` is a gallery app on the kit's debug build with HotSwan
  applied. An edit to a kit file reloads there; the commands are in AGENTS.md.
- **Tests:** the kit's unit tests run in `:ui`. The Roborazzi baselines that render kit
  components stay in `app/src/test/screenshots/`.
