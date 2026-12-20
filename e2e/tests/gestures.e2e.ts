import { test } from '@e2e-dev/mobile';
import { expect } from 'e2e';
import { imeShown, searchField, startHome } from './helpers';

// Injected input is too clean to judge gesture detection: the slow, slanted and short paths that
// decide it are covered by `HomeGestureRecognizerTest`. Here one swipe proves Home answers a
// gesture at all.

test('swipe up on Home opens Search with the keyboard shown', async ({ app, device, screen }) => {
  await startHome(app, device, screen);
  await screen.swipe({ from: { x: '50%', y: '70%' }, to: { x: '50%', y: '35%' }, duration: 300 });

  await expect(searchField(screen)).toBeVisible({ timeout: 10_000 });
  await expect(screen.getByRole('heading', 'Applications')).toBeVisible();
  await expect.poll(imeShown, { timeout: 5_000 }).toBe(true);
});
