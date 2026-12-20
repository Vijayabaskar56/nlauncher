import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { afterEach, test } from '@e2e-dev/mobile';
import type { Device } from '@e2e-dev/mobile';
import type { App, Screen } from 'e2e';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import {
  emulatorShell,
  goHome,
  grantBind,
  launcherWidgetIds,
  openSearch,
  openSearchButton,
  pushToEmulator,
  searchField,
  startFresh,
  startHome,
  pickAppWidget,
} from './helpers';

const DOWNLOAD_DIR = '/sdcard/Download';
const SEARCH_WIDGET = 'Chrome search';
const RESTORE_FILE = `backup-restore-${Date.now()}.json`;
const REFUSED_FILE = 'notes.json';
const RESTORE_DOCUMENT = JSON.stringify({
  format: 'nlauncher-backup',
  formatVersion: 1,
  createdAtMs: Date.now(),
  appVersion: '0.1.0',
  settings: { home: { showClock: false } },
});
const BARE_DOCUMENT = JSON.stringify({ home: { showClock: false } });

const tempDirs: string[] = [];
const deviceFiles: string[] = [];

afterEach(() => {
  for (const remote of deviceFiles.splice(0)) emulatorShell('rm', '-f', remote);
  for (const dir of tempDirs.splice(0)) rmSync(dir, { recursive: true, force: true });
});

// The clock reads as one phrase, "<time>, <date>"; the weekday is the part a test can know.
function clock(screen: Screen) {
  return screen.getByLabel(emulatorShell('date', '+%A').trim(), { exact: false });
}

/** Writes a fixture locally and copies it to the emulator's Downloads folder. */
function pushFixture(name: string, document: string): string {
  const dir = mkdtempSync(join(tmpdir(), 'nlauncher-backup-'));
  tempDirs.push(dir);
  const local = join(dir, name);
  writeFileSync(local, document, 'utf8');
  const remote = `${DOWNLOAD_DIR}/${name}`;
  pushToEmulator(local, remote);
  deviceFiles.push(remote);
  return remote;
}

async function openBackupSection(screen: Screen): Promise<void> {
  await searchField(screen).fill('backup');
  await screen.getByText('Launcher backup').tap();
  await expect(screen.getByRole('heading', 'Backup')).toBeVisible();
}

async function waitForPicker(device: Device): Promise<void> {
  await expect.poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 }).not.toBe(APP_ID);
}

async function waitForLauncher(device: Device): Promise<void> {
  await expect.poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 }).toBe(APP_ID);
}

/** Taps Save in DocumentsUI and returns the backup's file name from the snackbar. */
async function saveBackup(screen: Screen, device: Device): Promise<string> {
  await screen.getByText('Save to a file').tap();
  await waitForPicker(device);
  const saveButton = screen.getByText(/^save$/i);
  await expect(saveButton).toBeVisible({ timeout: 15_000 });
  await saveButton.tap();
  await waitForLauncher(device);

  const snackbar = screen.getByText(/^Saved nlauncher-backup-/);
  await expect(snackbar).toBeVisible({ timeout: 15_000 });
  const fileName = ((await snackbar.textContent()) ?? '').replace(/^Saved\s+/, '').trim();
  expect(fileName).toMatch(/^nlauncher-backup-.*\.json$/);
  deviceFiles.push(`${DOWNLOAD_DIR}/${fileName}`);
  return fileName;
}

/** Opens DocumentsUI and picks a file in Downloads, browsing there first if the picker starts elsewhere. */
async function openBackupFile(screen: Screen, device: Device, fileName: string): Promise<void> {
  await screen.getByText('Restore from a file').tap();
  await waitForPicker(device);
  await expect(screen.getByLabel('Show roots')).toBeVisible({ timeout: 15_000 });
  // The picker reopens the folder it used last, often Downloads already. Picking the root that is
  // already open leaves the drawer over the list, so go through the drawer only when needed.
  // Backup names go down to the minute, so an earlier save can share the name; the picker lists the
  // newest first.
  const file = screen.getByText(fileName).first();
  const listed = await file.waitFor({ timeout: 5_000 }).then(
    () => true,
    () => false,
  );
  if (!listed) {
    await screen.getByLabel('Show roots').tap();
    const drawerTitle = screen.getByText('Open from');
    await expect(drawerTitle).toBeVisible({ timeout: 15_000 });
    // The toolbar title can also read "Downloads"; the root is the last match, inside the drawer.
    // Let the drawer finish sliding in, and tap the row again if the first tap landed mid-animation.
    await new Promise((resolve) => setTimeout(resolve, 500));
    await screen.getByText('Downloads').last().tap();
    await new Promise((resolve) => setTimeout(resolve, 500));
    if (await drawerTitle.isVisible()) await screen.getByText('Downloads').last().tap();
    await expect(drawerTitle).toHaveCount(0, { timeout: 15_000 });
  }
  // Downloads keeps files from earlier runs; the fixture can sit below the fold.
  await screen.scrollUntilVisible(file, { direction: 'down', timeout: 10_000 });
  await expect(file).toBeVisible({ timeout: 15_000 });
  await file.tap();
  await expect.poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 }).toBe(APP_ID);
}

/** Adds Chrome's search widget from settings and returns to Search. */
async function addSearchWidget(app: App, screen: Screen): Promise<void> {
  grantBind();
  await searchField(screen).fill('widgets');
  await screen.getByText('Widgets').tap();
  await expect(screen.getByText('Add widget')).toBeVisible();
  await screen.getByText('Add widget').tap();
  await pickAppWidget(screen, 'Chrome', /^Chrome search/);
  await expect(screen.getByLabel(`Remove ${SEARCH_WIDGET}`)).toBeVisible();
  await app.back();
}

test('searching "backup" opens the backup section', async ({ app, screen }) => {
  await startFresh(app, screen);
  await openBackupSection(screen);
  await expect(screen.getByText('Save to a file')).toBeVisible();
});

test('cancelling the save picker leaves no saved message', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await openBackupSection(screen);
  await expect(screen.getByText('Save to a file')).toBeVisible();
  await screen.getByText('Save to a file').tap();
  await waitForPicker(device);

  await device.back();
  await waitForLauncher(device);
  await expect(screen.getByText(/^Saved nlauncher-backup-/)).toHaveCount(0);
});

test('saving writes a backup file the folder then lists', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await openBackupSection(screen);
  await expect(screen.getByText('Save to a file')).toBeVisible();

  const fileName = await saveBackup(screen, device);
  expect(emulatorShell('ls', DOWNLOAD_DIR)).toContain(fileName);
});

test('a restore asks first, then replaces the settings', async ({ app, device, screen }) => {
  pushFixture(RESTORE_FILE, RESTORE_DOCUMENT);
  await startHome(app, device, screen);
  const homeClock = clock(screen);
  await expect(homeClock).toBeVisible();

  await openSearch(screen);
  await openBackupSection(screen);
  await openBackupFile(screen, device, RESTORE_FILE);
  await expect(screen.getByText('Restore this backup?')).toBeVisible({ timeout: 15_000 });
  await expect(screen.getByText(/default settings/)).toBeVisible();
  await screen.getByText('Cancel').tap();
  await expect(screen.getByText('Restore this backup?')).toHaveCount(0);

  // The backup file picker stops the launcher, which closes Search; Back from Settings lands on Home.
  await app.back();
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(homeClock).toBeVisible();
  await openSearch(screen);
  await expect(screen.getByRole('heading', 'Applications')).toBeVisible();

  await openBackupSection(screen);
  await openBackupFile(screen, device, RESTORE_FILE);
  await expect(screen.getByText('Restore this backup?')).toBeVisible({ timeout: 15_000 });
  await screen.getByText('Replace').tap();
  await expect(screen.getByText('Settings restored')).toBeVisible({ timeout: 15_000 });

  await app.back();
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(homeClock).toHaveCount(0);
  await openSearch(screen);
  await expect(screen.getByRole('heading', 'Applications')).toBeVisible();
  await expect(homeClock).toHaveCount(0);

  await app.restart();
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(homeClock).toHaveCount(0);
  await openSearch(screen);
  await expect(screen.getByRole('heading', 'Applications')).toBeVisible();
  await expect(homeClock).toHaveCount(0);
});

test('a bare settings document is refused and changes nothing', async ({ app, device, screen }) => {
  pushFixture(REFUSED_FILE, BARE_DOCUMENT);
  await startHome(app, device, screen);
  const homeClock = clock(screen);
  await expect(homeClock).toBeVisible();

  await openSearch(screen);
  await openBackupSection(screen);
  await openBackupFile(screen, device, REFUSED_FILE);
  await expect(screen.getByText('That file is not a launcher backup')).toBeVisible({ timeout: 15_000 });
  await expect(screen.getByText('Restore this backup?')).toHaveCount(0);

  await app.back();
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(homeClock).toBeVisible();
  await openSearch(screen);
  await expect(screen.getByRole('heading', 'Applications')).toBeVisible();
  await goHome(app, screen);
  await expect(homeClock).toBeVisible();
});

test('a saved widget comes back on Home after a restore', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await addSearchWidget(app, screen);
  await goHome(app, screen);
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();
  expect(launcherWidgetIds()).toBe(1);

  await openSearch(screen);
  await openBackupSection(screen);
  const fileName = await saveBackup(screen, device);

  await app.back();
  await openSearch(screen);
  await searchField(screen).fill('widgets');
  await screen.getByText('Widgets').tap();
  await screen.getByLabel(`Remove ${SEARCH_WIDGET}`).tap();
  await expect(screen.getByText('No widgets on the home pages yet')).toBeVisible();
  await app.back();
  await goHome(app, screen);
  await expect(screen.getByLabel(SEARCH_WIDGET)).toHaveCount(0);
  expect(launcherWidgetIds()).toBe(0);

  await openSearch(screen);
  await openBackupSection(screen);
  await openBackupFile(screen, device, fileName);
  await expect(screen.getByText('Restore this backup?')).toBeVisible({ timeout: 15_000 });
  await screen.getByText('Replace').tap();
  await expect(screen.getByText('Settings restored')).toBeVisible({ timeout: 15_000 });

  await app.back();
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();
  expect(launcherWidgetIds()).toBe(1);
});
