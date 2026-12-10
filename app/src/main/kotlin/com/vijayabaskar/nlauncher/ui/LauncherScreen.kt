package com.vijayabaskar.nlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.apps.InstalledApp

private const val WALLPAPER_SCRIM_ALPHA = 0.9f
private val ScreenEdgePadding = 16.dp
private val SearchFieldVerticalPadding = 8.dp
private val AppRowVerticalPadding = 10.dp
private val AppIconSize = 40.dp

@Composable
fun LauncherScreen(
    query: String,
    results: List<InstalledApp>,
    onQueryChange: (String) -> Unit,
    onLaunch: (InstalledApp) -> Unit,
    loadIcon: suspend (InstalledApp, Int) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    // Home is the bottom of the back stack: back resets the search instead of closing the launcher.
    BackHandler { onQueryChange("") }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = WALLPAPER_SCRIM_ALPHA),
        // Surface only derives a content colour for exact theme colours, and the alpha copy is not one.
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenEdgePadding, vertical = SearchFieldVerticalPadding),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(onLaunch) }),
            )
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(results, key = { app -> app.id }) { app ->
                    AppRow(app = app, onLaunch = onLaunch, loadIcon = loadIcon)
                }
            }
        }
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    onLaunch: (InstalledApp) -> Unit,
    loadIcon: suspend (InstalledApp, Int) -> ImageBitmap?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onLaunch(app) }
            .padding(horizontal = ScreenEdgePadding, vertical = AppRowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app = app, loadIcon = loadIcon)
        Spacer(modifier = Modifier.width(ScreenEdgePadding))
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AppIcon(
    app: InstalledApp,
    loadIcon: suspend (InstalledApp, Int) -> ImageBitmap?,
) {
    val iconSizePx = with(LocalDensity.current) { AppIconSize.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, app.id, iconSizePx) {
        value = loadIcon(app, iconSizePx)
    }

    Box(modifier = Modifier.size(AppIconSize)) {
        // The label beside the icon already names the app for screen readers.
        icon?.let { loadedIcon ->
            Image(bitmap = loadedIcon, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
    }
}
