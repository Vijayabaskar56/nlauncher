# Contributing to NLauncher

Thanks for helping improve NLauncher. Bug reports, fixes, tests and documentation changes are
welcome.

## Pull requests and branches

- Branch from `dev` and open pull requests against `dev`.
- Do not target `main`: it is the release branch and only receives merges when a release is being
  cut. Merging to `main` runs the release checks.
- Keep each pull request focused on one change. Explain what changed and why, and note how it was
  tested.
- Wait for CI checks (the gate and the unsigned release build) to pass before merging.

## Setting up

- Install JDK 17 and the Android SDK platform listed by `compileSdk` in
  `gradle/libs.versions.toml` (37.1 today). Set `ANDROID_HOME`, or add `sdk.dir` to
  `local.properties`.
- Android Studio works, but the command line is enough.

## Building and testing

Run the full gate before sending a pull request:

```sh
scripts/gate.sh
```

It takes the same tasks and flags as `./gradlew`, for example
`scripts/gate.sh :app:assembleDebug`. It runs unit tests, verifies Roborazzi screenshot baselines
and builds the debug APKs.

- **Screenshots:** when a UI change intentionally changes pixels, re-record the affected baselines
  with `scripts/gate.sh :app:recordRoborazziDebug`, inspect them, and commit them with the code.
- **End-to-end tests:** `e2e/` drives an Android emulator (`emulator-5554`). Build and install the
  debug APK first, then run one file with `cd e2e && npm ci && npx e2e run tests/<file>`.
- **Model tests:** changes to search, Home grid or tag rules should also run the matching model
  under `tear/` (see `AGENTS.md`).

## Code and commits

- Read [AGENTS.md](AGENTS.md) for the project rules and code layout.
- Keep launcher code in `app/`, shared UI in `ui/` and ecosystem contracts in `sdk/`; plain-Kotlin
  rules belong in JVM unit tests.
- Match the existing style, name things clearly, and add tests for behaviour changes.
- Every commit should build. Write short, imperative commit messages, for example
  `fix(search): keep the query when results refresh` or `test(home): cover widget resize`.
- Do not credit AI tools in commits or pull requests.

## License

By contributing, you agree that your contributions are licensed under the
[MIT License](LICENSE).
