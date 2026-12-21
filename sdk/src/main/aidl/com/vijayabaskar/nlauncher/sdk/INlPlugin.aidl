package com.vijayabaskar.nlauncher.sdk;

// The service every ecosystem app exposes under Ecosystem.ACTION_PLUGIN.
// Only append methods: a sibling app built against an older SDK must keep working.
interface INlPlugin {
    // Ecosystem.API_VERSION of the SDK the app was built with.
    int apiVersion();
}
