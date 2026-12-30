package com.example

import com.example.ai.DefaultModelCatalog
import com.example.ai.ProviderType
import com.example.security.KeystoreCryptoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `groq and openrouter do not expose fake video or image capabilities`() {
        val groq = DefaultModelCatalog.builtInModelsFor("groq", ProviderType.GROQ)
        assertTrue(groq.all { it.supportsChat && !it.supportsVideoGen && !it.supportsImageGen })

        val or = DefaultModelCatalog.builtInModelsFor("or", ProviderType.OPENROUTER)
        assertTrue(or.all { it.supportsChat && !it.supportsVideoGen })
    }

    @Test
    fun `api key masking never exposes middle characters`() {
        assertEquals("Not set", KeystoreCryptoManager.maskKey(""))
        assertEquals("••••", KeystoreCryptoManager.maskKey("short"))
        assertEquals("sk-p••••abcd", KeystoreCryptoManager.maskKey("sk-proj-12345678abcd"))
    }
}
