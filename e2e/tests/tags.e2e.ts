import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { browseApp, nothingMatches, rowTitle, searchField, startFresh } from './helpers';

const TAG = 'quillwort';

test('a tag added in the tag editor finds the app', async ({ app, screen }) => {
  await startFresh(app, screen);

  // A made-up word, so only the tag can make Files match it.
  await searchField(screen).fill('zorbleq');
  await expect(nothingMatches(screen, 'zorbleq')).toBeVisible();

  await searchField(screen).fill('files');
  await rowTitle(screen, 'Files').longPress();
  await screen.getByText('Edit tags').tap();

  // The field's name is on a node inside it, which cannot be filled.
  const fieldName = screen.getByLabel('New tag. Separate tags with commas.');
  await expect(fieldName).toBeVisible();
  await screen.getByRole('textbox').fill('zorbleq');
  await screen.getByLabel('Add tag').tap();
  await expect(screen.getByLabel('Remove tag zorbleq')).toBeVisible();
  await screen.getByText('Save').tap();
  await expect(fieldName).toBeHidden();

  await searchField(screen).fill('zorbleq');
  await expect(rowTitle(screen, 'Files')).toBeVisible();
});

test('a tag made in the tag manager filters the empty Search screen to its app', async ({ app, screen }) => {
  await startFresh(app, screen);

  await screen.getByLabel('More options').tap();
  await screen.getByRole('button', 'Tags').tap();
  await screen.getByText('New tag').tap();
  // The dialog's only text field; its "Tag name" label is a child group, not the field itself.
  await screen.getByRole('textbox').fill(TAG);
  await screen.getByText('Create').tap();

  // The new tag opens on its own page, unpinned; one tap puts its chip on Search.
  await screen.getByText('Show on Search').tap();
  // Add items searches everything Search finds; the apps show before anything is typed.
  await screen.getByText('Add items').tap();
  await screen.getByRole('textbox').fill('files');
  // A picker row is a checkbox holding the name and its kind; a settings page or a file may be named Files too.
  await screen.getByRole('checkbox').filter({ hasText: /^Files$/ }).filter({ hasText: /^App$/ }).tap();

  // Back steps out of the picker, the tag and the manager; the first press may only close the keyboard.
  // Each press waits for its page to settle, so a press never lands mid-transition and carries on to Home.
  const atSearch = () => searchField(screen).waitFor({ timeout: 2_000 }).then(() => true, () => false);
  for (let presses = 0; presses < 5 && !(await atSearch()); presses++) {
    await app.back();
  }
  await expect(searchField(screen)).toBeVisible();

  // The pinned tag is one of the shelf's choices.
  await screen.getByText(TAG).tap();
  // Files shows on the shelf and again in the list.
  await expect(browseApp(screen, 'Files')).toHaveCount(2);
});
