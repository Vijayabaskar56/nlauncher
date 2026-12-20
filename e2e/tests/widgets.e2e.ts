import { test } from '@e2e-dev/mobile';
import type { App, Screen } from 'e2e';
import { expect } from 'e2e';
import { goHome, grantBind, launcherWidgetIds, openSearch, pickAppWidget, rowTitle, searchField, startFresh } from './helpers';

// Chrome's search box widget. A placed widget's view is named after its provider's label.
const SEARCH_WIDGET = 'Chrome search';

async function openWidgetSettings(screen: Screen): Promise<void> {
  await searchField(screen).fill('widgets');
  await screen.getByText('Widgets').tap();
  await expect(screen.getByText('Add widget')).toBeVisible();
}

/** Adds Chrome's search widget from settings and returns to Search. */
async function addSearchWidget(app: App, screen: Screen): Promise<void> {
  grantBind();
  await openWidgetSettings(screen);
  await screen.getByText('Add widget').tap();
  await pickAppWidget(screen, 'Chrome', /^Chrome search/);
  await expect(screen.getByLabel(`Remove ${SEARCH_WIDGET}`)).toBeVisible();
  await app.back();
}

test('a widget added in settings shows on Home', async ({ app, screen }) => {
  await startFresh(app, screen);
  await addSearchWidget(app, screen);
  await goHome(app, screen);

  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();
  expect(launcherWidgetIds()).toBe(1);
});

test('a removed widget leaves Home and frees its id', async ({ app, screen }) => {
  await startFresh(app, screen);
  await addSearchWidget(app, screen);
  await goHome(app, screen);
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();

  await openSearch(screen);
  await openWidgetSettings(screen);
  await screen.getByLabel(`Remove ${SEARCH_WIDGET}`).tap();
  await expect(screen.getByText('No widgets on the home pages yet')).toBeVisible();
  await app.back();
  await goHome(app, screen);

  await expect(screen.getByLabel(SEARCH_WIDGET)).toHaveCount(0);
  expect(launcherWidgetIds()).toBe(0);
});

test('a widget stays on Home while a search query is typed and cleared', async ({ app, screen }) => {
  await startFresh(app, screen);
  await addSearchWidget(app, screen);
  await goHome(app, screen);
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();

  await openSearch(screen);
  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
  await goHome(app, screen);

  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();
});

test('the Favourites widget added from the picker shows the favourites on Home', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('files');
  await rowTitle(screen, 'Files').longPress();
  await screen.getByText('Add to favourites').tap();

  await openWidgetSettings(screen);
  await screen.getByText('Add widget').tap();
  // Built-in widgets lead the picker; a card adds in one tap.
  const card = screen.getByRole('button', /^Favourites, /);
  await screen.scrollUntilVisible(card, { direction: 'down', timeout: 10_000 });
  await card.tap();
  await expect(screen.getByLabel('Remove Favourites')).toBeVisible();
  // The launcher draws it, so the system holds no widget id for it.
  expect(launcherWidgetIds()).toBe(0);
  await app.back();
  await goHome(app, screen);

  await expect(screen.getByLabel('Favourites')).toBeVisible();
  await expect(screen.getByText('Nothing starred yet')).toHaveCount(0);
});
