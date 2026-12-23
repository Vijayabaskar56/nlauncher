import { afterEach, test } from '@e2e-dev/mobile';
import type { Screen } from 'e2e';
import { expect } from 'e2e';
import { emulatorShell, openSearch, removeTasksOf, rowTitle, searchField, startFresh } from './helpers';

// The emulator ships with only eight launcher apps. The rail test borrows a few switched-off
// system apps to clear its 10-app threshold, and the hook puts them back afterwards.
const BORROWED_APPS = [
  'com.google.android.calendar',
  'com.google.android.deskclock',
  'com.google.android.contacts',
  'com.google.android.gm',
  'com.google.android.apps.maps',
  'com.google.android.apps.photos',
  'com.google.android.youtube',
  'com.android.camera2',
];
let enabledApps: string[] = [];

function wasDisabled(pkg: string): boolean {
  return emulatorShell('pm', 'list', 'packages', '-d').split('\n').some((line) => line.trim() === `package:${pkg}`);
}

afterEach(() => {
  for (const pkg of enabledApps) emulatorShell('pm', 'disable-user', pkg);
  enabledApps = [];
});

async function openSearchSettings(screen: Screen): Promise<void> {
  await searchField(screen).fill('search engine');
  await screen.getByText('Launcher search').tap();
  await expect(screen.getByRole('heading', 'Search')).toBeVisible();
  await expect(screen.getByText('All apps order')).toBeVisible();
}

async function tapText(screen: Screen, label: string): Promise<void> {
  const box = await screen.getByText(label).boundingBox();
  if (!box) throw new Error(`"${label}" has no bounds on screen`);
  await screen.tapAt({ x: box.x + box.width / 2, y: box.y + box.height / 2 });
}

async function top(row: { y: number } | null): Promise<number> {
  if (!row) throw new Error('The row has no bounds on screen');
  return row.y;
}

/**
 * Taps a rail letter at its visible position. Compose expands each letter's accessible touch
 * bounds to the 48 dp minimum, so the tool's boxes for the small rows overlap and are sliced; the
 * last letter's box stays centred on its row, so we step back from it by row height. The letter set
 * depends on which apps are installed, so read it from the rail instead of hardcoding one.
 */
async function tapRailLetter(screen: Screen, letter: string): Promise<void> {
  const names = await screen.getByRole('button').allTextContents();
  const letters = names
    .filter((name) => name.startsWith('Jump to '))
    .map((name) => name.slice('Jump to '.length));
  const index = letters.indexOf(letter);
  if (index < 0) throw new Error(`The rail has no ${letter} letter`);
  const last = await screen.getByRole('button', `Jump to ${letters[letters.length - 1]}`).boundingBox();
  const first = await screen.getByRole('button', `Jump to ${letters[0]}`).boundingBox();
  if (!last || !first) throw new Error('The alphabet rail has no bounds on screen');
  await screen.tapAt({
    x: last.x + last.width / 2,
    y: last.y + last.height / 2 - (letters.length - 1 - index) * first.height,
  });
}

test('the alphabet rail appears with 10+ apps and jumps to a letter', async ({ app, screen }) => {
  for (const pkg of BORROWED_APPS) {
    if (!wasDisabled(pkg)) continue;
    emulatorShell('pm', 'enable', pkg);
    enabledApps.push(pkg);
  }
  await startFresh(app, screen);
  await expect(screen.getByRole('heading', 'Apps')).toBeVisible();
  const jumpToS = screen.getByRole('button', 'Jump to S');
  await expect(jumpToS).toBeVisible();
  // The S row is below the fold until the rail jumps to it.
  await expect(rowTitle(screen, 'Settings')).toHaveCount(0);

  await tapRailLetter(screen, 'S');
  await expect(rowTitle(screen, 'Settings')).toHaveCount(1, { timeout: 5_000 });
  // The first C row. With few apps the jump ends a screen from the top, where Chrome still shows.
  await expect(rowTitle(screen, 'Calendar')).toHaveCount(0);
  await tapRailLetter(screen, 'C');
  await expect(rowTitle(screen, 'Settings')).toHaveCount(0, { timeout: 5_000 });
  await expect(rowTitle(screen, 'Calendar')).toBeVisible();
});

test('the Z to A app list order setting reverses the app list', async ({ app, screen }) => {
  await startFresh(app, screen);
  await expect(rowTitle(screen, 'Chrome')).toBeVisible();
  await expect(rowTitle(screen, 'Files')).toBeVisible();
  expect(await top(await rowTitle(screen, 'Chrome').boundingBox())).toBeLessThan(
    await top(await rowTitle(screen, 'Files').boundingBox()),
  );

  await openSearchSettings(screen);
  await tapText(screen, 'Z→A');
  await app.back();
  await expect(screen.getByRole('heading', 'Search')).toHaveCount(0);
  await searchField(screen).fill('');
  await expect(rowTitle(screen, 'Files')).toBeVisible();
  expect(await top(await rowTitle(screen, 'Files').boundingBox())).toBeLessThan(
    await top(await rowTitle(screen, 'Chrome').boundingBox()),
  );
});

test('the Recent section shows a just-launched app', async ({ app, device, screen }) => {
  removeTasksOf('com.android.chrome');
  await startFresh(app, screen);
  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
  await rowTitle(screen, 'Chrome').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .toBe('com.android.chrome');

  await app.open();
  await openSearch(screen);
  await searchField(screen).fill('');
  await expect(screen.getByText('Recent')).toBeVisible();
  // Listed under Recent and again under Apps.
  await expect(rowTitle(screen, 'Chrome')).toHaveCount(2);
});

test('turning Learn from my usage off stops reordering search results', async ({ app, device, screen }) => {
  removeTasksOf('com.android.settings');
  await startFresh(app, screen);
  // Settings only: a setting never passes an app named with the query, however often it is picked.
  await searchField(screen).fill('bat');
  await expect(screen.getByRole('button', 'Open Battery')).toBeVisible();
  await removeTasksOf('com.android.settings');
  await rowTitle(screen, 'Battery Saver').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .not.toBe('com.vijayabaskar.nlauncher.debug');

  await app.open();
  await openSearch(screen);
  await searchField(screen).fill('bat');
  await expect(screen.getByRole('button', 'Open Battery Saver')).toBeVisible();

  await openSearchSettings(screen);
  await screen.getByText('Learn from my usage').tap();
  await app.back();
  await searchField(screen).fill('bat');
  await expect(screen.getByRole('button', 'Open Battery')).toBeVisible();
});

test('Clear learned history empties the Recent section', async ({ app, device, screen }) => {
  removeTasksOf('com.android.chrome');
  await startFresh(app, screen);
  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
  await rowTitle(screen, 'Chrome').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .toBe('com.android.chrome');

  await app.open();
  await openSearch(screen);
  await searchField(screen).fill('');
  await expect(screen.getByText('Recent')).toBeVisible();

  await openSearchSettings(screen);
  const clearHistory = screen.getByText('Clear learned history');
  await screen.scrollUntilVisible(clearHistory, { direction: 'down', timeout: 10_000 });
  await clearHistory.tap();
  await screen.getByText('Clear', { exact: true }).tap();
  await app.back();
  await searchField(screen).fill('');
  await expect(screen.getByText('Recent')).toHaveCount(0);
  await expect(rowTitle(screen, 'Chrome')).toHaveCount(1);
});
