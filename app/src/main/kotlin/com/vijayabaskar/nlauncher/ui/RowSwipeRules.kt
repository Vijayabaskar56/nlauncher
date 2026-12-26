package com.vijayabaskar.nlauncher.ui

import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.ContactNumber
import kotlin.math.abs
import kotlin.math.sign

// What swiping a result row does and how far it goes, as plain Kotlin. Distances are in dp and
// signed: positive is to the right, whatever the layout direction.

/** What a swipe each way does; null for a side with nothing on it. */
data class RowSwipes(val right: ResultAction?, val left: ResultAction?) {
    /** Both, right first: the order menus list them in. */
    val actions: List<ResultAction> get() = listOfNotNull(right, left)

    fun toward(right: Boolean): ResultAction? = if (right) this.right else left
}

/**
 * The swipes [result] answers to, or null when it answers to none. Right uses the thing, left
 * sends it: a contact is called or texted, a file shown in its folder or shared, an app or a
 * shortcut starred or its app looked up in the system's settings. A setting is only starred. Being
 * what Enter opens changes nothing here.
 */
fun rowSwipes(result: LauncherResult, isFavorite: Boolean = false): RowSwipes? = when (result) {
    is AppResult -> RowSwipes(right = starAction(isFavorite), left = ResultAction.AppInfo)
    is ShortcutResult -> RowSwipes(right = starAction(isFavorite), left = ResultAction.AppInfo.takeIf { result.app != null })
    is SettingResult -> RowSwipes(right = starAction(isFavorite), left = null)
    is ContactResult -> when {
        result.contact.phones.isNotEmpty() -> RowSwipes(right = ResultAction.Call, left = ResultAction.Message)
        result.contact.emails.isNotEmpty() -> RowSwipes(right = ResultAction.Email, left = null)
        else -> null
    }
    is FileResult -> RowSwipes(right = ResultAction.ShowInFolder, left = ResultAction.Share)
    is EventResult -> RowSwipes(
        right = ResultAction.Directions.takeUnless { result.event.place.isNullOrBlank() },
        left = ResultAction.Share,
    )
    is ArticleResult, is WebsiteResult -> LinkSwipes
    is CommandResult -> if (result.command is OpenLink) LinkSwipes else null
    // A note can only be opened: starring it would store its private title.
    is NoteResult, is QuickActionResult, is AccessResult -> null
}

private fun starAction(isFavorite: Boolean): ResultAction =
    if (isFavorite) ResultAction.RemoveFromFavourites else ResultAction.AddToFavourites

private val LinkSwipes = RowSwipes(right = ResultAction.CopyLink, left = ResultAction.Share)

/** The address a row stands for: an article's, a site's or a typed link's. */
val LauncherResult.linkUrl: String?
    get() = when (this) {
        is ArticleResult -> article.url
        is WebsiteResult -> website.url
        is CommandResult -> (command as? OpenLink)?.url
        else -> null
    }

/** Every number of a contact, the main one first, typed where the source knew the type. */
val ContactItem.allNumbers: List<ContactNumber>
    get() = numbers.ifEmpty { phones.map { number -> ContactNumber(number) } }

/** Whether calling or texting has to ask which number: there are several and the user set no default. */
val ContactItem.asksWhichNumber: Boolean get() = !hasDefaultNumber && allNumbers.size > 1

/** The end of [number] as a chip shows it, enough to tell two of the same type apart. */
fun numberTail(number: String): String {
    val digits = number.filter(Char::isDigit)
    return if (digits.length > NUMBER_TAIL_DIGITS) "…" + digits.takeLast(NUMBER_TAIL_DIGITS) else number
}

private const val NUMBER_TAIL_DIGITS = 4

/** What a drag that began on a row has turned out to be. */
enum class RowDrag { Undecided, Swipe, Scroll }

/**
 * Reads a drag [dx], [dy] from where the finger went down. Past [slop] sideways, and clearly more
 * sideways than not, it is a swipe. Past [slop] up or down it is the list's: the list scrolls from
 * the same distance, so an in-between drag must not become a swipe as well.
 */
fun rowDrag(dx: Float, dy: Float, slop: Float): RowDrag = when {
    abs(dx) >= slop && abs(dx) >= SIDEWAYS_BIAS * abs(dy) -> RowDrag.Swipe
    abs(dy) >= slop -> RowDrag.Scroll
    else -> RowDrag.Undecided
}

private const val SIDEWAYS_BIAS = 1.3f

/** Letting go of a row this far out runs its action. */
const val ROW_SWIPE_ARM_DP = 88f

/** Past this the row lags behind the finger: there is nothing further to reach. */
private const val FREE_TRAVEL_DP = 132f
private const val FAR_RESISTANCE = 0.25f

/** A side with no action gives a little, so the row answers the finger without promising anything. */
private const val EMPTY_RESISTANCE = 0.15f
private const val EMPTY_TRAVEL_DP = 24f

/** How far the row moves for a finger that moved [drag]. */
fun rowSwipeTravel(drag: Float, hasAction: Boolean): Float {
    val distance = abs(drag)
    val travel = when {
        !hasAction -> (distance * EMPTY_RESISTANCE).coerceAtMost(EMPTY_TRAVEL_DP)
        distance <= FREE_TRAVEL_DP -> distance
        else -> FREE_TRAVEL_DP + (distance - FREE_TRAVEL_DP) * FAR_RESISTANCE
    }
    return travel * drag.sign
}

/** The drag that puts the row at [travel], so a finger can catch a row still springing back without a jump. */
fun rowSwipeDragAt(travel: Float, hasAction: Boolean): Float {
    val distance = abs(travel)
    val drag = when {
        !hasAction -> distance.coerceAtMost(EMPTY_TRAVEL_DP) / EMPTY_RESISTANCE
        distance <= FREE_TRAVEL_DP -> distance
        else -> FREE_TRAVEL_DP + (distance - FREE_TRAVEL_DP) / FAR_RESISTANCE
    }
    return drag * travel.sign
}

/** Whether letting go of a row at [travel] runs its action. */
fun isRowSwipeArmed(travel: Float, hasAction: Boolean): Boolean = hasAction && abs(travel) >= ROW_SWIPE_ARM_DP
