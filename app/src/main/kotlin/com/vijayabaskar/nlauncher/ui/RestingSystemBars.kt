package com.vijayabaskar.nlauncher.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable

/**
 * The space the system bars and the cutout take, whether or not the bars are showing. Home can hide
 * its status bar, so every surface that shows with or over Home keeps this space: nothing moves as
 * the bar hides, comes back or slides in for a moment.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun restingSystemBars(): WindowInsets =
    WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)
