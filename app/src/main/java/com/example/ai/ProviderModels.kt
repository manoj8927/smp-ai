package com.example.ai

enum class ProviderType(
    val label: String,
    val defaultBaseUrl: String,
    val requiresApiKey: Boolean,
    val description: String
) {
    FIREBASE_GEMINI(
        label = "Google Gemini (Studio Cloud)",
        defaultBaseUrl = "firebase://ai-logic",
        requiresApiKey = false,
        description = "Built-in Gemini 4 Hydrogen, 3.8 Flash, 3.5 Flash-Lite & Nano Banana Image models via Firebase AI Logic."
    ),
    GEMINI_API_KEY(
        label = "Google Gemini (API Key)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        requiresApiKey = true,
        description = "Direct Gemini API endpoint using your own encrypted Google AI Studio API key."
    ),
    OPENAI(
        label = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        requiresApiKey = true,
        description = "GPT-4o, o3-mini, DALL-E 3, GPT-Image-1, and Sora (when enabled on your OpenAI tier)."
    ),
    GROQ(
        label = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        requiresApiKey = true,
        description = "Ultra-fast LPU inference for Llama 3.3, DeepSeek, Mixtral, and Qwen."
    ),
    OPENROUTER(
        label = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        requiresApiKey = true,
        description = "Unified gateway to 100+ frontier open & proprietary models."
    ),
    CUSTOM_OPENAI(
        label = "Custom OpenAI-Compatible",
        defaultBaseUrl = "https://api.example.com/v1",
        requiresApiKey = false,
        description = "Connect any HTTPS OpenAI-compatible chat, image, or video generation endpoint."
    )
}

enum class ProviderConnectionStatus(val label: String) {
    READY("Ready"),
    CONNECTED("Connected"),
    RATE_LIMITED("Rate Limited"),
    ERROR("Error"),
    UNCONFIGURED("Key Needed")
}

data class AiModelInfo(
    val id: String,
    val displayName: String,
    val providerId: String,
    val supportsChat: Boolean = true,
    val supportsVision: Boolean = false,
    val supportsImageGen: Boolean = false,
    val supportsVideoGen: Boolean = false,
    val supportsImageToVideo: Boolean = false,
    val minVideoDurationSec: Int = 4,
    val maxVideoDurationSec: Int = 8,
    val badge: String = "Chat"
)

data class AiProvider(
    val id: String,
    val accountId: String,
    val type: ProviderType,
    val displayName: String,
    val baseUrl: String,
    val apiKeyMasked: String,
    val hasApiKey: Boolean,
    val defaultModelId: String,
    val models: List<AiModelInfo>,
    val supportsImageGen: Boolean,
    val supportsVideoGen: Boolean,
    val supportsImageToVideo: Boolean,
    val maxVideoDurationSec: Int,
    val status: ProviderConnectionStatus,
    val lastStatusMessage: String
)

object DefaultModelCatalog {
    fun builtInModelsFor(
        providerId: String,
        type: ProviderType,
        customModelsCsv: String = "",
        supportsVideoGen: Boolean = false,
        supportsImageToVideo: Boolean = false,
        maxVideoDurationSec: Int = 8
    ): List<AiModelInfo> {
        val base = when (type) {
            ProviderType.FIREBASE_GEMINI -> listOf(
                AiModelInfo(
                    id = "gemini-4-hydrogen",
                    displayName = "Gemini 4 Hydrogen",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    badge = "Flagship"
                ),
                AiModelInfo(
                    id = "gemini-3.8-flash",
                    displayName = "Gemini 3.8 Flash",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    badge = "Fast"
                ),
                AiModelInfo(
                    id = "gemini-3.5-flash-lite",
                    displayName = "Gemini 3.5 Flash-Lite",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    badge = "Ultra-Fast"
                ),
                AiModelInfo(
                    id = "gemini-nano-banana-2.1",
                    displayName = "Nano Banana 2.1",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    badge = "Image"
                ),
                AiModelInfo(
                    id = "gemini-3-pro-image",
                    displayName = "Nano Banana Pro",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    badge = "Pro Image"
                ),
                AiModelInfo(
                    id = "gemini-3.1-flash-lite-image",
                    displayName = "Nano Banana Lite",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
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
                    badge = "API Key"
                ),
                AiModelInfo(
                    id = "gemini-3.5-flash-lite",
                    displayName = "Gemini 3.5 Flash-Lite",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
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
                    badge = "Multimodal"
                ),
                AiModelInfo(
                    id = "gpt-4o-mini",
                    displayName = "GPT-4o Mini",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    badge = "Fast"
                ),
                AiModelInfo(
                    id = "o3-mini",
                    displayName = "o3-mini",
                    providerId = providerId,
                    supportsChat = true,
                    badge = "Reasoning"
                ),
                AiModelInfo(
                    id = "gpt-image-1",
                    displayName = "GPT Image 1",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
                    badge = "Image"
                ),
                AiModelInfo(
                    id = "dall-e-3",
                    displayName = "DALL-E 3",
                    providerId = providerId,
                    supportsChat = false,
                    supportsImageGen = true,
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
                    badge = "Video"
                )
            )

            ProviderType.GROQ -> listOf(
                AiModelInfo(
                    id = "llama-3.3-70b-versatile",
                    displayName = "Llama 3.3 70B",
                    providerId = providerId,
                    supportsChat = true,
                    badge = "LPU Fast"
                ),
                AiModelInfo(
                    id = "llama-3.1-8b-instant",
                    displayName = "Llama 3.1 8B Instant",
                    providerId = providerId,
                    supportsChat = true,
                    badge = "Instant"
                ),
                AiModelInfo(
                    id = "mixtral-8x7b-32768",
                    displayName = "Mixtral 8x7B",
                    providerId = providerId,
                    supportsChat = true,
                    badge = "32K"
                )
            )

            ProviderType.OPENROUTER -> listOf(
                AiModelInfo(
                    id = "google/gemini-2.5-flash",
                    displayName = "Gemini 2.5 Flash (OR)",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    badge = "Router"
                ),
                AiModelInfo(
                    id = "anthropic/claude-3.7-sonnet",
                    displayName = "Claude 3.7 Sonnet",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    badge = "Router"
                ),
                AiModelInfo(
                    id = "openai/gpt-4o",
                    displayName = "GPT-4o (OR)",
                    providerId = providerId,
                    supportsChat = true,
                    supportsVision = true,
                    badge = "Router"
                ),
                AiModelInfo(
                    id = "meta-llama/llama-3.3-70b-instruct",
                    displayName = "Llama 3.3 70B",
                    providerId = providerId,
                    supportsChat = true,
                    badge = "Open"
                )
            )

            ProviderType.CUSTOM_OPENAI -> emptyList()
        }

        val custom = customModelsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .filter { customId -> base.none { it.id == customId } }
            .map { customId ->
                val isImg = customId.contains("image", ignoreCase = true) ||
                    customId.contains("dall", ignoreCase = true) ||
                    customId.contains("flux", ignoreCase = true)
                val isVid = supportsVideoGen && (
                    customId.contains("video", ignoreCase = true) ||
                        customId.contains("sora", ignoreCase = true) ||
                        customId.contains("veo", ignoreCase = true) ||
                        customId.contains("kling", ignoreCase = true)
                    )
                AiModelInfo(
                    id = customId,
                    displayName = customId,
                    providerId = providerId,
                    supportsChat = !isImg && !isVid,
                    supportsVision = !isImg && !isVid,
                    supportsImageGen = isImg,
                    supportsVideoGen = isVid,
                    supportsImageToVideo = isVid && supportsImageToVideo,
                    minVideoDurationSec = 4,
                    maxVideoDurationSec = maxVideoDurationSec.coerceIn(4, 60),
                    badge = when {
                        isVid -> "Video"
                        isImg -> "Image"
                        else -> "Custom"
                    }
                )
            }

        return base + custom
    }
}
