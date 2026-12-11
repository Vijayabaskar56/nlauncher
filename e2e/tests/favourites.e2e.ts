import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { rowTitle, searchField, startFresh } from './helpers';

test('an app added to favourites shows under Favourites until removed', async ({ app, screen }) => {
  await startFresh(app, screen);
  await expect(screen.getByText('Favourites')).toBeHidden();

  await searchField(screen).fill('files');
  await rowTitle(screen, 'Files').longPress();
  await screen.getByText('Add to favourites').tap();

  // With no query, a favourite is listed under Favourites and again under Applications.
  await searchField(screen).fill('');
  await expect(screen.getByText('Favourites')).toBeVisible();
  await expect(rowTitle(screen, 'Files')).toHaveCount(2);

  await rowTitle(screen, 'Files').first().longPress();
  await screen.getByText('Remove from favourites').tap();
  await expect(screen.getByText('Favourites')).toBeHidden();
  await expect(rowTitle(screen, 'Files')).toHaveCount(1);
});
