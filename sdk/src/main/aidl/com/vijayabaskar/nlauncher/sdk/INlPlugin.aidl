package com.vijayabaskar.nlauncher.sdk;

import com.vijayabaskar.nlauncher.sdk.PluginItem;

// The service every ecosystem app exposes under Ecosystem.ACTION_PLUGIN.
// Only append methods: a sibling app built against an older SDK must keep working.
interface INlPlugin {
    // Ecosystem.API_VERSION of the SDK the app was built with.
    int apiVersion();

    // Since version 2. What matches the typed text, best first, at most `limit` items and never more
    // than PluginSearch.capped() lets through. Called off the main thread; the launcher stops waiting
    // after about a second. Never log the query: it is what the user is typing.
    List<PluginItem> search(String query, int limit);
}
