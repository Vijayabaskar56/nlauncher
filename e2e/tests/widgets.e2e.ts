import { test } from '@e2e-dev/mobile';
import type { App, Screen } from 'e2e';
import { expect } from 'e2e';
import { grantBind, launcherWidgetIds, searchField, startFresh } from './helpers';

// Chrome's search box widget. A placed widget's view is named after its provider's label.
const SEARCH_WIDGET = 'Chrome search';

async function openWidgetSettings(screen: Screen): Promise<void> {
  await searchField(screen).fill('widgets');
  await screen.getByText('Widgets').tap();
  await expect(screen.getByText('Add widget')).toBeVisible();
}

/** Adds Chrome's search widget from settings and returns to the resting home list. */
async function addSearchWidget(app: App, screen: Screen): Promise<void> {
  grantBind();
  await openWidgetSettings(screen);
  await screen.getByText('Add widget').tap();
  await screen.getByText(SEARCH_WIDGET).tap();
  await expect(screen.getByLabel(`Remove ${SEARCH_WIDGET}`)).toBeVisible();
  await app.back();
  await searchField(screen).fill('');
}

test('a widget added in settings shows on the home list', async ({ app, screen }) => {
  await startFresh(app, screen);
  await addSearchWidget(app, screen);

  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();
  expect(launcherWidgetIds()).toBe(1);
});

test('a removed widget leaves the home list and frees its id', async ({ app, screen }) => {
  await startFresh(app, screen);
  await addSearchWidget(app, screen);
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();

  await openWidgetSettings(screen);
  await screen.getByLabel(`Remove ${SEARCH_WIDGET}`).tap();
  await expect(screen.getByText('No widgets on the home list yet')).toBeVisible();
  await app.back();
  await searchField(screen).fill('');

  await expect(screen.getByRole('heading', 'Applications')).toBeVisible();
  await expect(screen.getByLabel(SEARCH_WIDGET)).toHaveCount(0);
  expect(launcherWidgetIds()).toBe(0);
});

test('a widget comes back after a query is typed and cleared', async ({ app, screen }) => {
  await startFresh(app, screen);
  await addSearchWidget(app, screen);
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();

  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
  await expect(screen.getByLabel(SEARCH_WIDGET)).toHaveCount(0);

  await searchField(screen).fill('');
  await expect(screen.getByLabel(SEARCH_WIDGET)).toBeVisible();
});
