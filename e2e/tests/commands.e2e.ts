import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { dismissClipboardPreview, emulatorShell, goHome, nothingMatches, openSearch, searchField, startFresh, WEB_ROW } from './helpers';

const CHROME = 'com.android.chrome';
// Searches shown before the currency test gives up on the ECB feed.
const RATE_ATTEMPTS = 3;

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

// Currency answers need the ECB's rates, which a cleared launcher fetches once online results are
// on. The emulator usually has internet; without it there are no rates to answer with.
test('a currency conversion answers with the ECB rate date once online results are on', async ({ app, screen }) => {
  test.skip(!hasInternet(), 'the emulator has no validated internet connection, so no rates can be fetched');
  await startFresh(app, screen);
  await searchField(screen).fill('search engine');
  await screen.getByText('Launcher search').tap();
  await expect(screen.getByRole('heading', 'Search')).toBeVisible();
  const onlineResults = screen.getByText('Online results');
  await screen.scrollUntilVisible(onlineResults);
  await onlineResults.tap();
  // The online sources stop asking for the switch once it is on.
  await expect(screen.getByText('Turn on online results to use it')).toHaveCount(0);

  await app.back();
  await searchField(screen).fill('10 usd to eur');
  // On a slow link the feed can outlast the launcher's 10 s request cap, and a failed refresh is
  // retried only when Search shows again, so show it again a few times before failing.
  const answer = screen.getByText('10 USD');
  for (let attempt = 1; attempt < RATE_ATTEMPTS; attempt++) {
    const answered = await answer.waitFor({ timeout: 15_000 }).then(
      () => true,
      () => false,
    );
    if (answered) break;
    await goHome(app, screen);
    await openSearch(screen);
    await searchField(screen).fill('10 usd to eur');
  }
  await expect(answer).toBeVisible({ timeout: 15_000 });
  await expect(screen.getByText(/ECB rate, /)).toBeVisible();
  await expect(screen.getByText(/^1 USD = [0-9.]+ EUR/)).toBeVisible();
});

test('an app still leads when its name is typed', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
  await expect(screen.getByText(WEB_ROW).first()).toBeVisible();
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

/** Whether Android has validated that the active network reaches the internet. */
function hasInternet(): boolean {
  return /\bVALIDATED\b/.test(emulatorShell('dumpsys', 'connectivity'));
}
