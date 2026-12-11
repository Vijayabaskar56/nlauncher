import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { rowTitle, searchField, startFresh } from './helpers';

test('a query with two letters swapped still finds the app', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('chrmoe');
  await expect(rowTitle(screen, 'Chrome')).toBeVisible();
});

test('the first letters of a camelCase label find the app', async ({ app, screen }) => {
  await startFresh(app, screen);
  // "EnamelExample" has two word starts: E-namel and E-xample.
  await searchField(screen).fill('ee');
  await expect(rowTitle(screen, 'EnamelExample')).toBeVisible();
});

test('the start of a later word in the label finds the app', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('exam');
  await expect(rowTitle(screen, 'EnamelExample')).toBeVisible();
});

test('nonsense input says nothing matches', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('qxzvjw');
  await expect(screen.getByText('Nothing matches “qxzvjw”')).toBeVisible();
});
