package com.vijayabaskar.nlauncher.search

/**
 * A kind of result Search can be filtered to. [token] is stored in the default filters, so it
 * never changes once shipped. [online] kinds are fetched from the web, behind the online results gate.
 * A [sibling] kind comes from another NLauncher app, and is offered only while that app is installed.
 */
enum class ResultFilter(val token: String, val online: Boolean = false, val sibling: Boolean = false) {
    Apps("apps"),
    Shortcuts("shortcuts"),
    Contacts("contacts"),
    Events("events"),
    Files("files"),
    Settings("settings"),
    Articles("articles", online = true),
    Websites("websites", online = true),

    /** Answers (sums, conversions, currency), quick actions and the web search and link rows. */
    Actions("actions"),
    Notes("notes", sibling = true);

    companion object {
        /** The kinds Search can show on this phone. */
        fun available(hasNotes: Boolean): Set<ResultFilter> = entries.filterTo(LinkedHashSet()) { filter -> !filter.sibling || hasNotes }
    }
}

/** The filter a result of this kind falls under. */
val ResultKind.filter: ResultFilter
    get() = when (this) {
        ResultKind.App -> ResultFilter.Apps
        ResultKind.Shortcut -> ResultFilter.Shortcuts
        ResultKind.Setting -> ResultFilter.Settings
        ResultKind.Contact -> ResultFilter.Contacts
        ResultKind.Event -> ResultFilter.Events
        ResultKind.File -> ResultFilter.Files
        ResultKind.Article -> ResultFilter.Articles
        ResultKind.Website -> ResultFilter.Websites
        ResultKind.QuickAction -> ResultFilter.Actions
        ResultKind.Note -> ResultFilter.Notes
    }

/** The filter this provider's results fall under; currency feeds an answer, so it is an action. */
val SearchProviderId.filter: ResultFilter
    get() = when (this) {
        SearchProviderId.Contacts -> ResultFilter.Contacts
        SearchProviderId.Calendar -> ResultFilter.Events
        SearchProviderId.Files -> ResultFilter.Files
        SearchProviderId.QuickActions -> ResultFilter.Actions
        SearchProviderId.Wikipedia -> ResultFilter.Articles
        SearchProviderId.Websites -> ResultFilter.Websites
        SearchProviderId.Currency -> ResultFilter.Actions
        SearchProviderId.Notes -> ResultFilter.Notes
    }

/** At most how many rows Search shows of each kind that comes from the phone's own data. */
data class ResultCaps(val contacts: Int, val events: Int, val photos: Int, val files: Int, val notes: Int) {
    companion object {
        /** Among other kinds, where a longer run would bury the rest. */
        val Mixed = ResultCaps(contacts = 3, events = 2, photos = 4, files = 2, notes = 3)

        /** When one kind is all that shows. */
        val Alone = ResultCaps(contacts = 20, events = 20, photos = 30, files = 20, notes = 20)

        /** In the tag manager's Add items, a plain list of everything found. Notes are never tagged. */
        val Picker = ResultCaps(contacts = 5, events = 5, photos = 5, files = 5, notes = 0)
    }
}

/**
 * What one Search session shows: the kinds in [shown], and hidden items too while [showHidden].
 * A session starts at [defaults], the kinds the user's default filters leave on, and goes back to
 * them when Search closes. A filter only narrows: an online kind still needs online results on.
 */
data class SearchFilters(
    val shown: Set<ResultFilter>,
    val defaults: Set<ResultFilter>,
    val showHidden: Boolean = false,
    /** Every kind there is to pick from. */
    val kinds: Set<ResultFilter> = ResultFilter.available(hasNotes = false),
) {
    /** True while the session shows less or more than the defaults, so the filter button reads as on. */
    val isNarrowed: Boolean get() = shown != defaults

    /** Whether any online kind shows. */
    val showsOnline: Boolean get() = shown.any(ResultFilter::online)

    fun allows(filter: ResultFilter): Boolean = filter in shown

    /** Whether [filter]'s kind is the only one that shows. */
    fun showsOnly(filter: ResultFilter): Boolean = shown.size == 1 && filter in shown

    /** How many rows each kind may have: more when only one kind shows. */
    val caps: ResultCaps get() = if (shown.size == 1) ResultCaps.Alone else ResultCaps.Mixed

    /** Whether [filter]'s chip reads as chosen: only once the session is narrowed, so at the defaults no chip is filled. */
    fun picks(filter: ResultFilter): Boolean = isNarrowed && allows(filter)

    /** Whether the Online chip reads as chosen; see [picks]. */
    val picksOnline: Boolean get() = isNarrowed && showsOnline

    /** Whether [id] is asked to search at all: a provider whose kind is filtered out sends nothing. */
    fun runs(id: SearchProviderId): Boolean = allows(id.filter)

    /**
     * A tap on [filter]'s chip. From the defaults it shows that kind alone ("Apps only"); after
     * that each tap adds or removes its kind, and removing the last one returns to the defaults.
     */
    fun toggled(filter: ResultFilter): SearchFilters {
        val next = when {
            !isNarrowed -> setOf(filter)
            filter in shown -> shown - filter
            else -> shown + filter
        }
        return copy(shown = next.ifEmpty { defaults })
    }

    /**
     * A tap on the Online chip, which acts like a kind's chip for every online kind the defaults
     * show: from the defaults it shows them alone, after that it adds or removes them together.
     */
    fun toggledOnline(): SearchFilters {
        val onlineDefaults = defaults.filterTo(HashSet(), ResultFilter::online)
        val next = when {
            !isNarrowed -> onlineDefaults
            showsOnline -> shown.filterNotTo(HashSet(), ResultFilter::online)
            else -> shown + onlineDefaults
        }
        return copy(shown = next.ifEmpty { defaults })
    }

    fun withHiddenShown(show: Boolean): SearchFilters = copy(showHidden = show)

    /** The session as Search opens it: the defaults, with hidden items hidden. */
    fun reset(): SearchFilters = copy(shown = defaults, showHidden = false)

    companion object {
        /**
         * A session at the default filters stored as [turnedOff] tokens. Storing what is off lets a
         * kind added later show for users who never touched the filters; defaults that turn every
         * kind off would show nothing, so they show everything instead.
         */
        fun fromDefaults(turnedOff: Set<String>, hasNotes: Boolean = false): SearchFilters {
            val kinds = ResultFilter.available(hasNotes)
            val defaults = kinds.filterNot { filter -> filter.token in turnedOff }.toSet().ifEmpty { kinds }
            return SearchFilters(shown = defaults, defaults = defaults, kinds = kinds)
        }
    }
}
