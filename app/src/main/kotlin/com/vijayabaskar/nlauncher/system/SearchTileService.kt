package com.vijayabaskar.nlauncher.system

import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.vijayabaskar.nlauncher.LauncherActivity
import com.vijayabaskar.nlauncher.R

private const val TAG = "SearchTileService"
private const val OPEN_SEARCH_REQUEST = 0

/** Android 13 added a system prompt that adds a tile; before it the user drags the tile in by hand. */
val canAskToAddSearchTile: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** What the system said when asked to add the tile. */
enum class AddTileAnswer { Added, AlreadyAdded, NotAdded }

/**
 * Shows the system prompt that adds the Search tile to quick settings. [onAnswer] runs on the
 * main thread; a refusal or an error reads as [AddTileAnswer.NotAdded].
 */
fun askToAddSearchTile(context: Context, onAnswer: (AddTileAnswer) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        onAnswer(AddTileAnswer.NotAdded)
        return
    }
    val statusBar = context.getSystemService(StatusBarManager::class.java)
    val asked = statusBar != null && attemptSystemCall(onFailure = { error -> Log.w(TAG, "Cannot ask to add the tile", error) }) {
        statusBar.requestAddTileService(
            ComponentName(context, SearchTileService::class.java),
            context.getString(R.string.search_tile_label),
            Icon.createWithResource(context, R.drawable.ic_tile_search),
            context.mainExecutor,
        ) { result ->
            onAnswer(
                when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> AddTileAnswer.Added
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> AddTileAnswer.AlreadyAdded
                    else -> AddTileAnswer.NotAdded
                },
            )
        }
    }
    if (!asked) onAnswer(AddTileAnswer.NotAdded)
}

/** The "Search" quick settings tile: opens the launcher's Search with the keyboard up. */
class SearchTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        // A launch tile has no on state; inactive draws it like the system's own shortcut tiles.
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        // On the lock screen the user unlocks first; Search shows apps, so it never opens over the keyguard.
        if (isLocked) unlockAndRun(::openSearch) else openSearch()
    }

    private fun openSearch() {
        val intent = Intent(this, LauncherActivity::class.java)
            .setAction(LaunchActions.OPEN_SEARCH)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        attemptSystemCall(onFailure = { error -> Log.w(TAG, "Cannot open Search from the tile", error) }) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(this, OPEN_SEARCH_REQUEST, intent, PendingIntent.FLAG_IMMUTABLE)
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION") // The Intent overload is the only one before Android 14.
                startActivityAndCollapse(intent)
            }
        }
    }
}
