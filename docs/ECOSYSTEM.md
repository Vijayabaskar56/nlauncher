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
shared contract (`sdk`), the shared UI kit (`ui`) and a deliberately small Notes app (`apps/notes`)
exist so far. Notes proves the contract: the launcher finds it, searches it, opens a note and
starts a new one. Its Home card and its ContentProvider come next. Add each other module when its
first real code arrives, not before.

## Target layout

```
nlauncher/
├─ app/                  the launcher (exists)
├─ sdk/                  the shared contract every app builds against (exists)
├─ apps/
│  ├─ notes/             :apps:notes     first sibling app (exists)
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
| `INlPlugin.aidl` | The service interface: `apiVersion()`, then `search(query, limit)` (API 2). Cards come next. |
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
   each build type too, as `apps/notes/build.gradle.kts` does, and test the merged manifest (`ManifestTest`).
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
