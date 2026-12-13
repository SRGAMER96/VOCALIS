package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.prefs.UserSettings
import com.example.di.AppContainer
import com.example.ui.VocalisRoot
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.VocalisTheme
import com.example.ui.viewmodel.BatchViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val container = AppContainer(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val settings by container.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val currentUser by remember {
                container.authManager.authState
            }.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            VocalisTheme(themeMode = settings.themeMode) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(authManager = container.authManager)
                } else {
                    key(user.uid) {
                        LaunchedEffect(user.uid) {
                            container.authManager.syncActiveUid(user.uid)
                            container.cloudSyncRepository.ensureUserProfile(user)
                        }

                        val studioViewModel: StudioViewModel = viewModel(
                            key = "studio_${user.uid}",
                            factory = StudioViewModel.Factory(
                                container.repository,
                                container.playerController
                            )
                        )
                        val libraryViewModel: LibraryViewModel = viewModel(
                            key = "library_${user.uid}",
                            factory = LibraryViewModel.Factory(
                                container.repository,
                                container.settingsRepository,
                                container.playerController
                            )
                        )
                        val batchViewModel: BatchViewModel = viewModel(
                            key = "batch_${user.uid}",
                            factory = BatchViewModel.Factory(
                                container.repository,
                                container.playerController
                            )
                        )
                        val settingsViewModel: SettingsViewModel = viewModel(
                            key = "settings_${user.uid}",
                            factory = SettingsViewModel.Factory(
                                container.settingsRepository,
                                container.repository
                            )
                        )

                        VocalisRoot(
                            userDisplayName = user.displayName.orEmpty(),
                            userEmail = user.email.orEmpty(),
                            onSignOut = {
                                scope.launch {
                                    container.playerController.stopAndClear()
                                    container.authManager.signOut(this@MainActivity)
                                }
                            },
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
    }
}
