import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { rowTitle, searchField, startFresh } from './helpers';

test('a tag added in the tag editor finds the app', async ({ app, screen }) => {
  await startFresh(app, screen);

  // A made-up word, so only the tag can make Files match it.
  await searchField(screen).fill('zorbleq');
  await expect(screen.getByText('Nothing matches', { exact: false })).toBeVisible();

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
