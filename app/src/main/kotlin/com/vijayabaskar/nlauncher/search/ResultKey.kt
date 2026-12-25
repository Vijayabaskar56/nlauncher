package com.vijayabaskar.nlauncher.search

/** What a [ResultKey] names. [token] is stored, so it never changes once shipped. */
enum class ResultKind(val token: String) {
    App("app"),
    Shortcut("shortcut"),
    Setting("setting"),
    Contact("contact"),
    Event("event"),
    File("file"),
    Article("article"),
    Website("website"),
    QuickAction("action"),

    /** Only names a row while it shows: a note is private, so it is never stored in settings or the usage history. */
    Note("note"),
}

/**
 * Names one result of any kind across restarts, so tags, favourites and hiding can point at it.
 * Settings store it as [serialized] text, `"<version>:<kind>:<value>"`.
 *
 * [value] must survive a restart and a re-sync: an app's `InstalledApp.id`, a contact's lookup
 * key, an event's id with its start, a file's content URI. It may contain `:`.
 */
data class ResultKey(val kind: ResultKind, val value: String) {
    init {
        require(value.isNotEmpty()) { "A result key needs a value" }
    }

    val serialized: String get() = "$FORMAT_VERSION$SEPARATOR${kind.token}$SEPARATOR$value"

    companion object {
        /** Bump only when the layout of [serialized] changes; keys of a newer version read as null. */
        const val FORMAT_VERSION = 1
        private const val SEPARATOR = ':'

        private val kindsByToken = ResultKind.entries.associateBy(ResultKind::token)

        /**
         * The key [text] names, or null when it is not a key this build can read. Callers keep the
         * text they could not read, so a key written by a newer build survives a round trip.
         */
        fun parse(text: String): ResultKey? {
            val parts = text.split(SEPARATOR, limit = 3)
            if (parts.size != 3) return null
            val (version, token, value) = parts
            if (version.toIntOrNull() != FORMAT_VERSION) return null
            val kind = kindsByToken[token] ?: return null
            if (value.isEmpty()) return null
            return ResultKey(kind, value)
        }
    }
}
