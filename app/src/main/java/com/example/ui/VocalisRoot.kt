package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AudioPlayerController
import com.example.data.local.TakeEntity
import com.example.data.model.AudioExportFormat
import com.example.data.model.ExportQuality
import com.example.data.model.TtsModelOption
import com.example.data.repository.VocalisRepository
import com.example.ui.components.ExportClipDialog
import com.example.ui.components.GeminiApiKeyDialog
import com.example.ui.components.StudioInspectorContent
import com.example.ui.components.WaveformPlayerBar
import com.example.ui.screens.BatchScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VoicesScreen
import com.example.ui.theme.studioAtmosphereBackground
import com.example.ui.viewmodel.BatchViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.StudioEvent
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class StudioDestination(val label: String, val icon: ImageVector) {
    STUDIO("Studio", Icons.Filled.Mic),
    VOICES("Voices", Icons.Filled.RecordVoiceOver),
    PROJECTS("Projects", Icons.Filled.FolderCopy),
    BATCH("Batch", Icons.Filled.DynamicFeed),
    HISTORY("History", Icons.Filled.History),
    SETTINGS("Settings", Icons.Filled.Settings)
}

private data class PendingSingleExport(
    val take: TakeEntity,
    val format: AudioExportFormat,
    val quality: ExportQuality
)

private data class PendingZipExport(
    val format: AudioExportFormat,
    val quality: ExportQuality
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocalisRoot(
    studioViewModel: StudioViewModel,
    libraryViewModel: LibraryViewModel,
    batchViewModel: BatchViewModel,
    settingsViewModel: SettingsViewModel,
    playerController: AudioPlayerController,
    repository: VocalisRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeDestination by remember { mutableStateOf(StudioDestination.STUDIO) }
    var showControlsSheet by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var exportTargetTake by remember { mutableStateOf<TakeEntity?>(null) }
    var pendingSingleExport by remember { mutableStateOf<PendingSingleExport?>(null) }
    var pendingZipExport by remember { mutableStateOf<PendingZipExport?>(null) }

    val studioState by studioViewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by playerController.state.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    val voices by libraryViewModel.filteredVoices.collectAsStateWithLifecycle()
    val voiceSearch by libraryViewModel.voiceSearch.collectAsStateWithLifecycle()
    val voiceTone by libraryViewModel.voiceToneFilter.collectAsStateWithLifecycle()
    val voiceGender by libraryViewModel.voiceGenderFilter.collectAsStateWithLifecycle()
    val favOnly by libraryViewModel.favoritesOnly.collectAsStateWithLifecycle()
    val favVoices by libraryViewModel.favoriteVoiceIds.collectAsStateWithLifecycle()
    val previewLoadingVoiceId by libraryViewModel.previewLoadingVoiceId.collectAsStateWithLifecycle()

    val allTakes by libraryViewModel.allTakes.collectAsStateWithLifecycle()
    val filteredHistory by libraryViewModel.filteredHistory.collectAsStateWithLifecycle()
    val historySearch by libraryViewModel.historySearch.collectAsStateWithLifecycle()

    val projects by libraryViewModel.projects.collectAsStateWithLifecycle()
    val selectedProject by libraryViewModel.selectedProject.collectAsStateWithLifecycle()
    val projectLines by libraryViewModel.projectLines.collectAsStateWithLifecycle()
    val compareLine by libraryViewModel.compareLine.collectAsStateWithLifecycle()
    val compareTakes by libraryViewModel.compareTakes.collectAsStateWithLifecycle()

    val batchState by batchViewModel.uiState.collectAsStateWithLifecycle()

    val createAudioDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = pendingSingleExport
        pendingSingleExport = null
        if (uri != null && pending != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) {
                settingsViewModel.exportTake(
                    take = pending.take,
                    format = pending.format,
                    quality = pending.quality,
                    outputStream = out
                ) { _, message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                }
            }
        }
    }

    val createZipDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val pending = pendingZipExport
        pendingZipExport = null
        if (uri != null && pending != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) {
                batchViewModel.exportAllAsZip(
                    format = pending.format,
                    quality = pending.quality,
                    outputStream = out
                ) { _, message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        studioViewModel.events.collect { event ->
            when (event) {
                is StudioEvent.ShowMessage -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.canRetry) "Retry" else null,
                        duration = if (event.canRetry) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.canRetry) {
                        studioViewModel.generateSpeech()
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        libraryViewModel.errors.collect { msg ->
            val lower = msg.lowercase()
            val needsKeyAction = "api key" in lower || "built-in ai" in lower || "app check" in lower
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (needsKeyAction) "Add Key" else null,
                duration = if (needsKeyAction) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                showApiKeyDialog = true
            }
        }
    }

    LaunchedEffect(Unit) {
        batchViewModel.messages.collect { msg ->
            val lower = msg.lowercase()
            val needsKeyAction = "api key" in lower || "built-in ai" in lower || "app check" in lower
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (needsKeyAction) "Add Key" else null,
                duration = if (needsKeyAction) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                showApiKeyDialog = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTabletOrWide = maxWidth >= 600.dp
        val isExpandedDesktop = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isTabletOrWide) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .border(
                                                width = 1.dp,
                                                brush = Brush.linearGradient(
                                                    colors = listOf(
                                                        MaterialTheme.colorScheme.primary,
                                                        MaterialTheme.colorScheme.secondary
                                                    )
                                                ),
                                                shape = RoundedCornerShape(10.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Vocalis", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = if (settings.useCustomApiKey && settings.customApiKey.isNotBlank()) {
                                                "Gemini TTS • Custom Key"
                                            } else {
                                                "Gemini TTS • Built-in"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val hasKey = settings.useCustomApiKey && settings.customApiKey.isNotBlank()
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (hasKey) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { showApiKeyDialog = true }
                                            .testTag("topbar_api_key_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Key,
                                                contentDescription = "Configure Gemini API Key",
                                                tint = if (hasKey) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (hasKey) "Key Active" else "API Key",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (hasKey) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                }
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { activeDestination = StudioDestination.SETTINGS },
                                        modifier = Modifier.testTag("topbar_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = "Open Settings",
                                            tint = if (activeDestination == StudioDestination.SETTINGS) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            },
            bottomBar = {
                if (!isTabletOrWide) {
                    val mobileNavItems = listOf(
                        StudioDestination.STUDIO,
                        StudioDestination.VOICES,
                        StudioDestination.PROJECTS,
                        StudioDestination.BATCH,
                        StudioDestination.HISTORY
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            mobileNavItems.forEach { dest ->
                                NavigationBarItem(
                                    selected = activeDestination == dest,
                                    onClick = { activeDestination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_tab_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .studioAtmosphereBackground()
                    .padding(innerPadding)
            ) {
                if (isTabletOrWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            Box(
                                modifier = Modifier
                                    .padding(vertical = 10.dp)
                                    .size(40.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = "Vocalis Studio",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    ) {
                        StudioDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = activeDestination == dest,
                                onClick = { activeDestination = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_tab_${dest.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outline)
                }

                // Center Workspace + Sticky Audio Player
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        when (activeDestination) {
                            StudioDestination.STUDIO -> {
                                val hasCustomApiKey = settings.useCustomApiKey && settings.customApiKey.isNotBlank()
                                val activeModelLabel = TtsModelOption.entries
                                    .firstOrNull { it.modelId == settings.preferredModelId }
                                    ?.displayName
                                    ?: settings.preferredModelId
                                StudioScreen(
                                    uiState = studioState,
                                    showCompactInspectorTrigger = !isExpandedDesktop,
                                    hasCustomApiKey = hasCustomApiKey,
                                    activeModelLabel = activeModelLabel,
                                    onOpenControlsSheet = { showControlsSheet = true },
                                    onOpenApiKeyDialog = { showApiKeyDialog = true },
                                    onDismissError = studioViewModel::dismissError,
                                    onScriptChange = studioViewModel::updateScript,
                                    onInsertPause = studioViewModel::insertPauseMarker,
                                    onInsertEmphasis = studioViewModel::insertEmphasisMarker,
                                    onInsertSpeakerTurn = studioViewModel::insertSpeakerTurn,
                                    onApplySample = studioViewModel::applySampleScript,
                                    onClearScript = studioViewModel::clearScript,
                                    onClearTargetLine = studioViewModel::clearTargetProjectLine,
                                    onGenerateClick = studioViewModel::generateSpeech,
                                    onCancelClick = studioViewModel::cancelGeneration
                                )
                            }
                            StudioDestination.VOICES -> {
                                VoicesScreen(
                                    voices = voices,
                                    searchQuery = voiceSearch,
                                    selectedTone = voiceTone,
                                    selectedGender = voiceGender,
                                    favoritesOnly = favOnly,
                                    favoriteVoiceIds = favVoices,
                                    activePrimaryVoiceId = studioState.primaryVoiceId,
                                    activeSecondaryVoiceId = studioState.secondaryVoiceId,
                                    isMultiSpeakerMode = studioState.isMultiSpeaker,
                                    previewLoadingVoiceId = previewLoadingVoiceId,
                                    playingClipId = playbackState.activeClipId,
                                    isPlaying = playbackState.isPlaying,
                                    onSearchChange = libraryViewModel::setVoiceSearch,
                                    onToneSelect = libraryViewModel::setVoiceToneFilter,
                                    onGenderSelect = libraryViewModel::setVoiceGenderFilter,
                                    onToggleFavoritesOnly = libraryViewModel::toggleFavoritesOnly,
                                    onToggleFavoriteVoice = libraryViewModel::toggleFavoriteVoice,
                                    onPreviewVoice = libraryViewModel::previewVoice,
                                    onUsePrimaryVoice = { voice ->
                                        studioViewModel.selectPrimaryVoice(voice.id)
                                        activeDestination = StudioDestination.STUDIO
                                    },
                                    onUseSecondaryVoice = { voice ->
                                        studioViewModel.selectSecondaryVoice(voice.id)
                                    }
                                )
                            }
                            StudioDestination.PROJECTS -> {
                                ProjectsScreen(
                                    projects = projects,
                                    selectedProject = selectedProject,
                                    projectLines = projectLines,
                                    allTakes = allTakes,
                                    compareLine = compareLine,
                                    compareTakes = compareTakes,
                                    playingClipId = playbackState.activeClipId,
                                    isPlaying = playbackState.isPlaying,
                                    onOpenProject = libraryViewModel::openProject,
                                    onOpenCompareLine = libraryViewModel::openCompareTakes,
                                    onCreateProject = libraryViewModel::createProject,
                                    onDeleteProject = libraryViewModel::deleteProject,
                                    onAddLine = libraryViewModel::addLineToCurrentProject,
                                    onDeleteLine = libraryViewModel::deleteLine,
                                    onRecordLineInStudio = { line ->
                                        studioViewModel.attachProjectLine(line)
                                        activeDestination = StudioDestination.STUDIO
                                    },
                                    onPlayTake = libraryViewModel::playTake,
                                    onPromoteWinner = libraryViewModel::promoteTakeAsWinner
                                )
                            }
                            StudioDestination.BATCH -> {
                                BatchScreen(
                                    uiState = batchState,
                                    defaultQuality = settings.defaultExportQuality,
                                    onRawTextChange = batchViewModel::updateRawText,
                                    onLoadSampleBatch = batchViewModel::loadSampleBatch,
                                    onVoiceChange = batchViewModel::setVoiceId,
                                    onStartBatch = batchViewModel::startBatch,
                                    onCancelBatch = batchViewModel::cancelBatch,
                                    onRetryItem = batchViewModel::retrySingleItem,
                                    onPlayItem = batchViewModel::playBatchItem,
                                    onRequestExportZip = { format, quality ->
                                        pendingZipExport = PendingZipExport(format, quality)
                                        createZipDocLauncher.launch("vocalis_batch_${System.currentTimeMillis() / 1000}.zip")
                                    }
                                )
                            }
                            StudioDestination.HISTORY -> {
                                HistoryScreen(
                                    takes = filteredHistory,
                                    searchQuery = historySearch,
                                    playingClipId = playbackState.activeClipId,
                                    isPlaying = playbackState.isPlaying,
                                    onSearchChange = libraryViewModel::setHistorySearch,
                                    onPlayTake = libraryViewModel::playTake,
                                    onLoadIntoEditor = { take ->
                                        studioViewModel.loadTakeIntoEditor(take)
                                        activeDestination = StudioDestination.STUDIO
                                    },
                                    onRenameTake = libraryViewModel::renameTake,
                                    onToggleFavorite = libraryViewModel::toggleTakeFavorite,
                                    onExportTake = { exportTargetTake = it },
                                    onDeleteTake = libraryViewModel::deleteTake
                                )
                            }
                            StudioDestination.SETTINGS -> {
                                SettingsScreen(
                                    settings = settings,
                                    onSaveApiKey = settingsViewModel::saveCustomApiKey,
                                    onToggleCustomApiKey = settingsViewModel::setUseCustomApiKey,
                                    onModelChange = settingsViewModel::setPreferredModel,
                                    onDefaultVoiceChange = settingsViewModel::setDefaultVoice,
                                    onDefaultStyleChange = settingsViewModel::setDefaultStylePreset,
                                    onDefaultQualityChange = settingsViewModel::setDefaultExportQuality,
                                    onThemeModeChange = settingsViewModel::setThemeMode,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                        }
                    }

                    // Persistent Waveform Audio Player Bar
                    if (playbackState.activeClipId != null) {
                        val activeTake = remember(playbackState.activeClipId, allTakes) {
                            allTakes.firstOrNull { it.id == playbackState.activeClipId }
                        }
                        WaveformPlayerBar(
                            playbackState = playbackState,
                            onTogglePlayPause = playerController::togglePlayPause,
                            onSeekFraction = playerController::seekToFraction,
                            onSkipBack = { playerController.skipByMs(-5000L) },
                            onSkipForward = { playerController.skipByMs(5000L) },
                            onSpeedChange = playerController::setSpeed,
                            onVolumeChange = playerController::setVolume,
                            onToggleLoop = playerController::toggleLoop,
                            onExportClick = activeTake?.let { take -> { exportTargetTake = take } },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Docked Right Inspector Panel on Expanded Tablet / Foldable Screens
                if (isExpandedDesktop && activeDestination == StudioDestination.STUDIO) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outline)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .width(330.dp)
                            .fillMaxHeight()
                    ) {
                        StudioInspectorContent(
                            studioState = studioState,
                            playbackSpeed = playbackState.speed,
                            onPrimaryVoiceChange = studioViewModel::selectPrimaryVoice,
                            onSecondaryVoiceChange = studioViewModel::selectSecondaryVoice,
                            onToggleMultiSpeaker = studioViewModel::toggleMultiSpeaker,
                            onStylePresetSelect = studioViewModel::selectStylePreset,
                            onStyleDirectionChange = studioViewModel::updateStyleDirection,
                            onLanguageChange = studioViewModel::selectLanguage,
                            onToggleSplitParagraphs = studioViewModel::toggleSplitParagraphs,
                            onSpeedChange = playerController::setSpeed,
                            onBrowseAllVoices = { activeDestination = StudioDestination.VOICES }
                        )
                    }
                }
            }
        }
    }

    // Expandable Controls Sheet for Compact / Medium Widths
    if (showControlsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showControlsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            StudioInspectorContent(
                studioState = studioState,
                playbackSpeed = playbackState.speed,
                onPrimaryVoiceChange = studioViewModel::selectPrimaryVoice,
                onSecondaryVoiceChange = studioViewModel::selectSecondaryVoice,
                onToggleMultiSpeaker = studioViewModel::toggleMultiSpeaker,
                onStylePresetSelect = studioViewModel::selectStylePreset,
                onStyleDirectionChange = studioViewModel::updateStyleDirection,
                onLanguageChange = studioViewModel::selectLanguage,
                onToggleSplitParagraphs = studioViewModel::toggleSplitParagraphs,
                onSpeedChange = playerController::setSpeed,
                onBrowseAllVoices = {
                    showControlsSheet = false
                    activeDestination = StudioDestination.VOICES
                }
            )
        }
    }

    // Export Clip Dialog (WAV / MP3 + Quality + Custom Filename)
    exportTargetTake?.let { take ->
        ExportClipDialog(
            take = take,
            defaultQuality = settings.defaultExportQuality,
            onDismiss = { exportTargetTake = null },
            onSaveToDevice = { fileName, format, quality ->
                exportTargetTake = null
                pendingSingleExport = PendingSingleExport(take, format, quality)
                createAudioDocLauncher.launch("$fileName.${format.extension}")
            },
            onShareAudio = { fileName, format, quality ->
                exportTargetTake = null
                scope.launch {
                    try {
                        val exportFile = withContext(Dispatchers.IO) {
                            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val f = File(dir, "$fileName.${format.extension}")
                            FileOutputStream(f).use { fos ->
                                repository.exportAudioToStream(take.audioFilePath, format, quality, fos)
                            }
                            f
                        }
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            exportFile
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = format.mimeType
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Voiceover"))
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar(e.localizedMessage ?: "Failed to share audio.")
                    }
                }
            }
        )
    }

    if (showApiKeyDialog) {
        GeminiApiKeyDialog(
            currentApiKey = settings.customApiKey,
            isCustomKeyEnabled = settings.useCustomApiKey,
            preferredModelId = settings.preferredModelId,
            onDismiss = { showApiKeyDialog = false },
            onSaveAndActivate = { apiKey, modelId ->
                settingsViewModel.saveCustomApiKey(apiKey)
                settingsViewModel.setUseCustomApiKey(true)
                settingsViewModel.setPreferredModel(modelId)
                studioViewModel.dismissError()
                showApiKeyDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Gemini API key saved and activated.")
                }
            },
            onClearAndUseBuiltIn = {
                settingsViewModel.saveCustomApiKey("")
                settingsViewModel.setUseCustomApiKey(false)
                studioViewModel.dismissError()
                showApiKeyDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Custom API key removed.")
                }
            }
        )
    }
}
