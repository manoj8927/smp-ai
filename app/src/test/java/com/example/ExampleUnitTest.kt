package com.example

import com.example.ai.AiModelInfo
import com.example.ai.ApiFormat
import com.example.ai.DefaultModelCatalog
import com.example.ai.GatewayUrlResolver
import com.example.ai.PricingTier
import com.example.ai.ProviderType
import com.example.security.KeystoreCryptoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `firebase gemini catalog includes required flagship chat and image models`() {
        val models = DefaultModelCatalog.builtInModelsFor(
            providerId = "guest_firebase_gemini",
            type = ProviderType.FIREBASE_GEMINI
        )
        val ids = models.map { it.id }
        assertTrue(ids.contains("gemini-4-hydrogen"))
        assertTrue(ids.contains("gemini-3.8-flash"))
        assertTrue(ids.contains("gemini-3.5-flash-lite"))
        assertTrue(ids.contains("gemini-nano-banana-2.1"))
        assertTrue(ids.contains("gemini-3-pro-image"))

        val imageModels = models.filter { it.supportsImageGen }
        assertEquals(3, imageModels.size)
        assertFalse(imageModels.any { it.supportsVideoGen })
    }

    @Test
    fun `custom openai model parser classifies chat image and video models`() {
        val models = DefaultModelCatalog.builtInModelsFor(
            providerId = "custom_1",
            type = ProviderType.CUSTOM_OPENAI,
            customModelsCsv = "deepseek-r1, flux-pro-image, sora-video-v2, custom-chat",
            supportsVideoGen = true,
            supportsImageToVideo = true,
            maxVideoDurationSec = 90 // Should clamp to 60
        )
        assertEquals(4, models.size)

        val chatModel = models.first { it.id == "deepseek-r1" }
        assertTrue(chatModel.supportsChat)
        assertFalse(chatModel.supportsImageGen)
        assertFalse(chatModel.supportsVideoGen)

        val imageModel = models.first { it.id == "flux-pro-image" }
        assertTrue(imageModel.supportsImageGen)
        assertFalse(imageModel.supportsChat)

        val videoModel = models.first { it.id == "sora-video-v2" }
        assertTrue(videoModel.supportsVideoGen)
        assertTrue(videoModel.supportsImageToVideo)
        assertEquals(60, videoModel.maxVideoDurationSec)
    }

    @Test
    fun `third party gateways return empty catalog until dynamically fetched or customized`() {
        val groq = DefaultModelCatalog.builtInModelsFor("groq", ProviderType.GROQ)
        assertTrue(groq.all { it.supportsChat && !it.supportsVideoGen && !it.supportsImageGen })

        listOf(
            ProviderType.XKIRO,
            ProviderType.OPENROUTER,
            ProviderType.TOGETHER,
            ProviderType.FIREWORKS,
            ProviderType.CUSTOM_OPENAI,
            ProviderType.CUSTOM_ANTHROPIC,
            ProviderType.CUSTOM_GATEWAY
        ).forEach { gatewayType ->
            val unconfigured = DefaultModelCatalog.builtInModelsFor("gw_${gatewayType.name}", gatewayType)
            assertTrue("Expected empty static catalog for $gatewayType", unconfigured.isEmpty())
        }
    }

    @Test
    fun `dynamic models preserve verified pricing and do not invent free status`() {
        val freeModel = AiModelInfo(
            id = "google/gemini-2.0-flash-exp:free",
            displayName = "Gemini Flash Free",
            providerId = "or",
            contextLength = 1_000_000,
            inputPricePerMillion = 0.0,
            outputPricePerMillion = 0.0,
            pricingTier = PricingTier.VERIFIED_FREE
        )
        val unverifiedModel = AiModelInfo(
            id = "xkiro/custom-model",
            displayName = "xKiro Custom",
            providerId = "xk",
            pricingTier = PricingTier.UNKNOWN
        )
        assertEquals("1M ctx", freeModel.formatContextWindow())
        assertEquals("$0.00 / $0.00 per 1M tokens", freeModel.formatPricingSummary())
        assertNull(unverifiedModel.formatContextWindow())
        assertNull(unverifiedModel.formatPricingSummary())
    }

    @Test
    fun `gateway url resolver enforces https and computes provider endpoints`() {
        assertEquals("https://api.xkiro.com/v1", GatewayUrlResolver.validateHttpsBaseUrl("https://api.xkiro.com/v1/"))
        assertEquals("https://api.xkiro.com/v1/chat/completions", GatewayUrlResolver.resolveOpenAiChatUrl("https://api.xkiro.com/v1"))
        assertEquals("https://api.anthropic.com/v1/messages", GatewayUrlResolver.resolveAnthropicMessagesUrl("https://api.anthropic.com/v1/"))

        var failedHttp = false
        try {
            GatewayUrlResolver.validateHttpsBaseUrl("http://insecure.example.com/v1")
        } catch (_: IllegalArgumentException) {
            failedHttp = true
        }
        assertTrue(failedHttp)
        assertEquals(ApiFormat.ANTHROPIC, ProviderType.CUSTOM_ANTHROPIC.defaultApiFormat)
        assertEquals(ApiFormat.OPENAI, ProviderType.XKIRO.defaultApiFormat)
    }

    @Test
    fun `api key masking never exposes middle characters`() {
        assertEquals("Not set", KeystoreCryptoManager.maskKey(""))
        assertEquals("••••", KeystoreCryptoManager.maskKey("short"))
        assertEquals("sk-p••••abcd", KeystoreCryptoManager.maskKey("sk-proj-12345678abcd"))
    }

    @Test
    fun `neon glow levels and route moods map cleanly`() {
        assertEquals(com.example.data.prefs.NeonGlowLevel.LOW, com.example.data.prefs.NeonGlowLevel.fromIntensity(0.55f))
        assertEquals(com.example.data.prefs.NeonGlowLevel.MEDIUM, com.example.data.prefs.NeonGlowLevel.fromIntensity(1.0f))
        assertEquals(com.example.data.prefs.NeonGlowLevel.HIGH, com.example.data.prefs.NeonGlowLevel.fromIntensity(1.4f))

        assertEquals(com.example.ui.components.BackgroundMood.COSMIC_HOME, com.example.ui.components.backgroundMoodForRoute("home"))
        assertEquals(com.example.ui.components.BackgroundMood.CYBER_CHAT, com.example.ui.components.backgroundMoodForRoute("chat"))
        assertEquals(com.example.ui.components.BackgroundMood.AURORA_IMAGE, com.example.ui.components.backgroundMoodForRoute("image_studio"))
        assertEquals(com.example.ui.components.BackgroundMood.CINEMA_VIDEO, com.example.ui.components.backgroundMoodForRoute("video_studio"))
        assertEquals(com.example.ui.components.BackgroundMood.SONIC_VOICE, com.example.ui.components.backgroundMoodForRoute("voice_studio"))
        assertEquals(com.example.ui.components.BackgroundMood.GATEWAY_MATRIX, com.example.ui.components.backgroundMoodForRoute("providers"))
    }
}
