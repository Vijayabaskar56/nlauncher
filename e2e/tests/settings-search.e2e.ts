import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorShell, openSearch, searchField, startFresh } from './helpers';

test('"wifi" opens the phone\'s Wi-Fi settings', async ({ app, device, screen }) => {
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

// The Settings app keeps one task. A second page opens on top of the first, and
// asking for the first again must show it, not the task as it was left.
test('a settings page opened again shows that page, not the last one', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  // The bar's "Open <title>" button names the top result. Wi-Fi leads its query once picked.
  const visits = [
    ['wifi', 'Wi-Fi', 'Open Turn Wi-Fi on or off'],
    ['battery', 'Battery', 'Open Battery'],
    ['wifi', 'Wi-Fi', 'Open Wi-Fi'],
  ] as const;
  for (const [query, row, topResult] of visits) {
    await app.open();
    await openSearch(screen);
    await searchField(screen).fill(query);
    await expect(screen.getByRole('button', topResult)).toBeVisible();
    await screen.getByText(row).tap();
    await expect
      .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
      .toBe('com.android.settings');
  }
  await expect.poll(() => resumedActivity(), { timeout: 10_000 }).toContain('Wifi');
});

function resumedActivity(): string {
  const dump = emulatorShell('dumpsys', 'activity', 'activities');
  return /topResumedActivity=.* u\d+ (\S+) /.exec(dump)?.[1] ?? '';
}
