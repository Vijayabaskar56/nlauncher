package com.vijayabaskar.nlauncher.notes

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.vijayabaskar.nlauncher.sdk.Ecosystem
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.theme.SystemBarsEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class NotesActivity : ComponentActivity() {
    private val viewModel: NotesViewModel by viewModels {
        viewModelFactory { initializer { NotesViewModel(NoteStore.getInstance(applicationContext)) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Until the setting is read, the page stays out of screenshots, in case it should.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        lifecycleScope.launch {
            viewModel.settings.filterNotNull().collect { settings ->
                if (settings.hideContent) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
        lifecycleScope.launch(Dispatchers.Default) {
            val shortcuts = HomeShortcuts(applicationContext)
            NoteStore.getInstance(applicationContext).all
                .map { notes -> notes.associate { note -> note.id to shortcuts.label(note) } }
                .distinctUntilChanged()
                .conflate()
                .collect(shortcuts::update)
        }
        if (viewModel.openNote == null) {
            val shown = savedInstanceState?.getString(STATE_OPEN_NOTE)
            when {
                shown != null -> viewModel.open(shown, quiet = true, thenAll = savedInstanceState.getBoolean(STATE_ALL_NOTES))
                // Coming back from Recents hands over the old intent, which would start its note again.
                savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 -> viewModel.openLast()
                !follow(intent) -> viewModel.openLast()
            }
        }
        setContent {
            NLauncherTheme {
                SystemBarsEffect()
                NotesScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_OPEN_NOTE, viewModel.openNote?.id)
        outState.putBoolean(STATE_ALL_NOTES, viewModel.page == NotesPage.All)
    }

    override fun onStart() {
        super.onStart()
        viewModel.retrySave()
    }

    override fun onStop() {
        super.onStop()
        viewModel.retrySave()
    }

    /**
     * Does what the launcher asked. Only the alias guarded by the ecosystem permission may ask: any
     * app can start the launcher entry, with any action it likes. False when it asked for nothing.
     */
    private fun follow(intent: Intent): Boolean {
        if (intent.component?.className != ECOSYSTEM_ENTRY) return false
        val id = intent.getStringExtra(Ecosystem.EXTRA_ITEM_ID)
        when {
            intent.action == Ecosystem.ACTION_NEW_NOTE -> viewModel.startNote(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
            intent.action == Ecosystem.ACTION_OPEN_ITEM && id != null -> viewModel.open(id)
            else -> return false
        }
        return true
    }

    internal companion object {
        const val ECOSYSTEM_ENTRY = "com.vijayabaskar.nlauncher.notes.EcosystemEntry"
        private const val STATE_OPEN_NOTE = "openNote"
        private const val STATE_ALL_NOTES = "allNotes"
    }
}
