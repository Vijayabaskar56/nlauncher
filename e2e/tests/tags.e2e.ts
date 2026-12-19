import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { nothingMatches, rowTitle, searchField, startFresh } from './helpers';

const TAG = 'quillwort';

test('a tag added in the tag editor finds the app', async ({ app, screen }) => {
  await startFresh(app, screen);

  // A made-up word, so only the tag can make Files match it.
  await searchField(screen).fill('zorbleq');
  await expect(nothingMatches(screen, 'zorbleq')).toBeVisible();

  await searchField(screen).fill('files');
  await rowTitle(screen, 'Files').longPress();
  await screen.getByText('Edit tags').tap();

  const tagField = screen.getByPlaceholder('New tag. Separate tags with commas.');
  await tagField.fill('zorbleq');
  await screen.getByRole('group', 'Add tag').tap();
  await expect(screen.getByRole('group', 'Remove tag zorbleq')).toBeVisible();
  await screen.getByText('Save').tap();
  await expect(tagField).toBeHidden();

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

  // The new tag opens on its own page; Add items lists the apps to tag.
  await screen.getByText('Add items').tap();
  await screen.getByRole('textbox').fill('files');
  // A picker row is a checkbox holding the app's name and its kind; the field also holds the typed text.
  await screen.getByRole('checkbox').filter({ hasText: /^Files$/ }).tap();

  // Back steps out of the picker, the tag and the manager; the first press may only close the keyboard.
  // Each press waits for its page to settle, so a press never lands mid-transition and carries on to Home.
  const atSearch = () => searchField(screen).waitFor({ timeout: 2_000 }).then(() => true, () => false);
  for (let presses = 0; presses < 5 && !(await atSearch()); presses++) {
    await app.back();
  }
  await expect(searchField(screen)).toBeVisible();

  // A new tag is pinned, so its chip sits above the favourites.
  await screen.getByText(TAG).tap();
  // Files is listed under the tag and again under Applications.
  await expect(rowTitle(screen, 'Files')).toHaveCount(2);
});
