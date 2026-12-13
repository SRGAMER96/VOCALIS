package com.example

import com.example.audio.AudioProcessor
import com.example.audio.ScriptSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.io.path.createTempDirectory

class AudioProcessorTest {
    @Test
    fun parseScriptSegments_handlesPausesEmphasisAndMultiSpeaker() {
        val script = """
            Speaker1: Hello [pause:0.5s] welcome to *Vocalis*!
            Speaker2: Glad to be here. [pause:2.0s] Let's start.
        """.trimIndent()

        val segments = AudioProcessor.parseScriptSegments(
            rawScript = script,
            splitParagraphs = true,
            isMultiSpeaker = true
        )

        assertEquals(6, segments.size)
        assertEquals(ScriptSegment.Speech("Hello", 1), segments[0])
        assertEquals(ScriptSegment.Pause(0.5f), segments[1])
        assertEquals(ScriptSegment.Speech("welcome to *Vocalis*!", 1), segments[2])
        assertEquals(ScriptSegment.Speech("Glad to be here.", 2), segments[3])
        assertEquals(ScriptSegment.Pause(2.0f), segments[4])
        assertEquals(ScriptSegment.Speech("Let's start.", 2), segments[5])
    }

    @Test
    fun wavAndWaveformAndZip_workCorrectly() {
        val pcm = AudioProcessor.buildSilencePcm(0.5f, 24000)
        assertEquals(24000, pcm.size)

        val wav = AudioProcessor.writeWavBytes(pcm, 24000)
        assertEquals(44 + pcm.size, wav.size)
        val (unwrapped, rate) = AudioProcessor.unwrapWavPcm(wav)
        assertEquals(24000, rate)
        assertEquals(pcm.size, unwrapped.size)

        val peaks = AudioProcessor.extractWaveformPeaks(pcm, 32)
        assertEquals(32, peaks.size)

        val zipOut = ByteArrayOutputStream()
        AudioProcessor.writeZipArchive(
            listOf("01_test.wav" to wav, "01_test.wav" to wav),
            zipOut
        )
        assertTrue(zipOut.size() > 64)
    }

    @Test
    fun jump3r_encodesWavToMp3WithoutJavaxSound() {
        val tempDir = createTempDirectory("vocalis_test").toFile()
        val wavFile = File(tempDir, "in.wav")
        val mp3File = File(tempDir, "out.mp3")
        try {
            val pcm = AudioProcessor.buildSilencePcm(0.5f, 24000)
            wavFile.writeBytes(AudioProcessor.writeWavBytes(pcm, 24000))
            val main = de.sciss.jump3r.Main()
            main.run(
                arrayOf(
                    "--silent",
                    "-b",
                    "192",
                    "-m",
                    "m",
                    wavFile.absolutePath,
                    mp3File.absolutePath
                )
            )
            assertTrue(mp3File.exists() && mp3File.length() > 100)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
