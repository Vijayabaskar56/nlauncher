# Design rules

One rule for each thing the UI repeats. When a screen needs something this page covers, use the
named component or token; when it needs something new, add it to `:ui` first. How to animate
(phases, springs, testing) is in [MOTION.md](MOTION.md).

**The idea.** Dots carry information, so dots are the only thing with a personality: a dot lights,
dims or swells to say that a value changed. Everything else (cards, sheets, rows, buttons) moves
plainly, briefly and by one shared rule. Nothing moves to decorate.

## Touch

| Thing | Press | Built with |
|---|---|---|
| A row, or anything as wide as its container | `tile2` fill at once, fades out in 120 ms. No scale | the default: any `clickable` with no `indication` |
| A thing that stands alone: button, chip, icon button, tile, app icon, card | shrinks, plate and contents together: 0.95 (small) to 0.98 (wide), 120 ms down, spring up. No fill | `v2PressScale()` first in the chain, then `clickable(interactionSource = null, indication = V2FocusRing)` |
| A segment, a switch, a rail letter, a scrim | nothing; the moving pill, thumb or bubble answers | `indication = V2FocusRing`, or `null` where it cannot take focus |

- No Material ripple anywhere. A press lets go as soon as the finger starts a scroll.
- Keyboard focus shows: rows hold the fill, free-standing things get a 2 dp `text` ring.
- Every target is at least 48 dp, even when the visible pill is 36.
- Disabled: `enabled = false` on the component. Glyph, title and control go to `V2Spacing.disabledAlpha` 0.38.
  A line that explains why stays at full `text2`.
- Waiting: `waiting = true` looks the same but still works, for a choice that counts once another setting is on
  or access is given. Disable only what cannot be chosen at all.

### Haptics

Only through `performV2Haptic`, only for a finger's own action:
`Lift` pick up · `Drop` it landed or succeeded · `Threshold` letting go now will do something ·
`Tick` one step (slider, stepper, rail, segment, drop cell) · `ToggleOn`/`ToggleOff` a switch · `Reject` refused.
None on taps, launches, chips, play or page swipes.

## Type

| Job | Style |
|---|---|
| Page title | `pageTitleCompact` in dots; only the main Settings page uses `pageTitle` |
| Sheet or dialog title | `cardHeader`, through `V2SheetHeader`. A folder's name stays `folderTitle`: it is content |
| Label over a group, on every surface | `V2SectionLabelRow`: `subtitle` 14, sentence case, `text2` |
| Row title / second line | `title` / `subtitle` in `text2` |
| Something measured: count, time, size, unit, version | mono: `accessory` or `data` |
| A figure to read across the room | dots |

- Sentence case everywhere. Capitals only in dot page titles and in mono metadata.
- `text3` is for placeholders and hints only; anything meant to be read is `text2` or `text`.
- Dots are round, always.

## Shape, ground and spacing

| Surface | Corner | Ground |
|---|---|---|
| Plate on the wallpaper: widget, media card, folder | `shapes.widget` 18 | `glass` |
| Card on a page | `shapes.group` 16 | `tile`; nested parts `tile2` |
| Popup or menu | `shapes.group` 16 | `glass(solid = true)`, 16 from the screen edge |
| Row, artwork, thumbnail | `shapes.row` 12 | |
| Sheet, dialog | `shapes.sheet` 24 on top, `shapes.dialog` 24 all round | `glass(solid = true)` |
| Anything pressed on its own | pill | |

- Page margin 12, card padding 18 × 14, sheet padding 24, 24 under a page title whatever comes first.
- Row heights: one line 52, two lines 71, three lines 90, 40 dp icon rows 60.
- A row's leading glyph is 22, a real app or person icon 40. Glyphs are 1.5 stroke on the 24 grid, in `text`.
- A chosen value is the row's second line. A trailing mono value is only for figures and versions.
- A chevron means "opens a page". Add rows and switches have none.
- One red per screen, on the thing you act on, plus destructive labels. The text cursor is ink.

## Components

| Need | Use | Not |
|---|---|---|
| Button | `V2ActionButton`: 44 in sheets and dialogs, `compact` 36 in rows and cards. Trailing edge, primary last | half-width pairs |
| Round button | `V2IconButton`; its glyph crossfades when it changes | a boxed `Icon` |
| Chip | `V2Chip` | 48 dp pills |
| One of a few, always in view | `V2SegmentedControl`; `onCard = true` inside a card | |
| Pick from a list | a sheet of `V2ChoiceRow` with a trailing check | dialogs with radio dots |
| Confirm, or type one thing | dialog | |
| Text | `V2TextField`; `onTile = true` in sheets and cards. Errors on Save, in words, cleared by the next key | silent refusal |
| Number up and down | `V2Stepper` | |
| Nothing here yet | `V2Message`: one sentence, then what to do | a blank |
| Tell the user something | `V2MessagePill`; toast only when the app is off screen | snackbar |

- **Take out of a list**: trailing X, no question, pill with Undo. **Destroy what the user made**: red label and a confirm dialog.
- **Reorder**: drag handle on the list, with "Move up" and "Move down" as accessibility actions.

## Motion

| Moment | Spec |
|---|---|
| Select, toggle, tint | 160 ms `smallStateEasing`, or `smallStateSpring` when something slides |
| Menu and popup | from the anchor corner, 0.95 to 1; out 140 ms |
| Sheet | springs up; out faster, carrying the finger's speed. Cancel, confirm and picks close it the same way as Back |
| Page | 28 dp and fade, mirrored on Back; Back returns to the same scroll position. Contents do not stagger inside it |
| Add to a list or Home | 0.95 to 1 and fade, 160 ms |
| Remove | fade 140 ms, to 0.65 on Home and 0.95 in lists; neighbours close the gap on `itemPlacementSpring` at once |
| Swap a glyph | old out 80 ms, new in 120 ms from 0.9 |
| Lift and settle | from the item's own place and size, 8 dp longer and at most 1.06; back to its real place on `dragSettleSpring` |

**Signature moments**, and nothing else in this class:

1. The dot clock's minute turns: only dots that differ change, top row to bottom, 238 ms.
2. The slider's dot swells to 1.6 under the finger and its neighbours to 1.2.
3. The drop cell lights from the middle out, 200 ms, one `Tick` per new target.
4. The dot check draws itself in the message pill after a success that is off screen.
5. A settings page's title scans on, left to right, 160 ms, going forward only.

**What never moves**

- Result rows, the chip line, the A–Z rail and the answer while a query is being typed.
- An idle Home or Search. A loop may run only while something real is in progress and on screen.
- Anything already placed, text being read, the search pill's height, and red.
- Back: it never waits for a flourish.
