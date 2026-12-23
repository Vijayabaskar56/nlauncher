# How to think about a new design

Whether something should exist, and which physical instrument it borrows, in the way Nothing OS seems to
decide it. [DESIGN.md](DESIGN.md) has the components, sizes, colours and motion to build it with, and wins
where the two disagree. **Seen** is visible in the owner's screenshots; **Read** is our inference.

Run these steps in order for anything new. Each ends on a check; a step is done only when its
check passes.

## Step 1. Earn its place: climb the ladder from the bottom

**Read.** Nothing ships few apps of its own. Things other systems make into apps arrive as the
smallest form that does the job: compass, countdown, pedometer, breathing break, soundscapes,
screen time and even a Snake game exist only as Home widgets (`w-compass.png`, `w-countdown.png`,
`w-pedometer.png`, `w-breathing-break.png`, `w-soundscapes.png`, `w-snake-game.png`). Nothing
added the Compass widget in Nothing OS 2.0.3, rather than a compass app. Call recording first came
as a widget too (`w-recorder.png`).

Climb this **ladder** one rung at a time and stop at the first rung that does the job:

| Rung | Form | Use it when | Example here |
|---|---|---|---|
| 0 | **Nothing**: use what is there | Android or an installed app already does it well | Hand off with "Search with…" instead of a web view |
| 1 | **A search answer** | The need is one question with one answer | Sums and unit conversions in `commands/` |
| 2 | **A widget** | The value is glanceable or one touch | Compass, timer, battery, now playing |
| 3 | **A widget that opens** | It needs a second look, not a workspace | Away Time opens a card over a blurred Home (`pop-away.png`); Screen Time flips a page inside the widget (`screentime-page2.png`) |
| 4 | **An app** | It needs to create, browse or manage things over time | Notes, Files, Messages |

Check: you can name, for each rung below the one you chose, the job it fails to do. If you can't,
take the lower rung. An app also offers its lower rungs: a search answer and a widget come with it.

## Step 2. Borrow one instrument

**Read.** Where a feature has a physical ancestor, Nothing draws that ancestor's **working part**
and drops its surface. There is no leather, no metal and no shadow; the object is reduced to a
diagram. This is the main idea of the style: **an instrument, not an app**.

| Seen in | Instrument | Working part kept |
|---|---|---|
| Recorder app (`app-recorder.png`) | Tape recorder | A red playhead line, a gain dial with ticks, one red button, a three-way mode switch |
| Recorder widget (`w-recorder.png`) | The REC lamp | A red dot and dotted `REC` |
| Glyph timer (`w-glyph-timer.png`) | Kitchen timer | Radial ticks, a yellow knob as the handle, mono `05:00` |
| Clock (`w-clock.png`) | Watch | Two thick hands on a bare disc; no numerals, no ticks |
| Compass (`w-compass.png`) | Compass | A dot arrow on a round plate, one letter |
| Countdown (`w-countdown.png`) | Hourglass | Two rounded lobes |
| Quick settings (`b-quick-settings.png`) | Mixing desk | Tall faders for volume and brightness, round toggles |
| Camera (`b-app-camera.png`) | Camera body | A mode strip like a dial, a zoom ring as a pill, a plain white shutter disc |
| Weather details (`app-weather-2.png`) | Lab gauges | A UV dome, a visibility cone, a dot field for air quality, a range bar |
| Essential Apps (`app-essentialapps.png`) | Ticket | A card in two pieces, like a stub |
| Battery, Glyph (`w-battery.png`, `app-glyph.png`) | The phone itself | A phone silhouette, the back of the phone with its lights |

How to apply it:
1. Name the physical object a person would have used for this job before phones.
2. Keep the one part a hand would touch or an eye would read (the knob, the needle, the lamp).
3. Draw that part flat: lines, discs and dots in ink, on paper.
4. If there is no physical ancestor (a list of notes, a file browser), skip this step: it is a
   **paper** screen (Step 4).

Check: the screen's main drawing can be named as an object part in two words ("gain dial",
"timer knob"), or the screen is declared paper.

## Step 3. One drawing per screen

**Seen.** Every widget and single-purpose app has one focal drawing, and everything else steps
back to small grey text (`board.json`: "one strong drawing per screen"). Dot lettering appears
once per screen at most. A widget is often only the drawing plus a pixel icon in the corner
(`widgets-1.png`).

Check: cover the drawing and the screen has nothing left that draws the eye.

## Step 4. Pick the register: instrument or paper

**Read.** The system speaks in two registers, and each screen uses one:

- **Instrument**: things you watch or play with. Widgets, the recorder, the timer, the camera,
  weather. Drawn objects, dot readouts, the red and yellow marks.
- **Paper**: things you look up or manage. Search, settings, the drawer, lists, notes. A serif
  title, grouped cards on grey, plain rows, no drawings (`b-settings-root.png`,
  `b-search-gp-2.png`, `home-settings.png`).

A paper screen can hold one instrument as its header (weather's big dot temperature over plain
forecast rows, `app-weather.png`). For a search-first launcher, most surfaces are paper; the
instrument register belongs to Home widgets and a few hero moments.

Check: you can say which register each screen uses; no screen mixes two drawings.

## Step 5. Colour has to mean something

**Seen.** The interface is grey; colour arrives only with meaning or from content.
- **Red** means *recording*, *now* or *high*: the REC dot, the record button, the clock's second
  hand, a reading above range. It covers under 2% of a screen.
- **Yellow** marks the **one** thing to grab: the timer knob, the search screen's single action
  (`b-search-gp-2.png`).
- A widget may carry **one data hue** for its data only, with the rest of it grey (Away Time's
  blue, `w-away-time.png`, `pop-away.png`).
- Photos supply all other colour (`w-photos.png`, `w-nothing-headlines.png`). Icons stay
  monochrome.

Check: for every coloured pixel you can say which of these four it is.

## Step 6. An empty state still shows the instrument

**Seen.** An idle widget shows its object, not a blank or an apology: the media player at rest is
a dot note (`w-media-player.png`), Nothing X with no device is one round `+` (`b-app-nothingx.png`),
and a search with no matches skips the empty screen and moves the "Search with…" hand-off to the
top (`search-3-zzqx.png`).

Check: every state the feature can be in (empty, loading, denied permission, no data) has a
drawing or a next action, never only a sentence.

## Step 7. Subtract

**Read.** Before calling a design done, remove one thing: a label the drawing already says, a
second colour, a border, a setting. Keep removing while the job still gets done. This is the same
test as the ladder, applied inside the screen.

Check: you removed at least one element and the screen still does its job; note what went.
