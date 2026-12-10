package com.vijayabaskar.nlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.theme.NLauncherTheme
import com.vijayabaskar.nlauncher.ui.LauncherScreen
import com.vijayabaskar.nlauncher.ui.LauncherViewModel

class LauncherActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NLauncherTheme {
                val results by viewModel.results.collectAsStateWithLifecycle()
                LauncherScreen(
                    query = viewModel.query,
                    results = results,
                    onQueryChange = viewModel::onQueryChange,
                    onLaunch = viewModel::launch,
                    loadIcon = viewModel::loadIcon,
                )
            }
        }
    }

    // Home pressed while the launcher is already in front arrives here, not in onCreate.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.clearQuery()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.clearQuery()
    }
}
