package com.example.ui.viewmodel

import android.util.Log
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioPlayerController
import com.example.audio.AudioProcessor
import com.example.data.local.ScriptLineEntity
import com.example.data.local.TakeEntity
import com.example.data.model.SampleScript
import com.example.data.model.StylePreset
import com.example.data.model.VoiceCatalog
import com.example.data.repository.GenerationProgress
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

private const val TAG = "StudioViewModel"

data class StudioUiState(
    val scriptField: TextFieldValue = TextFieldValue(""),
    val primaryVoiceId: String = "Kore",
    val secondaryVoiceId: String = "Puck",
    val isMultiSpeaker: Boolean = false,
    val selectedStylePreset: StylePreset? = StylePreset.NARRATION,
    val styleDirection: String = StylePreset.NARRATION.directionPrompt,
    val languageCode: String = "auto",
    val splitParagraphs: Boolean = true,
    val activeTargetLineId: String? = null,
    val activeTargetProjectId: String? = null,
    val activeTargetLineTitle: String? = null,
    val isGenerating: Boolean = false,
    val generationProgress: GenerationProgress? = null,
    val lastGeneratedTake: TakeEntity? = null,
    val errorMessage: String? = null
) {
    val charCount: Int get() = scriptField.text.length
    val wordCount: Int get() = AudioProcessor.countWords(scriptField.text)
    val estimatedChunks: Int
        get() = AudioProcessor.estimateChunkCount(
            rawScript = scriptField.text,
            splitParagraphs = splitParagraphs,
            isMultiSpeaker = isMultiSpeaker
        )
}

sealed interface StudioEvent {
    data class ShowMessage(val message: String, val canRetry: Boolean = false) : StudioEvent
}

class StudioViewModel(
    private val repository: VocalisRepository,
    private val playerController: AudioPlayerController
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StudioEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StudioEvent> = _events.asSharedFlow()

    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            val defaults = repository.settingsFlow.first()
            _uiState.update {
                it.copy(
                    primaryVoiceId = defaults.defaultVoiceId,
                    selectedStylePreset = defaults.defaultStylePreset,
                    styleDirection = defaults.defaultStylePreset.directionPrompt,
                    languageCode = defaults.defaultLanguageCode
                )
            }
        }
    }

    fun updateScript(value: TextFieldValue) {
        _uiState.update { it.copy(scriptField = value, errorMessage = null) }
    }

    fun clearScript() {
        _uiState.update {
            it.copy(
                scriptField = TextFieldValue(""),
                activeTargetLineId = null,
                activeTargetProjectId = null,
                activeTargetLineTitle = null,
                errorMessage = null
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun insertPauseMarker(secondsTag: String) {
        val current = _uiState.value.scriptField
        val text = current.text
        val start = current.selection.min.coerceIn(0, text.length)
        val end = current.selection.max.coerceIn(0, text.length)
        val marker = "[pause:$secondsTag]"
        val prefixSpace = if (start > 0 && !text[start - 1].isWhitespace()) " " else ""
        val suffixSpace = if (end < text.length && !text[end].isWhitespace()) " " else ""
        val inserted = "$prefixSpace$marker$suffixSpace"
        val updatedText = text.substring(0, start) + inserted + text.substring(end)
        val cursor = start + inserted.length
        _uiState.update {
            it.copy(scriptField = TextFieldValue(updatedText, TextRange(cursor)))
        }
    }

    fun insertEmphasisMarker() {
        val current = _uiState.value.scriptField
        val text = current.text
        val start = current.selection.min.coerceIn(0, text.length)
        val end = current.selection.max.coerceIn(0, text.length)
        if (start < end) {
            val selected = text.substring(start, end)
            val wrapped = "*$selected*"
            val updated = text.substring(0, start) + wrapped + text.substring(end)
            _uiState.update {
                it.copy(scriptField = TextFieldValue(updated, TextRange(start + wrapped.length)))
            }
        } else {
            val placeholder = "*emphasized*"
            val updated = text.substring(0, start) + placeholder + text.substring(end)
            _uiState.update {
                it.copy(
                    scriptField = TextFieldValue(
                        updated,
                        TextRange(start + 1, start + placeholder.length - 1)
                    )
                )
            }
        }
    }

    fun insertSpeakerTurn(speakerSlot: Int) {
        val current = _uiState.value.scriptField
        val text = current.text
        val prefix = if (text.isNotBlank() && !text.endsWith("\n")) "\n" else ""
        val label = "Speaker$speakerSlot: "
        val updated = text + prefix + label
        _uiState.update {
            it.copy(
                isMultiSpeaker = true,
                scriptField = TextFieldValue(updated, TextRange(updated.length))
            )
        }
    }

    fun applySampleScript(sample: SampleScript) {
        _uiState.update {
            it.copy(
                scriptField = TextFieldValue(sample.script, TextRange(sample.script.length)),
                primaryVoiceId = sample.voiceId,
                secondaryVoiceId = sample.secondaryVoiceId ?: it.secondaryVoiceId,
                isMultiSpeaker = sample.isMultiSpeaker,
                selectedStylePreset = sample.stylePreset,
                styleDirection = sample.customDirection,
                languageCode = sample.languageCode,
                activeTargetLineId = null,
                activeTargetProjectId = null,
                activeTargetLineTitle = null,
                errorMessage = null
            )
        }
    }

    fun selectPrimaryVoice(voiceId: String) {
        _uiState.update { it.copy(primaryVoiceId = voiceId) }
    }

    fun selectSecondaryVoice(voiceId: String) {
        _uiState.update { it.copy(secondaryVoiceId = voiceId) }
    }

    fun toggleMultiSpeaker(enabled: Boolean) {
        _uiState.update { state ->
            var nextField = state.scriptField
            if (enabled && state.scriptField.text.isBlank()) {
                val starter = "Speaker1: Welcome back to the studio.\nSpeaker2: Thanks! Let's record our first multi-speaker take."
                nextField = TextFieldValue(starter, TextRange(starter.length))
            }
            state.copy(isMultiSpeaker = enabled, scriptField = nextField)
        }
    }

    fun selectStylePreset(preset: StylePreset) {
        _uiState.update {
            it.copy(
                selectedStylePreset = preset,
                styleDirection = preset.directionPrompt
            )
        }
    }

    fun updateStyleDirection(direction: String) {
        _uiState.update {
            it.copy(
                styleDirection = direction,
                selectedStylePreset = StylePreset.entries.firstOrNull { p ->
                    p.directionPrompt == direction
                }
            )
        }
    }

    fun selectLanguage(code: String) {
        _uiState.update { it.copy(languageCode = code) }
    }

    fun toggleSplitParagraphs(enabled: Boolean) {
        _uiState.update { it.copy(splitParagraphs = enabled) }
    }

    fun loadTakeIntoEditor(take: TakeEntity) {
        _uiState.update {
            it.copy(
                scriptField = TextFieldValue(take.scriptSnapshot, TextRange(take.scriptSnapshot.length)),
                primaryVoiceId = take.voicePrimary,
                secondaryVoiceId = take.voiceSecondary ?: it.secondaryVoiceId,
                isMultiSpeaker = take.isMultiSpeaker,
                styleDirection = take.styleDirection,
                selectedStylePreset = StylePreset.entries.firstOrNull { p ->
                    p.directionPrompt == take.styleDirection
                },
                languageCode = take.languageCode,
                activeTargetLineId = take.lineId,
                activeTargetLineTitle = if (take.lineId != null) take.label else null
            )
        }
    }

    fun attachProjectLine(line: ScriptLineEntity) {
        _uiState.update {
            it.copy(
                scriptField = TextFieldValue(line.scriptText, TextRange(line.scriptText.length)),
                isMultiSpeaker = line.isMultiSpeaker,
                activeTargetLineId = line.id,
                activeTargetProjectId = line.projectId,
                activeTargetLineTitle = line.title
            )
        }
    }

    fun clearTargetProjectLine() {
        _uiState.update {
            it.copy(
                activeTargetLineId = null,
                activeTargetProjectId = null,
                activeTargetLineTitle = null
            )
        }
    }

    fun generateSpeech() {
        val state = _uiState.value
        if (state.isGenerating) return
        val script = state.scriptField.text.trim()
        if (script.isEmpty()) {
            _events.tryEmit(StudioEvent.ShowMessage("Enter or pick a sample script first."))
            return
        }

        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    generationProgress = GenerationProgress(0, state.estimatedChunks, "Preparing Gemini TTS..."),
                    errorMessage = null
                )
            }
            try {
                val take = repository.generateVoiceover(
                    rawScript = script,
                    primaryVoiceId = state.primaryVoiceId,
                    secondaryVoiceId = if (state.isMultiSpeaker) state.secondaryVoiceId else null,
                    isMultiSpeaker = state.isMultiSpeaker,
                    styleDirection = state.styleDirection,
                    languageCode = state.languageCode,
                    splitParagraphs = state.splitParagraphs,
                    label = state.activeTargetLineTitle,
                    targetLineId = state.activeTargetLineId,
                    targetProjectId = state.activeTargetProjectId,
                    onProgress = { progress ->
                        _uiState.update { it.copy(generationProgress = progress) }
                    }
                )
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationProgress = null,
                        lastGeneratedTake = take
                    )
                }
                val peaks = take.waveformPeaksCsv.split(",")
                    .mapNotNull { it.toFloatOrNull() }
                val voiceSummary = if (take.isMultiSpeaker && take.voiceSecondary != null) {
                    "${take.voicePrimary} & ${take.voiceSecondary}"
                } else {
                    VoiceCatalog.findById(take.voicePrimary).name
                }
                playerController.loadAndPlay(
                    clipId = take.id,
                    title = take.label,
                    subtitle = "$voiceSummary • ${take.languageCode}",
                    filePath = take.audioFilePath,
                    waveformPeaks = peaks,
                    autoPlay = true
                )
                _events.emit(StudioEvent.ShowMessage("Voiceover generated and saved to History."))
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false, generationProgress = null) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Speech generation failed", e)
                val msg = e.localizedMessage ?: "Failed to generate voiceover."
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationProgress = null,
                        errorMessage = msg
                    )
                }
                _events.emit(
                    StudioEvent.ShowMessage(
                        message = msg,
                        canRetry = true
                    )
                )
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        _uiState.update { it.copy(isGenerating = false, generationProgress = null) }
    }

    class Factory(
        private val repository: VocalisRepository,
        private val playerController: AudioPlayerController
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(repository, playerController) as T
        }
    }
}
