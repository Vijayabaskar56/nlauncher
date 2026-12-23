import { createServer, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { execFileSync } from 'node:child_process';
import { afterEach, test } from '@e2e-dev/mobile';
import type { App, Screen } from 'e2e';
import { expect } from 'e2e';
import { APP_ID, EMULATOR } from '../e2e.config';
import { emulatorShell, openSearchButton, startFresh } from './helpers';

// Chrome playing a page's <audio> gives a real media session, with the title and artist the
// page sets through the Media Session API. The page is served from this machine over adb reverse.
const CHROME = 'com.android.chrome';
const LISTENER = `${APP_ID}/com.vijayabaskar.nlauncher.notifications.LauncherNotificationListener`;
const TITLE = 'Test Tone';
const ARTIST = 'Launcher Check';
const START_BUTTON = 'Start tone';

// The page renames the session when the card's buttons reach it, so the card shows they did.
const PAGE = `<!doctype html><html><head><meta name="viewport" content="width=device-width"><title>Media</title></head>
<body><audio id="tone" src="tone.wav" loop></audio>
<button style="font-size:40px;padding:40px" onclick="document.getElementById('tone').play()">${START_BUTTON}</button>
<script>
const named = (title) => { navigator.mediaSession.metadata = new MediaMetadata({ title, artist: '${ARTIST}' }); };
named('${TITLE}');
navigator.mediaSession.setActionHandler('nexttrack', () => named('Went Next'));
navigator.mediaSession.setActionHandler('previoustrack', () => named('Went Back'));
</script></body></html>`;

/** Ten seconds of a quiet 440 Hz tone as 8 kHz mono 16-bit PCM. */
function toneWav(): Buffer {
  const rate = 8000;
  const samples = rate * 10;
  const wav = Buffer.alloc(44 + samples * 2);
  wav.write('RIFF', 0);
  wav.writeUInt32LE(36 + samples * 2, 4);
  wav.write('WAVEfmt ', 8);
  wav.writeUInt32LE(16, 16);
  wav.writeUInt16LE(1, 20);
  wav.writeUInt16LE(1, 22);
  wav.writeUInt32LE(rate, 24);
  wav.writeUInt32LE(rate * 2, 28);
  wav.writeUInt16LE(2, 32);
  wav.writeUInt16LE(16, 34);
  wav.write('data', 36);
  wav.writeUInt32LE(samples * 2, 40);
  for (let i = 0; i < samples; i++) {
    wav.writeInt16LE(Math.round(2000 * Math.sin((2 * Math.PI * 440 * i) / rate)), 44 + i * 2);
  }
  return wav;
}

let server: Server | undefined;
let reversedPort: number | undefined;

function adb(...args: string[]): string {
  return execFileSync('adb', ['-s', EMULATOR, ...args], { encoding: 'utf8' });
}

/** Serves the page on a free port and makes it reachable from the emulator as localhost. */
async function servePage(): Promise<string> {
  const tone = toneWav();
  server = createServer((request, response) => {
    if (request.url?.startsWith('/tone.wav')) {
      response.writeHead(200, { 'Content-Type': 'audio/wav', 'Content-Length': tone.length });
      response.end(tone);
      return;
    }
    response.writeHead(200, { 'Content-Type': 'text/html' });
    response.end(PAGE);
  });
  await new Promise<void>((resolve) => server!.listen(0, '127.0.0.1', resolve));
  const port = (server.address() as AddressInfo).port;
  adb('reverse', `tcp:${port}`, `tcp:${port}`);
  reversedPort = port;
  return `http://localhost:${port}/`;
}

// Runs even when the test fails: no audio keeps playing and nothing stays forwarded.
afterEach(async () => {
  emulatorShell('am', 'force-stop', CHROME);
  emulatorShell('cmd', 'notification', 'disallow_listener', LISTENER);
  if (reversedPort !== undefined) adb('reverse', '--remove', `tcp:${reversedPort}`);
  reversedPort = undefined;
  await new Promise<void>((resolve) => (server ? server.close(() => resolve()) : resolve()));
  server = undefined;
});

/**
 * Opens the page in Chrome, starts the tone and comes back to the launcher. Chrome's first-run
 * screens show once per emulator: an account choice, then a notifications prompt a moment later.
 */
async function playInChrome(app: App, screen: Screen, url: string): Promise<void> {
  emulatorShell('am', 'start', '-a', 'android.intent.action.VIEW', '-d', url, CHROME);
  const start = screen.getByRole('button', START_BUTTON);
  const noAccount = screen.getByText('Use without an account');
  const noNotifications = screen.getByText('No thanks');

  // The first-run account choice and notifications prompt can arrive in either order.
  await expect(start.or(noAccount).or(noNotifications)).toBeVisible({ timeout: 30_000 });
  if (await noNotifications.isVisible()) await noNotifications.tap();
  if (await noAccount.isVisible()) {
    await noAccount.tap();
    await expect(start.or(noNotifications)).toBeVisible({ timeout: 20_000 });
    if (await noNotifications.isVisible()) await noNotifications.tap();
  }

  await expect(start).toBeVisible({ timeout: 20_000 });
  await start.tap();
  await app.open();
}

test('the media card shows what plays on Home, drives the player and leaves when it stops', async ({ app, screen }) => {
  emulatorShell('am', 'force-stop', CHROME);
  const url = await servePage();
  await startFresh(app, screen);
  emulatorShell('cmd', 'notification', 'allow_listener', LISTENER);

  await playInChrome(app, screen, url);
  await expect(screen.getByText(TITLE)).toBeVisible({ timeout: 15_000 });
  await expect(screen.getByText(ARTIST)).toBeVisible();

  await screen.getByLabel('Pause').tap();
  await expect(screen.getByLabel('Play')).toBeVisible();
  await screen.getByLabel('Play').tap();
  await expect(screen.getByLabel('Pause')).toBeVisible();

  await screen.getByLabel('Next track').tap();
  await expect(screen.getByText('Went Next')).toBeVisible();
  await screen.getByLabel('Previous track').tap();
  await expect(screen.getByText('Went Back')).toBeVisible();

  // Chrome names no player screen for its session, so a tap on the card opens Chrome, on its
  // latest tab: the page. Closing the open tabs in Chrome's tab switcher ends the session.
  await screen.getByText('Went Back').tap();
  await screen.getByLabel(/^See \d+ tabs?$/).tap();
  // An untitled tab's button reads "Close  tab". Chrome's "find your tabs here" text is no sign of the
  // end: it stays away while Chrome keeps old tabs in its inactive list.
  const closeTab = screen.getByLabel(/^Close .*tab$/);
  for (let i = 0; i < 20 && (await closeTab.count()) > 0; i++) {
    // A closed tab's button stays in the tree while it leaves, so the last one can go before the tap.
    await closeTab.first().tap({ timeout: 3_000 }).catch(() => undefined);
  }
  await expect(closeTab).toHaveCount(0);
  await app.open();
  await expect(screen.getByText('Went Back')).toHaveCount(0);
  await expect(openSearchButton(screen)).toBeVisible();
});
