import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { openSearch, removeTasksOf, rowTitle, searchField, startFresh } from './helpers';

// The bar's "Open <title>" button always names the top result.
test('a result picked for a query leads that query next time', async ({ app, device, screen }) => {
  removeTasksOf('com.android.settings');
  await startFresh(app, screen);

  await searchField(screen).fill('se');
  await expect(screen.getByRole('button', 'Open Settings')).toBeVisible();
  // Results read up from the pill, so the best match sits lowest. The pill's Settings button
  // also reads "Settings"; the list row comes first.
  const settings = await rowTitle(screen, 'Settings').first().boundingBox();
  const security = await rowTitle(screen, 'Security').boundingBox();
  expect(security!.y).toBeLessThan(settings!.y);

  await rowTitle(screen, 'Security').tap();
  await expect
    .poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 })
    .not.toBe('com.vijayabaskar.nlauncher.debug');

  // Back to the launcher without clearing its data, so the pick is remembered. It opens on Home.
  await app.open();
  await openSearch(screen);
  await searchField(screen).fill('se');
  await expect(screen.getByRole('button', 'Open Security')).toBeVisible();
});
