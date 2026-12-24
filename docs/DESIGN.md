# Design rules

One rule for each thing the UI repeats. When a screen needs something this page covers, use the
named component or token; when it needs something new, add it to `:ui` first. How to animate
(phases, springs, testing) is in [MOTION.md](MOTION.md). Whether a thing should exist at
all, and what it borrows, is in [DESIGN_THINKING.md](DESIGN_THINKING.md).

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
| Page title | `pageTitleCompact` in dots; only the main Settings page uses `pageTitle`. A page with a back arrow pins it in `V2PageBar` and scrolls `V2PageBigTitle` first in its content: the big title fades as it goes under the bar, then `pageBarTitle` fades in beside the arrow (`SettingsScrollPage`, `SettingsDetailPage`) |
| Sheet or dialog title | `cardHeader`, centred, through `V2SheetLayout` or `V2SheetHeader`. A folder's name stays `folderTitle`: it is content |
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
| · with "Glass widgets" on: built-in widgets and media card | the same | `WallpaperPlate`: the blurred wallpaper under 60% or more of `glass`'s colour, as much as 4.5:1 needs |
| Card on a page | `shapes.group` 16 | `tile`; nested parts `tile2` |
| Menu, all three kinds | see below | `v2MenuPlate`: opaque, one step up from a card, no outline, 16 from the screen edge |
| · hold on Home | `shapes.pill` | stacked `V2MenuPill`s, 56 high and 4 apart, just above the finger, Settings last; Home dims |
| · hold on an item | `shapes.dialog` 28 | actions in a bar over the app's shortcuts in two columns; Home dims and the item stays lit |
| · three dots | `shapes.dialog` 28 | one card by the button, 52 rows in `title`; nothing behind it dims |
| Row, artwork, thumbnail | `shapes.row` 12 | |
| Sheet, dialog | `shapes.sheet` 28 on top, `shapes.dialog` 28 all round | a page's grey (one step up in dark), no outline; cards on it are `tile` |
| Anything pressed on its own | pill | |

- A menu never blurs what is behind it. Blur is for sheets, dialogs and open folders.
- Page margin 12, in a sheet too; card padding 18 × 14, dialog padding 24, 24 under a page title whatever comes first.
- Row heights: one line 52, two lines 71, three lines 90, 40 dp icon rows 60.
- A row's leading glyph is 22, a real app or person icon 40. Glyphs are 1.5 stroke on the 24 grid, in `text`.
- A chosen value is the row's second line. A trailing mono value is only for figures and versions.
- A chevron means "opens a page". Add rows and switches have none.
- Search and All apps sit on solid `bg` with `tile` cards; no wallpaper shows through them.
- Yellow marks the one thing a finger is moving, and only in dark: `dialMark`, which is ink in light.
- One red per screen, on the thing you act on, plus destructive labels. The text cursor is ink.

## Sheets

Every sheet is a `V2BottomSheet` holding a `V2SheetLayout`. A sheet is a small page: grey ground, cards on it.

- **Fixed parts.** The handle, the centred title and the buttons stay put; only the cards between them scroll,
  fading out at the edge they pass. A search field or chips that choose what the list shows go in `pinned`.
- **About one thing** (an app, a contact): its icon at 56 over the name, up to four round buttons
  (`V2RoundActions`) for what it is most often opened for, then a card with the rest. Destroying it is red,
  in the last card, alone.
- **Rows** lie in a `V2SettingsGroupCard`, or `V2SettingsGroupPart` in a lazy list. Never bare on the ground.
- **Height.** As tall as its contents, up to 90% of the screen. A long list to pick from opens at 60%
  (`rememberV2SheetState(opensPartway = true)`) and grows as it is dragged. A sheet with a form or a grid
  opens at its full height.
- **Leaving.** A flick down closes it from any height, a slow drag settles at the nearest one, and a Back
  swipe draws it down with the finger.

## Components

| Need | Use | Not |
|---|---|---|
| Button | `V2ActionButton`: 44 in sheets and dialogs, `compact` 36 in rows and cards | |
| The buttons that end a sheet or dialog | `V2ButtonRow`: equal widths, primary last; it stacks them when a label is too long | a pair at the trailing edge |
| Round button | `V2IconButton`; a new glyph shows at once | a boxed `Icon` |
| Chip | `V2Chip` | 48 dp pills |
| One of a few, always in view | `V2SegmentedControl`; `onCard = true` inside a card | |
| What the row of icons under it shows | plain words, the chosen one in `text`, the rest in `text2`: Search's shelf | chips, an underline |
| Jump through a long A-Z list | `V2EdgeDial`: nothing shows until the right edge is held or dragged, then thin lines grow out of it, longest beside the finger, whose line is `dialMark`, with that one letter in dots. The finger's height is the letter, first at the top. Stops at both ends, with a firmer haptic. Other rows dim to 0.32, other tiles to 0.24 | printed letters beside the list, a plate behind the lines, a dial that turns or comes round |
| Pick from a list | a sheet of `V2ChoiceRow` with a trailing check | dialogs with radio dots |
| Confirm, or type one thing | dialog | |
| Text | `V2TextField`, on the ground of a page, sheet or dialog. Errors on Save, in words, cleared by the next key | silent refusal |
| Number up and down | `V2Stepper` | |
| Nothing here yet | `V2Message`: one sentence, then what to do | a blank |
| Tell the user something | `V2MessagePill`; toast only when the app is off screen | snackbar |

- **Take out of a list**: trailing X, no question, pill with Undo. **Destroy what the user made**: red label and a confirm dialog.
- **Reorder**: drag handle on the list, with "Move up" and "Move down" as accessibility actions.

## Motion

How often something is used decides whether it moves. What a person does all day must feel instant.

**The rule.** If a finger moved it, it settles from where the finger left it, at the finger's speed.
If no finger moved it, it cuts on the paths used all day and gets one short fade elsewhere.

| How often | What | Motion |
|---|---|---|
| 100 times a day | open Search, type, pick, launch, Back, Home | none, unless a finger is dragging it |
| Tens of times | folders, All apps, the letter dial, row swipes, chips, badges, page swipes | follow the finger; else a cut or one `fast` fade |
| A few times | menus, sheets, dialogs, settings pages, messages | in on `enter`, out on `fast`; a sheet and a page travel on `settle` |
| Rarely | drag, drop, edit mode, reorder, slider | `settle`, 1:1 with the finger |

- **Nothing waits.** The action runs on the tap: launch, save, focus, keyboard, page change. No delay, no stagger.
- **An answer cuts, a dismissal animates.** A pick, Confirm or Save closes its sheet or dialog at once and acts in the same call. Back, the scrim, a pull or Cancel plays the exit, and what is leaving takes no input.
- **Nothing bounces.**
- Six values in `V2Motion` cover everything: `EaseOut`, `fast` 100 ms, `enter` 150 ms, `settle`, `startScale` 0.95, `slide` 28 dp. A new one needs a reason that these cannot meet.

| Moment | Spec |
|---|---|
| Press | down on `fast` to 0.95-0.98 by size, back on `settle` |
| Menu and popup | from its anchor corner, `startScale` to 1 |
| Settings page | `slide` and fade, mirrored on Back, which returns to the same scroll position; a Back swipe draws both pages with the finger |
| Add to a list or Home | `startScale` to 1 and fade on `enter` |
| Remove | gone from Home at once; in a list, fades on `fast` while its neighbours close up on `settle` |
| Lift | from the item's own place and size, 8 dp longer and at most 1.06 |

**What never moves**

- Result rows, the answer, the line over the field and the Enter button while a query is being typed.
- An idle Home or Search. A loop may run only while something real is in progress and on screen.
- Anything already placed, text being read, the search pill's height, and red.
