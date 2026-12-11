package com.vijayabaskar.nlauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/**
 * One thing the list shows above its sections while nothing is typed: the clock, the media card
 * or an app widget. Each is one lazy item, so [key] must be unique and stay the same while the
 * item does.
 */
@Stable
class HomeItem(val key: String, val content: @Composable () -> Unit)
