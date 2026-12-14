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
import com.example.data.repository.VocalisRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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

    fun saveCustomApiKey(key: String) {
        viewModelScope.launch { settingsRepository.setCustomApiKey(key) }
    }

    fun setUseCustomApiKey(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setUseCustomApiKey(enabled) }
    }

    fun setPreferredModel(modelId: String) {
        viewModelScope.launch { settingsRepository.setPreferredModelId(modelId) }
    }

    fun setDefaultVoice(voiceId: String) {
        viewModelScope.launch { settingsRepository.setDefaultVoiceId(voiceId) }
    }

    fun setDefaultStylePreset(preset: StylePreset) {
        viewModelScope.launch { settingsRepository.setDefaultStylePreset(preset) }
    }

    fun setDefaultLanguageCode(code: String) {
        viewModelScope.launch { settingsRepository.setDefaultLanguageCode(code) }
    }

    fun setDefaultExportQuality(quality: ExportQuality) {
        viewModelScope.launch { settingsRepository.setDefaultExportQuality(quality) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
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
