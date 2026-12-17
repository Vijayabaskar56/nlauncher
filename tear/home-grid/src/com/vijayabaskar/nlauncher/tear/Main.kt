package com.vijayabaskar.nlauncher.tear

import dev.tear.host.serveTests

/** Serves the home grid model on the channel tear gives this process. */
fun main() {
    serveTests(HomeGridTest())
}
