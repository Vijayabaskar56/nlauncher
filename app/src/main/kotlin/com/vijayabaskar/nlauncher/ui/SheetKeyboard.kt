package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Brings the keyboard back to Search after an item sheet, which takes the focus and lowers it.
 *
 * Search takes the focus and raises the keyboard each time it turns ready for it, so while
 * [holdsBack] it is told it is not ready. That is only ever the case for a sheet that found the
 * keyboard up: one opened while reading the list leaves the keyboard down when it closes.
 */
@Stable
internal class SheetKeyboard(private val isKeyboardUp: () -> Boolean) {
    private var wasUp by mutableStateOf(false)

    /** An action is taking the user out of Search, so the keyboard must not flash up on the way. */
    private var isLeaving by mutableStateOf(false)

    fun onSheetOpening() {
        wasUp = isKeyboardUp()
        // With the keyboard down this has to stay: dropping it would raise the keyboard under the sheet.
        if (wasUp) isLeaving = false
    }

    /** Call as an action that opens something else runs. */
    fun onLeavingSearch() {
        isLeaving = wasUp
    }

    /** Back in Search, or Search has closed: either way nothing is being left any more. */
    fun onArrived() {
        isLeaving = false
    }

    fun holdsBack(isSheetOpen: Boolean): Boolean = isLeaving || (wasUp && isSheetOpen)
}

/** The window's [SheetKeyboard]; see [SheetKeyboardArrivals] for the two questions. */
@Composable
internal fun rememberSheetKeyboard(isSearchReady: () -> Boolean, isCovered: () -> Boolean): SheetKeyboard {
    val view = LocalView.current
    val sheetKeyboard = remember(view) {
        // Asked on the long press, not observed: the keyboard moving must not recompose Search.
        SheetKeyboard { ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true }
    }
    SheetKeyboardArrivals(sheetKeyboard, isSearchReady, isCovered)
    return sheetKeyboard
}

/**
 * Tells [sheetKeyboard] it has arrived when the launcher resumes, when [isSearchReady] ends, or when
 * [isCovered] does: the launcher's own settings open over Search without pausing the activity.
 */
@Composable
internal fun SheetKeyboardArrivals(sheetKeyboard: SheetKeyboard, isSearchReady: () -> Boolean, isCovered: () -> Boolean) {
    val currentIsSearchReady by rememberUpdatedState(isSearchReady)
    val currentIsCovered by rememberUpdatedState(isCovered)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { sheetKeyboard.onArrived() }
    LaunchedEffect(sheetKeyboard) {
        snapshotFlow { currentIsSearchReady() }.collect { isReady -> if (!isReady) sheetKeyboard.onArrived() }
    }
    LaunchedEffect(sheetKeyboard) {
        // On the way out from under it only: arriving as it opens would raise the keyboard beneath it.
        snapshotFlow { currentIsCovered() }.collect { covered -> if (!covered) sheetKeyboard.onArrived() }
    }
}
