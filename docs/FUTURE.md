# NLauncher future plans

What comes after the launcher work done so far.
[ECOSYSTEM.md](ECOSYSTEM.md) holds the vision, principles and contract that do not change; this page
holds the roadmap and is updated as work lands. Dates are not promised.

## Where things stand (2026-12-24)

- The launcher (`app`) is on `main`: Home, Search, widgets, settings, backup and the parity work.
- The shared pieces exist: `:sdk` (ecosystem permission, plugin discovery, AIDL contract), `:ui`
  (the shared kit) and `:ui:catalog`.
- Notes, a tear-off pad, began as the first sibling app and moved into the launcher on 2026-12-25
  as the `:notes` library: a Home widget you write on, a full screen, and notes in launcher Search.
  It is no longer an app of its own and has no `INlPlugin` service.
- The old feature-comparison tracker was retired on 2026-12-24. Decisions that outlive it live in
  this page, [ECOSYSTEM.md](ECOSYSTEM.md) and git history.

## Sibling apps (the ecosystem)

The order stays as [ECOSYSTEM.md](ECOSYSTEM.md) sets it:

1. **Notes** — built, and now part of the launcher rather than a sibling. Next: finish its remaining
   plans (sharing notes with pictures, optional Markdown).
2. **Music** — the first sibling app to come. A player that serves the launcher's Music widget and media card
   and searches songs, artists and albums.
3. **Clock**, **Calculator**, **Calendar**, **Files**, **Browser** and **Email** — each its own
   module under `apps/` and its own APK, added when its first real code arrives.
4. **Dialer** and **Messages** — last. Play grants SMS and call-log permissions only to the default
   handler and reviews them with a declaration form; Files needs `MANAGE_EXTERNAL_STORAGE`, also
   reviewed.

Rules for every new sibling:

- Separate APK, application id under `com.vijayabaskar.nlauncher.*`, signed with the same key as the
  launcher, built against `:sdk` and `:ui` only.
- Export `Ecosystem.ACTION_PLUGIN` guarded by the ecosystem permission and return an
  `INlPlugin.Stub`; append AIDL methods only and raise `Ecosystem.API_VERSION` when the contract
  changes.
- Own data through a permission-guarded ContentProvider; features through AIDL; events through
  permission-guarded broadcasts. Use Android's shared stores first.
- A missing sibling is normal: hide the feature or fall back to the Google app.
- The launcher discovers siblings with `SiblingApps` and exposes them to Search, Home cards,
  settings and quick actions. `PluginConnection` and `NotesSearchProvider` show the pattern.

## Plugin SDK

The parity list's later provider work waits on this: cloud files (Nextcloud and ownCloud through
WebDAV), tasks (Tasks.org), more weather sources (Breezy Weather broadcasts, OpenWeatherMap with a
user key), Smartspacer and feed bridges. It also covers plugin providers for files, contacts,
calendar, places and weather.

Proposed steps:

1. Keep provider interfaces internal and plain Kotlin until one external app needs them.
2. Publish a stable, permission-guarded contract in `:sdk` (or a new `:sdk-plugin`) for third-party
   apps: exported ContentProvider/AIDL methods, capability and version checks, and a signature or
   user-granted permission distinct from our own sibling key.
3. Let the user enable or disable each plugin in Settings, see what data it receives, and keep
   online plugin results behind the online-results switch.
4. Ship a sample plugin and docs; integrate one real bridge (cloud files or Tasks.org) end to end
   before widening the surface.

## JS extensions and the extension store

The runtime shape is decided in [ECOSYSTEM.md](ECOSYSTEM.md): TypeScript extensions run in QuickJS
in a separate `:ext` process, describe UI as JSON that the launcher's Compose renders, and call a
permission-checked `nl.*` host API. Search integration is an `ExtensionSearchProvider` keyed by
extension id. Play allows interpreted JS with indirect API access, but no downloaded DEX or `.so`
files.

Proposed plan:

1. **Runtime and host API:** `:ext` bound service, a manifest with declared `nl.*` permissions,
   JSON list/detail/action descriptors, and one worked example such as `nl.notes.search()`.
2. **Launcher integration:** extension settings (enable, disable, remove, permissions), extension
   results in Search, and Home cards or actions only where the extension asks for them.
3. **Packaging and signing:** the `extensions/` npm package with TypeScript types, a validator and
   a signer; bundles signed with ed25519; the launcher verifies the signature before loading and
   refuses updates that are not signed by the same publisher.
4. **Registry:** our signed registry holds publisher keys, extension metadata, versions and
   bundles. Publishing runs automated checks (manifest, permissions, signature, size) before a
   version is listed; users can also install a signed bundle directly while the store is young.
5. **Store UI:** a store page or app for browsing, installing, updating and removing extensions,
   with per-extension permission prompts and offline copies. Decide later whether it lives inside
   the launcher or as a sibling app.

Open questions: whether the store is a launcher page or a sibling app, how monetisation and
publisher verification work, whether extensions can be rated or reported, and how signing keys
rotate.

## Skipped or not planned

- Widgets on the Search page were dropped by the owner on 2026-12-22. The Notes widget was dropped
  with them and brought back on 2026-12-25 as the pad itself on Home, when Notes moved from a
  sibling app into the launcher ([ECOSYSTEM.md](ECOSYSTEM.md), "Widgets from extensions and prompts").
- Places search (public Overpass) was built and removed on 2026-12-22 because the public server
  discourages app use; a future return needs a server that allows app traffic.
- No accounts, cloud sync or server between the sibling apps: the ecosystem stays on-device only.
- The launcher, siblings and extensions are Android only; no React Native or WebViews in the
  launcher.
