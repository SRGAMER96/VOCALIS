package com.example.data.remote

import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptLineEntity
import com.example.data.local.TakeEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.ExportQuality
import com.example.data.model.StylePreset
import com.example.data.model.TtsModelOption
import com.example.data.prefs.UserSettings
import com.google.firebase.firestore.DocumentSnapshot
import java.io.File

internal object CloudMapper {
    private fun DocumentSnapshot.estimatedMillis(field: String): Long {
        return getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time
            ?: System.currentTimeMillis()
    }

    fun toProjectEntity(doc: DocumentSnapshot): ProjectEntity? {
        val data = doc.data ?: return null
        val name = data["name"] as? String ?: return null
        return ProjectEntity(
            id = doc.id,
            name = name,
            description = data["description"] as? String ?: "",
            createdAt = doc.estimatedMillis("createdAt"),
            updatedAt = doc.estimatedMillis("updatedAt")
        )
    }

    fun toScriptLineEntity(doc: DocumentSnapshot): ScriptLineEntity? {
        val data = doc.data ?: return null
        val projectId = data["projectId"] as? String ?: return null
        val title = data["title"] as? String ?: return null
        val scriptText = data["scriptText"] as? String ?: return null
        return ScriptLineEntity(
            id = doc.id,
            projectId = projectId,
            orderIndex = (data["orderIndex"] as? Number)?.toInt() ?: 0,
            title = title,
            scriptText = scriptText,
            isMultiSpeaker = data["multiSpeaker"] as? Boolean ?: false,
            selectedTakeId = data["selectedTakeId"] as? String,
            updatedAt = doc.estimatedMillis("updatedAt")
        )
    }

    fun toTakeEntity(doc: DocumentSnapshot, audioDir: File): TakeEntity? {
        val data = doc.data ?: return null
        val label = data["label"] as? String ?: return null
        val scriptSnapshot = data["scriptSnapshot"] as? String ?: return null
        val voicePrimary = data["voicePrimary"] as? String ?: return null
        val localFileName = data["localFileName"] as? String ?: ""
        val audioFilePath = if (localFileName.isNotBlank()) {
            File(audioDir, localFileName).absolutePath
        } else {
            ""
        }
        val peaksList = (data["waveformPeaks"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toFloat() }
            ?: emptyList()

        return TakeEntity(
            id = doc.id,
            lineId = data["lineId"] as? String,
            label = label,
            scriptSnapshot = scriptSnapshot,
            voicePrimary = voicePrimary,
            voiceSecondary = data["voiceSecondary"] as? String,
            isMultiSpeaker = data["multiSpeaker"] as? Boolean ?: false,
            styleDirection = data["styleDirection"] as? String ?: "",
            languageCode = data["languageCode"] as? String ?: "auto",
            modelId = data["modelId"] as? String ?: TtsModelOption.GEMINI_3_1_FLASH_TTS.modelId,
            audioFilePath = audioFilePath,
            durationMs = (data["durationMs"] as? Number)?.toLong() ?: 0L,
            waveformPeaksCsv = peaksList.joinToString(",") { "%.3f".format(it) },
            isFavorite = data["favorite"] as? Boolean ?: false,
            createdAt = doc.estimatedMillis("createdAt")
        )
    }

    fun applyRemotePreferences(doc: DocumentSnapshot, local: UserSettings): UserSettings? {
        val data = doc.data ?: return null
        val favs = (data["favoriteVoiceIds"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.toSet()
            ?: local.favoriteVoiceIds
        val stylePreset = (data["defaultStylePreset"] as? String)?.let { name ->
            StylePreset.entries.firstOrNull { it.name == name }
        } ?: local.defaultStylePreset
        val exportQuality = (data["defaultExportQuality"] as? String)?.let { name ->
            ExportQuality.entries.firstOrNull { it.name == name }
        } ?: local.defaultExportQuality
        val themeMode = (data["themeMode"] as? String)?.let { name ->
            AppThemeMode.entries.firstOrNull { it.name == name }
        } ?: local.themeMode

        return local.copy(
            preferredModelId = data["preferredModelId"] as? String ?: local.preferredModelId,
            defaultVoiceId = data["defaultVoiceId"] as? String ?: local.defaultVoiceId,
            defaultStylePreset = stylePreset,
            defaultLanguageCode = data["defaultLanguageCode"] as? String ?: local.defaultLanguageCode,
            defaultExportQuality = exportQuality,
            themeMode = themeMode,
            favoriteVoiceIds = favs
        )
    }
}
