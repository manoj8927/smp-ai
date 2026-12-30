package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

data class TokenUsage(
    val promptTokens: Long = 0L,
    val completionTokens: Long = 0L
)

data class ParsedChatCompletion(
    val text: String,
    val usage: TokenUsage = TokenUsage()
)

data class ParsedStreamEvent(
    val deltaText: String = "",
    val usage: TokenUsage? = null,
    val errorMessage: String? = null,
    val isDone: Boolean = false
)

object GatewayHeaderCodec {
    fun encode(headers: List<CustomHeaderEntry>): String {
        val clean = headers
            .map { it.name.trim() to it.value.trim() }
            .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
        if (clean.isEmpty()) return ""
        val arr = JSONArray()
        clean.forEach { (k, v) ->
            arr.put(JSONObject().apply {
                put("name", k)
                put("value", v)
            })
        }
        return arr.toString()
    }

    fun decode(jsonStr: String): List<CustomHeaderEntry> {
        if (jsonStr.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    val value = obj.optString("value").trim()
                    if (name.isNotEmpty()) add(CustomHeaderEntry(name, value))
                }
            }
        }.getOrDefault(emptyList())
    }
}

object GatewayUrlResolver {
    fun validateHttpsBaseUrl(rawUrl: String): String {
        val clean = rawUrl.trim().trimEnd('/')
        require(clean.startsWith("https://", ignoreCase = true) || clean.startsWith("firebase://", ignoreCase = true)) {
            "API Base URL must use HTTPS (e.g. https://api.xkiro.com/v1)."
        }
        return clean
    }

    fun resolveModelsUrl(provider: AiProvider): String {
        val explicitCatalog = provider.modelCatalogUrl.trim()
        if (explicitCatalog.isNotBlank()) return explicitCatalog
        val cleanBase = provider.baseUrl.trim().trimEnd('/')
        return when {
            cleanBase.endsWith("/models") -> cleanBase
            cleanBase.endsWith("/chat/completions") -> cleanBase.removeSuffix("/chat/completions") + "/models"
            cleanBase.endsWith("/messages") -> cleanBase.removeSuffix("/messages") + "/models"
            else -> "$cleanBase/models"
        }
    }

    fun resolveOpenAiChatUrl(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        return if (clean.endsWith("/chat/completions")) clean else "$clean/chat/completions"
    }

    fun resolveAnthropicMessagesUrl(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        return if (clean.endsWith("/messages")) clean else "$clean/messages"
    }
}

interface GatewayProviderAdapter {
    fun buildModelsRequest(
        provider: AiProvider,
        apiKey: String,
        customHeaders: List<CustomHeaderEntry>
    ): Request

    fun parseModelsResponse(provider: AiProvider, rawBody: String): List<AiModelInfo>

    fun buildChatRequest(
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
        toolsJson: JSONArray? = null
    ): Request

    fun parseNonStreamingResponse(rawBody: String): ParsedChatCompletion

    fun parseStreamingEvent(rawData: String): ParsedStreamEvent
}

object OpenAiGatewayAdapter : GatewayProviderAdapter {
    override fun buildModelsRequest(
        provider: AiProvider,
        apiKey: String,
        customHeaders: List<CustomHeaderEntry>
    ): Request {
        val url = GatewayUrlResolver.resolveModelsUrl(provider)
        val req = Request.Builder().url(url).get()
        if (apiKey.isNotBlank()) {
            req.header("Authorization", "Bearer $apiKey")
        }
        if (provider.type == ProviderType.OPENROUTER) {
            req.header("HTTP-Referer", "https://smp.aistudio.app")
            req.header("X-Title", "SMP AI Studio")
        }
        applyCustomHeaders(req, customHeaders)
        return req.build()
    }

    override fun parseModelsResponse(provider: AiProvider, rawBody: String): List<AiModelInfo> {
        val trimmed = rawBody.trim()
        val array: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            else -> {
                val root = JSONObject(trimmed)
                root.optJSONArray("data") ?: root.optJSONArray("models") ?: JSONArray()
            }
        }
        val list = mutableListOf<AiModelInfo>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim().ifBlank { obj.optString("name").trim() }
            if (id.isEmpty()) continue

            val displayName = obj.optString("display_name")
                .ifBlank { obj.optString("name") }
                .ifBlank { id }

            val contextLen = listOf("context_length", "context_window", "max_context_length")
                .firstNotNullOfOrNull { key ->
                    val v = obj.optInt(key, -1)
                    if (v > 0) v else null
                }

            val pricingObj = obj.optJSONObject("pricing")
            var inPerMillion: Double? = null
            var outPerMillion: Double? = null
            if (pricingObj != null) {
                // OpenRouter / xKiro standard: "prompt" and "completion" as USD per token
                val promptToken = parseNullableDouble(pricingObj, "prompt")
                val completionToken = parseNullableDouble(pricingObj, "completion")
                if (promptToken != null || completionToken != null) {
                    inPerMillion = promptToken?.let { it * 1_000_000.0 }
                    outPerMillion = completionToken?.let { it * 1_000_000.0 }
                } else {
                    inPerMillion = parseNullableDouble(pricingObj, "input_per_1m")
                        ?: parseNullableDouble(pricingObj, "input")
                    outPerMillion = parseNullableDouble(pricingObj, "output_per_1m")
                        ?: parseNullableDouble(pricingObj, "output")
                }
            }

            val explicitFreeFlag = when {
                obj.has("is_free") -> obj.optBoolean("is_free", false)
                obj.has("free") -> obj.optBoolean("free", false)
                else -> null
            }

            val pricingTier = when {
                explicitFreeFlag == true -> PricingTier.VERIFIED_FREE
                inPerMillion != null && outPerMillion != null && inPerMillion == 0.0 && outPerMillion == 0.0 -> PricingTier.VERIFIED_FREE
                (inPerMillion ?: 0.0) > 0.0 || (outPerMillion ?: 0.0) > 0.0 -> PricingTier.PAID
                else -> PricingTier.UNKNOWN
            }

            val archObj = obj.optJSONObject("architecture")
            val inputModalities = archObj?.optJSONArray("input_modalities").toStringList()
            val outputModalities = archObj?.optJSONArray("output_modalities").toStringList()
            val modalityString = archObj?.optString("modality").orEmpty().lowercase()
            val supportedParams = obj.optJSONArray("supported_parameters").toStringList()
            val capsObj = obj.optJSONObject("capabilities")
            val modelType = obj.optString("type").lowercase()

            val isImageGen = "image" in outputModalities ||
                modalityString.endsWith("->image") ||
                modelType == "image"
            val isVideoGen = modelType == "video" || "video" in outputModalities

            val supportsVision = ("image" in inputModalities) ||
                "image" in modalityString.substringBefore("->", "") ||
                (capsObj?.optBoolean("vision", false) == true) ||
                obj.optBoolean("supports_vision", false)

            val supportsTools = ("tools" in supportedParams) ||
                ("tool_choice" in supportedParams) ||
                (capsObj?.optBoolean("tools", false) == true) ||
                (capsObj?.optBoolean("function_calling", false) == true) ||
                obj.optBoolean("supports_tools", false)

            val isReasoning = id.contains("o1", true) ||
                id.contains("o3", true) ||
                id.contains("r1", true) ||
                id.contains("thinking", true) ||
                id.contains("reasoner", true) ||
                ("reasoning" in supportedParams)

            val category = when {
                isVideoGen -> "Video"
                isImageGen -> "Image"
                isReasoning -> "Reasoning"
                supportsVision -> "Vision"
                supportsTools -> "Tools"
                else -> "Chat"
            }

            list.add(
                AiModelInfo(
                    id = id,
                    displayName = displayName,
                    providerId = provider.id,
                    supportsChat = !isImageGen && !isVideoGen,
                    supportsVision = supportsVision,
                    supportsTools = supportsTools,
                    supportsImageGen = isImageGen,
                    supportsVideoGen = isVideoGen,
                    supportsImageToVideo = isVideoGen && provider.supportsImageToVideo,
                    maxVideoDurationSec = provider.maxVideoDurationSec,
                    contextLength = contextLen,
                    inputPricePerMillion = inPerMillion,
                    outputPricePerMillion = outPerMillion,
                    pricingTier = pricingTier,
                    category = category,
                    isFromDynamicCatalog = true,
                    badge = when {
                        pricingTier == PricingTier.VERIFIED_FREE -> "Free"
                        category != "Chat" -> category
                        else -> provider.type.label.substringBefore(" ")
                    }
                )
            )
        }
        return list.distinctBy { it.id }
    }

    override fun buildChatRequest(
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
        toolsJson: JSONArray?
    ): Request {
        if (imageAttachment != null && modelInfo != null && modelInfo.isFromDynamicCatalog && !modelInfo.supportsVision) {
            throw IllegalStateException(
                "Model '$modelId' does not advertise vision capability on ${provider.displayName}. Choose a vision model or remove the image."
            )
        }

        val endpoint = GatewayUrlResolver.resolveOpenAiChatUrl(provider.baseUrl)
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
            put("stream", streaming)
            if (toolsJson != null && toolsJson.length() > 0 && (modelInfo?.supportsTools != false)) {
                put("tools", toolsJson)
            }
        }

        val req = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        if (apiKey.isNotBlank()) {
            req.header("Authorization", "Bearer $apiKey")
        }
        if (provider.type == ProviderType.OPENROUTER) {
            req.header("HTTP-Referer", "https://smp.aistudio.app")
            req.header("X-Title", "SMP AI Studio")
        }
        applyCustomHeaders(req, customHeaders)
        return req.build()
    }

    override fun parseNonStreamingResponse(rawBody: String): ParsedChatCompletion {
        val obj = JSONObject(rawBody)
        val choices = obj.optJSONArray("choices") ?: JSONArray()
        val first = choices.optJSONObject(0)
        val msgObj = first?.optJSONObject("message")
        val content = msgObj?.optString("content").orEmpty()
        val toolCalls = msgObj?.optJSONArray("tool_calls")
        val toolSummary = if (toolCalls != null && toolCalls.length() > 0) {
            buildString {
                if (content.isNotBlank()) append(content).append("\n\n")
                append("```json\n")
                append(toolCalls.toString(2))
                append("\n```")
            }
        } else content

        val usageObj = obj.optJSONObject("usage")
        val usage = TokenUsage(
            promptTokens = usageObj?.optLong("prompt_tokens", 0L) ?: 0L,
            completionTokens = usageObj?.optLong("completion_tokens", 0L) ?: 0L
        )
        return ParsedChatCompletion(text = toolSummary, usage = usage)
    }

    override fun parseStreamingEvent(rawData: String): ParsedStreamEvent {
        if (rawData == "[DONE]") return ParsedStreamEvent(isDone = true)
        val json = JSONObject(rawData)
        val err = json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        if (err != null) return ParsedStreamEvent(errorMessage = err)

        val usageObj = json.optJSONObject("usage")
        val usage = if (usageObj != null) {
            TokenUsage(
                promptTokens = usageObj.optLong("prompt_tokens", 0L),
                completionTokens = usageObj.optLong("completion_tokens", 0L)
            )
        } else null

        val choices = json.optJSONArray("choices") ?: return ParsedStreamEvent(usage = usage)
        val first = choices.optJSONObject(0) ?: return ParsedStreamEvent(usage = usage)
        val deltaObj = first.optJSONObject("delta") ?: first.optJSONObject("message")
        val deltaText = deltaObj?.optString("content").orEmpty()
        return ParsedStreamEvent(deltaText = deltaText, usage = usage)
    }
}

object AnthropicGatewayAdapter : GatewayProviderAdapter {
    override fun buildModelsRequest(
        provider: AiProvider,
        apiKey: String,
        customHeaders: List<CustomHeaderEntry>
    ): Request {
        val url = GatewayUrlResolver.resolveModelsUrl(provider)
        val req = Request.Builder().url(url).get()
            .header("anthropic-version", "2023-06-01")
        if (apiKey.isNotBlank()) {
            req.header("x-api-key", apiKey)
        }
        applyCustomHeaders(req, customHeaders)
        return req.build()
    }

    override fun parseModelsResponse(provider: AiProvider, rawBody: String): List<AiModelInfo> {
        val root = JSONObject(rawBody.trim())
        val arr = root.optJSONArray("data") ?: root.optJSONArray("models") ?: JSONArray()
        val list = mutableListOf<AiModelInfo>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val display = obj.optString("display_name").ifBlank { obj.optString("name").ifBlank { id } }
            val ctx = obj.optInt("context_length", -1).takeIf { it > 0 }
                ?: obj.optInt("max_tokens", -1).takeIf { it > 0 }
            list.add(
                AiModelInfo(
                    id = id,
                    displayName = display,
                    providerId = provider.id,
                    supportsChat = true,
                    supportsVision = id.contains("claude-3", true) || id.contains("claude-4", true) || id.contains("sonnet", true) || id.contains("opus", true),
                    supportsTools = true,
                    contextLength = ctx,
                    category = "Chat",
                    isFromDynamicCatalog = true,
                    badge = "Anthropic"
                )
            )
        }
        return list.distinctBy { it.id }
    }

    override fun buildChatRequest(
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
        toolsJson: JSONArray?
    ): Request {
        val endpoint = GatewayUrlResolver.resolveAnthropicMessagesUrl(provider.baseUrl)
        val messages = JSONArray()
        history.forEach { turn ->
            messages.put(
                JSONObject()
                    .put("role", if (turn.role == "assistant") "assistant" else "user")
                    .put("content", turn.content)
            )
        }
        if (imageAttachment != null) {
            val blocks = JSONArray().apply {
                put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", "image/jpeg")
                                .put("data", bitmapToBase64(imageAttachment))
                        )
                )
                put(JSONObject().put("type", "text").put("text", userPrompt))
            }
            messages.put(JSONObject().put("role", "user").put("content", blocks))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val payload = JSONObject().apply {
            put("model", modelId)
            put("max_tokens", 4096)
            if (systemPrompt.isNotBlank()) {
                put("system", systemPrompt)
            }
            put("messages", messages)
            put("stream", streaming)
            if (toolsJson != null && toolsJson.length() > 0 && (modelInfo?.supportsTools != false)) {
                put("tools", toolsJson)
            }
        }

        val req = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .header("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        if (apiKey.isNotBlank()) {
            req.header("x-api-key", apiKey)
        }
        applyCustomHeaders(req, customHeaders)
        return req.build()
    }

    override fun parseNonStreamingResponse(rawBody: String): ParsedChatCompletion {
        val obj = JSONObject(rawBody)
        val contentArr = obj.optJSONArray("content") ?: JSONArray()
        val sb = StringBuilder()
        for (i in 0 until contentArr.length()) {
            val block = contentArr.optJSONObject(i) ?: continue
            when (block.optString("type")) {
                "text" -> sb.append(block.optString("text"))
                "tool_use" -> {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append("```json\n").append(block.toString(2)).append("\n```")
                }
            }
        }
        val usageObj = obj.optJSONObject("usage")
        return ParsedChatCompletion(
            text = sb.toString(),
            usage = TokenUsage(
                promptTokens = usageObj?.optLong("input_tokens", 0L) ?: 0L,
                completionTokens = usageObj?.optLong("output_tokens", 0L) ?: 0L
            )
        )
    }

    override fun parseStreamingEvent(rawData: String): ParsedStreamEvent {
        if (rawData == "[DONE]") return ParsedStreamEvent(isDone = true)
        val json = JSONObject(rawData)
        return when (json.optString("type")) {
            "message_stop" -> ParsedStreamEvent(isDone = true)
            "error" -> ParsedStreamEvent(errorMessage = json.optJSONObject("error")?.optString("message") ?: "Anthropic stream error")
            "message_start" -> {
                val u = json.optJSONObject("message")?.optJSONObject("usage")
                ParsedStreamEvent(usage = u?.let { TokenUsage(promptTokens = it.optLong("input_tokens", 0L)) })
            }
            "message_delta" -> {
                val u = json.optJSONObject("usage")
                ParsedStreamEvent(usage = u?.let { TokenUsage(completionTokens = it.optLong("output_tokens", 0L)) })
            }
            "content_block_delta" -> {
                val delta = json.optJSONObject("delta")
                val text = if (delta?.optString("type") == "text_delta") delta.optString("text") else ""
                ParsedStreamEvent(deltaText = text)
            }
            else -> ParsedStreamEvent()
        }
    }
}

private fun applyCustomHeaders(builder: Request.Builder, headers: List<CustomHeaderEntry>) {
    headers.forEach { entry ->
        val name = entry.name.trim()
        val value = entry.value.trim()
        if (name.isNotEmpty() && value.isNotEmpty()) {
            builder.header(name, value)
        }
    }
}

private fun parseNullableDouble(obj: JSONObject, key: String): Double? {
    if (!obj.has(key) || obj.isNull(key)) return null
    val raw = obj.opt(key) ?: return null
    return when (raw) {
        is Number -> raw.toDouble()
        is String -> raw.trim().toDoubleOrNull()
        else -> null
    }
}

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return buildList {
        for (i in 0 until length()) {
            optString(i)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        }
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
