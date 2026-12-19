import { afterEach, test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorShell, openSearch, searchField, startHome } from './helpers';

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
  await expect(screen.getByLabel(`Call ${NUMBER}`)).toBeVisible();
});

test('without contacts access, the Contacts section asks for it instead', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);
  await searchField(screen).fill('zz');

  // The access row is one button whose name joins its title and reason.
  await expect(screen.getByLabel('Allow access to contacts', { exact: false })).toBeVisible({ timeout: 10_000 });
});
