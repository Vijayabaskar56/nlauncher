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
 * bounds to the 48 dp minimum, so the tool's boxes for the small 16 dp rows overlap and are
 * sliced; the last letter's box stays centred on its row, so we step back from it by row height.
 */
async function tapRailLetter(screen: Screen, index: number, count: number): Promise<void> {
  const letters = ['C', 'E', 'F', 'G', 'M', 'P', 'S', 'Y'];
  const box = await screen.getByRole('button', `Jump to ${letters[letters.length - 1]}`).boundingBox();
  const first = await screen.getByRole('button', 'Jump to C').boundingBox();
  if (!box || !first) throw new Error('The alphabet rail has no bounds on screen');
  const rowHeight = first.height;
  await screen.tapAt({
    x: box.x + box.width / 2,
    y: box.y + box.height / 2 - (count - 1 - index) * rowHeight,
  });
}

test('the alphabet rail appears with 10+ apps and jumps to a letter', async ({ app, screen }) => {
  for (const pkg of BORROWED_APPS) {
    if (!wasDisabled(pkg)) continue;
    emulatorShell('pm', 'enable', pkg);
    enabledApps.push(pkg);
  }
  await startFresh(app, screen);
  await expect(screen.getByText('Applications')).toBeVisible();
  const jumpToS = screen.getByRole('button', 'Jump to S');
  await expect(jumpToS).toBeVisible();
  // Before the jump only the action bar's Settings glyph is there; the S row is below the fold.
  await expect(rowTitle(screen, 'Settings')).toHaveCount(1);

  await tapRailLetter(screen, 6, 8);
  // The S row joins the glyph once the rail scrolls to it.
  await expect(rowTitle(screen, 'Settings')).toHaveCount(2, { timeout: 5_000 });
  await expect(rowTitle(screen, 'Chrome')).toHaveCount(0);
  await tapRailLetter(screen, 0, 8);
  await expect(rowTitle(screen, 'Settings')).toHaveCount(1, { timeout: 5_000 });
  await expect(rowTitle(screen, 'Chrome')).toBeVisible();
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
  // Listed under Recent and again under Applications.
  await expect(rowTitle(screen, 'Chrome')).toHaveCount(2);
});

test('turning Learn from my usage off stops reordering search results', async ({ app, device, screen }) => {
  removeTasksOf('com.android.settings');
  await startFresh(app, screen);
  await searchField(screen).fill('se');
  await expect(screen.getByRole('button', 'Open Settings')).toBeVisible();
  await removeTasksOf('com.android.settings');
  await rowTitle(screen, 'Security').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .not.toBe('com.vijayabaskar.nlauncher.debug');

  await app.open();
  await openSearch(screen);
  await searchField(screen).fill('se');
  await expect(screen.getByRole('button', 'Open Security')).toBeVisible();

  await openSearchSettings(screen);
  await screen.getByText('Learn from my usage').tap();
  await app.back();
  await searchField(screen).fill('se');
  await expect(screen.getByRole('button', 'Open Settings')).toBeVisible();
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
  await screen.getByText('Clear learned history').tap();
  await screen.getByText('Clear', { exact: true }).tap();
  await app.back();
  await searchField(screen).fill('');
  await expect(screen.getByText('Recent')).toHaveCount(0);
  await expect(rowTitle(screen, 'Chrome')).toHaveCount(1);
});
