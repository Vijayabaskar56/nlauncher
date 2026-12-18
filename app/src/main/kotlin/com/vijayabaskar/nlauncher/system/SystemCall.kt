package com.vijayabaskar.nlauncher.system

import kotlinx.coroutines.CancellationException

/**
 * Runs a call into one of Android's launcher services and falls back when it throws. A stale
 * app, a locked or paused profile or a binder failure makes those services throw; a launcher
 * shows [fallback] instead of crashing.
 */
inline fun <T> systemCallOr(fallback: T, onFailure: (Exception) -> Unit = {}, block: () -> T): T = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    onFailure(error)
    fallback
}

/** Runs a system call and reports whether it was accepted; a throw counts as refused. */
inline fun attemptSystemCall(onFailure: (Exception) -> Unit = {}, block: () -> Unit): Boolean =
    systemCallOr(fallback = false, onFailure = onFailure) {
        block()
        true
    }
