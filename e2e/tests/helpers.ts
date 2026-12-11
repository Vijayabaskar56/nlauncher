import type { App, Screen } from 'e2e';
import { expect } from 'e2e';

// agent-device reads the placeholder without its trailing ellipsis.
export const SEARCH_PLACEHOLDER = 'Search apps and settings';

export function searchField(screen: Screen) {
  return screen.getByPlaceholder(SEARCH_PLACEHOLDER);
}

/** Wipes the launcher's data (favourites, tags, hidden apps, usage history) and opens it. */
export async function startFresh(app: App, screen: Screen): Promise<void> {
  await app.clearState();
  await expect(searchField(screen)).toBeVisible({ timeout: 20_000 });
}

/**
 * A result row's title. Rows are unnamed buttons holding two texts, the
 * label and the kind ("Application", "Shortcut", "Setting"); tapping the
 * label taps the row.
 */
export function rowTitle(screen: Screen, label: string) {
  return screen.getByText(label);
}
