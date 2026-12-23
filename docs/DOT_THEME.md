# Design: the Dot theme and how to design like it

How NLauncher and its sibling apps decide **what to build** and **how it looks** when it follows
Nothing OS. Read it before designing a new app, widget, card or screen, and before adding a token
or component to `:ui`. Motion is in [MOTION.md](MOTION.md); the app family is in
[ECOSYSTEM.md](ECOSYSTEM.md).

**Dot** is one theme among several in `:ui`, not the only look. Part 1 (how to think) holds for
every theme. Part 2 (how it looks) is the Dot theme only.

## Sources and how sure each rule is

- `docs/reference/nothing-os/`: 88 screenshots of Nothing OS 5 from the owner's phone, with notes
  in `board.json`. The folder is git-ignored and exists only on the owner's Mac, so every value
  below is written out here; shot names are given as provenance only.
- `taste/nothing-os/index.html`: the extracted taste canvas, 13 boards of working HTML (palette,
  fonts, type scale, gauges, controls, rows, record dial, search, popup). Open it in a browser to
  see a rule drawn.
- Each rule is marked **Seen** (visible in the shots) or **Read** (our inference about Nothing's
  thinking from what the shots show). Nothing has published no rule list that we quote; nothing
  here is a Nothing quote.

---

# Part 1: How to think

Moved to [DESIGN_THINKING.md](DESIGN_THINKING.md). It holds for every theme.

# Part 2: How it looks (Dot theme)

Values come from the taste canvas, sampled at a 420 dp-wide screen, so canvas px read as dp.

## Colour

| Role | Light | Use |
|---|---|---|
| Paper (ground) | `#F1F1F1` | Screen background |
| Card | `#FCFCFC` | Cards and rows on paper |
| Tray | `#E2E2E2` | One step below paper: pressed rows, segmented control track |
| Off | `#D0D1D0` | Unlit dots, inactive tracks, pressed state |
| Ink | `#1B1B1B` | Text, lines, lit dots |
| Ink soft | `#757575` | Secondary text, captions |
| Red mark | `#D61920` | The red as a **mark**: a dot, a button, a playhead |
| Red text | `#C4141B` | The red as **text** on paper (4.5:1); dates in a list |
| Yellow mark | `#FFC704` | The one action, always as a fill with ink on it; never text |
| Plate | `#F2F2F2` at 38% over a 24 dp blur | Widgets and folders over a wallpaper |
| Icon disc | `#FFF8F8`, opaque | Behind app glyphs on Home and in the drawer |

- No borders, no shadows. Surfaces separate by tone alone: paper, card, tray.
- Paper, card and ink are the kit's existing Light palette values; the canvas sampled them within
  one step (`#FBFCFB`, `#1C1C1C`), so the kit's values win.
- **Dark** is not covered by the shots beyond the camera and dimmed popups. Until it is captured,
  use the kit's Dark palette (`#000000`, `#1B1B1B`, `#303030`, text `#F1F1F1`, red `#F33A42`) and
  keep every rule above.

## Type: three voices and the dots

| Voice | Face | Weight | Use |
|---|---|---|---|
| **Dots** | 5 × 7 grid of touching circles (diameter = pitch), capitals and figures only | — | One reading or title per screen: a temperature, `REC`, `SETTINGS`, a timer |
| **Sans** | Geist (stands in for Nothing's sans) | 350 body, 400 labels | All reading text |
| **Serif** | Roboto Serif, 70% width, weight 300, tracking −0.03 em | 300 | Titles on paper screens, 28/34; one large numeral on a widget (`w-date.png`) |
| **Mono** | Geist Mono | 350 | Measured values: times, durations, counts (`05:00`, `9 hr 57 min`) |

Sizes: body 14/20, labels 16/22 and 17/24, row titles 18/24, captions 12/20, small caps labels
12/20 uppercase, page titles 28/34. Bold (600) appears only on the matched letters of a search
result. Our dot face is drawn, not Nothing's font.

## Shape

- True circles or 20 dp corners, mixed in one grid; a circle takes the same cell as a square
  (`home-page1.png`). Round means an object or control (dial, toggle, icon, clock); square means
  a container (folder, list, photo).
- Home grid: a widget cell is 168 dp, two to a row on a 420 dp screen; icons are 73 dp discs on a
  95 dp step (73 + 22 gap), so a 168 dp plate spans two icon steps.
- Pills: full-round ends, for labels, menus and grouped actions (`home-menu.png`, `recents.png`).
- Inner cards in a grid: 16 dp corners with 4 dp gaps (the gauge cards).

## The instrument parts

Reusable parts for [Step 2](DESIGN_THINKING.md). Build new widgets from these before drawing anything new.

| Part | Drawing | Seen in |
|---|---|---|
| **Dial** | A hairline ring (2 dp, `#4A4A4C`) with a few ticks, a control at its centre | Recorder |
| **Knob** | A yellow disc riding a radial tick scale | Glyph timer |
| **Fader** | A tall rounded track; the fill is the value | Quick settings |
| **Toggle disc** | A round button, one glyph; on = ink fill, off = card | Quick settings |
| **Mode switch** | Three spaced uppercase words; the chosen one in ink, others `#B1B1B1` | Recorder, camera |
| **Dot readout** | A value in dots, unlit digits in Off grey before it starts | Recorder `00:00.00`, weather |
| **Gauge disc** | A black disc with the reading in paper-coloured dots | Weather RealFeel |
| **Diagram card** | Title, a soft caption, and one line drawing of the measure | Weather UV, visibility, air quality |
| **Lamp** | One red dot beside a word | REC widget |
| **Pictogram** | A dot-grid picture on the icon grid | Pedometer, fortune cookie, media idle |

## Surfaces

| Surface | Register | Rules |
|---|---|---|
| Home | Instrument | Frosted plates on the wallpaper, icons on opaque discs, circles beside squares |
| Widget popup | Instrument | Opens as a card over a blurred, dimmed Home with a round close button below (`pop-away.png`, `b-pop-focus.png`) |
| Search | Paper | One card per source with an arrow to its full results; the best match is lit after one letter; one yellow action |
| Drawer | Paper | Monochrome glyphs on discs, search field at the bottom within thumb reach (`drawer.png`) |
| Settings, lists | Paper | Dot or serif title, grouped cards, plain rows with switch or chevron |
| Sheets and menus | Paper | Stacked full-width pills over a dimmed Home (`home-menu.png`) |

## Not captured yet

Press, focus and hover states and the popup's timing are not in the stills. The canvas guesses a
0.96 press scale over 160 ms; treat that as a placeholder and settle it in MOTION.md against a
screen recording.

---

# Part 3: Mapping to `:ui`

The theme is a `ThemeSpec` plus kit work. What fits today:
- The palette: the twelve `PaletteColors` slots, with `yellow = #FFC704` (fill only) and
  `red = #D61920`, `accent = #C4141B`.
- `cornerRadiusDp = 20` (under the 28 dp limit).

What the kit cannot express yet; this is the work list for the Dot theme:
1. **Three voices at once.** `FontChoice` picks one family; Dot needs sans, serif and mono by role.
2. **The dot face.** A 5 × 7 composable drawn with circles, for figures and capitals.
3. **Plate opacity.** Home plates are 38% white; the kit's default panel opacity is 0.88.
4. **Circle or square per item.** Shape is one radius today; Dot needs a per-tile choice.
5. **Yellow as a fill.** The Light palette's yellow (`#946200`) is a text colour; Dot's is a fill
   only, so components must treat it as such.
6. **The instrument parts** above, as `ui.components`.
