# NLauncher

A search-first Android launcher: a full Home-screen replacement where typing is the main way to
reach anything. Kotlin and Jetpack Compose, one `app` module.

## Gate

Run before calling a change done:

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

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

## Code layout

- `apps/` reads installed apps and icons from `LauncherApps`. `search/` ranks results.
  `ui/` holds the Compose screens and view model.
- Ranking in `search/` is plain Kotlin with no Android imports, so it runs in JVM unit tests under
  `app/src/test`. Write the test first when changing how results rank.

## Versions

- AGP, Kotlin and the Gradle wrapper move together. Check AGP's release notes for the Gradle and
  Kotlin versions it supports before bumping any one of them.
- The Compose BOM sets the minimum `compileSdk` (37.1 today). If a build asks for a platform that
  is missing, install it with `android sdk install platforms/android-<version>`.

## Reference

`~/work/references/Kvaesitso` is an open-source search-focused launcher on the same stack. It is
GPL-3.0: read it to learn which Android APIs a feature needs and how its build is set up, then
write this project's code fresh.
