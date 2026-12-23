import { afterEach, test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { APP_ID } from '../e2e.config';
import { emulatorShell, imeShown, letterHeading, openSearch, searchField, startHome } from './helpers';

const READ_CONTACTS = 'android.permission.READ_CONTACTS';
const RAW_CONTACTS = 'content://com.android.contacts/raw_contacts';
const DATA = 'content://com.android.contacts/data';

// One word, so `adb shell` keeps it one argument, and new each run, so a contact left behind by
// a crashed run never doubles the row.
const NAME = `Quillon${Date.now().toString(36)}`;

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

/** A name-only contact with no account. */
function insertContact(name: string): void {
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
}

test('the Apps chip shows only apps, so a contact drops out until it is tapped again', async ({ app, device, screen }) => {
  insertContact(NAME);
  await startHome(app, device, screen);
  // Clearing the app's data took back its permissions, so grant after it.
  emulatorShell('pm', 'grant', APP_ID, READ_CONTACTS);
  await openSearch(screen);
  // A prefix, so the field's own text never matches the row's name.
  await searchField(screen).fill(NAME.slice(0, -2));
  await expect(screen.getByText(NAME)).toBeVisible({ timeout: 10_000 });

  // A name also offers actions such as Search web, which have the line over the field until this swaps it.
  await screen.getByLabel('Show filters').tap();
  // A chip is an unnamed button holding its label, like a result row.
  const appsChip = screen.getByText('Apps', { exact: true });
  await expect(appsChip).toBeVisible();
  await appsChip.tap();
  await expect(screen.getByText(NAME)).toHaveCount(0, { timeout: 10_000 });
  await expect(screen.getByText('Nothing in apps')).toBeVisible();

  await appsChip.tap();
  await expect(screen.getByText(NAME)).toBeVisible({ timeout: 10_000 });
});

test('the menu switches the app list to a grid of tiles and back', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);
  // The list groups apps under their letters; the grid has none.
  await expect(letterHeading(screen)).toBeVisible({ timeout: 10_000 });

  await screen.getByLabel('More options').tap();
  await screen.getByRole('button', 'Show apps as grid').tap();
  await expect(letterHeading(screen)).toHaveCount(0, { timeout: 10_000 });
  await expect(screen.getByText('Chrome').first()).toBeVisible();

  await screen.getByLabel('More options').tap();
  await screen.getByRole('button', 'Show apps as list').tap();
  await expect(letterHeading(screen)).toBeVisible({ timeout: 10_000 });
});

test('the filter button opens the sheet, which closes on Back', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await openSearch(screen);

  await screen.getByLabel('Filters').tap();
  await expect(screen.getByText('Tap a kind to show only that; tap more to add them.')).toBeVisible({ timeout: 10_000 });
  await screen.getByText('Events', { exact: true }).tap();
  await expect(screen.getByText('Reset', { exact: true })).toBeVisible();

  await app.back();
  await expect(screen.getByText('Tap a kind to show only that; tap more to add them.')).toHaveCount(0, { timeout: 10_000 });
  await expect(screen.getByLabel('Filters, some kinds off')).toBeVisible();
  // The keyboard was up when the sheet opened, so it comes back for the field.
  await expect.poll(() => imeShown(), { timeout: 5_000 }).toBe(true);
});
