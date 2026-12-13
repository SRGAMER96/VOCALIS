package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlayerController
import com.example.audio.AudioProcessor
import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptLineEntity
import com.example.data.local.TakeEntity
import com.example.data.model.VoiceCatalog
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceProfile
import com.example.data.prefs.SettingsRepository
import com.example.data.repository.VocalisRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "LibraryViewModel"

class LibraryViewModel(
    private val repository: VocalisRepository,
    private val settingsRepository: SettingsRepository,
    private val playerController: AudioPlayerController
) : ViewModel() {

    private val _voiceSearch = MutableStateFlow("")
    val voiceSearch: StateFlow<String> = _voiceSearch.asStateFlow()

    private val _voiceToneFilter = MutableStateFlow("All")
    val voiceToneFilter: StateFlow<String> = _voiceToneFilter.asStateFlow()

    private val _voiceGenderFilter = MutableStateFlow<VoiceGender?>(null)
    val voiceGenderFilter: StateFlow<VoiceGender?> = _voiceGenderFilter.asStateFlow()

    private val _favoritesOnly = MutableStateFlow(false)
    val favoritesOnly: StateFlow<Boolean> = _favoritesOnly.asStateFlow()

    private val _previewLoadingVoiceId = MutableStateFlow<String?>(null)
    val previewLoadingVoiceId: StateFlow<String?> = _previewLoadingVoiceId.asStateFlow()

    private val _historySearch = MutableStateFlow("")
    val historySearch: StateFlow<String> = _historySearch.asStateFlow()

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _selectedLineId = MutableStateFlow<String?>(null)
    val selectedLineId: StateFlow<String?> = _selectedLineId.asStateFlow()

    private val _compareLineId = MutableStateFlow<String?>(null)
    val compareLineId: StateFlow<String?> = _compareLineId.asStateFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private var previewJob: Job? = null

    val favoriteVoiceIds: StateFlow<Set<String>> = settingsRepository.settingsFlow
        .combine(flowOf(Unit)) { settings, _ -> settings.favoriteVoiceIds }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val filteredVoices: StateFlow<List<VoiceProfile>> = combine(
        _voiceSearch,
        _voiceToneFilter,
        _voiceGenderFilter,
        _favoritesOnly,
        favoriteVoiceIds
    ) { query, tone, gender, favOnly, favs ->
        val q = query.trim().lowercase()
        VoiceCatalog.allVoices.filter { voice ->
            val matchesQuery = q.isEmpty() ||
                voice.name.lowercase().contains(q) ||
                voice.primaryTone.lowercase().contains(q) ||
                voice.description.lowercase().contains(q) ||
                voice.tags.any { it.contains(q) }
            val matchesTone = tone == "All" ||
                voice.primaryTone.equals(tone, ignoreCase = true) ||
                voice.tags.any { it.equals(tone, ignoreCase = true) }
            val matchesGender = gender == null || voice.gender == gender
            val matchesFav = !favOnly || favs.contains(voice.id)
            matchesQuery && matchesTone && matchesGender && matchesFav
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoiceCatalog.allVoices)

    val allTakes: StateFlow<List<TakeEntity>> = repository.allTakes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredHistory: StateFlow<List<TakeEntity>> = combine(
        allTakes,
        _historySearch
    ) { takes, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) takes
        else takes.filter {
            it.label.lowercase().contains(q) ||
                it.scriptSnapshot.lowercase().contains(q) ||
                it.voicePrimary.lowercase().contains(q) ||
                it.styleDirection.lowercase().contains(q)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val selectedProject: StateFlow<ProjectEntity?> = _selectedProjectId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeProject(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val projectLines: StateFlow<List<ScriptLineEntity>> = _selectedProjectId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.getLinesForProject(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val compareLine: StateFlow<ScriptLineEntity?> = combine(_compareLineId, _selectedProjectId) { lineId, projectId ->
        lineId to projectId
    }.flatMapLatest { (lineId, projectId) ->
        if (lineId == null) flowOf(null) else repository.observeLine(lineId, projectId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val compareTakes: StateFlow<List<TakeEntity>> = _compareLineId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.getTakesForLine(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setVoiceSearch(query: String) { _voiceSearch.value = query }
    fun setVoiceToneFilter(tone: String) { _voiceToneFilter.value = tone }
    fun setVoiceGenderFilter(gender: VoiceGender?) { _voiceGenderFilter.value = gender }
    fun toggleFavoritesOnly() { _favoritesOnly.value = !_favoritesOnly.value }
    fun setHistorySearch(query: String) { _historySearch.value = query }

    fun toggleFavoriteVoice(voiceId: String) {
        viewModelScope.launch {
            settingsRepository.toggleFavoriteVoice(voiceId)
            val uid = repository.currentActiveUid() ?: return@launch
            val updated = settingsRepository.settingsFlow.first()
            repository.pushPreferencesToCloud(uid, updated)
        }
    }

    fun previewVoice(voice: VoiceProfile) {
        val currentPlayingId = playerController.state.value.activeClipId
        val previewClipId = "preview_${voice.id}"
        if (currentPlayingId == previewClipId && playerController.state.value.isPlaying) {
            playerController.pause()
            return
        }
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            _previewLoadingVoiceId.value = voice.id
            try {
                val wavFile = repository.getOrGenerateVoicePreview(voice)
                val (pcm, _) = AudioProcessor.readPcmFromWavFile(wavFile)
                val peaks = AudioProcessor.extractWaveformPeaks(pcm, 48)
                playerController.loadAndPlay(
                    clipId = previewClipId,
                    title = "${voice.name} (5s Preview)",
                    subtitle = "${voice.gender.label} • ${voice.primaryTone}",
                    filePath = wavFile.absolutePath,
                    waveformPeaks = peaks,
                    autoPlay = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice preview failed", e)
                _errors.tryEmit(e.localizedMessage ?: "Failed to generate voice preview.")
            } finally {
                _previewLoadingVoiceId.value = null
            }
        }
    }

    fun playTake(take: TakeEntity) {
        val fileExists = take.audioFilePath.isNotBlank() && java.io.File(take.audioFilePath).exists()
        if (!fileExists) {
            _errors.tryEmit("Audio file was created on another device. Tap Re-edit to regenerate it locally.")
            return
        }
        val peaks = take.waveformPeaksCsv.split(",").mapNotNull { it.toFloatOrNull() }
        val voiceLabel = if (take.isMultiSpeaker && take.voiceSecondary != null) {
            "${take.voicePrimary} & ${take.voiceSecondary}"
        } else {
            take.voicePrimary
        }
        playerController.loadAndPlay(
            clipId = take.id,
            title = take.label,
            subtitle = "$voiceLabel • ${take.languageCode}",
            filePath = take.audioFilePath,
            waveformPeaks = peaks,
            autoPlay = true
        )
    }

    fun renameTake(takeId: String, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.renameTake(takeId, newName) }
                .onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to rename take.") }
        }
    }

    fun toggleTakeFavorite(take: TakeEntity) {
        viewModelScope.launch {
            runCatching { repository.toggleTakeFavorite(take.id, !take.isFavorite) }
                .onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to update favorite.") }
        }
    }

    fun deleteTake(take: TakeEntity) {
        viewModelScope.launch {
            if (playerController.state.value.activeClipId == take.id) {
                playerController.stopAndClear()
            }
            runCatching { repository.deleteTake(take) }
                .onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to delete take.") }
        }
    }

    fun openProject(projectId: String?) {
        _selectedProjectId.value = projectId
        _compareLineId.value = null
    }

    fun openCompareTakes(lineId: String?) {
        _compareLineId.value = lineId
    }

    fun createProject(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching {
                val created = repository.createProject(name, description)
                _selectedProjectId.value = created.id
            }.onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to create project.") }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            if (_selectedProjectId.value == projectId) {
                _selectedProjectId.value = null
                _compareLineId.value = null
            }
            runCatching { repository.deleteProject(projectId) }
                .onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to delete project.") }
        }
    }

    fun addLineToCurrentProject(title: String, scriptText: String, isMultiSpeaker: Boolean) {
        val projectId = _selectedProjectId.value ?: return
        if (title.isBlank() || scriptText.isBlank()) return
        viewModelScope.launch {
            val nextIndex = projectLines.value.size
            runCatching { repository.addLineToProject(projectId, title, scriptText, nextIndex, isMultiSpeaker) }
                .onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to add script line.") }
        }
    }

    fun deleteLine(lineId: String) {
        val projectId = _selectedProjectId.value
        viewModelScope.launch {
            if (_compareLineId.value == lineId) _compareLineId.value = null
            runCatching { repository.deleteLine(lineId, projectId) }
                .onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to delete line.") }
        }
    }

    fun promoteTakeAsWinner(lineId: String, takeId: String) {
        val projectId = _selectedProjectId.value
        viewModelScope.launch {
            runCatching { repository.promoteTakeAsSelected(lineId, takeId, projectId) }
                .onFailure { if (it is CancellationException) throw it else _errors.tryEmit(it.localizedMessage ?: "Failed to select winning take.") }
        }
    }

    class Factory(
        private val repository: VocalisRepository,
        private val settingsRepository: SettingsRepository,
        private val playerController: AudioPlayerController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository, settingsRepository, playerController) as T
        }
    }
}
