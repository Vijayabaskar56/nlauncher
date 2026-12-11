import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { emulatorShell, searchField, startFresh } from './helpers';

// The clock reads as one phrase, "<time>, <date>"; the weekday is the part a test can know.
function weekday(): string {
  return emulatorShell('date', '+%A').trim();
}

test('the clock shows above the list until something is typed', async ({ app, screen }) => {
  await startFresh(app, screen);
  const clock = screen.getByLabel(weekday(), { exact: false });
  await expect(clock).toBeVisible();

  await searchField(screen).fill('chrome');
  await expect(screen.getByRole('button', 'Open Chrome')).toBeVisible();
  await expect(clock).toHaveCount(0);
});

test('the clock can be switched off in settings', async ({ app, screen }) => {
  await startFresh(app, screen);
  await searchField(screen).fill('home clock');
  await screen.getByText('Home clock').tap();
  await screen.getByText('Clock').tap();
  await app.back();
  await searchField(screen).fill('');

  await expect(screen.getByRole('heading', 'Applications')).toBeVisible();
  await expect(screen.getByLabel(weekday(), { exact: false })).toHaveCount(0);
});
