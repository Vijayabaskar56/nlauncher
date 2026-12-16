# Phase 6 device performance (emulator-5554, debug build)

Measured 2026-12-16 on the debug APK at HEAD plus the phase 6 device fixes, after a clean cold start.
Home held 3 pages, app tiles and a folder, 3 widgets, and a 3-tile dock.

## Cold start (`am start -W`, 6 runs)

| Run | TotalTime (ms) |
| --- | --- |
| 1 (discarded) | 837 |
| 2 | 804 |
| 3 | 813 |
| 4 | 782 |
| 5 | 782 |
| 6 | 800 |

Median of runs 2-6: **800 ms** (baseline 958 ms; budget <= 958 ms, fail above 1006 ms) — **PASS**.

Caveat: the logcat `Skipped .* frames` sub-budget is **not met** on this debug/HotSwan build.
Every start logs a `Choreographer: Skipped 30-33 frames!` line and a `Davey! duration=841-905ms`
about a second after `Displayed`, right after `HotSwanV2: mangle-split repair:
com/vijayabaskar/nlauncher/theme/ColorDerivationKt...` is interpreted instead of running on ART.
The first frame is within budget; the interpreter stall is debug-build overhead, so this needs a
release build to judge fairly.

## Frame jank (`dumpsys gfxinfo`, page swipes + drag)

After warm-up: reset gfxinfo, 10 page swipes left, 10 right, then a tile drag between cells.

- Total frames rendered: 688
- Janky frames: 11 (**1.60%**) — budget <= 5% — **PASS**
- Janky frames (legacy counter): 277 (40.26%)
