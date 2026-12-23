package com.vijayabaskar.nlauncher.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Runs what a swipe on a result row asks for. [run]'s `number` picks one of a contact's numbers;
 * null uses their first. The default does nothing, for previews and screenshot fixtures.
 */
@Stable
fun interface ResultRowActions {
    fun run(result: LauncherResult, action: ResultAction, number: String?)
}

val LocalResultRowActions = staticCompositionLocalOf { ResultRowActions { _, _, _ -> } }
