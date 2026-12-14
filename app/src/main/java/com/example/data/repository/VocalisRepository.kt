package com.example.data.repository

import android.content.Context
import com.example.ai.TtsGateway
import com.example.audio.AudioProcessor
import com.example.audio.ScriptSegment
import com.example.data.local.ProjectDao
import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptLineDao
import com.example.data.local.ScriptLineEntity
import com.example.data.local.TakeDao
import com.example.data.local.TakeEntity
import com.example.data.model.AudioExportFormat
import com.example.data.model.ExportQuality
import com.example.data.model.TtsModelOption
import com.example.data.model.VoiceProfile
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.OutputStream
import java.util.UUID

data class GenerationProgress(
    val currentChunk: Int,
    val totalChunks: Int,
    val statusMessage: String
)

class VocalisRepository(
    private val context: Context,
    private val projectDao: ProjectDao,
    private val scriptLineDao: ScriptLineDao,
    private val takeDao: TakeDao,
    private val settingsRepository: SettingsRepository,
    private val ttsGateway: TtsGateway
) {
    private val audioDir: File
        get() = File(context.filesDir, "audio").apply { mkdirs() }

    private val previewDir: File
        get() = File(context.cacheDir, "voice_previews").apply { mkdirs() }

    val allProjects: Flow<List<ProjectEntity>> = projectDao.getAllProjects()

    val allTakes: Flow<List<TakeEntity>> = takeDao.getAllTakes()

    val settingsFlow: Flow<UserSettings> = settingsRepository.settingsFlow

    fun observeProject(projectId: String): Flow<ProjectEntity?> =
        projectDao.observeProject(projectId)

    fun getLinesForProject(projectId: String): Flow<List<ScriptLineEntity>> =
        scriptLineDao.getLinesForProject(projectId)

    fun observeLine(lineId: String): Flow<ScriptLineEntity?> =
        scriptLineDao.observeLine(lineId)

    fun getTakesForLine(lineId: String): Flow<List<TakeEntity>> =
        takeDao.getTakesForLine(lineId)

    suspend fun generateVoiceover(
        rawScript: String,
        primaryVoiceId: String,
        secondaryVoiceId: String?,
        isMultiSpeaker: Boolean,
        styleDirection: String,
        languageCode: String,
        splitParagraphs: Boolean,
        label: String? = null,
        targetLineId: String? = null,
        targetProjectId: String? = null,
        onProgress: (GenerationProgress) -> Unit
    ): TakeEntity {
        val settings = settingsRepository.settingsFlow.first()
        val segments = AudioProcessor.parseScriptSegments(
            rawScript = rawScript,
            splitParagraphs = splitParagraphs,
            isMultiSpeaker = isMultiSpeaker
        )
        val speechSegments = segments.filterIsInstance<ScriptSegment.Speech>()
        val totalChunks = speechSegments.size.coerceAtLeast(1)

        val pcmAccumulator = ByteArrayOutputStream()
        var chunkIndex = 0

        val effectiveModel = if (settings.useCustomApiKey && settings.customApiKey.isNotBlank()) {
            settings.preferredModelId
        } else {
            TtsModelOption.GEMINI_3_1_FLASH_TTS.modelId
        }

        val canUseNativeMultiSpeakerRest = isMultiSpeaker &&
            settings.useCustomApiKey &&
            settings.customApiKey.isNotBlank() &&
            segments.none { it is ScriptSegment.Pause } &&
            rawScript.length <= 1600

        if (canUseNativeMultiSpeakerRest) {
            onProgress(GenerationProgress(1, 1, "Synthesizing dual-speaker dialogue..."))
            val pcm = ttsGateway.synthesizeMultiSpeakerDirectRest(
                dialogueScript = rawScript,
                speaker1Alias = "Speaker1",
                speaker1Voice = primaryVoiceId,
                speaker2Alias = "Speaker2",
                speaker2Voice = secondaryVoiceId ?: primaryVoiceId,
                styleDirection = styleDirection,
                languageCode = languageCode,
                settings = settings,
                onRetryNotice = { notice ->
                    onProgress(GenerationProgress(1, 1, notice))
                }
            )
            pcmAccumulator.write(pcm)
        } else {
            var prevSpeakerSlot: Int? = null
            for (segment in segments) {
                when (segment) {
                    is ScriptSegment.Pause -> {
                        pcmAccumulator.write(AudioProcessor.buildSilencePcm(segment.durationSeconds))
                    }
                    is ScriptSegment.Speech -> {
                        chunkIndex++
                        if (prevSpeakerSlot != null && prevSpeakerSlot != segment.speakerSlot) {
                            pcmAccumulator.write(AudioProcessor.buildSilencePcm(0.22f))
                        }
                        val voice = if (isMultiSpeaker && segment.speakerSlot == 2 && !secondaryVoiceId.isNullOrBlank()) {
                            secondaryVoiceId
                        } else {
                            primaryVoiceId
                        }
                        onProgress(
                            GenerationProgress(
                                currentChunk = chunkIndex,
                                totalChunks = totalChunks,
                                statusMessage = "Synthesizing chunk $chunkIndex of $totalChunks ($voice)..."
                            )
                        )
                        val chunkPcm = ttsGateway.synthesizeSegment(
                            text = segment.text,
                            voiceName = voice,
                            styleDirection = styleDirection,
                            languageCode = languageCode,
                            settings = settings,
                            onRetryNotice = { notice ->
                                onProgress(GenerationProgress(chunkIndex, totalChunks, notice))
                            }
                        )
                        pcmAccumulator.write(chunkPcm)
                        prevSpeakerSlot = segment.speakerSlot
                    }
                }
            }
        }

        val finalPcm = pcmAccumulator.toByteArray()
        val durationMs = AudioProcessor.pcmDurationMs(finalPcm.size)
        val peaks = AudioProcessor.extractWaveformPeaks(finalPcm, 64)
        val wavBytes = AudioProcessor.writeWavBytes(finalPcm, AudioProcessor.DEFAULT_SAMPLE_RATE)

        val takeId = UUID.randomUUID().toString()
        val outFile = File(audioDir, "take_$takeId.wav")
        withContext(Dispatchers.IO) {
            outFile.writeBytes(wavBytes)
        }

        val defaultLabel = label?.takeIf { it.isNotBlank() } ?: run {
            val previewWords = rawScript.trim().replace(Regex("""\s+"""), " ").take(34)
            if (previewWords.length >= 34) "$previewWords…" else previewWords.ifBlank { "Untitled Take" }
        }

        val take = TakeEntity(
            id = takeId,
            lineId = targetLineId,
            label = defaultLabel,
            scriptSnapshot = rawScript,
            voicePrimary = primaryVoiceId,
            voiceSecondary = if (isMultiSpeaker) secondaryVoiceId else null,
            isMultiSpeaker = isMultiSpeaker,
            styleDirection = styleDirection,
            languageCode = languageCode,
            modelId = effectiveModel,
            audioFilePath = outFile.absolutePath,
            durationMs = durationMs,
            waveformPeaksCsv = peaks.joinToString(",") { "%.3f".format(it) }
        )

        takeDao.insertTake(take)

        if (targetLineId != null) {
            val line = scriptLineDao.getLineById(targetLineId)
            if (line != null) {
                if (line.selectedTakeId == null) {
                    scriptLineDao.setSelectedTake(targetLineId, take.id)
                }
                projectDao.touchProject(targetProjectId ?: line.projectId)
            }
        }
        return take
    }

    suspend fun getOrGenerateVoicePreview(voice: VoiceProfile): File {
        val cached = File(previewDir, "preview_${voice.id.lowercase()}.wav")
        if (cached.exists() && cached.length() > 100) {
            return cached
        }
        val settings = settingsRepository.settingsFlow.first()
        val pcm = ttsGateway.synthesizeSegment(
            text = voice.samplePhrase,
            voiceName = voice.id,
            styleDirection = "Natural ${voice.primaryTone.lowercase()} studio voice preview, clear and concise (around 5 seconds).",
            languageCode = "en-US",
            settings = settings
        )
        val maxBytes = (5.5f * AudioProcessor.DEFAULT_SAMPLE_RATE * 2).toInt()
        val trimmedPcm = if (pcm.size > maxBytes) pcm.copyOfRange(0, maxBytes) else pcm
        val wavBytes = AudioProcessor.writeWavBytes(trimmedPcm)
        withContext(Dispatchers.IO) {
            cached.writeBytes(wavBytes)
        }
        return cached
    }

    suspend fun exportAudioToStream(
        wavFilePath: String,
        format: AudioExportFormat,
        quality: ExportQuality,
        outputStream: OutputStream
    ) = withContext(Dispatchers.IO) {
        val file = File(wavFilePath)
        if (!file.exists()) {
            throw FileNotFoundException("Local audio file is missing on this device. Re-edit and regenerate to export.")
        }
        val (pcm24k, sourceRate) = AudioProcessor.readPcmFromWavFile(file)
        val resampled = if (sourceRate == quality.wavSampleRate) {
            pcm24k
        } else {
            AudioProcessor.resamplePcm16Mono(pcm24k, sourceRate, quality.wavSampleRate)
        }
        val outBytes = when (format) {
            AudioExportFormat.WAV -> AudioProcessor.writeWavBytes(resampled, quality.wavSampleRate)
            AudioExportFormat.MP3 -> AudioProcessor.encodeWavFileToMp3Bytes(
                context = context,
                pcmData = resampled,
                sampleRate = quality.wavSampleRate,
                bitrateKbps = quality.mp3BitrateKbps
            )
        }
        outputStream.use { it.write(outBytes) }
    }

    suspend fun exportBatchZipToStream(
        clips: List<Pair<String, String>>,
        format: AudioExportFormat,
        quality: ExportQuality,
        outputStream: OutputStream
    ) = withContext(Dispatchers.IO) {
        val entries = clips.map { (name, path) ->
            val (pcm, sourceRate) = AudioProcessor.readPcmFromWavFile(File(path))
            val resampled = if (sourceRate == quality.wavSampleRate) {
                pcm
            } else {
                AudioProcessor.resamplePcm16Mono(pcm, sourceRate, quality.wavSampleRate)
            }
            val encoded = when (format) {
                AudioExportFormat.WAV -> AudioProcessor.writeWavBytes(resampled, quality.wavSampleRate)
                AudioExportFormat.MP3 -> AudioProcessor.encodeWavFileToMp3Bytes(
                    context = context,
                    pcmData = resampled,
                    sampleRate = quality.wavSampleRate,
                    bitrateKbps = quality.mp3BitrateKbps
                )
            }
            "$name.${format.extension}" to encoded
        }
        AudioProcessor.writeZipArchive(entries, outputStream)
    }

    suspend fun renameTake(takeId: String, newName: String) {
        takeDao.renameTake(takeId, newName.trim())
    }

    suspend fun toggleTakeFavorite(takeId: String, isFavorite: Boolean) {
        takeDao.setFavorite(takeId, isFavorite)
    }

    suspend fun deleteTake(take: TakeEntity) {
        takeDao.deleteTakeById(take.id)
        if (take.audioFilePath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { File(take.audioFilePath).delete() }
            }
        }
    }

    suspend fun createProject(name: String, description: String): ProjectEntity {
        val project = ProjectEntity(
            name = name.trim(),
            description = description.trim()
        )
        projectDao.insertProject(project)
        return project
    }

    suspend fun deleteProject(projectId: String) {
        projectDao.deleteProjectById(projectId)
    }

    suspend fun addLineToProject(
        projectId: String,
        title: String,
        scriptText: String,
        orderIndex: Int,
        isMultiSpeaker: Boolean
    ): ScriptLineEntity {
        val line = ScriptLineEntity(
            projectId = projectId,
            orderIndex = orderIndex,
            title = title.trim(),
            scriptText = scriptText,
            isMultiSpeaker = isMultiSpeaker
        )
        scriptLineDao.insertLine(line)
        projectDao.touchProject(projectId)
        return line
    }

    suspend fun updateLineScript(line: ScriptLineEntity) {
        scriptLineDao.updateLine(line.copy(updatedAt = System.currentTimeMillis()))
        projectDao.touchProject(line.projectId)
    }

    suspend fun promoteTakeAsSelected(lineId: String, takeId: String) {
        scriptLineDao.setSelectedTake(lineId, takeId)
    }

    suspend fun deleteLine(lineId: String) {
        scriptLineDao.deleteLineById(lineId)
    }
}
