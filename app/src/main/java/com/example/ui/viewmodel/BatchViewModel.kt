package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlayerController
import com.example.data.local.TakeEntity
import com.example.data.model.AudioExportFormat
import com.example.data.model.ExportQuality
import com.example.data.model.StylePreset
import com.example.data.repository.VocalisRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.OutputStream
import java.util.UUID

private const val TAG = "BatchViewModel"

sealed interface BatchItemStatus {
    data object Queued : BatchItemStatus
    data object Generating : BatchItemStatus
    data class Done(val take: TakeEntity) : BatchItemStatus
    data class Failed(val error: String) : BatchItemStatus
}

data class BatchClipItem(
    val id: String = UUID.randomUUID().toString(),
    val index: Int,
    val text: String,
    val status: BatchItemStatus = BatchItemStatus.Queued
)

data class BatchUiState(
    val rawLinesText: String = "",
    val items: List<BatchClipItem> = emptyList(),
    val voiceId: String = "Kore",
    val styleDirection: String = StylePreset.NARRATION.directionPrompt,
    val languageCode: String = "auto",
    val isRunning: Boolean = false
) {
    val completedCount: Int get() = items.count { it.status is BatchItemStatus.Done }
    val totalCount: Int get() = items.size
}

class BatchViewModel(
    private val repository: VocalisRepository,
    private val playerController: AudioPlayerController
) : ViewModel() {

    private val _uiState = MutableStateFlow(BatchUiState())
    val uiState: StateFlow<BatchUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var batchJob: Job? = null

    init {
        viewModelScope.launch {
            val defaults = repository.settingsFlow.first()
            _uiState.update {
                it.copy(
                    voiceId = defaults.defaultVoiceId,
                    styleDirection = defaults.defaultStylePreset.directionPrompt,
                    languageCode = defaults.defaultLanguageCode
                )
            }
        }
    }

    fun updateRawText(text: String) {
        val parsed = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, line ->
                val existing = _uiState.value.items.getOrNull(idx)
                if (existing != null && existing.text == line) {
                    existing
                } else {
                    BatchClipItem(index = idx + 1, text = line)
                }
            }
        _uiState.update { it.copy(rawLinesText = text, items = parsed) }
    }

    fun loadSampleBatch() {
        val sample = listOf(
            "Scene one: Welcome aboard the midnight express to Horizon Station.",
            "Scene two: Please keep your belongings secure while the doors close.",
            "Scene three: Next stop, Central Observatory—transfer for Orbital Line B.",
            "Scene four: Thank you for traveling with Vocalis Transit."
        ).joinToString("\n")
        updateRawText(sample)
    }

    fun setVoiceId(voiceId: String) { _uiState.update { it.copy(voiceId = voiceId) } }
    fun setStyleDirection(direction: String) { _uiState.update { it.copy(styleDirection = direction) } }
    fun setLanguageCode(code: String) { _uiState.update { it.copy(languageCode = code) } }

    fun startBatch() {
        val current = _uiState.value
        if (current.isRunning) return
        if (current.items.isEmpty()) {
            _messages.tryEmit("Paste at least one line to generate a batch.")
            return
        }

        batchJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunning = true) }
            val itemsSnapshot = _uiState.value.items
            for (item in itemsSnapshot) {
                if (item.status is BatchItemStatus.Done) continue
                synthesizeSingleItem(item.id)
            }
            _uiState.update { it.copy(isRunning = false) }
            val doneCount = _uiState.value.completedCount
            _messages.emit("Batch finished: $doneCount of ${_uiState.value.totalCount} clips ready.")
        }
    }

    fun retrySingleItem(itemId: String) {
        if (_uiState.value.isRunning) return
        viewModelScope.launch {
            synthesizeSingleItem(itemId)
        }
    }

    fun cancelBatch() {
        batchJob?.cancel()
        batchJob = null
        _uiState.update { state ->
            state.copy(
                isRunning = false,
                items = state.items.map {
                    if (it.status is BatchItemStatus.Generating) it.copy(status = BatchItemStatus.Queued) else it
                }
            )
        }
    }

    private suspend fun synthesizeSingleItem(itemId: String) {
        val state = _uiState.value
        val item = state.items.firstOrNull { it.id == itemId } ?: return
        updateItemStatus(itemId, BatchItemStatus.Generating)
        try {
            val take = repository.generateVoiceover(
                rawScript = item.text,
                primaryVoiceId = state.voiceId,
                secondaryVoiceId = null,
                isMultiSpeaker = false,
                styleDirection = state.styleDirection,
                languageCode = state.languageCode,
                splitParagraphs = false,
                label = "Batch #${item.index}: ${item.text.take(24)}",
                onProgress = {}
            )
            updateItemStatus(itemId, BatchItemStatus.Done(take))
        } catch (e: CancellationException) {
            updateItemStatus(itemId, BatchItemStatus.Queued)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Batch item ${item.index} failed", e)
            updateItemStatus(itemId, BatchItemStatus.Failed(e.localizedMessage ?: "Generation failed"))
        }
    }

    private fun updateItemStatus(itemId: String, status: BatchItemStatus) {
        _uiState.update { state ->
            state.copy(
                items = state.items.map { if (it.id == itemId) it.copy(status = status) else it }
            )
        }
    }

    fun playBatchItem(item: BatchClipItem) {
        val take = (item.status as? BatchItemStatus.Done)?.take ?: return
        val peaks = take.waveformPeaksCsv.split(",").mapNotNull { it.toFloatOrNull() }
        playerController.loadAndPlay(
            clipId = take.id,
            title = "Clip #${item.index}",
            subtitle = "${take.voicePrimary} • Batch",
            filePath = take.audioFilePath,
            waveformPeaks = peaks,
            autoPlay = true
        )
    }

    fun exportAllAsZip(
        format: AudioExportFormat,
        quality: ExportQuality,
        outputStream: OutputStream,
        onComplete: (Boolean, String) -> Unit
    ) {
        val completed = _uiState.value.items.mapNotNull { item ->
            val take = (item.status as? BatchItemStatus.Done)?.take ?: return@mapNotNull null
            val slug = item.text.lowercase()
                .replace(Regex("""[^a-z0-9]+"""), "_")
                .trim('_')
                .take(24)
                .ifBlank { "clip" }
            val name = String.format("%02d_%s", item.index, slug)
            name to take.audioFilePath
        }
        if (completed.isEmpty()) {
            onComplete(false, "No completed clips to archive.")
            return
        }
        viewModelScope.launch {
            try {
                repository.exportBatchZipToStream(completed, format, quality, outputStream)
                onComplete(true, "Exported ${completed.size} clips to ZIP archive.")
            } catch (e: Exception) {
                Log.e(TAG, "ZIP export failed", e)
                onComplete(false, e.localizedMessage ?: "ZIP export failed.")
            }
        }
    }

    class Factory(
        private val repository: VocalisRepository,
        private val playerController: AudioPlayerController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BatchViewModel(repository, playerController) as T
        }
    }
}
