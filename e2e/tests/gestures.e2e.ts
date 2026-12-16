import { afterEach, test } from '@e2e-dev/mobile';
import type { Screen } from 'e2e';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorShell, focusedWindow, searchField, startFresh, startHome } from './helpers';

// After a fresh start the defaults apply on Home: a swipe down opens notifications and a long
// press on empty space opens the Home menu, which holds Settings.

const SHADE = 'NotificationShade';
// Comfortably past the 72dp pull threshold at any emulator density.
const PULL_DURATION_MS = 400;
// A gesture that must not fire gets this long to show it did not.
const SETTLE_MS = 1_500;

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
  test.skip('waits on the Home grid UI');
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
  test.skip('waits on the Home grid UI');
  await startHome(app, device, screen);
  const point = { x: '50%', y: '50%' };
  await screen.swipe({ from: point, to: point, duration: 900 });
  await expect(screen.getByText('Settings')).toBeVisible();

  await screen.getByText('Settings').tap();
  await expect(screen.getByText('Appearance')).toBeVisible();
});

test('with a query typed, a pull down only scrolls', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('zzq');
  await expect(screen.getByText('Web search')).toBeVisible();

  await screen.swipe({ from: { x: '50%', y: '25%' }, to: { x: '50%', y: '50%' }, duration: PULL_DURATION_MS });
  await pause(SETTLE_MS);

  expect(focusedWindow()).toContain(APP_ID);
  await expect(screen.getByText('Web search')).toBeVisible();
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
