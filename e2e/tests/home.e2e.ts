import { afterEach, test } from '@e2e-dev/mobile';
import type { App, Screen } from 'e2e';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import {
  emulatorShell,
  goHome,
  grantBind,
  imeShown,
  openSearch,
  openSearchButton,
  rowTitle,
  searchField,
  startFresh,
  startHome,
  pickAppWidget,
} from './helpers';

const LAUNCHER = `${APP_ID}/com.vijayabaskar.nlauncher.LauncherActivity`;
const PIXEL_LAUNCHER = 'com.google.android.apps.nexuslauncher/.NexusLauncherActivity';
const SEARCH_WIDGET = 'Chrome search';

// The clock reads as one phrase, "<time>, <date>"; the weekday is the part a test can know.
function weekday(): string {
  return emulatorShell('date', '+%A').trim();
}

// The Home-key test takes the Home role; put the emulator back even if it fails.
afterEach(() => {
  emulatorShell('cmd', 'package', 'set-home-activity', PIXEL_LAUNCHER);
});

/** Long-presses empty Home space to open the Home menu. */
async function openHomeMenu(screen: Screen): Promise<void> {
  // Let a preceding pager fling finish; its scrollable consumes the touch that stops it.
  await new Promise((resolve) => setTimeout(resolve, 300));
  const point = { x: '50%', y: '45%' };
  await screen.swipe({ from: point, to: point, duration: 900 });
}

/** Adds a second Home page from the Home menu, which Home then shows, and swipes back to page 1. */
async function addPage(screen: Screen): Promise<void> {
  await openHomeMenu(screen);
  await screen.getByText('Add page').tap();
  await expect(screen.getByLabel('Page 2 of 2')).toBeVisible();
  await screen.swipe({ from: { x: '20%', y: '40%' }, to: { x: '80%', y: '40%' }, duration: 250 });
  await expect(screen.getByLabel('Page 1 of 2')).toBeVisible();
  // The indicator turns before the fling ends, and a running fling eats the next touch.
  await new Promise((resolve) => setTimeout(resolve, 300));
}

test('the launcher opens on Home with no search field or keyboard', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await expect(openSearchButton(screen)).toBeVisible();
  await expect(screen.getByLabel('Open search')).toBeVisible();
  await expect(searchField(screen)).toHaveCount(0);
  expect(await device.isKeyboardShown()).toBe(false);
});

test('the clock shows on Home and is gone once Search opens', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  const clock = screen.getByLabel(weekday(), { exact: false });
  await expect(clock).toBeVisible();

  await openSearch(screen);
  await expect(clock).toHaveCount(0);
  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
});

test('the clock is a widget: Remove takes it off Home and the picker adds it back', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  const clock = screen.getByLabel(weekday(), { exact: false });
  await clock.longPress();
  await screen.getByText('Remove').tap();
  await expect(clock).toHaveCount(0);

  await openSearch(screen);
  await searchField(screen).fill('widgets');
  await screen.getByText('Widgets').tap();
  await screen.getByText('Add widget').tap();
  // Built-in widgets lead the picker and the clock leads them; a card adds in one tap.
  await screen.getByRole('button', /^Clock, /).tap();
  await expect(screen.getByLabel('Remove Clock')).toBeVisible();
  await app.back();
  await goHome(app, screen);

  await expect(clock).toBeVisible();
});

test('Open search shows the field with the keyboard up', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);
  await expect(searchField(screen)).toBeVisible();
  await expect.poll(imeShown, { timeout: 5_000 }).toBe(true);
});

test('Back returns from Search to Home with the keyboard hidden', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);
  await expect.poll(imeShown, { timeout: 5_000 }).toBe(true);
  await app.back();

  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(searchField(screen)).toHaveCount(0);
  await expect.poll(imeShown, { timeout: 5_000 }).toBe(false);
  expect(await device.isKeyboardShown()).toBe(false);
});

test('the Home key while Search is open returns to Home', async ({ app, device, screen }) => {
  emulatorShell('cmd', 'package', 'set-home-activity', LAUNCHER);
  await startFresh(app, screen);
  await expect.poll(imeShown, { timeout: 5_000 }).toBe(true);

  await device.home();

  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(searchField(screen)).toHaveCount(0);
  await expect.poll(imeShown, { timeout: 5_000 }).toBe(false);
});

test('a page swipe moves to page 2 and the indicator says "Page 2 of 2"', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await addPage(screen);

  await screen.swipe({ from: { x: '80%', y: '40%' }, to: { x: '20%', y: '40%' }, duration: 250 });

  await expect(screen.getByLabel('Page 2 of 2')).toBeVisible();
});

test('an app added to Home from search becomes a tile that launches it', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();

  await rowTitle(screen, 'Chrome').longPress();
  await screen.getByText('Add to Home').tap();
  await goHome(app, screen);

  const tile = screen.getByText('Chrome');
  await expect(tile).toBeVisible();
  await tile.tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .toBe('com.android.chrome');
});

test('a widget added on page 2 is still on page 2 after a restart', async ({ app, device, screen }) => {
  grantBind();
  await startHome(app, device, screen);
  await addPage(screen);

  // Opened from page 1, the picker adds to page 1 until its "Page 2" chip is picked.
  await openHomeMenu(screen);
  await screen.getByText('Add widget').tap();
  await expect(screen.getByText('Add widget')).toBeVisible();
  await screen.getByText('Page 2').tap();
  await expect(screen.getByRole('button', /^Music, .*add to page 2$/)).toBeVisible();
  await pickAppWidget(screen, 'Chrome', /^Chrome search/);
  // Page 2 is the last, so this lands there whether or not Home already moved to it.
  await screen.swipe({ from: { x: '80%', y: '40%' }, to: { x: '20%', y: '40%' }, duration: 250 });
  await expect(screen.getByLabel('Page 2 of 2')).toBeVisible();
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();

  await app.restart();
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(screen.getByLabel('Page 1 of 2')).toBeVisible();
  await expect(screen.getByLabel(SEARCH_WIDGET)).toHaveCount(0);
  await screen.swipe({ from: { x: '80%', y: '40%' }, to: { x: '20%', y: '40%' }, duration: 250 });
  await expect(screen.getByLabel('Page 2 of 2')).toBeVisible();
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();
});

test('dropping an app on another makes a folder that opens, launches and closes with Back', async ({
  app,
  device,
  screen,
}) => {
  await startHome(app, device, screen);
  for (const label of ['Chrome', 'Files']) {
    await openSearch(screen);
    await searchField(screen).fill(label);
    await rowTitle(screen, label).longPress();
    await screen.getByText('Add to Home').tap();
    await goHome(app, screen);
  }

  await screen.getByText('Chrome').dragTo(screen.getByText('Files'));
  // A folder with no title shows "Folder".
  const folder = screen.getByLabel('Folder');
  await expect(folder).toBeVisible();
  await folder.tap();
  await expect(screen.getByText('Chrome')).toBeVisible();
  await expect(screen.getByText('Files')).toBeVisible();
  await app.back();
  await expect(screen.getByText('Chrome')).toHaveCount(0);

  await folder.tap();
  await screen.getByText('Chrome').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .toBe('com.android.chrome');
});
