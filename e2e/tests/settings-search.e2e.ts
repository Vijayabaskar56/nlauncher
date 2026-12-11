import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { removeTasksOf, searchField, startFresh } from './helpers';

test('"wifi" opens the phone\'s Wi-Fi settings', async ({ app, device, screen }) => {
  removeTasksOf('com.android.settings');
  await startFresh(app, screen);
  await searchField(screen).fill('wifi');
  // Wait for the results of the whole query before a tap that leaves the app;
  // tapping mid-update trips agent-device's "tap escaped the app" check.
  await expect(screen.getByRole('button', 'Open Turn Wi-Fi on or off')).toBeVisible();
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
