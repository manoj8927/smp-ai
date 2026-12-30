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
import kotlinx.coroutines.delay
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
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val role: String,
    val content: String
)

sealed interface StreamChunk {
    data object Thinking : StreamChunk
    data class Delta(val text: String, val modelUsed: String) : StreamChunk
    data class Done(
        val fullText: String,
        val modelUsed: String,
        val providerIdUsed: String = "",
        val promptTokens: Long = 0L,
        val completionTokens: Long = 0L,
        val usedFallback: Boolean = false
    ) : StreamChunk
}

data class ConnectionTestResult(
    val ok: Boolean,
    val status: ProviderConnectionStatus,
    val message: String,
    val latencyMs: Long,
    val discoveredModels: List<AiModelInfo> = emptyList(),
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
        private const val TAG = "UnifiedAiRouter"
        private const val PRIMARY_TIMEOUT_MS = 28_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|502|503|504)\\b")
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
            else -> ThinkingLevel.LOW
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is IOException) return true
        val msg = e.message.orEmpty().lowercase()
        if (e is ServerException && ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg))) {
            return false
        }
        return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }

    /**
     * Unified AI Router entrypoint:
     * - Automatically routes to the selected provider's API format (Firebase AI, Gemini REST, OpenAI, Anthropic).
     * - Respects Streaming ON/OFF.
     * - Applies transient retry with backoff.
     * - Fails over ONLY when an explicit fallback provider + model was configured by the user.
     */
    fun streamChat(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap? = null,
        customHeaders: List<CustomHeaderEntry> = emptyList(),
        streaming: Boolean = true,
        fallbackProvider: AiProvider? = null,
        fallbackApiKey: String = "",
        fallbackHeaders: List<CustomHeaderEntry> = emptyList(),
        fallbackModelId: String? = null
    ): Flow<StreamChunk> = flow {
        try {
            routeSingleProvider(
                provider = provider,
                apiKey = apiKey,
                customHeaders = customHeaders,
                modelId = modelId,
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                imageAttachment = imageAttachment,
                streaming = streaming,
                usedFallback = false,
                emitChunk = { emit(it) }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            if (fallbackProvider != null && !fallbackModelId.isNullOrBlank() && fallbackProvider.id != provider.id) {
                Log.w(TAG, "Primary provider ${provider.id} failed (${primaryErr.javaClass.simpleName}); routing to configured fallback ${fallbackProvider.id}")
                routeSingleProvider(
                    provider = fallbackProvider,
                    apiKey = fallbackApiKey,
                    customHeaders = fallbackHeaders,
                    modelId = fallbackModelId,
                    systemPrompt = systemPrompt,
                    history = history,
                    userPrompt = userPrompt,
                    imageAttachment = imageAttachment,
                    streaming = streaming,
                    usedFallback = true,
                    emitChunk = { emit(it) }
                )
            } else {
                throw primaryErr
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun routeSingleProvider(
        provider: AiProvider,
        apiKey: String,
        customHeaders: List<CustomHeaderEntry>,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap?,
        streaming: Boolean,
        usedFallback: Boolean,
        emitChunk: suspend (StreamChunk) -> Unit
    ) {
        val modelInfo = provider.models.firstOrNull { it.id == modelId }
        when {
            provider.type == ProviderType.FIREBASE_GEMINI -> executeFirebaseGemini(
                providerId = provider.id,
                modelId = modelId.ifBlank { "gemini-4-hydrogen" },
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                imageAttachment = imageAttachment,
                streaming = streaming,
                usedFallback = usedFallback,
                emitChunk = emitChunk
            )
            provider.apiFormat == ApiFormat.GEMINI_REST || provider.type == ProviderType.GEMINI_API_KEY -> executeGeminiRest(
                provider = provider,
                apiKey = apiKey,
                modelId = modelId.ifBlank { "gemini-4-hydrogen" },
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                imageAttachment = imageAttachment,
                streaming = streaming,
                usedFallback = usedFallback,
                emitChunk = emitChunk
            )
            provider.apiFormat == ApiFormat.ANTHROPIC -> executeAdapterGateway(
                adapter = AnthropicGatewayAdapter,
                provider = provider,
                apiKey = apiKey,
                customHeaders = customHeaders,
                modelId = modelId,
                modelInfo = modelInfo,
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                imageAttachment = imageAttachment,
                streaming = streaming,
                usedFallback = usedFallback,
                emitChunk = emitChunk
            )
            else -> executeAdapterGateway(
                adapter = OpenAiGatewayAdapter,
                provider = provider,
                apiKey = apiKey,
                customHeaders = customHeaders,
                modelId = modelId,
                modelInfo = modelInfo,
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                imageAttachment = imageAttachment,
                streaming = streaming,
                usedFallback = usedFallback,
                emitChunk = emitChunk
            )
        }
    }

    private suspend fun executeFirebaseGemini(
        providerId: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap?,
        streaming: Boolean,
        usedFallback: Boolean,
        emitChunk: suspend (StreamChunk) -> Unit
    ) {
        emitChunk(StreamChunk.Thinking)
        val primaryName = if (modelId in listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite")) {
            modelId
        } else {
            "gemini-4-hydrogen"
        }
        val primaryModel by lazy { createFirebaseModel(primaryName, thinkingLevelFor(primaryName), systemPrompt) }
        val fallbackModel by lazy { createFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt) }

        val firebaseHistory: List<Content> = history.map { turn ->
            val role = if (turn.role == "assistant") "model" else "user"
            content(role) { text(turn.content) }
        }
        val userContent = content("user") {
            if (imageAttachment != null) image(imageAttachment)
            text(userPrompt)
        }

        suspend fun executeAttempt(model: GenerativeModel, activeName: String): String {
            if (!streaming) {
                val resp = when {
                    firebaseHistory.isEmpty() -> model.generateContent(userContent)
                    imageAttachment != null -> model.generateContent(firebaseHistory + userContent)
                    else -> model.startChat(history = firebaseHistory).sendMessage(userPrompt)
                }
                return resp.text.orEmpty()
            }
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
                    emitChunk(StreamChunk.Delta(delta, activeName))
                }
            }
            return acc.toString()
        }

        var usedModel = primaryName
        val finalText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { executeAttempt(primaryModel, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (primaryName == "gemini-3.5-flash-lite") throw e
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) { executeAttempt(fallbackModel, usedModel) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (primaryName == "gemini-3.5-flash-lite" || !isTransientAiFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            usedModel = "gemini-3.5-flash-lite"
            withTimeout(FALLBACK_TIMEOUT_MS) { executeAttempt(fallbackModel, usedModel) }
        }

        if (finalText.isBlank()) throw IllegalStateException("Gemini returned an empty response.")
        emitChunk(
            StreamChunk.Done(
                fullText = finalText,
                modelUsed = usedModel,
                providerIdUsed = providerId,
                usedFallback = usedFallback
            )
        )
    }

    private suspend fun executeGeminiRest(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap?,
        streaming: Boolean,
        usedFallback: Boolean,
        emitChunk: suspend (StreamChunk) -> Unit
    ) {
        if (apiKey.isBlank()) {
            throw IllegalStateException("Please configure your Google Gemini API key in AI Providers.")
        }
        emitChunk(StreamChunk.Thinking)

        val cleanBase = provider.baseUrl.trimEnd('/')
        val action = if (streaming) "streamGenerateContent?alt=sse" else "generateContent"
        val url = "$cleanBase/models/$modelId:$action"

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
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
            put("contents", contentsArray)
        }

        val request = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("x-goog-api-key", apiKey)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val acc = StringBuilder()
        var promptTokens = 0L
        var completionTokens = 0L

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw mapHttpException(response.code, response.body?.string().orEmpty())
            }
            val body = response.body ?: throw IllegalStateException("Empty response")
            if (!streaming) {
                val obj = JSONObject(body.string())
                val parts = obj.optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        acc.append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
                val usageMeta = obj.optJSONObject("usageMetadata")
                promptTokens = usageMeta?.optLong("promptTokenCount", 0L) ?: 0L
                completionTokens = usageMeta?.optLong("candidatesTokenCount", 0L) ?: 0L
            } else {
                BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data.isEmpty() || data == "[DONE]") continue
                        val obj = JSONObject(data)
                        val usageMeta = obj.optJSONObject("usageMetadata")
                        if (usageMeta != null) {
                            promptTokens = usageMeta.optLong("promptTokenCount", promptTokens)
                            completionTokens = usageMeta.optLong("candidatesTokenCount", completionTokens)
                        }
                        val parts = obj.optJSONArray("candidates")?.optJSONObject(0)
                            ?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                        for (i in 0 until parts.length()) {
                            val delta = parts.optJSONObject(i)?.optString("text").orEmpty()
                            if (delta.isNotEmpty()) {
                                acc.append(delta)
                                emitChunk(StreamChunk.Delta(delta, modelId))
                            }
                        }
                    }
                }
            }
        }
        if (acc.isBlank()) throw IllegalStateException("Model returned an empty response.")
        emitChunk(
            StreamChunk.Done(
                fullText = acc.toString(),
                modelUsed = modelId,
                providerIdUsed = provider.id,
                promptTokens = promptTokens,
                completionTokens = completionTokens,
                usedFallback = usedFallback
            )
        )
    }

    private suspend fun executeAdapterGateway(
        adapter: GatewayProviderAdapter,
        provider: AiProvider,
        apiKey: String,
        customHeaders: List<CustomHeaderEntry>,
        modelId: String,
        modelInfo: AiModelInfo?,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageAttachment: Bitmap?,
        streaming: Boolean,
        usedFallback: Boolean,
        emitChunk: suspend (StreamChunk) -> Unit
    ) {
        if (provider.type.requiresApiKey && apiKey.isBlank()) {
            throw IllegalStateException("API key is required for ${provider.displayName}. Configure it in AI Providers.")
        }
        if (modelId.isBlank()) {
            throw IllegalStateException("No model selected for ${provider.displayName}. Open Model Explorer or refresh catalog.")
        }
        emitChunk(StreamChunk.Thinking)

        val request = adapter.buildChatRequest(
            provider = provider,
            apiKey = apiKey,
            customHeaders = customHeaders,
            modelId = modelId,
            modelInfo = modelInfo,
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt,
            imageAttachment = imageAttachment,
            streaming = streaming
        )

        val acc = StringBuilder()
        var promptTokens = 0L
        var completionTokens = 0L

        var lastException: Exception? = null
        val maxAttempts = 2
        for (attempt in 1..maxAttempts) {
            try {
                acc.clear()
                withTimeout(if (attempt == 1) PRIMARY_TIMEOUT_MS else FALLBACK_TIMEOUT_MS) {
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw mapHttpException(response.code, response.body?.string().orEmpty())
                        }
                        val body = response.body ?: throw IllegalStateException("Empty response body")
                        if (!streaming) {
                            val parsed = adapter.parseNonStreamingResponse(body.string())
                            acc.append(parsed.text)
                            promptTokens = parsed.usage.promptTokens
                            completionTokens = parsed.usage.completionTokens
                        } else {
                            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val line = reader.readLine() ?: break
                                    if (!line.startsWith("data:")) continue
                                    val data = line.removePrefix("data:").trim()
                                    if (data.isEmpty()) continue
                                    val ev = adapter.parseStreamingEvent(data)
                                    if (ev.errorMessage != null) {
                                        throw IllegalStateException(ev.errorMessage)
                                    }
                                    ev.usage?.let {
                                        if (it.promptTokens > 0) promptTokens = it.promptTokens
                                        if (it.completionTokens > 0) completionTokens = it.completionTokens
                                    }
                                    if (ev.deltaText.isNotEmpty()) {
                                        acc.append(ev.deltaText)
                                        emitChunk(StreamChunk.Delta(ev.deltaText, modelId))
                                    }
                                    if (ev.isDone) break
                                }
                            }
                        }
                    }
                }
                lastException = null
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastException = e
                if (attempt < maxAttempts && acc.isEmpty() && isTransientAiFailure(e)) {
                    delay(700L * attempt)
                } else {
                    throw e
                }
            }
        }
        lastException?.let { throw it }

        if (acc.isBlank()) throw IllegalStateException("${provider.displayName} returned an empty response.")
        emitChunk(
            StreamChunk.Done(
                fullText = acc.toString(),
                modelUsed = modelId,
                providerIdUsed = provider.id,
                promptTokens = promptTokens,
                completionTokens = completionTokens,
                usedFallback = usedFallback
            )
        )
    }

    suspend fun testConnectionAndFetchModels(
        provider: AiProvider,
        apiKey: String,
        customHeaders: List<CustomHeaderEntry> = emptyList()
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            when {
                provider.type == ProviderType.FIREBASE_GEMINI -> {
                    val model = createFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, null)
                    val resp = withTimeout(20_000L) { model.generateContent("Reply with OK") }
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

                provider.apiFormat == ApiFormat.GEMINI_REST || provider.type == ProviderType.GEMINI_API_KEY -> {
                    if (apiKey.isBlank()) {
                        return@withContext ConnectionTestResult(
                            ok = false,
                            status = ProviderConnectionStatus.UNCONFIGURED,
                            message = "Enter a Google Gemini API key first.",
                            latencyMs = 0
                        )
                    }
                    val url = "${provider.baseUrl.trimEnd('/')}/models"
                    val req = Request.Builder()
                        .url(url)
                        .header("x-goog-api-key", apiKey)
                        .get()
                        .build()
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
                        val models = mutableListOf<AiModelInfo>()
                        val arr = JSONObject(body).optJSONArray("models")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                val clean = obj.optString("name").removePrefix("models/")
                                if (clean.startsWith("gemini")) {
                                    models.add(
                                        AiModelInfo(
                                            id = clean,
                                            displayName = obj.optString("displayName").ifBlank { clean },
                                            providerId = provider.id,
                                            supportsChat = true,
                                            supportsVision = true,
                                            supportsTools = true,
                                            contextLength = obj.optInt("inputTokenLimit", -1).takeIf { it > 0 },
                                            category = "Chat",
                                            isFromDynamicCatalog = true,
                                            badge = "Gemini"
                                        )
                                    )
                                }
                            }
                        }
                        ConnectionTestResult(
                            ok = true,
                            status = ProviderConnectionStatus.CONNECTED,
                            message = "Connected (${models.size} Gemini models available).",
                            latencyMs = elapsed,
                            discoveredModels = models,
                            discoveredModelIds = models.map { it.id }
                        )
                    }
                }

                else -> {
                    if (provider.type.requiresApiKey && apiKey.isBlank()) {
                        return@withContext ConnectionTestResult(
                            ok = false,
                            status = ProviderConnectionStatus.UNCONFIGURED,
                            message = "API key is required for ${provider.displayName}.",
                            latencyMs = 0
                        )
                    }
                    val adapter = if (provider.apiFormat == ApiFormat.ANTHROPIC) {
                        AnthropicGatewayAdapter
                    } else {
                        OpenAiGatewayAdapter
                    }
                    val req = adapter.buildModelsRequest(provider, apiKey, customHeaders)
                    httpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        val elapsed = System.currentTimeMillis() - start
                        if (!resp.isSuccessful) {
                            // Some custom gateways don't expose GET /models (404/405); if user provided a custom model, surface clear message
                            return@withContext ConnectionTestResult(
                                ok = false,
                                status = if (resp.code == 429) ProviderConnectionStatus.RATE_LIMITED else ProviderConnectionStatus.ERROR,
                                message = parseApiErrorMessage(resp.code, body),
                                latencyMs = elapsed
                            )
                        }
                        val discovered = adapter.parseModelsResponse(provider, body)
                        ConnectionTestResult(
                            ok = true,
                            status = ProviderConnectionStatus.CONNECTED,
                            message = "Connected (${discovered.size} models discovered in ${elapsed}ms).",
                            latencyMs = elapsed,
                            discoveredModels = discovered,
                            discoveredModelIds = discovered.map { it.id }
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
        val maxDim = 1280
        val w = bitmap.width
        val h = bitmap.height
        val scaled = if (w <= maxDim && h <= maxDim) bitmap else {
            val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
            Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt(), (h * ratio).toInt(), true)
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun mapHttpException(code: Int, body: String): Exception =
        IllegalStateException(parseApiErrorMessage(code, body))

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
