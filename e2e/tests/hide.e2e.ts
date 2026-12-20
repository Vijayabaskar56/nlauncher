import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { nothingMatches, openSettingsFromOverflow, rowTitle, searchField, startFresh } from './helpers';

test('a hidden app leaves search until it is unhidden in Settings', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('enamel');
  await rowTitle(screen, 'EnamelExample').longPress();
  await screen.getByText('Hide').tap();

  await searchField(screen).fill('enamelexample');
  await expect(nothingMatches(screen, 'enamelexample')).toBeVisible();

  await searchField(screen).fill('');
  await openSettingsFromOverflow(screen);
  const hiddenItems = screen.getByText('Hidden items');
  await screen.scrollUntilVisible(hiddenItems);
  await expect(screen.getByText('1 item hidden')).toBeVisible();
  await hiddenItems.tap();
  await screen.getByLabel('Unhide EnamelExample').tap();
  await app.back();
  await app.back();

  await searchField(screen).fill('enamelexample');
  await expect(rowTitle(screen, 'EnamelExample')).toBeVisible();
});
