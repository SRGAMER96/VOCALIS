package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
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
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private const val TAG = "MainActivity"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            var previousCrash by remember {
                mutableStateOf(VocalisApplication.getRecordedCrash(applicationContext))
            }
            if (previousCrash != null) {
                VocalisTheme {
                    StartupErrorFallback(
                        title = "Previous session stopped unexpectedly",
                        errorMessage = previousCrash.orEmpty(),
                        primaryLabel = "Continue to Studio",
                        onPrimaryAction = {
                            VocalisApplication.clearRecordedCrash(applicationContext)
                            previousCrash = null
                        }
                    )
                }
                return@setContent
            }

            var retryTrigger by remember { mutableIntStateOf(0) }
            val containerResult = remember(retryTrigger) {
                runCatching {
                    if (FirebaseApp.getApps(applicationContext).isEmpty()) {
                        FirebaseApp.initializeApp(applicationContext)
                    }
                    AppContainer(applicationContext)
                }.onFailure { err ->
                    Log.e(TAG, "Failed to initialize Vocalis container", err)
                }
            }

            val container = containerResult.getOrNull()
            if (container == null) {
                val errorText = containerResult.exceptionOrNull()?.let {
                    "${it.javaClass.simpleName}: ${it.localizedMessage ?: "Unknown startup error"}"
                } ?: "Unable to initialize studio services."
                VocalisTheme {
                    StartupErrorFallback(
                        title = "Vocalis could not start",
                        errorMessage = errorText,
                        primaryLabel = "Retry",
                        onPrimaryAction = { retryTrigger++ }
                    )
                }
                return@setContent
            }

            val scope = rememberCoroutineScope()
            val settings by container.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val initialFirebaseUser = remember {
                runCatching { Firebase.auth.currentUser }.getOrNull()
            }
            val currentUser by remember(container) {
                container.authManager.authState
            }.collectAsStateWithLifecycle(initialValue = initialFirebaseUser)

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

                        val rawEmail = user.email.orEmpty()
                        val displayUsername = user.displayName?.takeIf { it.isNotBlank() }
                            ?: rawEmail.substringBefore("@")
                        val formattedSubtitle = if (rawEmail.endsWith("@users.vocalis.app")) {
                            "@${rawEmail.substringBefore("@")}"
                        } else {
                            rawEmail
                        }

                        VocalisRoot(
                            userDisplayName = displayUsername,
                            userEmail = formattedSubtitle,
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

@Suppress("DEPRECATION")
@Composable
private fun StartupErrorFallback(
    title: String,
    errorMessage: String,
    primaryLabel: String,
    onPrimaryAction: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(errorMessage)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("startup_error_copy_button")
                ) {
                    Text("Copy Details")
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("startup_error_retry_button")
                ) {
                    Text(primaryLabel)
                }
            }
        }
    }
}
