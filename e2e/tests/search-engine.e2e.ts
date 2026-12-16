import { test } from '@e2e-dev/mobile';
import type { Screen } from 'e2e';
import { expect } from 'e2e';
import { searchField, startFresh } from './helpers';

async function openSearchSection(screen: Screen): Promise<void> {
  await searchField(screen).fill('search engine');
  await screen.getByText('Launcher search').tap();
  await expect(screen.getByRole('heading', 'Search')).toBeVisible();
  await expect(screen.getByText('Default search engine')).toBeVisible();
}

async function chooseDuckDuckGo(screen: Screen): Promise<void> {
  await screen.getByText('Default search engine').tap();
  await screen.getByText('DuckDuckGo').tap();
  await expect(screen.getByText('DuckDuckGo')).toBeVisible();
}

test('search engine and google both find the launcher search settings and open them', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('google');
  await expect(screen.getByText('Launcher search')).toBeVisible();

  await openSearchSection(screen);
  await expect(screen.getByText('Default search engine')).toBeVisible();
});

test('changing the default engine sends unprefixed queries to DuckDuckGo', async ({ app, screen }) => {
  await startFresh(app, screen);
  await openSearchSection(screen);
  await chooseDuckDuckGo(screen);

  await app.back();
  await searchField(screen).fill('qxzvjw');
  await expect(screen.getByRole('button', 'Search DuckDuckGo for qxzvjw')).toBeVisible();
  await expect(screen.getByText('DuckDuckGo')).toBeVisible();
});

test('a g prefix still searches Google when DuckDuckGo is the default', async ({ app, screen }) => {
  await startFresh(app, screen);
  await openSearchSection(screen);
  await chooseDuckDuckGo(screen);

  await app.back();
  await searchField(screen).fill('g qxzvjw');
  await expect(screen.getByRole('button', 'Search Google for qxzvjw')).toBeVisible();
});
