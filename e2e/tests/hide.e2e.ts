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
  const hiddenApps = screen.getByText('Hidden apps');
  await screen.scrollUntilVisible(hiddenApps);
  await expect(screen.getByText('1 app hidden')).toBeVisible();
  await hiddenApps.tap();
  await screen.getByLabel('Unhide EnamelExample').tap();
  await app.back();
  await app.back();

  await searchField(screen).fill('enamelexample');
  await expect(rowTitle(screen, 'EnamelExample')).toBeVisible();
});
