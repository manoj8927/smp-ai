package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val role: String,
    val content: String
)

sealed interface StreamChunk {
    data object Thinking : StreamChunk
    data class Delta(val text: String, val modelUsed: String) : StreamChunk
    data class Done(val fullText: String, val modelUsed: String) : StreamChunk
}

data class ConnectionTestResult(
    val ok: Boolean,
    val status: ProviderConnectionStatus,
    val message: String,
    val latencyMs: Long,
    val discoveredModelIds: List<String> = emptyList()
)

class AiChatEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
) {
    companion object {
        private const val TAG = "AiChatEngine"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private fun createFirebaseModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String?
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstructionText?.takeIf { it.isNotBlank() }?.let { sys ->
            content { text(sys) }
        }
    )

    private fun thinkingLevelFor(modelName: String): ThinkingLevel {
        return when (modelName) {
            "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW // gemini-4-hydrogen & gemini-3.8-flash reject MINIMAL with HTTP 400
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    fun streamChat(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap? = null
    ): Flow<StreamChunk> = when (provider.type) {
        ProviderType.FIREBASE_GEMINI -> streamFirebaseGemini(
            modelId = modelId.ifBlank { "gemini-4-hydrogen" },
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt,
            imageAttachment = imageAttachment
        )
        ProviderType.GEMINI_API_KEY -> streamGeminiRest(
            baseUrl = provider.baseUrl,
            apiKey = apiKey,
            modelId = modelId.ifBlank { "gemini-4-hydrogen" },
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt,
            imageAttachment = imageAttachment
        )
        ProviderType.OPENAI,
        ProviderType.GROQ,
        ProviderType.OPENROUTER,
        ProviderType.CUSTOM_OPENAI -> streamOpenAiCompatible(
            provider = provider,
            apiKey = apiKey,
            modelId = modelId,
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt,
            imageAttachment = imageAttachment
        )
    }

    private fun streamFirebaseGemini(
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap?
    ): Flow<StreamChunk> = flow {
        emit(StreamChunk.Thinking)
        val primaryName = if (modelId in listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite")) {
            modelId
        } else {
            "gemini-4-hydrogen"
        }
        val primaryModel by lazy {
            createFirebaseModel(primaryName, thinkingLevelFor(primaryName), systemPrompt)
        }
        val fallbackModel by lazy {
            createFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
        }

        val firebaseHistory: List<Content> = history.map { turn ->
            val role = if (turn.role == "assistant") "model" else "user"
            content(role) { text(turn.content) }
        }

        val userContent = content("user") {
            if (imageAttachment != null) {
                image(imageAttachment)
            }
            text(userPrompt)
        }

        suspend fun executeAttempt(model: GenerativeModel, activeName: String): String {
            val acc = StringBuilder()
            val stream = when {
                firebaseHistory.isEmpty() -> model.generateContentStream(userContent)
                imageAttachment != null -> model.generateContentStream(firebaseHistory + userContent)
                else -> model.startChat(history = firebaseHistory).sendMessageStream(userPrompt)
            }

            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    emit(StreamChunk.Delta(delta, activeName))
                }
            }
            return acc.toString()
        }

        var usedModel = primaryName
        val finalText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                executeAttempt(primaryModel, primaryName)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (primaryName == "gemini-3.5-flash-lite") throw e
            Log.w(TAG, "Primary model $primaryName timed out; falling back to gemini-3.5-flash-lite", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeAttempt(fallbackModel, usedModel)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (primaryName == "gemini-3.5-flash-lite" || !isTransientAiFailure(e)) {
                throw e
            }
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName hit transient error; failing over", e)
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeAttempt(fallbackModel, usedModel)
            }
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        emit(StreamChunk.Done(finalText, usedModel))
    }.flowOn(Dispatchers.IO)

    private fun streamGeminiRest(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap?
    ): Flow<StreamChunk> = flow {
        if (apiKey.isBlank()) {
            throw IllegalStateException("Please configure your Google Gemini API key in AI Providers.")
        }
        emit(StreamChunk.Thinking)

        val cleanBase = baseUrl.trimEnd('/')
        val url = "$cleanBase/models/$modelId:streamGenerateContent?alt=sse&key=$apiKey"

        val contentsArray = JSONArray()
        history.forEach { turn ->
            contentsArray.put(JSONObject().apply {
                put("role", if (turn.role == "assistant") "model" else "user")
                put("parts", JSONArray().put(JSONObject().put("text", turn.content)))
            })
        }
        val userParts = JSONArray()
        if (imageAttachment != null) {
            userParts.put(JSONObject().put("inlineData", JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("data", bitmapToBase64(imageAttachment))
            }))
        }
        userParts.put(JSONObject().put("text", userPrompt))
        contentsArray.put(JSONObject().apply {
            put("role", "user")
            put("parts", userParts)
        })

        val bodyJson = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put("systemInstruction", JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                ))
            }
            put("contents", contentsArray)
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val acc = StringBuilder()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw mapHttpException(response.code, errBody)
            }
            val body = response.body ?: throw IllegalStateException("Empty response stream")
            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val obj = JSONObject(data)
                    val candidates = obj.optJSONArray("candidates") ?: continue
                    val first = candidates.optJSONObject(0) ?: continue
                    val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: continue
                    for (i in 0 until parts.length()) {
                        val delta = parts.optJSONObject(i)?.optString("text").orEmpty()
                        if (delta.isNotEmpty()) {
                            acc.append(delta)
                            emit(StreamChunk.Delta(delta, modelId))
                        }
                    }
                }
            }
        }
        if (acc.isBlank()) throw IllegalStateException("Model returned an empty response.")
        emit(StreamChunk.Done(acc.toString(), modelId))
    }.flowOn(Dispatchers.IO)

    private fun streamOpenAiCompatible(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap?
    ): Flow<StreamChunk> = flow {
        if (provider.type.requiresApiKey && apiKey.isBlank()) {
            throw IllegalStateException("API key is required for ${provider.displayName}. Add it in AI Providers.")
        }
        emit(StreamChunk.Thinking)

        val cleanBase = provider.baseUrl.trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"

        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        history.forEach { turn ->
            messages.put(JSONObject().put("role", turn.role).put("content", turn.content))
        }
        if (imageAttachment != null) {
            val contentParts = JSONArray().apply {
                put(JSONObject().put("type", "text").put("text", userPrompt))
                put(
                    JSONObject().put("type", "image_url").put(
                        "image_url",
                        JSONObject().put("url", "data:image/jpeg;base64,${bitmapToBase64(imageAttachment)}")
                    )
                )
            }
            messages.put(JSONObject().put("role", "user").put("content", contentParts))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val payload = JSONObject().apply {
            put("model", modelId)
            put("messages", messages)
            put("stream", true)
        }

        val reqBuilder = Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        if (apiKey.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $apiKey")
        }
        if (provider.type == ProviderType.OPENROUTER) {
            reqBuilder.addHeader("HTTP-Referer", "https://smp.aistudio.app")
            reqBuilder.addHeader("X-Title", "SMP AI Studio")
        }

        val acc = StringBuilder()
        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw mapHttpException(response.code, errBody)
            }
            val body = response.body ?: throw IllegalStateException("Empty response stream")
            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty()) continue
                    if (data == "[DONE]") break
                    val json = JSONObject(data)
                    val choices = json.optJSONArray("choices") ?: continue
                    val first = choices.optJSONObject(0) ?: continue
                    val deltaObj = first.optJSONObject("delta") ?: first.optJSONObject("message") ?: continue
                    val delta = deltaObj.optString("content", "")
                    if (delta.isNotEmpty()) {
                        acc.append(delta)
                        emit(StreamChunk.Delta(delta, modelId))
                    }
                }
            }
        }
        if (acc.isBlank()) throw IllegalStateException("Provider returned an empty response.")
        emit(StreamChunk.Done(acc.toString(), modelId))
    }.flowOn(Dispatchers.IO)

    suspend fun testConnectionAndFetchModels(
        provider: AiProvider,
        apiKey: String
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            when (provider.type) {
                ProviderType.FIREBASE_GEMINI -> {
                    val model = createFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, null)
                    val resp = withTimeout(20_000L) {
                        model.generateContent("Reply with OK")
                    }
                    val elapsed = System.currentTimeMillis() - start
                    if (!resp.text.isNullOrBlank()) {
                        ConnectionTestResult(
                            ok = true,
                            status = ProviderConnectionStatus.CONNECTED,
                            message = "Firebase AI Logic & App Check verified (${elapsed}ms).",
                            latencyMs = elapsed
                        )
                    } else {
                        ConnectionTestResult(
                            ok = false,
                            status = ProviderConnectionStatus.ERROR,
                            message = "Empty response from Gemini.",
                            latencyMs = elapsed
                        )
                    }
                }

                ProviderType.GEMINI_API_KEY -> {
                    if (apiKey.isBlank()) {
                        return@withContext ConnectionTestResult(
                            ok = false,
                            status = ProviderConnectionStatus.UNCONFIGURED,
                            message = "Enter a Google Gemini API key first.",
                            latencyMs = 0
                        )
                    }
                    val url = "${provider.baseUrl.trimEnd('/')}/models?key=$apiKey"
                    val req = Request.Builder().url(url).get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        val elapsed = System.currentTimeMillis() - start
                        if (!resp.isSuccessful) {
                            return@withContext ConnectionTestResult(
                                ok = false,
                                status = if (resp.code == 429) ProviderConnectionStatus.RATE_LIMITED else ProviderConnectionStatus.ERROR,
                                message = parseApiErrorMessage(resp.code, body),
                                latencyMs = elapsed
                            )
                        }
                        val models = mutableListOf<String>()
                        val arr = JSONObject(body).optJSONArray("models")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val rawName = arr.optJSONObject(i)?.optString("name").orEmpty()
                                val clean = rawName.removePrefix("models/")
                                if (clean.startsWith("gemini")) models.add(clean)
                            }
                        }
                        ConnectionTestResult(
                            ok = true,
                            status = ProviderConnectionStatus.CONNECTED,
                            message = "Connected (${models.size} Gemini models available).",
                            latencyMs = elapsed,
                            discoveredModelIds = models.take(40)
                        )
                    }
                }

                ProviderType.OPENAI,
                ProviderType.GROQ,
                ProviderType.OPENROUTER,
                ProviderType.CUSTOM_OPENAI -> {
                    if (provider.type.requiresApiKey && apiKey.isBlank()) {
                        return@withContext ConnectionTestResult(
                            ok = false,
                            status = ProviderConnectionStatus.UNCONFIGURED,
                            message = "API key is required for ${provider.displayName}.",
                            latencyMs = 0
                        )
                    }
                    val url = "${provider.baseUrl.trimEnd('/')}/models"
                    val reqBuilder = Request.Builder().url(url).get()
                    if (apiKey.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $apiKey")
                    httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        val elapsed = System.currentTimeMillis() - start
                        if (!resp.isSuccessful) {
                            return@withContext ConnectionTestResult(
                                ok = false,
                                status = if (resp.code == 429) ProviderConnectionStatus.RATE_LIMITED else ProviderConnectionStatus.ERROR,
                                message = parseApiErrorMessage(resp.code, body),
                                latencyMs = elapsed
                            )
                        }
                        val discovered = mutableListOf<String>()
                        val arr = JSONObject(body).optJSONArray("data")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val id = arr.optJSONObject(i)?.optString("id").orEmpty()
                                if (id.isNotBlank()) discovered.add(id)
                            }
                        }
                        ConnectionTestResult(
                            ok = true,
                            status = ProviderConnectionStatus.CONNECTED,
                            message = "Connected (${discovered.size} models discovered in ${elapsed}ms).",
                            latencyMs = elapsed,
                            discoveredModelIds = discovered.sorted().take(80)
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            val msg = e.localizedMessage ?: "Connection failed"
            val st = if ("429" in msg || "quota" in msg.lowercase()) {
                ProviderConnectionStatus.RATE_LIMITED
            } else {
                ProviderConnectionStatus.ERROR
            }
            ConnectionTestResult(ok = false, status = st, message = msg, latencyMs = elapsed)
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val scaled = scaleBitmapForApi(bitmap, 1280)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun scaleBitmapForApi(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt(), (h * ratio).toInt(), true)
    }

    private fun mapHttpException(code: Int, body: String): Exception {
        val parsed = parseApiErrorMessage(code, body)
        return IllegalStateException(parsed)
    }

    private fun parseApiErrorMessage(code: Int, body: String): String {
        val extracted = try {
            val obj = JSONObject(body)
            obj.optJSONObject("error")?.optString("message")
                ?: obj.optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        return when (code) {
            401 -> "Authentication failed (401): ${extracted ?: "Invalid API key."}"
            403 -> "Access denied (403): ${extracted ?: "Check API key permissions."}"
            404 -> "Endpoint or model not found (404): ${extracted ?: "Verify model ID and base URL."}"
            429 -> "Rate limit / quota exceeded (429): ${extracted ?: "Please wait and retry."}"
            else -> "HTTP $code: ${extracted ?: body.take(200).ifBlank { "Request failed." }}"
        }
    }
}
