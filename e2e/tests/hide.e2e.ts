import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { nothingMatches, openSettingsFromOverflow, rowTitle, searchField, startFresh } from './helpers';

test('a hidden app leaves search until it is unhidden in Settings', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('dotm');
  await rowTitle(screen, 'DotMatrix').longPress();
  await screen.getByText('Hide').tap();

  await searchField(screen).fill('dotmatrix');
  await expect(nothingMatches(screen, 'dotmatrix')).toBeVisible();

  await searchField(screen).fill('');
  await openSettingsFromOverflow(screen);
  const hiddenItems = screen.getByText('Hidden items');
  await screen.scrollUntilVisible(hiddenItems);
  await expect(screen.getByText('1 item hidden')).toBeVisible();
  await hiddenItems.tap();
  await screen.getByLabel('Unhide DotMatrix').tap();
  await app.back();
  await app.back();

  await searchField(screen).fill('dotmatrix');
  await expect(rowTitle(screen, 'DotMatrix')).toBeVisible();
});
