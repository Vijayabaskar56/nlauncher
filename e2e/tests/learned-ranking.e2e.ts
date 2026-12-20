import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { openSearch, removeTasksOf, rowTitle, searchField, startFresh } from './helpers';

// The bar's "Open <title>" button always names the top result. Settings only: a setting never
// passes an app named with the query, however often it is picked, so an app would hold it down.
test('a result picked for a query leads that query next time', async ({ app, device, screen }) => {
  removeTasksOf('com.android.settings');
  await startFresh(app, screen);

  await searchField(screen).fill('bat');
  await expect(screen.getByRole('button', 'Open Battery')).toBeVisible();
  // Results read up from the pill, so the best match sits lowest.
  const battery = await rowTitle(screen, 'Battery').first().boundingBox();
  const saver = await rowTitle(screen, 'Battery Saver').boundingBox();
  expect(saver!.y).toBeLessThan(battery!.y);

  await rowTitle(screen, 'Battery Saver').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .not.toBe('com.vijayabaskar.nlauncher.debug');

  // Back to the launcher without clearing its data, so the pick is remembered. It opens on Home.
  await app.open();
  await openSearch(screen);
  await searchField(screen).fill('bat');
  await expect(screen.getByRole('button', 'Open Battery Saver')).toBeVisible();
});

test('a picked setting still gives way to an app named with the query', async ({ app, device, screen }) => {
  removeTasksOf('com.android.settings');
  await startFresh(app, screen);

  await searchField(screen).fill('se');
  await expect(screen.getByRole('button', 'Open Settings')).toBeVisible();
  await rowTitle(screen, 'Security').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .not.toBe('com.vijayabaskar.nlauncher.debug');

  await app.open();
  await openSearch(screen);
  await searchField(screen).fill('se');
  await expect(screen.getByRole('button', 'Open Settings')).toBeVisible();
});
