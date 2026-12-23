# Motion and animation rules

This page is how to build motion. What moves, when, and with which values is in [DESIGN.md](DESIGN.md).

How animation is done in this codebase. Copied from the v2 motion round's brief
(`~/work/design/v2-spec/MOTION.md`), keeping only the rules that hold for any change here. The
target is 120 fps on the owner's 120 Hz phone.

## Before writing an animation

- Read the skills in `.agents/skills/`: `emil-design-eng`, `animate`, `gestures`, `choreograph`,
  `animation-performance` and `find-animation-opportunities`, and the Compose ones:
  `compose-animations`, `compose-state-and-effects`, `compose-performance`,
  `jetpack-compose-performance` and `navigation-event` (predictive back).
- Emil's skills are written for the web and React Native. Take the principles and implement them
  in Compose: purpose before motion, springs for gestures and interruption, short durations for
  frequent actions, exits faster than enters, no motion for keyboard-driven or high-frequency
  actions, and respect for reduced motion.

## Performance rules

- Animate in the draw or layout phase: `Modifier.graphicsLayer { }` with lambda reads,
  `Modifier.offset { }`, `drawBehind`. Never read an animating value in composition.
- No recomposition per frame. Hoist `Animatable`s and read `.value` only inside those lambdas.
- `V2Motion.settle` for anything a finger drives, with the release velocity; `V2Motion.fast()` and
  `V2Motion.enter()` for the rest. Do not write a spring, a duration or an easing in a screen.
- Nothing the user asked for waits for an animation: no focus, launch, save, page change or next tap.
- Three short spells ignore input on purpose, because a surface that goes at once leaves the second
  half of a double press over whatever was behind it. Add no others without a case as concrete:
  - where a folder's card was, for the double-tap timeout after a tap on the card closes it;
  - rows in Search, for the double-tap timeout after an action is chosen from a row's sheet;
  - Enter, for 500 ms after a press that was held for its results has opened the top one.
- Known gap: a Settings row tapped again within about 240 ms of dismissing the sheet it opened does
  not open it again. A different row does.
- Every animation is interruptible: a new gesture or tap mid-animation takes over from the current
  value, and never jumps or restarts.
- Use haptics sparingly and with meaning (`HapticFeedbackType.*`): drag lift, drop, crossing the
  remove target, a rail letter change.
- Respect the system's animator duration scale and reduce motion. Compose follows the duration
  scale; at scale 0, nothing may wait on an animation to finish.

## Known traps

- HotSwan's interpreter has crashed on delegated state (`by`) in some lambdas (see
  `ui/home/HomeClock.kt`). In code that runs inside callbacks, prefer
  `val x = remember { mutableStateOf(..) }` or an `Animatable`, and read `x.value`.
- The open folder once used `sharedBounds` with the same key on the tile and the card, which kept
  Compose recomposing forever. Do not bring that back. For a shared element, give the two ends
  different keys, or animate the card from the tile's measured bounds yourself.

## Verifying motion

- Compose UI tests with `mainClock.autoAdvance = false` and `advanceTimeBy`: step the animation,
  assert position, alpha and scale at chosen times, and check that a second input mid-animation
  continues from the current value.
- Roborazzi tests (`V2ScreenshotTest`, `scripts/v2-diff.sh`) for start and end states.
- Recompositions: count those of the animating composable during an animation (for example with a
  `SideEffect` counter), and assert the count does not grow per frame.
- Frame times and jank are measured with the staging build on a phone, never on the emulator (see
  AGENTS.md).
- If you change a label, content description, placeholder or test tag that an e2e test uses
  (grep `e2e/tests/`), update the test in the same commit.
