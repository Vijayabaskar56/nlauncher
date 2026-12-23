import { afterEach, test } from '@e2e-dev/mobile';
import type { Screen } from 'e2e';
import { expect } from 'e2e';
import { browseApp, emulatorShell, letterHeading, openSearch, removeTasksOf, rowTitle, searchField, startFresh } from './helpers';

// The emulator ships with only eight launcher apps. The dial test borrows a few switched-off
// system apps so the list is long enough to move, and the hook puts them back afterwards.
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

test('dragging down the right edge moves the list down its letters, and up moves it back', async ({ app, screen }) => {
  for (const pkg of BORROWED_APPS) {
    if (!wasDisabled(pkg)) continue;
    emulatorShell('pm', 'enable', pkg);
    enabledApps.push(pkg);
  }
  await startFresh(app, screen);
  await expect(screen.getByRole('button', 'Jump to S')).toHaveCount(1);
  await expect(browseApp(screen, 'Calendar')).toBeVisible();

  // The finger's height is the letter: the foot of the list is its last one, the head its first.
  await screen.swipe({ from: { x: '98%', y: '45%' }, to: { x: '98%', y: '80%' }, duration: 900 });
  await expect(browseApp(screen, 'Calendar')).toHaveCount(0, { timeout: 5_000 });

  await screen.swipe({ from: { x: '98%', y: '45%' }, to: { x: '98%', y: '12%' }, duration: 900 });
  await expect(browseApp(screen, 'Calendar')).toBeVisible({ timeout: 5_000 });
});

test('the Z to A app list order setting reverses the app list', async ({ app, screen }) => {
  await startFresh(app, screen);
  await expect(browseApp(screen, 'Chrome')).toBeVisible();
  await expect(browseApp(screen, 'Files')).toBeVisible();
  expect(await top(await browseApp(screen, 'Chrome').boundingBox())).toBeLessThan(
    await top(await browseApp(screen, 'Files').boundingBox()),
  );

  await openSearchSettings(screen);
  await tapText(screen, 'Z→A');
  await app.back();
  await expect(screen.getByRole('heading', 'Search')).toHaveCount(0);
  await searchField(screen).fill('');
  // Two near the top of the reversed list, so other apps on the emulator can't push them off screen.
  await expect(browseApp(screen, 'Settings')).toBeVisible();
  await expect(browseApp(screen, 'Photos')).toBeVisible();
  expect(await top(await browseApp(screen, 'Settings').boundingBox())).toBeLessThan(
    await top(await browseApp(screen, 'Photos').boundingBox()),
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
  // On the shelf and again in the list.
  await expect(browseApp(screen, 'Chrome')).toHaveCount(2);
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
  await expect(browseApp(screen, 'Chrome')).toHaveCount(1);
});
