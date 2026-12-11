import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { removeTasksOf, searchField, startFresh } from './helpers';

test('"wifi" opens the phone\'s Wi-Fi settings', async ({ app, device, screen }) => {
  removeTasksOf('com.android.settings');
  await startFresh(app, screen);
  await searchField(screen).fill('wifi');
  // Results re-rank as the query grows; wait for the final list so the row
  // does not move under the tap. "wifi" lists exactly three Wi-Fi pages.
  await expect(screen.getByText('Setting')).toHaveCount(3);
  await expect(screen.getByText('Wi-Fi preferences')).toBeVisible();
  await screen.getByText('Wi-Fi').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .toBe('com.android.settings');
});

test('"icon pack" opens the launcher\'s own icon settings', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('icon pack');
  await screen.getByText('Launcher icons').tap();
  await expect(screen.getByRole('heading', 'Icons')).toBeVisible();
  expect((await device.foregroundApp()).bundleId).toBe(APP_ID);
});
