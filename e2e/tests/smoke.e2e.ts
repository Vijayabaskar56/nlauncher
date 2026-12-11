import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { rowTitle, searchField, startFresh } from './helpers';

test('typing "chrome" finds Chrome and opens it', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('chrome');
  const chrome = rowTitle(screen, 'Chrome');
  await expect(chrome).toBeVisible();
  await chrome.tap();
  await expect.poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 }).toBe('com.android.chrome');
});
