import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { dismissClipboardPreview, nothingMatches, searchField, startFresh } from './helpers';

const CHROME = 'com.android.chrome';

// The launch button names what the top result does: "Copy <answer>" for an answer row.
test('a sum shows its answer first and copies it', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('12*4');
  await expect(screen.getByText('12 × 4')).toBeVisible();
  await screen.getByRole('button', 'Copy 48').tap();
  // The clipboard preview lands where the bottom search pill is; clear it before touching the pill.
  await dismissClipboardPreview(screen);

  // The Android 16 emulator has no shell command for the clipboard, so paste it back.
  await searchField(screen).fill('');
  await searchField(screen).longPress();
  await screen.getByText('Paste').tap();
  await expect(screen.getByRole('button', 'Search Google for 48')).toBeVisible();
});

test('a long press on an answer offers only to copy it', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('12*4');
  await screen.getByText('12 × 4').longPress();
  await expect(screen.getByText('Copy')).toBeVisible();
  await expect(screen.getByText('Open')).toHaveCount(0);
  await screen.getByText('Copy').tap();
  await expect(screen.getByRole('button', 'Copy 48')).toBeVisible();
});

test('a unit conversion shows its answer first', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('12 in in cm');
  await expect(screen.getByText('12 in')).toBeVisible();
  await expect(screen.getByRole('button', 'Copy 30.48 cm')).toBeVisible();
});

test('an app still leads when its name is typed', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
  await expect(screen.getByText('Web search')).toBeVisible();
});

test('the web search row opens the browser', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('qxzvjw');
  await nothingMatches(screen, 'qxzvjw').tap();
  await expect.poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 }).toBe(CHROME);
});

test('a prefix picks the site to search', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('yt qxzvjw');
  await expect(screen.getByRole('button', 'Search YouTube for qxzvjw')).toBeVisible();
});

test('a typed address opens in the browser', async ({ app, device, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('example.com');
  await expect(screen.getByText('Link')).toBeVisible();
  await screen.getByRole('button', 'Open example.com').tap();
  await expect.poll(async () => (await device.foregroundApp()).bundleId, { timeout: 15_000 }).toBe(CHROME);
});
