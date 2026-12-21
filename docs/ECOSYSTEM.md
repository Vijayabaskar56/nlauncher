# NLauncher ecosystem

NLauncher is the hub of a family of native apps (Notes, Music, Files, Clock, Dialer, Messages…)
that share data and features on the phone, with no accounts and no server. On top of that,
users can install JS extensions into the launcher, as in Raycast, without going through Play review.

This page describes where each part lives in this repo. Only the launcher (`app`) and the shared
contract (`sdk`) exist so far. Add each other module when its first real code arrives, not before.

## Target layout

```
nlauncher/
├─ app/                  the launcher (exists)
├─ sdk/                  the shared contract every app builds against (exists)
├─ apps/
│  ├─ notes/             :apps:notes     first sibling app (planned)
│  ├─ music/             :apps:music     (planned)
│  └─ …                  one Gradle module per app, each its own APK
├─ ui/                   :ui             shared Compose design system (planned, see below)
└─ extensions/           TypeScript extension API and examples, an npm package (planned)
```

Every sibling app is a separate APK with its own application id under
`com.vijayabaskar.nlauncher.*`, signed with the **same key** as the launcher. They share code only
when they are built, through `:sdk` (and later `:ui`). On the phone they talk through the contract below.

## The contract in `:sdk`

| Piece | What it does |
|---|---|
| Signature permission (`nlEcosystemPermission`, set per build type in `sdk/build.gradle.kts`) | Granted only to apps signed with our key. Every exported service and provider requires it. |
| `Ecosystem.ACTION_PLUGIN` | The action of the plugin service each app exposes. The launcher finds siblings with `Ecosystem.installedPlugins()`. |
| `INlPlugin.aidl` | The service interface. It starts with `apiVersion()`; search, quick actions and cards come next. |
| `<queries>` for the action | Merged into every app, so each one can see its siblings on Android 11 and later. |

Rules:

- **Use Android's shared stores before inventing ours**: `ContactsContract`, `CallLog`,
  `Telephony`, `CalendarContract`, MediaStore, `MediaSession`. Sharing that data needs no contract at all.
- **Data** an app owns (notes) is shared through a ContentProvider guarded by the permission.
  **Features** (search notes, pick a file) go through AIDL. **Events** use broadcasts that require
  the permission.
- **Compatibility**: apps update separately. Only append AIDL methods, and check
  `apiVersion()` before calling one newer than the caller's SDK.
- **A missing sibling** is normal: hide the feature, or fall back to the Google app through a normal intent.
- **Permission names** differ per signing key (debug vs release); `:sdk`'s build types set them.

### Adding a sibling app

1. `include(":apps:<name>")` in `settings.gradle.kts`, `implementation(project(":sdk"))`.
2. Give it `debug`, `staging` and `release` build types (or `matchingFallbacks` to them), so it picks the matching `:sdk` permission name.
3. Export a service with action `Ecosystem.ACTION_PLUGIN` and
   `android:permission="${nlEcosystemPermission}"` that returns an `INlPlugin.Stub`.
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

## Planned extraction: `:ui`

The sibling apps should look like the launcher. The theme (`app/…/theme/`) and the v2 components
are the natural shared UI kit, but they are not ready to move:

- `theme/` imports `settings.ThemeSettings`, `PaletteColors`, `LayoutDensity` and others. The kit
  should take plain values (a palette, a density) and let the launcher map its settings to them.
- HotSwan's compiler plugin is applied only to `app`. Check that hot reload still works for code
  in a library module before moving UI out of `app`.
- The Roborazzi baselines for these components live under `app/src/test/screenshots/` and would move with them.

Extract `:ui` when the first sibling app needs it, and change the theme to take plain values first.
