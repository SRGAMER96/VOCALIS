package com.example.ai

import android.util.Base64
import android.util.Log
import com.example.audio.AudioProcessor
import com.example.data.model.TtsModelOption
import com.example.data.model.VoiceCatalog
import com.example.data.prefs.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val TAG = "TtsGateway"
private const val REQUEST_TIMEOUT_MS = 45_000L

class TtsException(
    message: String,
    val isRetryable: Boolean = false,
    val httpCode: Int? = null
) : Exception(message)

class TtsGateway {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun synthesizeSegment(
        text: String,
        voiceName: String,
        styleDirection: String,
        languageCode: String,
        settings: UserSettings,
        onRetryNotice: (String) -> Unit = {}
    ): ByteArray {
        val prompt = buildTtsPrompt(text, styleDirection, languageCode)
        val trimmedKey = settings.customApiKey.trim()
        val useCustomKey = settings.useCustomApiKey && trimmedKey.isNotBlank()
        val modelId = if (useCustomKey) {
            settings.preferredModelId.ifBlank { TtsModelOption.GEMINI_2_5_FLASH_TTS.modelId }
        } else {
            TtsModelOption.GEMINI_3_1_FLASH_TTS.modelId
        }

        return retryWithBackoff(onRetryNotice) {
            if (useCustomKey) {
                synthesizeViaRestWithFallback(
                    apiKey = trimmedKey,
                    preferredModelId = modelId,
                    onRetryNotice = onRetryNotice
                ) { activeModelId ->
                    synthesizeViaRestApi(
                        apiKey = trimmedKey,
                        modelId = activeModelId,
                        prompt = prompt,
                        voiceName = voiceName
                    )
                }
            } else {
                synthesizeViaFirebaseAi(
                    modelId = modelId,
                    prompt = prompt,
                    voiceName = voiceName
                )
            }
        }
    }

    suspend fun synthesizeMultiSpeakerDirectRest(
        dialogueScript: String,
        speaker1Alias: String,
        speaker1Voice: String,
        speaker2Alias: String,
        speaker2Voice: String,
        styleDirection: String,
        languageCode: String,
        settings: UserSettings,
        onRetryNotice: (String) -> Unit = {}
    ): ByteArray {
        val trimmedKey = settings.customApiKey.trim()
        if (trimmedKey.isBlank()) {
            throw TtsException(
                "Please add your Gemini API key for multi-speaker dialogue synthesis.",
                isRetryable = false
            )
        }
        val prompt = buildTtsPrompt(dialogueScript, styleDirection, languageCode)
        val modelId = settings.preferredModelId.ifBlank { TtsModelOption.GEMINI_2_5_FLASH_TTS.modelId }
        return retryWithBackoff(onRetryNotice) {
            synthesizeViaRestWithFallback(
                apiKey = trimmedKey,
                preferredModelId = modelId,
                onRetryNotice = onRetryNotice
            ) { activeModelId ->
                synthesizeMultiSpeakerViaRestApi(
                    apiKey = trimmedKey,
                    modelId = activeModelId,
                    prompt = prompt,
                    speaker1Alias = speaker1Alias,
                    speaker1Voice = speaker1Voice,
                    speaker2Alias = speaker2Alias,
                    speaker2Voice = speaker2Voice
                )
            }
        }
    }

    private suspend fun synthesizeViaRestWithFallback(
        apiKey: String,
        preferredModelId: String,
        onRetryNotice: (String) -> Unit,
        call: suspend (String) -> ByteArray
    ): ByteArray {
        if (apiKey.isBlank()) {
            throw TtsException("Gemini API key is empty. Paste your key and tap Save.", isRetryable = false)
        }
        return try {
            call(preferredModelId)
        } catch (e: TtsException) {
            val fallbackModel = TtsModelOption.GEMINI_2_5_FLASH_TTS.modelId
            val isKeyRejection = e.message.orEmpty().lowercase().let {
                "api key" in it || "api_key_invalid" in it || "permission denied" in it
            }
            val shouldFallback = preferredModelId != fallbackModel &&
                !isKeyRejection &&
                (e.httpCode == 404 || e.httpCode == 400)
            if (shouldFallback) {
                Log.w(TAG, "Model $preferredModelId rejected (${e.httpCode}), falling back to $fallbackModel")
                onRetryNotice("Switching to Gemini 2.5 Flash TTS...")
                call(fallbackModel)
            } else {
                throw e
            }
        }
    }

    private fun buildTtsPrompt(
        text: String,
        styleDirection: String,
        languageCode: String
    ): String {
        val langNote = if (languageCode == "auto") {
            "Speak naturally in the exact language of the script."
        } else {
            val langName = VoiceCatalog.languages.firstOrNull { it.code == languageCode }?.name ?: languageCode
            "Speak in $langName ($languageCode) with native pronunciation."
        }
        val dirNote = styleDirection.trim()
        return if (dirNote.isNotEmpty()) {
            "Direction: $dirNote. $langNote Read the following transcript verbatim:\n$text"
        } else {
            "$langNote Read the following transcript verbatim:\n$text"
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeViaFirebaseAi(
        modelId: String,
        prompt: String,
        voiceName: String
    ): ByteArray {
        val firebaseReady = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (!firebaseReady) {
            throw TtsException(
                "Built-in AI is unavailable in this build. Tap 'Add Gemini API Key' above to paste your Gemini API key.",
                isRetryable = false
            )
        }

        try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(voiceName))
            }
            val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                .generativeModel(
                    modelName = modelId,
                    generationConfig = config
                )

            val response = withTimeout(REQUEST_TIMEOUT_MS) {
                model.generateContent(prompt)
            }

            val candidate = response.candidates.firstOrNull()
            val inlinePart = candidate?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()

            if (inlinePart == null || inlinePart.inlineData.isEmpty()) {
                throw TtsException("Gemini TTS returned no audio data. Please try rephrasing or retrying.", isRetryable = true)
            }

            return AudioProcessor.normalizeToPcm16Mono(
                bytes = inlinePart.inlineData,
                mimeType = inlinePart.mimeType
            )
        } catch (e: TimeoutCancellationException) {
            throw TtsException("Request timed out while generating speech.", isRetryable = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededException) {
            throw TtsException("Gemini TTS rate limit reached (429). Retrying shortly...", isRetryable = true)
        } catch (e: RequestTimeoutException) {
            throw TtsException("Network timeout reaching Gemini TTS.", isRetryable = true)
        } catch (e: ServerException) {
            val msg = e.message.orEmpty()
            val lower = msg.lowercase()
            if ("app check" in lower || "403" in lower || "401" in lower) {
                throw TtsException(
                    "Built-in AI authorization blocked (App Check). Tap 'Add Gemini API Key' to generate with your own Gemini API key.",
                    isRetryable = false
                )
            }
            val retryable = "429" in lower || "503" in lower || "504" in lower ||
                "quota" in lower || "unavailable" in lower || "overloaded" in lower
            throw TtsException(msg.ifBlank { "Gemini server error" }, isRetryable = retryable)
        } catch (e: TtsException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase TTS error", e)
            throw TtsException(e.localizedMessage ?: "Speech generation failed.", isRetryable = false)
        }
    }

    private suspend fun synthesizeViaRestApi(
        apiKey: String,
        modelId: String,
        prompt: String,
        voiceName: String
    ): ByteArray = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))
                put("speechConfig", JSONObject().apply {
                    put("voiceConfig", JSONObject().apply {
                        put("prebuiltVoiceConfig", JSONObject().apply {
                            put("voiceName", voiceName)
                        })
                    })
                })
            })
        }
        executeRestTtsCall(apiKey, modelId, bodyJson)
    }

    private suspend fun synthesizeMultiSpeakerViaRestApi(
        apiKey: String,
        modelId: String,
        prompt: String,
        speaker1Alias: String,
        speaker1Voice: String,
        speaker2Alias: String,
        speaker2Voice: String
    ): ByteArray = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))
                put("speechConfig", JSONObject().apply {
                    put("multiSpeakerVoiceConfig", JSONObject().apply {
                        put("speakerVoiceConfigs", JSONArray().apply {
                            put(JSONObject().apply {
                                put("speaker", speaker1Alias)
                                put("voiceConfig", JSONObject().apply {
                                    put("prebuiltVoiceConfig", JSONObject().apply {
                                        put("voiceName", speaker1Voice)
                                    })
                                })
                            })
                            put(JSONObject().apply {
                                put("speaker", speaker2Alias)
                                put("voiceConfig", JSONObject().apply {
                                    put("prebuiltVoiceConfig", JSONObject().apply {
                                        put("voiceName", speaker2Voice)
                                    })
                                })
                            })
                        })
                    })
                })
            })
        }
        executeRestTtsCall(apiKey, modelId, bodyJson)
    }

    private fun executeRestTtsCall(
        apiKey: String,
        modelId: String,
        bodyJson: JSONObject
    ): ByteArray {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty().ifBlank { "HTTP ${response.code}" }

                    val retryable = response.code == 429 || response.code == 503 || response.code == 504
                    val userMsg = when (response.code) {
                        400, 401, 403, 404 -> "API key or model request rejected (${response.code}): $errMsg"
                        429 -> "Rate limit reached (429): $errMsg"
                        else -> "Gemini TTS error (${response.code}): $errMsg"
                    }
                    throw TtsException(userMsg, isRetryable = retryable, httpCode = response.code)
                }

                val json = JSONObject(rawBody)
                val blockReason = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                val candidates = json.optJSONArray("candidates")
                val firstCandidate = candidates?.optJSONObject(0)
                val finishReason = firstCandidate?.optString("finishReason").orEmpty()
                val parts = firstCandidate
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                var audioBase64: String? = null
                var mimeType: String? = null
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val inline = parts.optJSONObject(i)?.optJSONObject("inlineData")
                        if (inline != null && inline.optString("data").isNotBlank()) {
                            audioBase64 = inline.optString("data")
                            mimeType = inline.optString("mimeType")
                            break
                        }
                    }
                }
                if (audioBase64.isNullOrBlank()) {
                    val reason = when {
                        blockReason.isNotBlank() -> "Prompt blocked ($blockReason)."
                        finishReason.isNotBlank() && finishReason != "STOP" -> "Generation stopped ($finishReason)."
                        else -> "No audio stream returned by Gemini TTS."
                    }
                    val retryable = blockReason.isBlank() && finishReason != "SAFETY" && finishReason != "PROHIBITED_CONTENT"
                    throw TtsException(reason, isRetryable = retryable)
                }
                val rawAudio = Base64.decode(audioBase64, Base64.DEFAULT)
                return AudioProcessor.normalizeToPcm16Mono(rawAudio, mimeType)
            }
        } catch (e: IOException) {
            throw TtsException("Network error: ${e.localizedMessage ?: "Check your connection"}", isRetryable = true)
        }
    }

    private suspend fun <T> retryWithBackoff(
        onRetryNotice: (String) -> Unit,
        maxAttempts: Int = 3,
        block: suspend () -> T
    ): T {
        var attempt = 0
        var backoffMs = 1500L
        while (true) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: TtsException) {
                attempt++
                if (!e.isRetryable || attempt >= maxAttempts) {
                    throw e
                }
                val secs = (backoffMs / 1000.0)
                onRetryNotice("Rate limit / busy — retrying in ${"%.1f".format(secs)}s (attempt ${attempt + 1}/$maxAttempts)")
                delay(backoffMs)
                backoffMs *= 2
            }
        }
    }
}
