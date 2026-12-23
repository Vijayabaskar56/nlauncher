import { execFileSync } from 'node:child_process';
import type { Device } from '@e2e-dev/mobile';
import type { App, Locator, Screen } from 'e2e';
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
export const OPEN_SEARCH_BUTTON = 'Open search';

export function searchField(screen: Screen) {
  return screen.getByPlaceholder(SEARCH_PLACEHOLDER);
}

/** Home's always-visible Search entry; its presence also marks the Home surface. */
export function openSearchButton(screen: Screen) {
  return screen.getByRole('button', OPEN_SEARCH_BUTTON);
}

/** The first letter over the app list; the list has loaded once it shows. */
export function letterHeading(screen: Screen) {
  return screen.getByRole('heading', /^[A-Z]$/).first();
}

/** Taps Home's Search button and waits for the Search surface to finish loading. */
export async function openSearch(screen: Screen): Promise<void> {
  await openSearchButton(screen).tap();
  // The field is drawn before the app list loads, and the screen recomposes
  // when it does; filling before then can lose the field mid-fill.
  await expect(searchField(screen)).toBeVisible({ timeout: 20_000 });
  await expect(letterHeading(screen)).toBeVisible({ timeout: 20_000 });
}

/** Opens the pill's three-dot menu and picks Settings. */
export async function openSettingsFromOverflow(screen: Screen): Promise<void> {
  await screen.getByLabel('More options').tap();
  await screen.getByRole('button', 'Settings').tap();
}

/**
 * Whether Android's input method service is showing. The emulator runs agent-device's headless
 * test IME, which draws no keyboard nodes, so `device.isKeyboardShown()` is false while the IME
 * is up; the system's own mInputShown still reports it.
 */
export function imeShown(): boolean {
  return /\bmInputShown=true\b/.test(emulatorShell('dumpsys', 'input_method'));
}

/** Dismisses Android's clipboard preview, which overlays Home's bottom Search button after a copy. */
export async function dismissClipboardPreview(screen: Screen): Promise<void> {
  const dismiss = screen.getByLabel('Dismiss copied text');
  // It slides in a moment after the copy.
  await expect.poll(() => dismiss.isVisible(), { timeout: 3_000 }).toBe(true).catch(() => undefined);
  if (await dismiss.isVisible()) await dismiss.tap();
}

/** Clears the launcher's data and waits for Home without opening Search or the keyboard. */
export async function startHome(app: App, device: Device, screen: Screen): Promise<void> {
  await app.clearState();
  await dismissClipboardPreview(screen);
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  expect(await device.isKeyboardShown()).toBe(false);
  expect(imeShown()).toBe(false);
}

/** Wipes the launcher's data (favourites, tags, hidden apps, usage history), then opens Search. */
export async function startFresh(app: App, screen: Screen): Promise<void> {
  await app.clearState();
  await dismissClipboardPreview(screen);
  await expect(openSearchButton(screen)).toBeVisible({ timeout: 20_000 });
  await openSearch(screen);
}

/** Leaves Search for Home. Back may first hide the IME while the field is focused. */
export async function goHome(app: App, screen: Screen): Promise<void> {
  await app.back();
  const button = openSearchButton(screen);
  const homeShown = await button.waitFor({ timeout: 3_000 }).then(
    () => true,
    () => false,
  );
  if (!homeShown) {
    await app.back();
    await expect(button).toBeVisible({ timeout: 20_000 });
  }
  // Wait out Search's exit transition so its field and rows are not matched on Home.
  await expect(searchField(screen)).toHaveCount(0, { timeout: 20_000 });
}

/** Lets the launcher bind widgets without the system's prompt, which a test cannot answer reliably. */
export function grantBind(): void {
  emulatorShell('appwidget', 'grantbind', '--package', APP_ID, '--user', '0');
}

/**
 * In the open widget picker, unfolds [app]'s group and taps the card whose spoken name starts
 * with [widget]. Built-in widgets come first, so the app's group may sit below the fold.
 */
export async function pickAppWidget(screen: Screen, app: string, widget: RegExp): Promise<void> {
  const group = screen.getByRole('button', new RegExp(`^${app}, `));
  await scrollPickerUntilVisible(screen, group);
  await group.tap();
  const card = screen.getByRole('button', widget);
  await scrollPickerUntilVisible(screen, card);
  // A card counts as visible while only its top edge shows, where the gesture bar takes the tap.
  await screen.swipe(PICKER_DRAG);
  await card.tap();
}

/**
 * Drags the picker's list up until [target] shows. With more than one Home page the picker
 * shows page chips, the only node the tree marks as scrolling, so `screen.scrollUntilVisible`
 * swipes the chip row and the list never moves; a drag over the list's middle scrolls it.
 */
async function scrollPickerUntilVisible(screen: Screen, target: Locator): Promise<void> {
  for (let drag = 0; drag < PICKER_DRAGS; drag++) {
    if (await target.isVisible()) return;
    await screen.swipe(PICKER_DRAG);
  }
  await expect(target).toBeVisible();
}

const PICKER_DRAGS = 8;
const PICKER_DRAG = { from: { x: '50%', y: '75%' }, to: { x: '50%', y: '40%' }, duration: 600 } as const;

/** How many widget ids the system holds for the launcher. */
export function launcherWidgetIds(): number {
  const dump = emulatorShell('dumpsys', 'appwidget');
  const widgets = dump.slice(dump.indexOf('Widgets:'), dump.indexOf('Hosts:'));
  return widgets.split(/\n\s+\[\d+\] id=/).slice(1).filter((entry) => entry.includes(`pkg:${APP_ID}`)).length;
}

/** What the web search row says: under its title, or as its title when nothing on the phone matches. */
export const WEB_ROW = /^(Search the web|Web search)$/;

/** An app while nothing is typed: its icon on the shelf or its row in the list, which name only the app. */
export function browseApp(screen: Screen, label: string) {
  return screen.getByRole('button').filter({ hasText: new RegExp(`^${label}$`) });
}

/**
 * A typed query's result row, by title. Rows are unnamed buttons holding the title; the web
 * search row, whose title is the query, is left out by its second line. A filter chip such as
 * "Files" looks the same as a row and comes after the list, so the first match is the row.
 * Tapping the locator taps the row.
 */
export function rowTitle(screen: Screen, label: string) {
  const title = new RegExp(`^${label.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}$`);
  return screen
    .getByRole('button')
    .filter({ hasText: title })
    .filter({ hasNotText: WEB_ROW })
    .first();
}

/**
 * The launch button when nothing on the phone matches `query`. The web search row is always
 * listed last, so it is the top result only when the search found nothing.
 */
export function nothingMatches(screen: Screen, query: string) {
  return screen.getByRole('button', `Search Google for ${query}`);
}
