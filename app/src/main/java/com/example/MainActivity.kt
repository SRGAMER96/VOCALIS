package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.di.AppContainer
import com.example.ui.VocalisRoot
import com.example.ui.theme.VocalisTheme
import com.example.ui.viewmodel.BatchViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val container = AppContainer(applicationContext)
        val studioViewModel = ViewModelProvider(
            this,
            StudioViewModel.Factory(container.repository, container.playerController)
        )[StudioViewModel::class.java]
        val libraryViewModel = ViewModelProvider(
            this,
            LibraryViewModel.Factory(
                container.repository,
                container.settingsRepository,
                container.playerController
            )
        )[LibraryViewModel::class.java]
        val batchViewModel = ViewModelProvider(
            this,
            BatchViewModel.Factory(container.repository, container.playerController)
        )[BatchViewModel::class.java]
        val settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModel.Factory(container.settingsRepository, container.repository)
        )[SettingsViewModel::class.java]

        setContent {
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            VocalisTheme(themeMode = settings.themeMode) {
                VocalisRoot(
                    studioViewModel = studioViewModel,
                    libraryViewModel = libraryViewModel,
                    batchViewModel = batchViewModel,
                    settingsViewModel = settingsViewModel,
                    playerController = container.playerController,
                    repository = container.repository
                )
            }
        }
    }
}
