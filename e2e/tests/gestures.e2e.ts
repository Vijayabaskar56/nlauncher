import { afterEach, test } from '@e2e-dev/mobile';
import type { Screen } from 'e2e';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorShell, focusedWindow, openSearchButton, searchField, startFresh, startHome } from './helpers';

// After a fresh start the defaults apply on Home: a swipe down opens notifications and a long
// press on empty space opens the Home menu, which holds Settings.

const SHADE = 'NotificationShade';
// Comfortably past the 72dp pull threshold at any emulator density.
const PULL_DURATION_MS = 400;
// A gesture that must not fire gets this long to show it did not.
const SETTLE_MS = 1_500;
// One pull on Search's results: past the 20% of the height that closes Search, even after
// touch slop, and quick enough to count as a flick as well.
const SEARCH_PULL = { from: { x: '50%', y: '25%' }, to: { x: '50%', y: '60%' }, duration: PULL_DURATION_MS } as const;

// Runs even when the test fails, so the shade never stays over the next test.
afterEach(() => {
  emulatorShell('cmd', 'statusbar', 'collapse');
});

// The clock reads as one phrase, "<time>, <date>"; the weekday is the part a test can know.
function clock(screen: Screen) {
  return screen.getByLabel(emulatorShell('date', '+%A').trim(), { exact: false });
}

function pause(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

test('a swipe down from the top of Home opens the notification shade', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  const box = await clock(screen).boundingBox();
  if (!box) throw new Error('The clock has no bounds on screen');
  const x = box.x + box.width / 2;
  const y = box.y + box.height / 2;

  await screen.swipe({ from: { x, y }, to: { x, y: y + box.height * 3 }, duration: PULL_DURATION_MS });

  await expect.poll(focusedWindow, { timeout: 5_000 }).toContain(SHADE);
});

test('a long press on empty Home space opens the Home menu, whose Settings opens launcher settings', async ({
  app,
  device,
  screen,
}) => {
  await startHome(app, device, screen);
  const point = { x: '50%', y: '50%' };
  await screen.swipe({ from: point, to: point, duration: 900 });
  await expect(screen.getByText('Settings')).toBeVisible();

  await screen.getByText('Settings').tap();
  await expect(screen.getByText('Appearance')).toBeVisible();
});

test('double tap set to Open launcher settings opens Settings from Home', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  const point = { x: '50%', y: '50%' };
  // The Home menu's Settings, then Settings → Gestures → Double tap.
  await screen.swipe({ from: point, to: point, duration: 900 });
  await screen.getByText('Settings').tap();
  await screen.getByText('Gestures').tap();
  // Both sit low: the row near the Settings pill, the action last in its sheet.
  const doubleTap = screen.getByText('Double tap');
  await screen.scrollUntilVisible(doubleTap, { direction: 'down', timeout: 10_000 });
  await doubleTap.tap();
  const openSettings = screen.getByText('Open launcher settings');
  await screen.scrollUntilVisible(openSettings, { direction: 'down', timeout: 10_000 });
  await openSettings.tap();
  await expect(screen.getByText('Open launcher settings · on empty space')).toBeVisible({ timeout: 5_000 });

  // Back from the Gestures page, then out of Settings onto Home.
  await app.back();
  await expect(screen.getByText('Appearance')).toBeVisible();
  await app.back();
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 10_000 });
  await expect(screen.getByText('Appearance')).toHaveCount(0, { timeout: 5_000 });

  await screen.doubleTapAt(point);

  await expect(screen.getByText('Appearance')).toBeVisible({ timeout: 5_000 });
});

test('with a query typed, a pull down on results resting at their top closes Search', async ({ app, screen }) => {
  await startFresh(app, screen);
  // Only the web rows match, so the list is short and already at its top.
  await searchField(screen).fill('zzq');
  await expect(screen.getByText('Web search')).toBeVisible();

  await screen.swipe(SEARCH_PULL);

  await expect(openSearchButton(screen)).toBeVisible({ timeout: 5_000 });
  await expect(searchField(screen)).toHaveCount(0, { timeout: 5_000 });
});

test('with a query typed, a pull down on a list scrolled from its top scrolls it and leaves Search open', async ({
  app,
  screen,
}) => {
  await startFresh(app, screen);
  // Most apps and settings pages hold an "e", and matches rest at the bottom with the best
  // last, so the list starts far from its top.
  await searchField(screen).fill('e');
  await pause(SETTLE_MS);

  // The same pull that closes Search over a list at its top: here the list spends it scrolling.
  await screen.swipe(SEARCH_PULL);
  await pause(SETTLE_MS);

  expect(focusedWindow()).toContain(APP_ID);
  await expect(searchField(screen)).toBeVisible();
  await expect(openSearchButton(screen)).toHaveCount(0);
});

test('a sideways swipe across a row does not open it', async ({ app, screen }) => {
  await startFresh(app, screen);
  const row = await screen.getByText('Files').boundingBox();
  if (!row) throw new Error('The Files row has no bounds on screen');
  const y = row.y + row.height / 2;

  await screen.swipe({ from: { x: '85%', y }, to: { x: '20%', y }, duration: 250 });
  await pause(SETTLE_MS);

  expect(focusedWindow()).toContain(APP_ID);
});
