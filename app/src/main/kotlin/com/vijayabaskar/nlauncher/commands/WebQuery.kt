package com.vijayabaskar.nlauncher.commands

/** A web search for [query], on the engine its prefix names or the default one. Null for a blank query. */
fun webSearch(query: String): WebSearch? = null

/** The web address [query] is, or null when it is not one. */
fun linkIn(query: String): OpenLink? = null
