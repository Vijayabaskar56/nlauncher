package com.vijayabaskar.nlauncher.search

import kotlinx.coroutines.CancellationException

/**
 * Runs the parts of search, such as the calculator, the matches or one source's rows, so that a
 * part that throws costs only its own results. Search runs on every keystroke in flows nothing
 * else catches, so without this a slip in one part closes the launcher.
 *
 * Put it inside a flow's transform, never as a trailing `catch`: that ends the flow, and the list
 * would freeze on what it last showed.
 */
class SearchParts(private val onFault: (part: String, fault: Throwable) -> Unit) {
    /** What [build] makes, or [fallback] when it throws. [onFault] may throw instead; see [Loud]. */
    fun <T> run(part: String, fallback: () -> T, build: () -> T): T = try {
        build()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (fault: Exception) {
        onFault(part, fault)
        fallback()
    } catch (fault: StackOverflowError) {
        onFault(part, fault)
        fallback()
    }

    companion object {
        /** Lets every fault through, so tests and debug builds still fail on one. */
        val Loud = SearchParts { _, fault -> throw fault }
    }
}
