package com.example.ai

enum class ApiFormat(val label: String, val wireName: String) {
    OPENAI("OpenAI Format", "openai"),
    ANTHROPIC("Anthropic Format", "anthropic"),
    GEMINI_REST("Gemini REST", "gemini_rest"),
    GEMINI_FIREBASE("Firebase AI Logic", "firebase_ai")
}

enum class ModelCategory(val label: String) {
    ALL("All"),
    CHAT("Chat"),
    VISION("Vision"),
    REASONING("Reasoning"),
    TOOLS("Tools"),
    IMAGE("Image"),
    VIDEO("Video")
}

enum class PricingTier(val label: String) {
    UNKNOWN(""),
    VERIFIED_FREE("Free"),
    PAID("Paid")
}

enum class ProviderType(
    val label: String,
    val defaultBaseUrl: String,
    val defaultApiFormat: ApiFormat,
    val isGateway: Boolean,
    val requiresApiKey: Boolean,
    val supportsDynamicCatalog: Boolean,
    val description: String
) {
    // --- Direct Providers ---
    FIREBASE_GEMINI(
        label = "Google Gemini (Studio Cloud)",
        defaultBaseUrl = "firebase://ai-logic",
        defaultApiFormat = ApiFormat.GEMINI_FIREBASE,
        isGateway = false,
        requiresApiKey = false,
        supportsDynamicCatalog = false,
        description = "Built-in Gemini 4 Hydrogen, 3.8 Flash, 3.5 Flash-Lite & Nano Banana Image models via Firebase AI Logic."
    ),
    GEMINI_API_KEY(
        label = "Google Gemini (API Key)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultApiFormat = ApiFormat.GEMINI_REST,
        isGateway = false,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "Direct Gemini API endpoint using your own encrypted Google AI Studio API key."
    ),
    OPENAI(
        label = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = false,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "Direct OpenAI endpoint for GPT-4o, o3-mini, DALL-E 3, GPT-Image-1, and Sora."
    ),
    GROQ(
        label = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = false,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "Direct ultra-fast LPU inference for Llama, DeepSeek, Mixtral, and Qwen."
    ),

    // --- Third-Party AI Gateways ---
    XKIRO(
        label = "xKiro",
        defaultBaseUrl = "https://api.xkiro.com/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = true,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "Unified xKiro gateway supporting prefixed multi-provider models via OpenAI-compatible routing."
    ),
    OPENROUTER(
        label = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = true,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "Dynamic unified gateway with verified pricing, context windows, and multi-provider routing."
    ),
    TOGETHER(
        label = "Together AI",
        defaultBaseUrl = "https://api.together.xyz/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = true,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "Open-source inference gateway for Llama, Qwen, DeepSeek, and Flux models."
    ),
    FIREWORKS(
        label = "Fireworks AI",
        defaultBaseUrl = "https://api.fireworks.ai/inference/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = true,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "High-throughput serverless & custom model inference gateway."
    ),
    CUSTOM_OPENAI(
        label = "OpenAI-Compatible API",
        defaultBaseUrl = "https://api.example.com/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = true,
        requiresApiKey = false,
        supportsDynamicCatalog = true,
        description = "Connect any HTTPS OpenAI-compatible chat, vision, tool, image, or video gateway."
    ),
    CUSTOM_ANTHROPIC(
        label = "Anthropic-Compatible API",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultApiFormat = ApiFormat.ANTHROPIC,
        isGateway = true,
        requiresApiKey = true,
        supportsDynamicCatalog = true,
        description = "Connect Anthropic Messages API or any compatible Claude proxy gateway."
    ),
    CUSTOM_GATEWAY(
        label = "Custom AI Gateway",
        defaultBaseUrl = "https://gateway.example.com/v1",
        defaultApiFormat = ApiFormat.OPENAI,
        isGateway = true,
        requiresApiKey = false,
        supportsDynamicCatalog = true,
        description = "Flexible gateway with custom headers, catalog URL, and OpenAI/Anthropic format switch."
    )
}

enum class ProviderConnectionStatus(val label: String) {
    READY("Ready"),
    CONNECTED("Connected"),
    RATE_LIMITED("Rate Limited"),
    ERROR("Error"),
    UNCONFIGURED("Key Needed")
}

data class CustomHeaderEntry(
    val name: String,
    val value: String
)

data class AiModelInfo(
    val id: String,
    val displayName: String,
    val providerId: String,
    val supportsChat: Boolean = true,
    val supportsVision: Boolean = false,
    val supportsTools: Boolean = false,
    val supportsImageGen: Boolean = false,
    val supportsVideoGen: Boolean = false,
    val supportsImageToVideo: Boolean = false,
    val minVideoDurationSec: Int = 4,
    val maxVideoDurationSec: Int = 8,
    val contextLength: Int? = null,
    val inputPricePerMillion: Double? = null,
    val outputPricePerMillion: Double? = null,
    val pricingTier: PricingTier = PricingTier.UNKNOWN,
    val category: String = "Chat",
    val isFromDynamicCatalog: Boolean = false,
    val badge: String = "Chat"
) {
    fun formatContextWindow(): String? {
        val ctx = contextLength ?: return null
        if (ctx <= 0) return null
        return when {
            ctx >= 1_000_000 -> "${ctx / 1_000_000}M ctx"
            ctx >= 1_000 -> "${ctx / 1_000}K ctx"
            else -> "$ctx ctx"
        }
    }

    fun formatPricingSummary(): String? {
        val inp = inputPricePerMillion
        val out = outputPricePerMillion
        if (inp == null && out == null) return null
        if (pricingTier == PricingTier.VERIFIED_FREE) return "$0.00 / $0.00 per 1M tokens"
        val inStr = inp?.let { "$" + trimPrice(it) } ?: "—"
        val outStr = out?.let { "$" + trimPrice(it) } ?: "—"
        return "$inStr in • $outStr out / 1M"
    }

    private fun trimPrice(v: Double): String {
        return if (v == 0.0) "0" else String.format(java.util.Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
    }
}

data class AiProvider(
    val id: String,
    val accountId: String,
    val type: ProviderType,
    val apiFormat: ApiFormat,
    val isGateway: Boolean,
    val displayName: String,
    val baseUrl: String,
    val modelCatalogUrl: String,
    val apiKeyMasked: String,
    val hasApiKey: Boolean,
    val customHeadersCount: Int,
    val customHeaderNames: List<String>,
    val customModelsCsv: String,
    val defaultModelId: String,
    val models: List<AiModelInfo>,
    val supportsImageGen: Boolean,
    val supportsVideoGen: Boolean,
    val supportsImageToVideo: Boolean,
    val maxVideoDurationSec: Int,
    val fallbackProviderId: String?,
    val fallbackModelId: String?,
    val status: ProviderConnectionStatus,
    val lastStatusMessage: String,
    val lastConnectedAt: Long,
    val totalPromptTokens: Long,
    val totalCompletionTokens: Long,
    val totalRequests: Int
)

object DefaultModelCatalog {
    /**
     * Built-in defaults apply ONLY to direct built-in providers that expose fixed first-party models
     * (e.g. Firebase Gemini Studio Cloud) or baseline direct endpoints.
     * Third-party gateways NEVER receive hardcoded fake model lists; their catalogs are loaded
     * dynamically from the live /models endpoint plus any explicit user-entered Custom Model ID.
     */
    fun builtInModelsFor(
        providerId: String,
        type: ProviderType,
        customModelsCsv: String = "",
        dynamicModels: List<AiModelInfo> = emptyList(),
        supportsVideoGen: Boolean = false,
        supportsImageToVideo: Boolean = false,
        maxVideoDurationSec: Int = 8
    ): List<AiModelInfo> {
        val base: List<AiModelInfo> = when (type) {
            ProviderType.FIREBASE_GEMINI -> listOf(
                AiModelInfo(
                    id = "gemini-4-hydrogen",
                    displayName = "Gemini 4 Hydrogen",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    supportsTools = true,
                    contextLength = 1_000_000,
                    category = "Chat",
                    badge = "Flagship"
                ),
                AiModelInfo(
                    id = "gemini-3.8-flash",
                    displayName = "Gemini 3.8 Flash",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    supportsTools = true,
                    contextLength = 1_000_000,
                    category = "Chat",
                    badge = "Fast"
                ),
                AiModelInfo(
                    id = "gemini-3.5-flash-lite",
                    displayName = "Gemini 3.5 Flash-Lite",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    supportsTools = true,
                    contextLength = 1_000_000,
                    category = "Chat",
                    badge = "Ultra-Fast"
                ),
                AiModelInfo(
                    id = "gemini-nano-banana-2.1",
                    displayName = "Nano Banana 2.1",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    category = "Image",
                    badge = "Image"
                ),
                AiModelInfo(
                    id = "gemini-3-pro-image",
                    displayName = "Nano Banana Pro",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    category = "Image",
                    badge = "Pro Image"
                ),
                AiModelInfo(
                    id = "gemini-3.1-flash-lite-image",
                    displayName = "Nano Banana Lite",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    category = "Image",
                    badge = "Fast Image"
                )
            )

            ProviderType.GEMINI_API_KEY -> listOf(
                AiModelInfo(
                    id = "gemini-4-hydrogen",
                    displayName = "Gemini 4 Hydrogen",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    supportsTools = true,
                    category = "Chat",
                    badge = "API Key"
                ),
                AiModelInfo(
                    id = "gemini-3.5-flash-lite",
                    displayName = "Gemini 3.5 Flash-Lite",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    supportsTools = true,
                    category = "Chat",
                    badge = "Fast"
                )
            )

            ProviderType.OPENAI -> listOf(
                AiModelInfo(
                    id = "gpt-4o",
                    displayName = "GPT-4o",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    supportsTools = true,
                    contextLength = 128_000,
                    category = "Vision",
                    badge = "Multimodal"
                ),
                AiModelInfo(
                    id = "gpt-4o-mini",
                    displayName = "GPT-4o Mini",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    supportsTools = true,
                    contextLength = 128_000,
                    category = "Chat",
                    badge = "Fast"
                ),
                AiModelInfo(
                    id = "o3-mini",
                    displayName = "o3-mini",
                    providerId = providerId,
                    supportsChat = true,
                    supportsTools = true,
                    contextLength = 200_000,
                    category = "Reasoning",
                    badge = "Reasoning"
                ),
                AiModelInfo(
                    id = "gpt-image-1",
                    displayName = "GPT Image 1",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    category = "Image",
                    badge = "Image"
                ),
                AiModelInfo(
                    id = "dall-e-3",
                    displayName = "DALL-E 3",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    category = "Image",
                    badge = "Image"
                ),
                AiModelInfo(
                    id = "sora-2",
                    displayName = "Sora 2 (If Enabled)",
                    providerId = providerId,
                    supportsChat = false,
                    supportsVideoGen = true,
                    supportsImageToVideo = true,
                    minVideoDurationSec = 4,
                    maxVideoDurationSec = 12,
                    category = "Video",
                    badge = "Video"
                )
            )

            ProviderType.GROQ -> listOf(
                AiModelInfo(
                    id = "llama-3.3-70b-versatile",
                    displayName = "Llama 3.3 70B",
                    providerId = providerId,
                    supportsChat = true,
                    supportsTools = true,
                    contextLength = 128_000,
                    category = "Chat",
                    badge = "LPU Fast"
                ),
                AiModelInfo(
                    id = "llama-3.1-8b-instant",
                    displayName = "Llama 3.1 8B Instant",
                    providerId = providerId,
                    supportsChat = true,
                    supportsTools = true,
                    contextLength = 128_000,
                    category = "Chat",
                    badge = "Instant"
                ),
                AiModelInfo(
                    id = "mixtral-8x7b-32768",
                    displayName = "Mixtral 8x7B",
                    providerId = providerId,
                    supportsChat = true,
                    contextLength = 32_768,
                    category = "Chat",
                    badge = "32K"
                )
            )

            // All Third-Party Gateways load models dynamically from the API (plus user custom IDs)
            ProviderType.XKIRO,
            ProviderType.OPENROUTER,
            ProviderType.TOGETHER,
            ProviderType.FIREWORKS,
            ProviderType.CUSTOM_OPENAI,
            ProviderType.CUSTOM_ANTHROPIC,
            ProviderType.CUSTOM_GATEWAY -> emptyList()
        }

        val combined = LinkedHashMap<String, AiModelInfo>()
        // Dynamic API catalog takes precedence for rich metadata on matching IDs
        dynamicModels.forEach { m -> combined[m.id] = m }
        base.forEach { m -> if (!combined.containsKey(m.id)) combined[m.id] = m }

        customModelsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { customId ->
                if (!combined.containsKey(customId)) {
                    val isImg = customId.contains("image", ignoreCase = true) ||
                        customId.contains("dall", ignoreCase = true) ||
                        customId.contains("flux", ignoreCase = true)
                    val isVid = supportsVideoGen && (
                        customId.contains("video", ignoreCase = true) ||
                            customId.contains("sora", ignoreCase = true) ||
                            customId.contains("veo", ignoreCase = true) ||
                            customId.contains("kling", ignoreCase = true)
                        )
                    val isVision = !isImg && !isVid && (
                        customId.contains("vision", ignoreCase = true) ||
                            customId.contains("gpt-4o", ignoreCase = true) ||
                            customId.contains("claude-3", ignoreCase = true) ||
                            customId.contains("claude-4", ignoreCase = true) ||
                            customId.contains("gemini", ignoreCase = true)
                        )
                    val isReasoning = !isImg && !isVid && (
                        customId.contains("r1", ignoreCase = true) ||
                            customId.contains("o1", ignoreCase = true) ||
                            customId.contains("o3", ignoreCase = true) ||
                            customId.contains("reasoning", ignoreCase = true) ||
                            customId.contains("thinking", ignoreCase = true)
                        )
                    combined[customId] = AiModelInfo(
                        id = customId,
                        displayName = customId,
                        providerId = providerId,
                        supportsChat = !isImg && !isVid,
                        supportsVision = isVision,
                        supportsTools = !isImg && !isVid,
                        supportsImageGen = isImg,
                        supportsVideoGen = isVid,
                        supportsImageToVideo = isVid && supportsImageToVideo,
                        minVideoDurationSec = 4,
                        maxVideoDurationSec = maxVideoDurationSec.coerceIn(4, 60),
                        category = when {
                            isVid -> "Video"
                            isImg -> "Image"
                            isReasoning -> "Reasoning"
                            isVision -> "Vision"
                            else -> "Chat"
                        },
                        isFromDynamicCatalog = false,
                        badge = when {
                            isVid -> "Video"
                            isImg -> "Image"
                            isReasoning -> "Reasoning"
                            isVision -> "Vision"
                            else -> "Custom"
                        }
                    )
                }
            }

        return combined.values.toList()
    }
}
