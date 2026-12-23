import { afterEach, test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorShell, openSearch, searchField, startHome, WEB_ROW } from './helpers';

const READ_CONTACTS = 'android.permission.READ_CONTACTS';
const RAW_CONTACTS = 'content://com.android.contacts/raw_contacts';
const DATA = 'content://com.android.contacts/data';

// One word, so `adb shell` keeps it one argument, and new each run, so a contact left behind by
// a crashed run never doubles the row.
const NAME = `Zephyr${Date.now().toString(36)}`;
const NUMBER = '5550142';

/** Raw contacts this file inserted, removed after each test. */
const inserted: string[] = [];

afterEach(() => {
  // As a sync adapter the delete is final; otherwise it only marks the row deleted.
  for (const id of inserted.splice(0)) emulatorShell('content', 'delete', '--uri', `'${RAW_CONTACTS}/${id}?caller_is_syncadapter=true'`);
  emulatorShell('pm', 'revoke', APP_ID, READ_CONTACTS);
});

function rawContactIds(): number[] {
  const listing = emulatorShell('content', 'query', '--uri', RAW_CONTACTS, '--projection', '_id');
  return [...listing.matchAll(/_id=(\d+)/g)].map((match) => Number(match[1]));
}

/** A phone-only contact (no account) with [name] and [number]; returns its raw contact id. */
function insertContact(name: string, number: string): string {
  const before = new Set(rawContactIds());
  emulatorShell('content', 'insert', '--uri', RAW_CONTACTS, '--bind', 'account_type:n:', '--bind', 'account_name:n:');
  const id = rawContactIds().find((candidate) => !before.has(candidate));
  if (id === undefined) throw new Error('the inserted raw contact did not show up');
  inserted.push(String(id));
  emulatorShell(
    'content', 'insert', '--uri', DATA,
    '--bind', `raw_contact_id:i:${id}`,
    '--bind', 'mimetype:s:vnd.android.cursor.item/name',
    '--bind', `data1:s:${name}`,
  );
  emulatorShell(
    'content', 'insert', '--uri', DATA,
    '--bind', `raw_contact_id:i:${id}`,
    '--bind', 'mimetype:s:vnd.android.cursor.item/phone_v2',
    '--bind', `data1:s:${number}`,
    '--bind', 'data2:i:2',
  );
  return String(id);
}

test('a contact shows in Search once contacts access is granted', async ({ app, device, screen }) => {
  insertContact(NAME, NUMBER);
  await startHome(app, device, screen);
  // Clearing the app's data took back its permissions, so grant after it. Search reads the grant
  // when it opens.
  emulatorShell('pm', 'grant', APP_ID, READ_CONTACTS);
  await openSearch(screen);
  // A prefix, so the field's own text never matches the row's name.
  await searchField(screen).fill(NAME.slice(0, -2));

  await expect(screen.getByRole('heading', 'Contacts')).toBeVisible({ timeout: 10_000 });
  await expect(screen.getByText(NAME)).toBeVisible();
  await expect(screen.getByText(NUMBER)).toBeVisible();
});

test('without access, one row offers to find contacts, events and files', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);
  await searchField(screen).fill('zz');

  // One row asks for every source still waiting; its button is named by its words.
  await expect(screen.getByRole('button', 'Find contacts, events and files')).toBeVisible({ timeout: 10_000 });
  await expect(screen.getByRole('button', 'Hide this row')).toBeVisible();
});

test('the access row stays out of the way of an app name', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);
  await searchField(screen).fill('chro');

  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible({ timeout: 10_000 });
  await expect(screen.getByRole('button', 'Find contacts, events and files')).toHaveCount(0);
});

test('hiding the access row keeps it hidden', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);
  await searchField(screen).fill('zz');
  await screen.getByRole('button', 'Hide this row').tap();
  await expect(screen.getByRole('button', 'Find contacts, events and files')).toHaveCount(0);

  await searchField(screen).fill('zzq');
  await expect(screen.getByText(WEB_ROW).first()).toBeVisible();
  await expect(screen.getByRole('button', 'Find contacts, events and files')).toHaveCount(0);
});
