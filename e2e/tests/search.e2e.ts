import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { nothingMatches, rowTitle, searchField, startFresh } from './helpers';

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

test('nonsense input matches nothing and offers a web search', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('qxzvjw');
  await expect(nothingMatches(screen, 'qxzvjw')).toBeVisible();
});
