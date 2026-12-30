package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.StudioDatabase
import com.example.security.KeystoreCryptoManager
import com.example.ui.screens.AuthGateScreen
import com.example.ui.theme.SmpAiStudioTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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

    @Test
    fun `app identity and package name match requirements`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("SMP AI Studio", appName)
        assertEquals("com.smp.aistudio", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun `keystore crypto round trip hides plaintext`() {
        val secret = "sk-live-secret-token-98765"
        val encrypted = KeystoreCryptoManager.encrypt(secret)
        assertTrue(encrypted.isNotBlank())
        assertFalse(encrypted.contains(secret))
        val decrypted = KeystoreCryptoManager.decrypt(encrypted)
        assertEquals(secret, decrypted)
    }

    @Test
    fun `room storage isolates conversations messages memories and providers by account`() = runTest {
        val convDao = db.conversationDao()
        val msgDao = db.messageDao()
        val memDao = db.memoryDao()
        val providerDao = db.providerConfigDao()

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
        convDao.upsert(
            ConversationEntity(
                id = "conv_user_1",
                accountId = "google_uid_abc",
                title = "Private Work Notes",
                providerId = "google_uid_abc_openai",
                modelId = "gpt-4o",
                pinned = false,
                lastMessagePreview = "Confidential",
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
                id = "guest_openai",
                accountId = "guest",
                providerType = "OPENAI",
                displayName = "OpenAI",
                baseUrl = "https://api.openai.com/v1",
                encryptedApiKey = KeystoreCryptoManager.encrypt("sk-guest-key"),
                defaultModelId = "gpt-4o",
                status = "READY"
            )
        )

        val guestConvs = convDao.observeConversations("guest").first()
        val userConvs = convDao.observeConversations("google_uid_abc").first()
        assertEquals(1, guestConvs.size)
        assertEquals("Guest Kotlin Help", guestConvs.first().title)
        assertEquals(1, userConvs.size)
        assertEquals("Private Work Notes", userConvs.first().title)

        val guestMessages = msgDao.getMessagesForConversation("conv_guest_1")
        assertEquals(1, guestMessages.size)
        assertEquals(
            "How does Compose StateFlow work?",
            KeystoreCryptoManager.decrypt(guestMessages.first().encryptedContent)
        )

        assertTrue(memDao.getMemories("guest").isEmpty())
        val userMemories = memDao.getMemories("google_uid_abc")
        assertEquals(1, userMemories.size)
        assertEquals(
            "Kotlin + Jetpack Compose + Material 3",
            KeystoreCryptoManager.decrypt(userMemories.first().encryptedContent)
        )

        assertTrue(providerDao.getProviders("google_uid_abc").isEmpty())
        assertEquals(1, providerDao.getProviders("guest").size)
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
    fun `room v2 favorite toggle updates conversation and media records`() = runTest {
        val convDao = db.conversationDao()
        val mediaDao = db.mediaHistoryDao()
        val now = System.currentTimeMillis()
        val initialConv = ConversationEntity(
            id = "conv_fav_1",
            accountId = "guest",
            title = "Favorite Prompt",
            providerId = "guest_firebase_gemini",
            modelId = "gemini-4-hydrogen",
            favorite = false,
            createdAt = now,
            updatedAt = now
        )
        convDao.upsert(initialConv)

        val initialMedia = com.example.data.local.MediaHistoryEntity(
            id = "img_fav_1",
            accountId = "guest",
            mediaType = "image",
            prompt = "Neon sunset cityscape",
            providerId = "guest_firebase_gemini",
            modelId = "gemini-nano-banana-2.1",
            aspectRatio = "1:1",
            favorite = false,
            createdAt = now
        )
        mediaDao.upsert(initialMedia)

        convDao.upsert(initialConv.copy(favorite = true))
        mediaDao.upsert(initialMedia.copy(favorite = true))

        val conv = convDao.getById("conv_fav_1")!!
        val media = mediaDao.observeAllForAccount("guest").first().first()
        assertTrue(conv.favorite)
        assertTrue(media.favorite)
    }
}
