package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.graphics.luminance
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiChatEngine
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ai.AnthropicGatewayAdapter
import com.example.ai.ApiFormat
import com.example.ai.ChatTurn
import com.example.ai.CustomHeaderEntry
import com.example.ai.GatewayHeaderCodec
import com.example.ai.GatewayUrlResolver
import com.example.ai.OpenAiGatewayAdapter
import com.example.ai.PricingTier
import com.example.ai.ProviderConnectionStatus
import com.example.ai.ProviderType
import com.example.ai.StreamChunk
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.CachedGatewayModelEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.StudioDatabase
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.repository.StudioRepository
import com.example.security.KeystoreCryptoManager
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.GatewayConfigScreen
import com.example.ui.screens.ModelExplorerScreen
import com.example.ui.theme.SmpAiStudioTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: StudioDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, StudioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    private fun testProvider(
        id: String,
        type: ProviderType,
        apiFormat: ApiFormat = type.defaultApiFormat,
        baseUrl: String = type.defaultBaseUrl,
        modelCatalogUrl: String = "",
        models: List<AiModelInfo> = emptyList(),
        fallbackProviderId: String? = null,
        fallbackModelId: String? = null
    ) = AiProvider(
        id = id,
        accountId = "guest",
        type = type,
        apiFormat = apiFormat,
        isGateway = type.isGateway,
        displayName = type.label,
        baseUrl = baseUrl,
        modelCatalogUrl = modelCatalogUrl,
        apiKeyMasked = "sk-t••••1234",
        hasApiKey = true,
        customHeadersCount = 0,
        customHeaderNames = emptyList(),
        customModelsCsv = "",
        defaultModelId = models.firstOrNull()?.id.orEmpty(),
        models = models,
        supportsImageGen = false,
        supportsVideoGen = false,
        supportsImageToVideo = false,
        maxVideoDurationSec = 8,
        fallbackProviderId = fallbackProviderId,
        fallbackModelId = fallbackModelId,
        status = ProviderConnectionStatus.CONNECTED,
        lastStatusMessage = "Ready",
        lastConnectedAt = 0L,
        totalPromptTokens = 0L,
        totalCompletionTokens = 0L,
        totalRequests = 0
    )

    @Test
    fun `app identity and package name match requirements`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("SMP AI Studio", appName)
        assertEquals("com.smp.aistudio", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `keystore crypto and gateway header codec hide plaintext`() {
        val secret = "sk-live-secret-token-98765"
        val encrypted = KeystoreCryptoManager.encrypt(secret)
        assertTrue(encrypted.isNotBlank())
        assertFalse(encrypted.contains(secret))
        assertEquals(secret, KeystoreCryptoManager.decrypt(encrypted))

        val headers = listOf(
            CustomHeaderEntry("X-Gateway-Tenant", "tenant-42"),
            CustomHeaderEntry("HTTP-Referer", "https://smp.studio")
        )
        val encoded = GatewayHeaderCodec.encode(headers)
        val encryptedHeaders = KeystoreCryptoManager.encrypt(encoded)
        assertFalse(encryptedHeaders.contains("tenant-42"))
        val decoded = GatewayHeaderCodec.decode(KeystoreCryptoManager.decrypt(encryptedHeaders))
        assertEquals(headers, decoded)
    }

    @Test
    fun `xkiro adapter builds prefixed request and preserves model prefix ids`() {
        val xkiro = testProvider(id = "xk_1", type = ProviderType.XKIRO)
        val modelsReq = OpenAiGatewayAdapter.buildModelsRequest(
            provider = xkiro,
            apiKey = "xk-key-123",
            customHeaders = listOf(CustomHeaderEntry("X-Org", "sanjoy-tech"))
        )
        assertEquals("https://api.xkiro.com/v1/models", modelsReq.url.toString())
        assertEquals("Bearer xk-key-123", modelsReq.header("Authorization"))
        assertEquals("sanjoy-tech", modelsReq.header("X-Org"))

        val modelsJson = """
            {"data":[
              {"id":"openai/gpt-4o","name":"GPT-4o via xKiro","context_length":128000,"architecture":{"input_modalities":["text","image"]}},
              {"id":"anthropic/claude-3.5-sonnet","context_length":200000}
            ]}
        """.trimIndent()
        val parsed = OpenAiGatewayAdapter.parseModelsResponse(xkiro, modelsJson)
        assertEquals(2, parsed.size)
        assertEquals("openai/gpt-4o", parsed[0].id)
        assertTrue(parsed[0].supportsVision)
        assertEquals(128000, parsed[0].contextLength)
        // xKiro JSON omitted pricing -> must remain UNKNOWN (never invented!)
        assertEquals(PricingTier.UNKNOWN, parsed[0].pricingTier)
        assertNull(parsed[0].formatPricingSummary())
        assertEquals("anthropic/claude-3.5-sonnet", parsed[1].id)

        val chatReq = OpenAiGatewayAdapter.buildChatRequest(
            provider = xkiro,
            apiKey = "xk-key-123",
            customHeaders = emptyList(),
            modelId = "openai/gpt-4o",
            modelInfo = parsed[0],
            systemPrompt = "Be helpful",
            history = listOf(ChatTurn("user", "Hi"), ChatTurn("assistant", "Hello")),
            userPrompt = "Ping",
            imageAttachment = null,
            streaming = true
        )
        assertEquals("https://api.xkiro.com/v1/chat/completions", chatReq.url.toString())
        assertEquals("Bearer xk-key-123", chatReq.header("Authorization"))
    }

    @Test
    fun `openrouter adapter parses verified free paid and unknown pricing accurately`() {
        val openrouter = testProvider(id = "or_1", type = ProviderType.OPENROUTER)
        val rawCatalog = """
            {"data":[
              {
                "id":"meta-llama/llama-3.3-70b-instruct:free",
                "name":"Llama 3.3 70B Free",
                "context_length":131072,
                "pricing":{"prompt":"0","completion":"0"},
                "supported_parameters":["tools"]
              },
              {
                "id":"anthropic/claude-3.7-sonnet",
                "name":"Claude 3.7 Sonnet",
                "context_length":200000,
                "architecture":{"input_modalities":["text","image"]},
                "pricing":{"prompt":"0.000003","completion":"0.000015"}
              },
              {
                "id":"custom/unpriced-model",
                "name":"Unpriced Model"
              }
            ]}
        """.trimIndent()
        val models = OpenAiGatewayAdapter.parseModelsResponse(openrouter, rawCatalog)
        assertEquals(3, models.size)

        val freeModel = models[0]
        assertEquals(PricingTier.VERIFIED_FREE, freeModel.pricingTier)
        assertTrue(freeModel.supportsTools)
        assertFalse(freeModel.supportsVision)

        val paidModel = models[1]
        assertEquals(PricingTier.PAID, paidModel.pricingTier)
        assertEquals(3.0, paidModel.inputPricePerMillion ?: 0.0, 0.001)
        assertEquals(15.0, paidModel.outputPricePerMillion ?: 0.0, 0.001)
        assertTrue(paidModel.supportsVision)

        val unpricedModel = models[2]
        assertEquals(PricingTier.UNKNOWN, unpricedModel.pricingTier)
        assertNull(unpricedModel.formatPricingSummary())

        val req = OpenAiGatewayAdapter.buildChatRequest(
            provider = openrouter,
            apiKey = "sk-or-v1-test",
            customHeaders = emptyList(),
            modelId = "anthropic/claude-3.7-sonnet",
            modelInfo = paidModel,
            systemPrompt = "",
            history = emptyList(),
            userPrompt = "Hi",
            imageAttachment = null,
            streaming = false
        )
        assertEquals("https://smp.aistudio.app", req.header("HTTP-Referer"))
        assertEquals("SMP AI Studio", req.header("X-Title"))
    }

    @Test
    fun `together fireworks and custom gateway use configured urls and headers`() {
        val together = testProvider(id = "tog_1", type = ProviderType.TOGETHER)
        assertEquals("https://api.together.xyz/v1/models", GatewayUrlResolver.resolveModelsUrl(together))
        assertEquals("https://api.together.xyz/v1/chat/completions", GatewayUrlResolver.resolveOpenAiChatUrl(together.baseUrl))

        val fireworks = testProvider(id = "fw_1", type = ProviderType.FIREWORKS)
        assertEquals("https://api.fireworks.ai/inference/v1/models", GatewayUrlResolver.resolveModelsUrl(fireworks))
        assertEquals("https://api.fireworks.ai/inference/v1/chat/completions", GatewayUrlResolver.resolveOpenAiChatUrl(fireworks.baseUrl))

        val custom = testProvider(
            id = "cust_1",
            type = ProviderType.CUSTOM_GATEWAY,
            baseUrl = "https://proxy.mycorp.dev/ai/v1",
            modelCatalogUrl = "https://proxy.mycorp.dev/catalog/list.json"
        )
        assertEquals("https://proxy.mycorp.dev/catalog/list.json", GatewayUrlResolver.resolveModelsUrl(custom))
        val customReq = OpenAiGatewayAdapter.buildModelsRequest(
            custom,
            apiKey = "",
            customHeaders = listOf(CustomHeaderEntry("X-Proxy-Auth", "token-xyz"))
        )
        assertEquals("https://proxy.mycorp.dev/catalog/list.json", customReq.url.toString())
        assertEquals("token-xyz", customReq.header("X-Proxy-Auth"))
        assertNull(customReq.header("Authorization"))
    }

    @Test
    fun `anthropic compatible adapter sends x-api-key and parses streaming and batch responses`() {
        val anthropic = testProvider(
            id = "ant_1",
            type = ProviderType.CUSTOM_ANTHROPIC,
            apiFormat = ApiFormat.ANTHROPIC
        )
        val req = AnthropicGatewayAdapter.buildChatRequest(
            provider = anthropic,
            apiKey = "sk-ant-test-key",
            customHeaders = listOf(CustomHeaderEntry("X-Trace-Id", "trace-1")),
            modelId = "claude-3-5-sonnet-20241022",
            modelInfo = null,
            systemPrompt = "Act concisely.",
            history = listOf(ChatTurn("user", "1+1?"), ChatTurn("assistant", "2")),
            userPrompt = "Now 2+2?",
            imageAttachment = null,
            streaming = true
        )
        assertEquals("https://api.anthropic.com/v1/messages", req.url.toString())
        assertEquals("sk-ant-test-key", req.header("x-api-key"))
        assertEquals("2023-06-01", req.header("anthropic-version"))
        assertEquals("trace-1", req.header("X-Trace-Id"))

        val batch = AnthropicGatewayAdapter.parseNonStreamingResponse(
            """{"content":[{"type":"text","text":"4"}],"usage":{"input_tokens":18,"output_tokens":3}}"""
        )
        assertEquals("4", batch.text)
        assertEquals(18L, batch.usage.promptTokens)
        assertEquals(3L, batch.usage.completionTokens)

        val deltaEvent = AnthropicGatewayAdapter.parseStreamingEvent(
            """{"type":"content_block_delta","delta":{"type":"text_delta","text":"Four"}}"""
        )
        assertEquals("Four", deltaEvent.deltaText)
        assertFalse(deltaEvent.isDone)

        val stopEvent = AnthropicGatewayAdapter.parseStreamingEvent("""{"type":"message_stop"}""")
        assertTrue(stopEvent.isDone)
    }

    @Test
    fun `unified router executes streaming batch retry and explicit fallback`() = runTest {
        var calls = 0
        val interceptor = Interceptor { chain ->
            calls++
            val req = chain.request()
            val url = req.url.toString()
            when {
                url.contains("api.xkiro.com/v1/models") -> {
                    Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .body("""{"data":[{"id":"openai/gpt-4o","name":"GPT-4o","context_length":128000}]}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
                url.contains("api.xkiro.com/v1/chat/completions") && calls == 1 -> {
                    // Simulate transient 503 followed by 200 on retry
                    Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(503).message("Unavailable")
                        .body("""{"error":{"message":"Temporarily overloaded"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
                url.contains("api.xkiro.com/v1/chat/completions") -> {
                    val sse = """
                        data: {"choices":[{"delta":{"content":"Hello "}}]}
                        
                        data: {"choices":[{"delta":{"content":"xKiro!"}}]}
                        
                        data: {"choices":[],"usage":{"prompt_tokens":11,"completion_tokens":4}}
                        
                        data: [DONE]
                        
                    """.trimIndent()
                    Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .body(sse.toResponseBody("text/event-stream".toMediaType()))
                        .build()
                }
                url.contains("failing.gateway.test") -> {
                    Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(401).message("Unauthorized")
                        .body("""{"error":{"message":"Bad token"}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
                url.contains("api.anthropic.com/v1/messages") -> {
                    Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .body("""{"content":[{"type":"text","text":"Fallback Claude reply"}],"usage":{"input_tokens":7,"output_tokens":5}}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
                else -> error("Unexpected URL in test: $url")
            }
        }

        val client = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val router = AiChatEngine(client)
        val xkiro = testProvider(id = "xk", type = ProviderType.XKIRO)

        // 1. Dynamic model discovery
        val testRes = router.testConnectionAndFetchModels(xkiro, "xk-secret")
        assertTrue(testRes.ok)
        assertEquals(listOf("openai/gpt-4o"), testRes.discoveredModelIds)

        // 2. Streaming with transient retry
        calls = 0
        val chunks = router.streamChat(
            provider = xkiro,
            apiKey = "xk-secret",
            modelId = "openai/gpt-4o",
            systemPrompt = "System",
            history = emptyList(),
            userPrompt = "Say hi",
            streaming = true
        ).toList()
        val done = chunks.filterIsInstance<StreamChunk.Done>().single()
        assertEquals("Hello xKiro!", done.fullText)
        assertEquals(11L, done.promptTokens)
        assertEquals(4L, done.completionTokens)
        assertFalse(done.usedFallback)
        assertEquals(2, calls)

        // 3. Explicit fallback provider execution (Non-streaming Anthropic)
        val failingGw = testProvider(
            id = "fail_gw",
            type = ProviderType.CUSTOM_OPENAI,
            baseUrl = "https://failing.gateway.test/v1"
        )
        val anthropicFb = testProvider(
            id = "fb_ant",
            type = ProviderType.CUSTOM_ANTHROPIC,
            apiFormat = ApiFormat.ANTHROPIC
        )
        val fbChunks = router.streamChat(
            provider = failingGw,
            apiKey = "bad",
            modelId = "some-model",
            systemPrompt = "Sys",
            history = emptyList(),
            userPrompt = "Hi",
            streaming = false,
            fallbackProvider = anthropicFb,
            fallbackApiKey = "sk-ant-ok",
            fallbackModelId = "claude-3-5-sonnet-20241022"
        ).toList()
        val fbDone = fbChunks.filterIsInstance<StreamChunk.Done>().single()
        assertEquals("Fallback Claude reply", fbDone.fullText)
        assertTrue(fbDone.usedFallback)
        assertEquals("fb_ant", fbDone.providerIdUsed)
    }

    @Test
    fun `room v3 gateway models and provider configs isolate by account`() = runTest {
        val convDao = db.conversationDao()
        val msgDao = db.messageDao()
        val memDao = db.memoryDao()
        val providerDao = db.providerConfigDao()
        val gatewayModelDao = db.gatewayModelDao()

        val now = System.currentTimeMillis()
        convDao.upsert(
            ConversationEntity(
                id = "conv_guest_1",
                accountId = "guest",
                title = "Guest Kotlin Help",
                providerId = "guest_firebase_gemini",
                modelId = "gemini-4-hydrogen",
                pinned = true,
                lastMessagePreview = "Hello",
                messageCount = 1,
                createdAt = now,
                updatedAt = now
            )
        )
        msgDao.upsert(
            MessageEntity(
                id = "msg_1",
                accountId = "guest",
                conversationId = "conv_guest_1",
                role = "user",
                encryptedContent = KeystoreCryptoManager.encrypt("How does Compose StateFlow work?"),
                providerId = "guest_firebase_gemini",
                modelId = "gemini-4-hydrogen",
                createdAt = now,
                updatedAt = now
            )
        )
        memDao.upsert(
            MemoryEntity(
                id = "mem_1",
                accountId = "google_uid_abc",
                title = "Preferred Stack",
                encryptedContent = KeystoreCryptoManager.encrypt("Kotlin + Jetpack Compose + Material 3"),
                category = "Engineering",
                createdAt = now,
                updatedAt = now
            )
        )
        providerDao.upsert(
            ProviderConfigEntity(
                id = "guest_xkiro",
                accountId = "guest",
                providerType = "XKIRO",
                apiFormat = "OPENAI",
                isGateway = true,
                displayName = "xKiro",
                baseUrl = "https://api.xkiro.com/v1",
                encryptedApiKey = KeystoreCryptoManager.encrypt("xk-guest-secret"),
                encryptedCustomHeadersJson = KeystoreCryptoManager.encrypt("""[{"name":"X-Env","value":"prod"}]"""),
                defaultModelId = "openai/gpt-4o",
                status = "CONNECTED"
            )
        )
        gatewayModelDao.upsertAll(
            listOf(
                CachedGatewayModelEntity(
                    providerId = "guest_xkiro",
                    modelId = "openai/gpt-4o",
                    accountId = "guest",
                    displayName = "GPT-4o",
                    supportsVision = true,
                    contextLength = 128000,
                    pricingTier = "PAID"
                )
            )
        )

        assertTrue(memDao.getMemories("guest").isEmpty())
        assertTrue(gatewayModelDao.observeForAccount("google_uid_abc").first().isEmpty())
        val cachedGuestModels = gatewayModelDao.observeForAccount("guest").first()
        assertEquals(1, cachedGuestModels.size)
        assertEquals("openai/gpt-4o", cachedGuestModels.first().modelId)
    }

    @Test
    fun `gateway config screen switches presets and renders encrypted credential form`() {
        val repo = StudioRepository(context, db, FirestoreSyncRepository(context))
        val settingsStore = AppSettingsDataStore(context)
        val vm = MainViewModel("guest_ui_test", repo, settingsStore, AiChatEngine())

        composeTestRule.setContent {
            SmpAiStudioTheme {
                GatewayConfigScreen(
                    mainViewModel = vm,
                    existingProviderId = null,
                    onBack = {},
                    onOpenModelExplorer = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gateway_preset_openrouter").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gateway_base_url_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gateway_name_input").performTextReplacement("My OpenRouter")
        composeTestRule.onNodeWithTag("gateway_lazy_column")
            .performScrollToNode(hasTestTag("gateway_save_test_button"))
        composeTestRule.onNodeWithTag("gateway_save_test_button").assertIsDisplayed()
    }

    @Test
    fun `model explorer never invents free badges when pricing tier is unknown`() = runTest {
        val repo = StudioRepository(context, db, FirestoreSyncRepository(context))
        val settingsStore = AppSettingsDataStore(context)
        repo.ensureDefaultProviders("guest_exp")
        repo.updateProviderTestResult(
            providerId = "guest_exp_openrouter",
            status = ProviderConnectionStatus.CONNECTED,
            message = "OK",
            discoveredModels = listOf(
                AiModelInfo(
                    id = "meta-llama/llama-free",
                    displayName = "Llama Verified Free",
                    providerId = "guest_exp_openrouter",
                    pricingTier = PricingTier.VERIFIED_FREE,
                    isFromDynamicCatalog = true
                ),
                AiModelInfo(
                    id = "vendor/unpriced-chat",
                    displayName = "Vendor Unpriced",
                    providerId = "guest_exp_openrouter",
                    pricingTier = PricingTier.UNKNOWN,
                    isFromDynamicCatalog = true
                )
            )
        )
        val vm = MainViewModel("guest_exp", repo, settingsStore, AiChatEngine())

        composeTestRule.setContent {
            SmpAiStudioTheme {
                ModelExplorerScreen(
                    mainViewModel = vm,
                    activeProviderId = "guest_exp_openrouter",
                    activeModelId = "meta-llama/llama-free",
                    initialProviderId = "guest_exp_openrouter",
                    onBack = {},
                    onAddGateway = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5000L) {
            composeTestRule.onAllNodesWithText("Llama Verified Free").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("explorer_model_meta-llama/llama-free").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pricing_badge_meta-llama/llama-free").assertIsDisplayed()

        composeTestRule.onNodeWithTag("explorer_lazy_column")
            .performScrollToNode(hasTestTag("explorer_model_vendor/unpriced-chat"))
        composeTestRule.onNodeWithTag("explorer_model_vendor/unpriced-chat").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithText("Free", useUnmergedTree = true).fetchSemanticsNodes().size.let { totalFreeLabels ->
            // Exactly 1 verified Free badge exists; none for vendor/unpriced-chat
            totalFreeLabels - 1
        })
        assertTrue(
            composeTestRule.onAllNodesWithText("Paid").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `auth gate displays google sign in guest mode and exact developer branding`() {
        var enteredGuest = false
        composeTestRule.setContent {
            SmpAiStudioTheme {
                AuthGateScreen(
                    onGoogleAuthSuccess = {},
                    onContinueGuest = { enteredGuest = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("SMP AI Studio").assertIsDisplayed()
        composeTestRule.onNodeWithText("𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("guest_mode_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(enteredGuest)
    }

    @Test
    fun `bottom navigation bar triggers all five routes cleanly`() {
        var selectedRoute = ""
        var centerClicked = false
        composeTestRule.setContent {
            SmpAiStudioTheme {
                com.example.ui.components.SmpStudioBottomBar(
                    currentRoute = "home",
                    onSelectRoute = { selectedRoute = it },
                    onCenterAiAssistantClick = { centerClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bottom_nav_ai_tools").assertIsDisplayed().performClick()
        assertEquals("ai_tools", selectedRoute)

        composeTestRule.onNodeWithTag("bottom_nav_history").assertIsDisplayed().performClick()
        assertEquals("history", selectedRoute)

        composeTestRule.onNodeWithTag("bottom_nav_profile").assertIsDisplayed().performClick()
        assertEquals("profile", selectedRoute)

        composeTestRule.onNodeWithTag("bottom_nav_ai_assistant").assertIsDisplayed().performClick()
        assertTrue(centerClicked)
    }

    @Test
    fun `about screen shows exact version tagline and developer branding`() {
        var backed = false
        composeTestRule.setContent {
            SmpAiStudioTheme {
                com.example.ui.screens.AboutScreen(onBack = { backed = true })
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("SMP AI Studio").assertIsDisplayed()
        composeTestRule.onNodeWithText("Version 1.0.0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Think • Create • Innovate").assertIsDisplayed()
        composeTestRule.onNodeWithTag("about_back_button").performClick()
        assertTrue(backed)

        composeTestRule.onNodeWithTag("about_lazy_column")
            .performScrollToNode(hasTestTag("about_developer_branding"))
        composeTestRule.onNodeWithTag("about_developer_branding").assertIsDisplayed()
    }

    @Test
    fun `app settings datastore persists animation background particle neon glow and reduce motion`() = runTest {
        val store = AppSettingsDataStore(context)
        store.updateAnimationsEnabled(false)
        store.updateAnimationIntensity(com.example.data.prefs.AnimationIntensity.HIGH)
        store.updateBackgroundEffectsEnabled(false)
        store.updateParticleEffectsEnabled(false)
        store.updateReduceMotion(true)
        store.updateNeonIntensity(com.example.data.prefs.NeonGlowLevel.HIGH.intensity)

        val loaded = store.settingsFlow.first()
        assertFalse(loaded.animationsEnabled)
        assertEquals(com.example.data.prefs.AnimationIntensity.HIGH, loaded.animationIntensity)
        assertFalse(loaded.backgroundEffectsEnabled)
        assertFalse(loaded.particleEffectsEnabled)
        assertTrue(loaded.reduceMotion)
        assertEquals(com.example.data.prefs.NeonGlowLevel.HIGH.intensity, loaded.neonIntensity, 0.01f)
    }

    @Test
    fun `shouldAnimate pauses when lifecycle stops and disables under reduce motion`() {
        lateinit var registry: androidx.lifecycle.LifecycleRegistry
        val lifecycleOwner = object : androidx.lifecycle.LifecycleOwner {
            override val lifecycle: androidx.lifecycle.Lifecycle
                get() = registry
        }
        registry = androidx.lifecycle.LifecycleRegistry(lifecycleOwner)
        registry.currentState = androidx.lifecycle.Lifecycle.State.RESUMED

        var latestShouldAnimate = false
        var activeWhenReduced = true

        composeTestRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.lifecycle.compose.LocalLifecycleOwner provides lifecycleOwner
            ) {
                SmpAiStudioTheme {
                    latestShouldAnimate = com.example.ui.components.shouldAnimate(
                        com.example.data.prefs.StudioSettings(animationsEnabled = true, reduceMotion = false)
                    )
                    activeWhenReduced = com.example.ui.components.shouldAnimate(
                        com.example.data.prefs.StudioSettings(animationsEnabled = true, reduceMotion = true)
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(latestShouldAnimate)
        assertFalse(activeWhenReduced)

        composeTestRule.runOnIdle {
            registry.handleLifecycleEvent(androidx.lifecycle.Lifecycle.Event.ON_STOP)
        }
        composeTestRule.waitForIdle()
        assertFalse(latestShouldAnimate)
    }

    @Test
    fun `ai status orb renders all five chat states cleanly`() {
        composeTestRule.setContent {
            SmpAiStudioTheme {
                androidx.compose.foundation.layout.Row {
                    com.example.ui.components.AiOrbState.entries.forEach { state ->
                        com.example.ui.components.AiStatusOrb(state = state)
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        com.example.ui.components.AiOrbState.entries.forEach { state ->
            composeTestRule.onNodeWithTag("ai_status_orb_${state.name.lowercase()}").assertIsDisplayed()
        }
    }

    @Test
    fun `settings screen exposes neon glow speed background and particle animation controls`() {
        val repo = StudioRepository(context, db, FirestoreSyncRepository(context))
        val settingsStore = AppSettingsDataStore(context)
        val vm = MainViewModel("guest_anim_ui", repo, settingsStore, AiChatEngine())

        composeTestRule.setContent {
            val st = vm.settings.value
            SmpAiStudioTheme(settings = st) {
                com.example.ui.screens.SettingsScreen(
                    mainViewModel = vm,
                    currentUser = null,
                    isGuest = true,
                    onOpenDrawer = {},
                    onNavigateRoute = {},
                    onExitGuestToAuth = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_neon_low"))
        composeTestRule.onNodeWithTag("settings_neon_low", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_bg_effects_switch"))
        composeTestRule.onNodeWithTag("settings_bg_effects_switch", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_particles_switch"))
        composeTestRule.onNodeWithTag("settings_particles_switch", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_reduce_motion_switch"))
        composeTestRule.onNodeWithTag("settings_reduce_motion_switch", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `theme and glass card propagate high contrast content color in dark and light modes`() {
        var darkRootColor = androidx.compose.ui.graphics.Color.Black
        var darkCardColor = androidx.compose.ui.graphics.Color.Black
        var lightRootColor = androidx.compose.ui.graphics.Color.White
        var lightCardColor = androidx.compose.ui.graphics.Color.White

        composeTestRule.setContent {
            SmpAiStudioTheme(
                settings = com.example.data.prefs.StudioSettings(
                    themeMode = com.example.data.prefs.ThemeMode.DARK,
                    animationsEnabled = false
                )
            ) {
                com.example.ui.components.AnimatedStudioBackground {
                    darkRootColor = androidx.compose.material3.LocalContentColor.current
                    com.example.ui.components.GlassStudioCard {
                        darkCardColor = androidx.compose.material3.LocalContentColor.current
                    }
                }
            }

            SmpAiStudioTheme(
                settings = com.example.data.prefs.StudioSettings(
                    themeMode = com.example.data.prefs.ThemeMode.LIGHT,
                    animationsEnabled = false
                )
            ) {
                com.example.ui.components.AnimatedStudioBackground {
                    lightRootColor = androidx.compose.material3.LocalContentColor.current
                    com.example.ui.components.GlassStudioCard {
                        lightCardColor = androidx.compose.material3.LocalContentColor.current
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(darkRootColor.luminance() > 0.7f)
        assertTrue(darkCardColor.luminance() > 0.7f)
        assertTrue(lightRootColor.luminance() < 0.1f)
        assertTrue(lightCardColor.luminance() < 0.1f)
    }

    @Test
    fun `profile and ai tools screens render all headings and card titles clearly in dark mode`() {
        val repo = StudioRepository(context, db, FirestoreSyncRepository(context))
        val settingsStore = AppSettingsDataStore(context)
        val mainVm = MainViewModel("guest_contrast", repo, settingsStore, AiChatEngine())
        val studiosVm = com.example.viewmodel.StudiosViewModel(
            accountId = "guest_contrast",
            repository = repo,
            settingsStore = settingsStore,
            aiChatEngine = AiChatEngine(),
            aiMediaEngine = com.example.ai.AiMediaEngine()
        )

        var activeCardContentColor = androidx.compose.ui.graphics.Color.Black
        val showTools = androidx.compose.runtime.mutableStateOf(false)

        composeTestRule.setContent {
            SmpAiStudioTheme(
                settings = com.example.data.prefs.StudioSettings(
                    themeMode = com.example.data.prefs.ThemeMode.DARK,
                    animationsEnabled = false
                )
            ) {
                com.example.ui.components.AnimatedStudioBackground {
                    if (!showTools.value) {
                        androidx.compose.foundation.layout.Column {
                            com.example.ui.components.GlassStudioCard {
                                activeCardContentColor = androidx.compose.material3.LocalContentColor.current
                            }
                            com.example.ui.screens.ProfileScreen(
                                mainViewModel = mainVm,
                                currentUser = null,
                                isGuest = true,
                                onOpenDrawer = {},
                                onNavigateRoute = {},
                                onExitGuestToAuth = {}
                            )
                        }
                    } else {
                        com.example.ui.screens.AiToolsScreen(
                            viewModel = studiosVm,
                            activeProvider = null,
                            activeModel = null,
                            onOpenDrawer = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(activeCardContentColor.luminance() > 0.7f)
        composeTestRule.onNodeWithText("Profile").assertIsDisplayed()
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()

        composeTestRule.runOnIdle { showTools.value = true }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("AI Tools").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_tile_summarize").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_tile_grammar_check").assertIsDisplayed()
    }
}
