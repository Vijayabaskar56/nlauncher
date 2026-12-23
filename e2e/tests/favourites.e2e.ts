import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { browseApp, rowTitle, searchField, startFresh } from './helpers';

test('an app added to favourites shows under Favourites until removed', async ({ app, screen }) => {
  await startFresh(app, screen);
  await expect(screen.getByText('Favourites')).toBeHidden();

  await searchField(screen).fill('files');
  await rowTitle(screen, 'Files').longPress();
  await screen.getByText('Add to favourites').tap();

  // With no query, a favourite shows on the shelf and again in the list.
  await searchField(screen).fill('');
  await expect(screen.getByText('Favourites')).toBeVisible();
  await expect(browseApp(screen, 'Files')).toHaveCount(2);

  await browseApp(screen, 'Files').first().longPress();
  await screen.getByText('Remove from favourites').tap();
  await expect(screen.getByText('Favourites')).toBeHidden();
  await expect(browseApp(screen, 'Files')).toHaveCount(1);
});
