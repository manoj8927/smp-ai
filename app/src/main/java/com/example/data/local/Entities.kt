package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "conversations",
    indices = [Index(value = ["accountId", "updatedAt"])]
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val title: String,
    val providerId: String,
    val modelId: String,
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val lastMessagePreview: String = "",
    val messageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    indices = [Index(value = ["conversationId", "createdAt"]), Index(value = ["accountId"])]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val conversationId: String,
    val role: String, // "user", "assistant", "system"
    val encryptedContent: String,
    val providerId: String,
    val modelId: String,
    val feedback: String = "none", // "none", "like", "dislike"
    val attachmentPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "provider_configs",
    indices = [Index(value = ["accountId"])]
)
data class ProviderConfigEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val providerType: String, // FIREBASE_GEMINI, GEMINI_API_KEY, OPENAI, GROQ, OPENROUTER, CUSTOM_OPENAI
    val displayName: String,
    val baseUrl: String,
    val encryptedApiKey: String,
    val defaultModelId: String,
    val customModelsCsv: String = "",
    val supportsImageGen: Boolean = false,
    val supportsVideoGen: Boolean = false,
    val supportsImageToVideo: Boolean = false,
    val maxVideoDurationSec: Int = 5,
    val status: String = "UNCONFIGURED", // READY, CONNECTED, ERROR, UNCONFIGURED
    val lastStatusMessage: String = "",
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "memories",
    indices = [Index(value = ["accountId", "updatedAt"])]
)
data class MemoryEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val title: String,
    val encryptedContent: String,
    val category: String = "General",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "media_history",
    indices = [Index(value = ["accountId", "createdAt"])]
)
data class MediaHistoryEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val mediaType: String, // "image" or "video"
    val prompt: String,
    val providerId: String,
    val modelId: String,
    val aspectRatio: String,
    val durationSec: Int = 0,
    val localFilePath: String? = null,
    val remoteUrl: String? = null,
    val favorite: Boolean = false,
    val status: String = "completed",
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
