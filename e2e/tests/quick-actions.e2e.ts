import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { searchField, startFresh } from './helpers';

// The pills above the search field. Each pill's accessible name is its action alone ("Call");
// the Enter button reads the action with its target ("Call 5550142"), so exact names tell them
// apart. These tests check the pills show; they never tap one, since that opens another app.

test('a typed phone number offers Call and Message', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('5550142');

  await expect(screen.getByRole('button', 'Call')).toBeVisible({ timeout: 10_000 });
  await expect(screen.getByRole('button', 'Message')).toBeVisible();
  // Nothing else matches a number, so Enter calls it.
  await expect(screen.getByRole('button', 'Call 5550142')).toBeVisible();
});

test('a typed span offers a timer', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('10 min');

  await expect(screen.getByRole('button', 'Start timer')).toBeVisible({ timeout: 10_000 });
});

test('plain text keeps Enter on the web search', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('qxzvjw');

  await expect(screen.getByRole('button', 'Search web')).toBeVisible({ timeout: 10_000 });
  await expect(screen.getByRole('button', 'Search Google for qxzvjw')).toBeVisible();
});
