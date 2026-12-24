# Releases

A release is a signed APK built on the owner's Mac by `scripts/release.sh`. GitHub runs the checks
(`.github/workflows/checks.yml`) on every push to `main` and every pull request. It never holds the key.

Development merges into `dev` first. `main` is the release branch: only merge `dev` into `main`
when cutting a release.

## The key

One key signs every app in the family, because the ecosystem permission is granted only between apps that
share it. The root `build.gradle.kts` applies it to each app module, so a sibling app needs no signing
code of its own.

| Piece | Where |
|---|---|
| Key store (PKCS12, alias `nlauncher`) | `~/.config/nlauncher/release.p12` |
| Its password | macOS Keychain, item `nlauncher-release-key` |
| The certificate's SHA-256, which is public | `scripts/release-certificate.sha256` |

- Android installs an update only when the same key signed it. Lose the key and every user has to
  uninstall, losing their data. Keep a copy of the file and the password in a password manager.
- Never commit the key or its password: the repo is public.
- On a new Mac, put the file back at that path and run
  `security add-generic-password -a nlauncher -s nlauncher-release-key -w`, which asks for the password.

## Making a release

1. Set the version. `versionName` is what people see. `versionCode` must go up with every APK given to
   anyone, or phones refuse the update. Both are in the app's `build.gradle.kts`.
2. Merge to `main` with the checks green, then run the whole e2e suite once (see AGENTS.md).
3. Run `scripts/release.sh` on that commit. It refuses uncommitted changes, a wrong key, a debuggable APK
   and a version already tagged on another commit, then writes `build/release/nlauncher-<version>.apk`.
4. Install that APK by serial and try it. It is `com.vijayabaskar.nlauncher`, a separate app from the debug and
   staging builds (`.debug`), so it starts empty: move settings over with a backup file.
5. Publish, once the owner says so:
   `gh release create v<version> build/release/nlauncher-<version>.apk --target <commit> --generate-notes`.
