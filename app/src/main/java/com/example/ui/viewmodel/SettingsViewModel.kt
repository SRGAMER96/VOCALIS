package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.TakeEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.AudioExportFormat
import com.example.data.model.ExportQuality
import com.example.data.model.StylePreset
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.UserSettings
import com.example.data.remote.CloudMapper
import com.example.data.repository.VocalisRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.OutputStream

private const val TAG = "SettingsViewModel"

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val repository: VocalisRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    init {
        viewModelScope.launch {
            repository.observeCloudPreferences().collect { doc ->
                val uid = repository.currentActiveUid() ?: return@collect
                val local = settingsRepository.settingsFlow.first()
                if (doc != null && doc.exists()) {
                    val merged = CloudMapper.applyRemotePreferences(doc, local)
                    if (merged != null && merged != local) {
                        settingsRepository.applyCloudPreferences(merged)
                    }
                } else if (doc != null && !doc.exists()) {
                    repository.pushPreferencesToCloud(uid, local)
                }
            }
        }
    }

    private suspend fun pushCurrentPreferencesToCloud() {
        val uid = repository.currentActiveUid() ?: return
        val current = settingsRepository.settingsFlow.first()
        repository.pushPreferencesToCloud(uid, current)
    }

    fun saveCustomApiKey(key: String) {
        viewModelScope.launch { settingsRepository.setCustomApiKey(key) }
    }

    fun setUseCustomApiKey(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setUseCustomApiKey(enabled) }
    }

    fun setPreferredModel(modelId: String) {
        viewModelScope.launch {
            settingsRepository.setPreferredModelId(modelId)
            pushCurrentPreferencesToCloud()
        }
    }

    fun setDefaultVoice(voiceId: String) {
        viewModelScope.launch {
            settingsRepository.setDefaultVoiceId(voiceId)
            pushCurrentPreferencesToCloud()
        }
    }

    fun setDefaultStylePreset(preset: StylePreset) {
        viewModelScope.launch {
            settingsRepository.setDefaultStylePreset(preset)
            pushCurrentPreferencesToCloud()
        }
    }

    fun setDefaultLanguageCode(code: String) {
        viewModelScope.launch {
            settingsRepository.setDefaultLanguageCode(code)
            pushCurrentPreferencesToCloud()
        }
    }

    fun setDefaultExportQuality(quality: ExportQuality) {
        viewModelScope.launch {
            settingsRepository.setDefaultExportQuality(quality)
            pushCurrentPreferencesToCloud()
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
            pushCurrentPreferencesToCloud()
        }
    }

    fun exportTake(
        take: TakeEntity,
        format: AudioExportFormat,
        quality: ExportQuality,
        outputStream: OutputStream,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.exportAudioToStream(take.audioFilePath, format, quality, outputStream)
                onResult(true, "Saved ${format.name} export successfully.")
            } catch (e: Exception) {
                Log.e(TAG, "Audio export failed", e)
                onResult(false, e.localizedMessage ?: "Export failed.")
            }
        }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val repository: VocalisRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsRepository, repository) as T
        }
    }
}
