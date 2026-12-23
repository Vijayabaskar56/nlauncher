import { afterEach, test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorShell, openSearch, searchField, startFresh, WEB_ROW } from './helpers';

// Android hands app shortcuts only to the Home app, so this test takes the role.
const LAUNCHER = `${APP_ID}/com.vijayabaskar.nlauncher.LauncherActivity`;
const PIXEL_LAUNCHER = 'com.google.android.apps.nexuslauncher/.NexusLauncherActivity';

function giveHomeRoleBack(): void {
  emulatorShell('cmd', 'package', 'set-home-activity', PIXEL_LAUNCHER);
}

// Runs even when the test fails or times out, which can skip its finally.
afterEach(() => {
  giveHomeRoleBack();
});

test('a shortcut appears in search while the launcher is the Home app', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('tab');
  // The web row shows once the results for the whole query are in.
  await expect(screen.getByText(WEB_ROW).first()).toBeVisible();
  await expect(screen.getByText('New tab')).toHaveCount(0);
  try {
    emulatorShell('cmd', 'package', 'set-home-activity', LAUNCHER);
    await app.restart();
    await openSearch(screen);
    await searchField(screen).fill('tab');
    await expect(screen.getByText('New tab')).toBeVisible();
    await expect(screen.getByText('Shortcuts').first()).toBeVisible();
  } finally {
    giveHomeRoleBack();
  }
});
