package com.vijayabaskar.nlauncher.sdk;

// One thing a sibling app found, small enough to list. Only append fields: an app built against
// an older SDK skips the ones it does not know.
parcelable PluginItem {
    // What it is, such as PluginSearch.KIND_NOTE. The launcher leaves out kinds it does not know.
    String kind;
    // The app's own id for it, handed back in Ecosystem.openItemIntent().
    String id;
    String title;
    // One line under the title, or null.
    @nullable String snippet;
}
