<img src="assets/icon.svg" width="72" height="72" alt="NLauncher icon" align="right">

# NLauncher

NLauncher is a search-first Android home-screen replacement. Type to reach apps, shortcuts,
contacts, events, files, settings and actions without leaving the keyboard, or use a clean Home
grid of apps, folders, widgets and a dock. It is written in Kotlin with Jetpack Compose and is the
hub of a family of on-device apps (Notes, Music, Files, Clock and more).

## What it includes

- **Search first:** fuzzy app search, contacts, calendar, files, settings, built-in commands and
  quick actions, plus optional online results.
- **Home:** fixed grid pages, folders, a dock, app widgets and built-in widgets including glass
  widgets and a placeable clock.
- **Personal:** themes, icon packs, themed icons, gestures, tags, favourites, hidden apps and backup
  and restore.
- **Ecosystem:** a shared `:sdk` contract for sibling apps, starting with Notes, and a plan for
  plugins and JavaScript extensions.

## Requirements

- JDK 17
- Android SDK with the platform set by `compileSdk` in `gradle/libs.versions.toml` (37.1 today).
  Point `ANDROID_HOME` at it or add `sdk.dir` to `local.properties`.

## Build and test

Run the full gate (unit tests, screenshot checks and debug builds):

```sh
scripts/gate.sh
```

It takes the same tasks and flags as `./gradlew`, for example:

```sh
scripts/gate.sh :app:assembleDebug
scripts/gate.sh :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it by serial:

```sh
adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
```

End-to-end tests live in `e2e/` and run against an Android emulator (`emulator-5554`):

```sh
cd e2e && npm ci
npx e2e run tests/search.e2e.ts
```

## Project layout

| Path | What it is |
|---|---|
| `app/` | The launcher app |
| `notes/` | Notes, the tear-off pad: a Home widget and a full screen, built into the launcher |
| `sdk/` | Shared ecosystem contract and plugin AIDL |
| `ui/` | Shared Compose design kit; `ui/catalog/` is its gallery app |
| `e2e/` | End-to-end UI tests |
| `tear/` | Model-based tests for search, Home and tags |
| `docs/` | Ecosystem, roadmap and release docs |
| `scripts/` | Gate, release and helper scripts |

More detail for contributors and agents is in [AGENTS.md](AGENTS.md) and
[CONTRIBUTING.md](CONTRIBUTING.md). The ecosystem vision and roadmap are in
[docs/ECOSYSTEM.md](docs/ECOSYSTEM.md) and [docs/FUTURE.md](docs/FUTURE.md).

## Contributing

Pull requests go to the `dev` branch, not `main`. Read [CONTRIBUTING.md](CONTRIBUTING.md) before
opening one.

## License

NLauncher is licensed under the [MIT License](LICENSE).
