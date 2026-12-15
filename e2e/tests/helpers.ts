import { execFileSync } from 'node:child_process';
import type { App, Screen } from 'e2e';
import { expect } from 'e2e';
import { APP_ID, EMULATOR } from '../e2e.config';

/** Runs `adb shell` on the pinned emulator only; never on another attached device. */
export function emulatorShell(...args: string[]): string {
  return execFileSync('adb', ['-s', EMULATOR, 'shell', ...args], { encoding: 'utf8' });
}

/** Copies a local file to the pinned emulator. */
export function pushToEmulator(local: string, remote: string): void {
  execFileSync('adb', ['-s', EMULATOR, 'push', local, remote], { encoding: 'utf8' });
}

/** Sends a command to the pinned emulator's console, such as `sms send <number> <text>`. */
export function emulatorConsole(...args: string[]): string {
  return execFileSync('adb', ['-s', EMULATOR, 'emu', ...args], { encoding: 'utf8' });
}

/** The window that holds input focus, such as `NotificationShade` or `<package>/<activity>`. */
export function focusedWindow(): string {
  // `dumpsys window windows` leaves the focus line out on Android 16; the full dump has it.
  const windows = emulatorShell('dumpsys', 'window');
  const focus = /mCurrentFocus=Window\{\S+ u\d+ ([^}]+)\}/.exec(windows)?.[1];
  if (focus === undefined) throw new Error('dumpsys window reported no focused window');
  return focus;
}

/**
 * Removes every task whose root activity belongs to `pkg`. A launch whose
 * intent matches a task's root brings that task to the front as it was left,
 * so a page opened earlier and navigated away from would show instead.
 */
export function removeTasksOf(pkg: string): void {
  const listing = emulatorShell('am', 'stack', 'list');
  for (const match of listing.matchAll(/taskId=(\d+): ([\w.]+)\//g)) {
    if (match[2] === pkg) emulatorShell('am', 'stack', 'remove', match[1]!);
  }
}

// agent-device reads the placeholder without its trailing ellipsis.
export const SEARCH_PLACEHOLDER = 'Search apps and settings';

export function searchField(screen: Screen) {
  return screen.getByPlaceholder(SEARCH_PLACEHOLDER);
}

/** Wipes the launcher's data (favourites, tags, hidden apps, usage history) and opens it. */
export async function startFresh(app: App, screen: Screen): Promise<void> {
  await app.clearState();
  await expect(searchField(screen)).toBeVisible({ timeout: 20_000 });
  // The field is drawn before the app list loads, and the screen recomposes
  // when it does; filling before then can lose the field mid-fill.
  await expect(screen.getByRole('heading', 'Applications')).toBeVisible({ timeout: 20_000 });
}

/** Lets the launcher bind widgets without the system's prompt, which a test cannot answer reliably. */
export function grantBind(): void {
  emulatorShell('appwidget', 'grantbind', '--package', APP_ID, '--user', '0');
}

/** How many widget ids the system holds for the launcher. */
export function launcherWidgetIds(): number {
  const dump = emulatorShell('dumpsys', 'appwidget');
  const widgets = dump.slice(dump.indexOf('Widgets:'), dump.indexOf('Hosts:'));
  return widgets.split(/\n\s+\[\d+\] id=/).slice(1).filter((entry) => entry.includes(`pkg:${APP_ID}`)).length;
}

/**
 * A result row's title. Rows are unnamed buttons holding two texts, the
 * label and the kind ("Application", "Shortcut", "Setting"); tapping the
 * label taps the row.
 */
export function rowTitle(screen: Screen, label: string) {
  return screen.getByText(label);
}

/**
 * The launch button when nothing on the phone matches `query`. The web search row is always
 * listed last, so it is the top result only when the search found nothing.
 */
export function nothingMatches(screen: Screen, query: string) {
  return screen.getByRole('button', `Search Google for ${query}`);
}
