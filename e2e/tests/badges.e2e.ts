import { afterEach, test } from '@e2e-dev/mobile';
import type { App, Screen } from 'e2e';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorConsole, emulatorShell, openSearch, searchField, startFresh } from './helpers';

// Messages turns an SMS sent to the emulator's console into a real notification of its own.
const MESSAGES = 'com.google.android.apps.messaging';
const LISTENER = `${APP_ID}/com.vijayabaskar.nlauncher.notifications.LauncherNotificationListener`;
// A badge is read as "<count> notification(s)"; the count depends on unread messages left by
// earlier runs, so tests look for the word, not a number.
const BADGE = 'notification';
const ACCESS_GRANTED = 'Allowed. Tap to change it in system settings';
const ACCESS_MISSING = 'Not allowed. Badges and media controls need it';

let messagesWasDisabled = false;

/** The emulator may ship with Messages switched off; a test turns it on and the hook puts it back. */
function enableMessages(): void {
  const disabled = emulatorShell('pm', 'list', 'packages', '-d');
  messagesWasDisabled = disabled.split('\n').some((line) => line.trim() === `package:${MESSAGES}`);
  if (messagesWasDisabled) emulatorShell('pm', 'enable', MESSAGES);
}

function grantNotificationAccess(): void {
  emulatorShell('cmd', 'notification', 'allow_listener', LISTENER);
}

function receiveSms(): void {
  emulatorConsole('sms', 'send', '5551234', 'badge');
}

function hasMessagesNotification(): boolean {
  return emulatorShell('cmd', 'notification', 'list').includes(`|${MESSAGES}|`);
}

/** Force-stopping an app cancels every notification it posted. */
function clearMessagesNotifications(): void {
  emulatorShell('am', 'force-stop', MESSAGES);
}

// Runs even when the test fails, so the emulator is left as other projects expect it.
afterEach(() => {
  clearMessagesNotifications();
  // Drop the test SMS so a later run cannot post a notification for an old conversation.
  emulatorShell('content', 'delete', '--uri', 'content://sms');
  emulatorShell('cmd', 'notification', 'disallow_listener', LISTENER);
  if (messagesWasDisabled) emulatorShell('pm', 'disable-user', MESSAGES);
  messagesWasDisabled = false;
});

/** Opens the launcher's own settings at its notifications section. */
async function openNotificationSettings(screen: Screen): Promise<void> {
  await searchField(screen).fill('badges');
  // Go opens the top result. A tap on it can land as the tap that only closes the keyboard.
  await expect(screen.getByRole('button', 'Open Notification badges and media')).toBeVisible();
  await searchField(screen).press('Enter');
  await expect(screen.getByText('Notification access')).toBeVisible();
}

/** Opens the launcher with access granted and Messages showing a notification, filtered to its row. */
async function startWithMessagesNotification(app: App, screen: Screen): Promise<void> {
  enableMessages();
  await startFresh(app, screen);
  grantNotificationAccess();
  receiveSms();
  await searchField(screen).fill('messages');
  await expect(screen.getByText('Messages')).toBeVisible();
}

test('a notification badges its app, and the badge clears with the notification', async ({ app, screen }) => {
  await startWithMessagesNotification(app, screen);
  await expect(screen.getByLabel(BADGE, { exact: false })).toBeVisible({ timeout: 20_000 });
  // The badge adds to the row; its label still finds it.
  await expect(screen.getByText('Messages')).toBeVisible();

  clearMessagesNotifications();
  await expect(screen.getByLabel(BADGE, { exact: false })).toHaveCount(0);
  await expect(screen.getByText('Messages')).toBeVisible();
});

test('badges can be switched off in settings', async ({ app, screen }) => {
  enableMessages();
  await startFresh(app, screen);
  grantNotificationAccess();
  await openNotificationSettings(screen);
  await screen.getByText('Notification badges').tap();
  // Back from Settings lands on Search with the last query still typed; start from an empty field.
  await app.back();
  await app.back();
  await openSearch(screen);

  receiveSms();
  await expect.poll(hasMessagesNotification, { timeout: 20_000 }).toBe(true);
  await searchField(screen).fill('messages');
  await expect(screen.getByText('Messages')).toBeVisible();
  await expect(screen.getByLabel(BADGE, { exact: false })).toHaveCount(0);
});

test('settings say whether notification access is on', async ({ app, screen }) => {
  await startFresh(app, screen);
  await openNotificationSettings(screen);
  await expect(screen.getByText(ACCESS_MISSING)).toBeVisible();
  // Back from Settings lands on Search with the last query still typed; start from an empty field.
  await app.back();
  await app.back();
  await openSearch(screen);

  grantNotificationAccess();
  await openNotificationSettings(screen);
  await expect(screen.getByText(ACCESS_GRANTED)).toBeVisible();
});
