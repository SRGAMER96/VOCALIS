package com.example.audio

import android.content.Context
import de.sciss.jump3r.Main as Jump3rMain
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min
import kotlin.math.sqrt

sealed interface ScriptSegment {
    data class Speech(
        val text: String,
        val speakerSlot: Int = 1 // 1 = Speaker 1 / Primary, 2 = Speaker 2
    ) : ScriptSegment

    data class Pause(val durationSeconds: Float) : ScriptSegment
}

object AudioProcessor {
    const val DEFAULT_SAMPLE_RATE = 24000
    private val PAUSE_REGEX = Regex("""\[pause:(\d+(?:\.\d+)?)s\]""", RegexOption.IGNORE_CASE)
    private val EMPHASIS_TAG_REGEX = Regex("""\[emphasis\](.*?)\[/emphasis\]""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val ASTERISK_EMPHASIS_REGEX = Regex("""\*([^*]+)\*""")
    private val SPEAKER_LINE_REGEX = Regex("""^(Speaker\s*([12])|S([12]))\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)

    fun countWords(text: String): Int {
        val cleaned = PAUSE_REGEX.replace(text, " ")
            .replace("[emphasis]", " ")
            .replace("[/emphasis]", " ")
        return cleaned.trim().split(Regex("""\s+""")).count { it.isNotBlank() }
    }

    fun estimateChunkCount(
        rawScript: String,
        splitParagraphs: Boolean,
        isMultiSpeaker: Boolean,
        maxChunkChars: Int = 1500
    ): Int {
        val segments = parseScriptSegments(rawScript, splitParagraphs, isMultiSpeaker, maxChunkChars)
        return segments.count { it is ScriptSegment.Speech }.coerceAtLeast(if (rawScript.isBlank()) 0 else 1)
    }

    fun parseScriptSegments(
        rawScript: String,
        splitParagraphs: Boolean,
        isMultiSpeaker: Boolean,
        maxChunkChars: Int = 1500
    ): List<ScriptSegment> {
        val trimmed = rawScript.trim()
        if (trimmed.isEmpty()) return emptyList()

        val result = mutableListOf<ScriptSegment>()

        if (isMultiSpeaker) {
            val lines = trimmed.lines()
            var currentSpeaker = 1
            val currentBuffer = StringBuilder()

            fun flushSpeakerBuffer() {
                val block = currentBuffer.toString().trim()
                currentBuffer.clear()
                if (block.isNotEmpty()) {
                    appendBlockWithPausesAndChunks(
                        block = block,
                        speakerSlot = currentSpeaker,
                        maxChunkChars = maxChunkChars,
                        out = result
                    )
                }
            }

            for (line in lines) {
                val cleanLine = line.trim()
                if (cleanLine.isEmpty()) {
                    if (splitParagraphs && currentBuffer.isNotEmpty()) {
                        flushSpeakerBuffer()
                        result.add(ScriptSegment.Pause(0.35f))
                    }
                    continue
                }
                val match = SPEAKER_LINE_REGEX.matchEntire(cleanLine)
                if (match != null) {
                    flushSpeakerBuffer()
                    val slot = (match.groupValues[2].ifEmpty { match.groupValues[3] }).toIntOrNull() ?: 1
                    currentSpeaker = if (slot == 2) 2 else 1
                    val content = match.groupValues[4].trim()
                    if (content.isNotEmpty()) {
                        currentBuffer.append(content)
                    }
                } else {
                    if (currentBuffer.isNotEmpty()) currentBuffer.append(' ')
                    currentBuffer.append(cleanLine)
                }
            }
            flushSpeakerBuffer()
            return result
        }

        if (splitParagraphs) {
            val paragraphs = trimmed.split(Regex("""\n\s*\n+"""))
            paragraphs.forEachIndexed { index, paragraph ->
                val p = paragraph.trim()
                if (p.isNotEmpty()) {
                    appendBlockWithPausesAndChunks(
                        block = p,
                        speakerSlot = 1,
                        maxChunkChars = maxChunkChars,
                        out = result
                    )
                    if (index < paragraphs.lastIndex) {
                        result.add(ScriptSegment.Pause(0.45f))
                    }
                }
            }
        } else {
            appendBlockWithPausesAndChunks(
                block = trimmed,
                speakerSlot = 1,
                maxChunkChars = maxChunkChars,
                out = result
            )
        }

        return result
    }

    private fun appendBlockWithPausesAndChunks(
        block: String,
        speakerSlot: Int,
        maxChunkChars: Int,
        out: MutableList<ScriptSegment>
    ) {
        var lastIndex = 0
        for (match in PAUSE_REGEX.findAll(block)) {
            val textPart = block.substring(lastIndex, match.range.first).trim()
            if (textPart.isNotEmpty()) {
                splitIntoSmartChunks(formatEmphasisForTts(textPart), maxChunkChars).forEach { chunk ->
                    out.add(ScriptSegment.Speech(chunk, speakerSlot))
                }
            }
            val seconds = match.groupValues[1].toFloatOrNull()?.coerceIn(0.1f, 10f) ?: 0.5f
            out.add(ScriptSegment.Pause(seconds))
            lastIndex = match.range.last + 1
        }
        val tail = block.substring(lastIndex).trim()
        if (tail.isNotEmpty()) {
            splitIntoSmartChunks(formatEmphasisForTts(tail), maxChunkChars).forEach { chunk ->
                out.add(ScriptSegment.Speech(chunk, speakerSlot))
            }
        }
    }

    private fun formatEmphasisForTts(text: String): String {
        var formatted = EMPHASIS_TAG_REGEX.replace(text) { m ->
            val inner = m.groupValues[1].trim()
            if (inner.isEmpty()) "" else "*$inner*"
        }
        // Keep *word* style cues intact as Gemini TTS responds naturally to emphasis markers,
        // while normalizing multiple spaces.
        formatted = ASTERISK_EMPHASIS_REGEX.replace(formatted) { m ->
            "*${m.groupValues[1].trim()}*"
        }
        return formatted.replace(Regex("""\s+"""), " ").trim()
    }

    fun splitIntoSmartChunks(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)

        val chunks = mutableListOf<String>()
        val sentences = text.split(Regex("""(?<=[.!?।])\s+|\n+"""))
        val current = StringBuilder()

        for (sentence in sentences) {
            val s = sentence.trim()
            if (s.isEmpty()) continue
            if (s.length > maxChars) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.clear()
                }
                // Hard wrap ultra-long run-on sentences on word boundaries
                var start = 0
                while (start < s.length) {
                    val end = min(start + maxChars, s.length)
                    val splitAt = if (end < s.length) {
                        val lastSpace = s.lastIndexOf(' ', end)
                        if (lastSpace > start) lastSpace else end
                    } else {
                        end
                    }
                    chunks.add(s.substring(start, splitAt).trim())
                    start = if (splitAt == end) end else splitAt + 1
                }
            } else if (current.length + s.length + 1 > maxChars) {
                chunks.add(current.toString().trim())
                current.clear()
                current.append(s)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(s)
            }
        }
        if (current.isNotEmpty()) {
            chunks.add(current.toString().trim())
        }
        return chunks
    }

    fun buildSilencePcm(durationSeconds: Float, sampleRate: Int = DEFAULT_SAMPLE_RATE): ByteArray {
        val sampleCount = (durationSeconds * sampleRate).toInt().coerceAtLeast(0)
        return ByteArray(sampleCount * 2) // 16-bit mono = 2 bytes per sample
    }

    /**
     * Ensures audio returned from Gemini (either raw 24kHz PCM or RIFF WAV) is normalized
     * to raw 16-bit mono PCM at [targetSampleRate].
     */
    fun normalizeToPcm16Mono(bytes: ByteArray, mimeType: String? = null, targetSampleRate: Int = DEFAULT_SAMPLE_RATE): ByteArray {
        if (bytes.size >= 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            val (pcm, sourceRate) = unwrapWavPcm(bytes)
            return if (sourceRate == targetSampleRate) pcm else resamplePcm16Mono(pcm, sourceRate, targetSampleRate)
        }
        val parsedRate = mimeType?.let {
            Regex("""rate=(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        } ?: DEFAULT_SAMPLE_RATE
        return if (parsedRate == targetSampleRate) bytes else resamplePcm16Mono(bytes, parsedRate, targetSampleRate)
    }

    fun unwrapWavPcm(wavBytes: ByteArray): Pair<ByteArray, Int> {
        if (wavBytes.size < 44) return wavBytes to DEFAULT_SAMPLE_RATE
        val buffer = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        val sampleRate = buffer.getInt(24).takeIf { it in 8000..192000 } ?: DEFAULT_SAMPLE_RATE
        val channels = buffer.getShort(22).toInt().coerceAtLeast(1)

        // Locate "data" chunk safely
        var pos = 12
        var dataOffset = 44
        var dataLength = wavBytes.size - 44
        while (pos + 8 <= wavBytes.size) {
            val chunkId = String(wavBytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = buffer.getInt(pos + 4)
            if (chunkId == "data") {
                dataOffset = pos + 8
                dataLength = min(chunkSize.coerceAtLeast(0), wavBytes.size - dataOffset)
                break
            }
            pos += 8 + chunkSize + (chunkSize and 1)
        }
        val raw = wavBytes.copyOfRange(dataOffset, dataOffset + dataLength)
        if (channels == 1) return raw to sampleRate

        // Downmix multi-channel 16-bit PCM to mono
        val frameCount = raw.size / (2 * channels)
        val mono = ByteArray(frameCount * 2)
        val inBuf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        val outBuf = ByteBuffer.wrap(mono).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frameCount) {
            var sum = 0
            for (c in 0 until channels) {
                sum += inBuf.getShort((i * channels + c) * 2).toInt()
            }
            outBuf.putShort(i * 2, (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
        }
        return mono to sampleRate
    }

    fun readPcmFromWavFile(file: File): Pair<ByteArray, Int> = unwrapWavPcm(file.readBytes())

    fun resamplePcm16Mono(pcm: ByteArray, fromRate: Int, toRate: Int): ByteArray {
        if (fromRate == toRate || pcm.size < 4) return pcm
        val inSamples = pcm.size / 2
        val outSamples = ((inSamples.toLong() * toRate) / fromRate).toInt().coerceAtLeast(1)
        val inBuf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        val out = ByteArray(outSamples * 2)
        val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until outSamples) {
            val srcPos = i.toDouble() * (inSamples - 1) / (outSamples - 1).coerceAtLeast(1)
            val idx0 = srcPos.toInt().coerceIn(0, inSamples - 1)
            val idx1 = (idx0 + 1).coerceIn(0, inSamples - 1)
            val frac = srcPos - idx0
            val s0 = inBuf.getShort(idx0 * 2).toDouble()
            val s1 = inBuf.getShort(idx1 * 2).toDouble()
            val interpolated = (s0 + (s1 - s0) * frac).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outBuf.putShort(i * 2, interpolated.toShort())
        }
        return out
    }

    fun pcmDurationMs(pcmBytesLength: Int, sampleRate: Int = DEFAULT_SAMPLE_RATE): Long {
        val totalSamples = pcmBytesLength / 2L
        return (totalSamples * 1000L) / sampleRate.coerceAtLeast(1)
    }

    fun writeWavBytes(pcmData: ByteArray, sampleRate: Int = DEFAULT_SAMPLE_RATE): ByteArray {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(chunkSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1.toShort())
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)

        val out = ByteArrayOutputStream(44 + dataSize)
        out.write(header.array())
        out.write(pcmData)
        return out.toByteArray()
    }

    fun extractWaveformPeaks(pcmData: ByteArray, barCount: Int = 64): List<Float> {
        val sampleCount = pcmData.size / 2
        if (sampleCount == 0 || barCount <= 0) return List(barCount.coerceAtLeast(1)) { 0.12f }
        val buf = ByteBuffer.wrap(pcmData).order(ByteOrder.LITTLE_ENDIAN)
        val samplesPerBar = (sampleCount / barCount).coerceAtLeast(1)
        val rawPeaks = FloatArray(barCount)
        var maxRms = 1e-4f

        for (bar in 0 until barCount) {
            val start = bar * samplesPerBar
            val end = if (bar == barCount - 1) sampleCount else min(start + samplesPerBar, sampleCount)
            var sumSq = 0.0
            var count = 0
            val step = ((end - start) / 64).coerceAtLeast(1)
            var idx = start
            while (idx < end) {
                val sample = buf.getShort(idx * 2).toFloat() / 32768f
                sumSq += sample * sample
                count++
                idx += step
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            rawPeaks[bar] = rms
            if (rms > maxRms) maxRms = rms
        }

        return rawPeaks.map { rms ->
            (rms / maxRms).coerceIn(0.08f, 1.0f)
        }
    }

    fun encodeWavFileToMp3Bytes(
        context: Context,
        pcmData: ByteArray,
        sampleRate: Int,
        bitrateKbps: Int
    ): ByteArray {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val tempWav = File.createTempFile("vocalis_in_", ".wav", exportDir)
        val tempMp3 = File.createTempFile("vocalis_out_", ".mp3", exportDir)
        try {
            val wavBytes = writeWavBytes(pcmData, sampleRate)
            tempWav.writeBytes(wavBytes)
            val main = Jump3rMain()
            main.run(
                arrayOf(
                    "--silent",
                    "-b",
                    bitrateKbps.toString(),
                    "-m",
                    "m",
                    tempWav.absolutePath,
                    tempMp3.absolutePath
                )
            )
            return tempMp3.readBytes()
        } finally {
            tempWav.delete()
            tempMp3.delete()
        }
    }

    fun writeZipArchive(entries: List<Pair<String, ByteArray>>, outputStream: OutputStream) {
        ZipOutputStream(outputStream).use { zip ->
            val usedNames = mutableSetOf<String>()
            for ((rawName, data) in entries) {
                var safeName = rawName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                if (!usedNames.add(safeName)) {
                    val base = safeName.substringBeforeLast('.')
                    val ext = safeName.substringAfterLast('.', "")
                    var counter = 2
                    while (!usedNames.add(if (ext.isEmpty()) "${base}_$counter" else "${base}_$counter.$ext")) {
                        counter++
                    }
                    safeName = if (ext.isEmpty()) "${base}_$counter" else "${base}_$counter.$ext"
                }
                zip.putNextEntry(ZipEntry(safeName))
                zip.write(data)
                zip.closeEntry()
            }
        }
    }
}
