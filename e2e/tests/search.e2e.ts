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
  // "DotMatrix", from fixtures/, has two word starts: D-ot and M-atrix.
  await searchField(screen).fill('dm');
  await expect(rowTitle(screen, 'DotMatrix')).toBeVisible();
});

test('the start of a later word in the label finds the app', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('matr');
  await expect(rowTitle(screen, 'DotMatrix')).toBeVisible();
});

test('nonsense input matches nothing and offers a web search', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('qxzvjw');
  await expect(nothingMatches(screen, 'qxzvjw')).toBeVisible();
});
