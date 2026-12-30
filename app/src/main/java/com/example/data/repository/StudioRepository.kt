package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ai.DefaultModelCatalog
import com.example.ai.ProviderConnectionStatus
import com.example.ai.ProviderType
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.ConversationEntity
import com.example.data.local.MediaHistoryEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.StudioDatabase
import com.example.security.KeystoreCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class DecryptedMessage(
    val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val providerId: String,
    val modelId: String,
    val feedback: String,
    val attachmentPath: String?,
    val createdAt: Long,
    val updatedAt: Long
)

data class DecryptedMemory(
    val id: String,
    val title: String,
    val content: String,
    val category: String,
    val createdAt: Long,
    val updatedAt: Long
)

class StudioRepository(
    private val context: Context,
    private val db: StudioDatabase,
    private val firestoreSync: FirestoreSyncRepository
) {
    private val convDao = db.conversationDao()
    private val msgDao = db.messageDao()
    private val providerDao = db.providerConfigDao()
    private val memoryDao = db.memoryDao()
    private val mediaDao = db.mediaHistoryDao()

    private fun isCloudAccount(accountId: String): Boolean = accountId != GUEST_ACCOUNT_ID

    suspend fun ensureDefaultProviders(accountId: String) = withContext(Dispatchers.IO) {
        val existing = providerDao.getProviders(accountId)
        if (existing.isNotEmpty()) return@withContext

        val defaults = listOf(
            ProviderConfigEntity(
                id = "${accountId}_firebase_gemini",
                accountId = accountId,
                providerType = ProviderType.FIREBASE_GEMINI.name,
                displayName = ProviderType.FIREBASE_GEMINI.label,
                baseUrl = ProviderType.FIREBASE_GEMINI.defaultBaseUrl,
                encryptedApiKey = "",
                defaultModelId = "gemini-4-hydrogen",
                supportsImageGen = true,
                supportsVideoGen = false,
                supportsImageToVideo = false,
                status = ProviderConnectionStatus.READY.name,
                lastStatusMessage = "Zero-key Firebase AI Logic + App Check active"
            ),
            ProviderConfigEntity(
                id = "${accountId}_gemini_key",
                accountId = accountId,
                providerType = ProviderType.GEMINI_API_KEY.name,
                displayName = ProviderType.GEMINI_API_KEY.label,
                baseUrl = ProviderType.GEMINI_API_KEY.defaultBaseUrl,
                encryptedApiKey = "",
                defaultModelId = "gemini-4-hydrogen",
                supportsImageGen = false,
                status = ProviderConnectionStatus.UNCONFIGURED.name,
                lastStatusMessage = "Optional: add your personal Gemini API key"
            ),
            ProviderConfigEntity(
                id = "${accountId}_openai",
                accountId = accountId,
                providerType = ProviderType.OPENAI.name,
                displayName = ProviderType.OPENAI.label,
                baseUrl = ProviderType.OPENAI.defaultBaseUrl,
                encryptedApiKey = "",
                defaultModelId = "gpt-4o",
                supportsImageGen = true,
                supportsVideoGen = true,
                supportsImageToVideo = true,
                maxVideoDurationSec = 12,
                status = ProviderConnectionStatus.UNCONFIGURED.name,
                lastStatusMessage = "Add OpenAI API key to connect"
            ),
            ProviderConfigEntity(
                id = "${accountId}_groq",
                accountId = accountId,
                providerType = ProviderType.GROQ.name,
                displayName = ProviderType.GROQ.label,
                baseUrl = ProviderType.GROQ.defaultBaseUrl,
                encryptedApiKey = "",
                defaultModelId = "llama-3.3-70b-versatile",
                supportsImageGen = false,
                status = ProviderConnectionStatus.UNCONFIGURED.name,
                lastStatusMessage = "Add Groq API key to connect"
            ),
            ProviderConfigEntity(
                id = "${accountId}_openrouter",
                accountId = accountId,
                providerType = ProviderType.OPENROUTER.name,
                displayName = ProviderType.OPENROUTER.label,
                baseUrl = ProviderType.OPENROUTER.defaultBaseUrl,
                encryptedApiKey = "",
                defaultModelId = "anthropic/claude-3.7-sonnet",
                supportsImageGen = false,
                status = ProviderConnectionStatus.UNCONFIGURED.name,
                lastStatusMessage = "Add OpenRouter API key to connect"
            )
        )
        defaults.forEach { providerDao.upsert(it) }
    }

    fun observeProviders(accountId: String): Flow<List<AiProvider>> {
        return providerDao.observeProviders(accountId).map { entities ->
            entities.map { entity -> entity.toDomain() }
        }
    }

    suspend fun getDecryptedApiKey(providerId: String): String = withContext(Dispatchers.IO) {
        val entity = providerDao.getById(providerId) ?: return@withContext ""
        KeystoreCryptoManager.decrypt(entity.encryptedApiKey)
    }

    suspend fun saveProviderConfig(
        accountId: String,
        existingId: String?,
        type: ProviderType,
        displayName: String,
        baseUrl: String,
        plainApiKey: String?,
        defaultModelId: String,
        customModelsCsv: String,
        supportsImageGen: Boolean,
        supportsVideoGen: Boolean,
        supportsImageToVideo: Boolean,
        maxVideoDurationSec: Int
    ) = withContext(Dispatchers.IO) {
        val id = existingId ?: "${accountId}_custom_${UUID.randomUUID().toString().take(8)}"
        val previous = existingId?.let { providerDao.getById(it) }
        val encryptedKey = when {
            plainApiKey == null -> previous?.encryptedApiKey.orEmpty()
            plainApiKey.isBlank() -> ""
            else -> KeystoreCryptoManager.encrypt(plainApiKey.trim())
        }
        val hasKey = encryptedKey.isNotEmpty()
        val status = when {
            type == ProviderType.FIREBASE_GEMINI -> ProviderConnectionStatus.READY
            !type.requiresApiKey && baseUrl.isNotBlank() -> ProviderConnectionStatus.READY
            hasKey -> ProviderConnectionStatus.READY
            else -> ProviderConnectionStatus.UNCONFIGURED
        }
        val entity = ProviderConfigEntity(
            id = id,
            accountId = accountId,
            providerType = type.name,
            displayName = displayName.trim().ifBlank { type.label },
            baseUrl = baseUrl.trim().ifBlank { type.defaultBaseUrl },
            encryptedApiKey = encryptedKey,
            defaultModelId = defaultModelId.trim().ifBlank { "gemini-4-hydrogen" },
            customModelsCsv = customModelsCsv,
            supportsImageGen = supportsImageGen,
            supportsVideoGen = supportsVideoGen,
            supportsImageToVideo = supportsImageToVideo,
            maxVideoDurationSec = maxVideoDurationSec.coerceIn(4, 60),
            status = status.name,
            lastStatusMessage = if (status == ProviderConnectionStatus.READY) "Configured" else "API key missing",
            updatedAt = System.currentTimeMillis()
        )
        providerDao.upsert(entity)
    }

    suspend fun deleteApiKey(providerId: String) = withContext(Dispatchers.IO) {
        val entity = providerDao.getById(providerId) ?: return@withContext
        val newStatus = if (entity.providerType == ProviderType.FIREBASE_GEMINI.name) {
            ProviderConnectionStatus.READY.name
        } else {
            ProviderConnectionStatus.UNCONFIGURED.name
        }
        providerDao.upsert(
            entity.copy(
                encryptedApiKey = "",
                status = newStatus,
                lastStatusMessage = "API key removed",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomProvider(providerId: String) = withContext(Dispatchers.IO) {
        providerDao.deleteById(providerId)
    }

    suspend fun updateProviderTestResult(
        providerId: String,
        status: ProviderConnectionStatus,
        message: String,
        discoveredModelIds: List<String>
    ) = withContext(Dispatchers.IO) {
        val entity = providerDao.getById(providerId) ?: return@withContext
        val existingModels = entity.customModelsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val mergedModels = (existingModels + discoveredModelIds).distinct().take(100)
        providerDao.upsert(
            entity.copy(
                customModelsCsv = mergedModels.joinToString(","),
                status = status.name,
                lastStatusMessage = message,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setDefaultModelForProvider(providerId: String, modelId: String) = withContext(Dispatchers.IO) {
        val entity = providerDao.getById(providerId) ?: return@withContext
        providerDao.upsert(entity.copy(defaultModelId = modelId, updatedAt = System.currentTimeMillis()))
    }

    fun observeConversations(accountId: String): Flow<List<ConversationEntity>> =
        convDao.observeConversations(accountId)

    fun observeMessages(conversationId: String): Flow<List<DecryptedMessage>> =
        msgDao.observeMessages(conversationId).map { list ->
            list.map { it.toDecrypted() }
        }

    suspend fun getMessages(conversationId: String): List<DecryptedMessage> = withContext(Dispatchers.IO) {
        msgDao.getMessagesForConversation(conversationId).map { it.toDecrypted() }
    }

    suspend fun createConversation(
        accountId: String,
        title: String,
        providerId: String,
        modelId: String
    ): ConversationEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val entity = ConversationEntity(
            id = id,
            accountId = accountId,
            title = title.ifBlank { "New Chat" },
            providerId = providerId,
            modelId = modelId,
            pinned = false,
            lastMessagePreview = "",
            messageCount = 0,
            createdAt = now,
            updatedAt = now
        )
        convDao.upsert(entity)
        if (isCloudAccount(accountId)) {
            firestoreSync.upsertConversation(
                conversationId = id,
                title = entity.title,
                providerId = providerId,
                modelId = modelId,
                pinned = false,
                lastMessagePreview = "",
                messageCount = 0
            )
        }
        entity
    }

    suspend fun renameConversation(accountId: String, conversationId: String, newTitle: String) =
        withContext(Dispatchers.IO) {
            val conv = convDao.getById(conversationId) ?: return@withContext
            val updated = conv.copy(
                title = newTitle.trim().ifBlank { conv.title },
                updatedAt = System.currentTimeMillis()
            )
            convDao.upsert(updated)
            if (isCloudAccount(accountId)) {
                firestoreSync.upsertConversation(
                    conversationId = updated.id,
                    title = updated.title,
                    providerId = updated.providerId,
                    modelId = updated.modelId,
                    pinned = updated.pinned,
                    lastMessagePreview = updated.lastMessagePreview,
                    messageCount = updated.messageCount
                )
            }
        }

    suspend fun togglePinConversation(accountId: String, conversationId: String) =
        withContext(Dispatchers.IO) {
            val conv = convDao.getById(conversationId) ?: return@withContext
            val updated = conv.copy(pinned = !conv.pinned, updatedAt = System.currentTimeMillis())
            convDao.upsert(updated)
            if (isCloudAccount(accountId)) {
                firestoreSync.upsertConversation(
                    conversationId = updated.id,
                    title = updated.title,
                    providerId = updated.providerId,
                    modelId = updated.modelId,
                    pinned = updated.pinned,
                    lastMessagePreview = updated.lastMessagePreview,
                    messageCount = updated.messageCount
                )
            }
        }

    suspend fun toggleFavoriteConversation(conversationId: String) = withContext(Dispatchers.IO) {
        val conv = convDao.getById(conversationId) ?: return@withContext
        convDao.upsert(conv.copy(favorite = !conv.favorite))
    }

    suspend fun deleteConversation(accountId: String, conversationId: String) =
        withContext(Dispatchers.IO) {
            msgDao.deleteForConversation(conversationId)
            convDao.deleteById(conversationId)
            if (isCloudAccount(accountId)) {
                firestoreSync.deleteConversation(conversationId)
            }
        }

    suspend fun saveMessage(
        accountId: String,
        conversationId: String,
        messageId: String = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
        role: String,
        plainContent: String,
        providerId: String,
        modelId: String,
        feedback: String = "none",
        attachmentPath: String? = null,
        syncToCloud: Boolean = true
    ): DecryptedMessage = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val encrypted = KeystoreCryptoManager.encrypt(plainContent)
        val entity = MessageEntity(
            id = messageId,
            accountId = accountId,
            conversationId = conversationId,
            role = role,
            encryptedContent = encrypted,
            providerId = providerId,
            modelId = modelId,
            feedback = feedback,
            attachmentPath = attachmentPath,
            createdAt = now,
            updatedAt = now
        )
        msgDao.upsert(entity)

        val conv = convDao.getById(conversationId)
        val allMsgs = msgDao.getMessagesForConversation(conversationId)
        if (conv != null) {
            val nextTitle = if (conv.title == "New Chat" && role == "user") {
                plainContent.lineSequence().firstOrNull()?.take(48)?.trim().orEmpty().ifBlank { "New Chat" }
            } else {
                conv.title
            }
            val updatedConv = conv.copy(
                title = nextTitle,
                providerId = providerId,
                modelId = modelId,
                lastMessagePreview = plainContent.take(160),
                messageCount = allMsgs.size,
                updatedAt = now
            )
            convDao.upsert(updatedConv)
            if (syncToCloud && isCloudAccount(accountId)) {
                firestoreSync.upsertConversation(
                    conversationId = updatedConv.id,
                    title = updatedConv.title,
                    providerId = updatedConv.providerId,
                    modelId = updatedConv.modelId,
                    pinned = updatedConv.pinned,
                    lastMessagePreview = updatedConv.lastMessagePreview,
                    messageCount = updatedConv.messageCount
                )
            }
        }
        if (syncToCloud && isCloudAccount(accountId)) {
            firestoreSync.upsertMessage(
                conversationId = conversationId,
                messageId = messageId,
                role = role,
                content = plainContent,
                providerId = providerId,
                modelId = modelId,
                feedback = feedback
            )
        }
        entity.toDecrypted()
    }

    suspend fun updateMessageContentAndFeedback(
        accountId: String,
        message: DecryptedMessage,
        newContent: String = message.content,
        newFeedback: String = message.feedback,
        syncToCloud: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = MessageEntity(
            id = message.id,
            accountId = accountId,
            conversationId = message.conversationId,
            role = message.role,
            encryptedContent = KeystoreCryptoManager.encrypt(newContent),
            providerId = message.providerId,
            modelId = message.modelId,
            feedback = newFeedback,
            attachmentPath = message.attachmentPath,
            createdAt = message.createdAt,
            updatedAt = now
        )
        msgDao.upsert(entity)
        if (syncToCloud && isCloudAccount(accountId)) {
            firestoreSync.upsertMessage(
                conversationId = message.conversationId,
                messageId = message.id,
                role = message.role,
                content = newContent,
                providerId = message.providerId,
                modelId = message.modelId,
                feedback = newFeedback
            )
        }
    }

    suspend fun deleteMessagesAfter(conversationId: String, timestamp: Long) = withContext(Dispatchers.IO) {
        msgDao.deleteAfter(conversationId, timestamp)
    }

    fun observeMemories(accountId: String): Flow<List<DecryptedMemory>> =
        memoryDao.observeMemories(accountId).map { list ->
            list.map {
                DecryptedMemory(
                    id = it.id,
                    title = it.title,
                    content = KeystoreCryptoManager.decrypt(it.encryptedContent),
                    category = it.category,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            }
        }

    suspend fun getMemoriesSnapshot(accountId: String): List<DecryptedMemory> = withContext(Dispatchers.IO) {
        memoryDao.getMemories(accountId).map {
            DecryptedMemory(
                id = it.id,
                title = it.title,
                content = KeystoreCryptoManager.decrypt(it.encryptedContent),
                category = it.category,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
    }

    suspend fun addMemory(accountId: String, title: String, content: String, category: String) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val id = "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            memoryDao.upsert(
                MemoryEntity(
                    id = id,
                    accountId = accountId,
                    title = title.trim(),
                    encryptedContent = KeystoreCryptoManager.encrypt(content.trim()),
                    category = category.trim().ifBlank { "General" },
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (isCloudAccount(accountId)) {
                firestoreSync.upsertMemory(id, title, content, category)
            }
        }

    suspend fun updateMemory(
        accountId: String,
        memoryId: String,
        title: String,
        content: String,
        category: String
    ) = withContext(Dispatchers.IO) {
        val existing = memoryDao.getById(memoryId) ?: return@withContext
        val now = System.currentTimeMillis()
        memoryDao.upsert(
            existing.copy(
                title = title.trim().ifBlank { existing.title },
                encryptedContent = KeystoreCryptoManager.encrypt(content.trim()),
                category = category.trim().ifBlank { existing.category },
                updatedAt = now
            )
        )
        if (isCloudAccount(accountId)) {
            firestoreSync.upsertMemory(memoryId, title, content, category)
        }
    }

    suspend fun deleteMemory(accountId: String, memoryId: String) = withContext(Dispatchers.IO) {
        memoryDao.deleteById(memoryId)
        if (isCloudAccount(accountId)) {
            firestoreSync.deleteMemory(memoryId)
        }
    }

    fun observeMediaHistory(accountId: String, mediaType: String): Flow<List<MediaHistoryEntity>> =
        mediaDao.observeByType(accountId, mediaType)

    fun observeAllMediaHistory(accountId: String): Flow<List<MediaHistoryEntity>> =
        mediaDao.observeAllForAccount(accountId)

    suspend fun toggleFavoriteMedia(mediaId: String) = withContext(Dispatchers.IO) {
        val item = mediaDao.getById(mediaId) ?: return@withContext
        mediaDao.upsert(item.copy(favorite = !item.favorite))
    }

    suspend fun deleteMediaItem(mediaId: String) = withContext(Dispatchers.IO) {
        mediaDao.deleteById(mediaId)
    }

    suspend fun saveGeneratedBitmapToAppFiles(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "studio_images").apply { mkdirs() }
        val file = File(dir, "img_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file.absolutePath
    }

    suspend fun recordMediaHistory(
        accountId: String,
        mediaType: String,
        prompt: String,
        providerId: String,
        modelId: String,
        aspectRatio: String,
        durationSec: Int,
        localFilePath: String?,
        remoteUrl: String?,
        status: String,
        errorMessage: String? = null
    ) = withContext(Dispatchers.IO) {
        val id = "med_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val entity = MediaHistoryEntity(
            id = id,
            accountId = accountId,
            mediaType = mediaType,
            prompt = prompt,
            providerId = providerId,
            modelId = modelId,
            aspectRatio = aspectRatio,
            durationSec = durationSec,
            localFilePath = localFilePath,
            remoteUrl = remoteUrl,
            status = status,
            errorMessage = errorMessage,
            createdAt = System.currentTimeMillis()
        )
        mediaDao.upsert(entity)
        if (isCloudAccount(accountId)) {
            firestoreSync.recordMediaHistory(
                mediaId = id,
                mediaType = mediaType,
                prompt = prompt,
                providerId = providerId,
                modelId = modelId,
                aspectRatio = aspectRatio,
                status = status,
                remoteUrl = remoteUrl
            )
        }
    }

    suspend fun saveBitmapToGallery(bitmap: Bitmap, title: String): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val filename = "SMP_AI_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.TITLE, title.take(64))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SMP AI Studio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("MediaStore insert failed"))
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getShareableFileUri(bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(cacheDir, "smp_share_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun getShareableFileUri(file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun exportAccountBackupJson(accountId: String): String = withContext(Dispatchers.IO) {
        val convs = convDao.getAllForAccount(accountId)
        val msgs = msgDao.getAllForAccount(accountId)
        val mems = memoryDao.getMemories(accountId)

        val root = JSONObject().apply {
            put("app", "SMP AI Studio")
            put("version", "1.0")
            put("exportedAt", System.currentTimeMillis())
            put("accountId", accountId)
            put("conversations", JSONArray().apply {
                convs.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("providerId", c.providerId)
                        put("modelId", c.modelId)
                        put("pinned", c.pinned)
                        put("lastMessagePreview", c.lastMessagePreview)
                        put("messageCount", c.messageCount)
                        put("createdAt", c.createdAt)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })
            put("messages", JSONArray().apply {
                msgs.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("conversationId", m.conversationId)
                        put("role", m.role)
                        put("content", KeystoreCryptoManager.decrypt(m.encryptedContent))
                        put("providerId", m.providerId)
                        put("modelId", m.modelId)
                        put("feedback", m.feedback)
                        put("createdAt", m.createdAt)
                        put("updatedAt", m.updatedAt)
                    })
                }
            })
            put("memories", JSONArray().apply {
                mems.forEach { mem ->
                    put(JSONObject().apply {
                        put("id", mem.id)
                        put("title", mem.title)
                        put("content", KeystoreCryptoManager.decrypt(mem.encryptedContent))
                        put("category", mem.category)
                        put("createdAt", mem.createdAt)
                        put("updatedAt", mem.updatedAt)
                    })
                }
            })
        }
        root.toString(2)
    }

    suspend fun importAccountBackupJson(accountId: String, jsonText: String): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val root = JSONObject(jsonText)
                var importedCount = 0
                val convs = root.optJSONArray("conversations") ?: JSONArray()
                for (i in 0 until convs.length()) {
                    val c = convs.getJSONObject(i)
                    val convId = c.optString("id").ifBlank { "imp_${UUID.randomUUID().toString().take(12)}" }
                    val entity = ConversationEntity(
                        id = convId,
                        accountId = accountId,
                        title = c.optString("title", "Imported Chat"),
                        providerId = c.optString("providerId", "firebase_gemini"),
                        modelId = c.optString("modelId", "gemini-4-hydrogen"),
                        pinned = c.optBoolean("pinned", false),
                        lastMessagePreview = c.optString("lastMessagePreview", ""),
                        messageCount = c.optInt("messageCount", 0),
                        createdAt = c.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = c.optLong("updatedAt", System.currentTimeMillis())
                    )
                    convDao.upsert(entity)
                    importedCount++
                }
                val msgs = root.optJSONArray("messages") ?: JSONArray()
                for (i in 0 until msgs.length()) {
                    val m = msgs.getJSONObject(i)
                    val msgId = m.optString("id").ifBlank { "msg_${UUID.randomUUID().toString().take(12)}" }
                    msgDao.upsert(
                        MessageEntity(
                            id = msgId,
                            accountId = accountId,
                            conversationId = m.optString("conversationId"),
                            role = m.optString("role", "user"),
                            encryptedContent = KeystoreCryptoManager.encrypt(m.optString("content", "")),
                            providerId = m.optString("providerId", "firebase_gemini"),
                            modelId = m.optString("modelId", "gemini-4-hydrogen"),
                            feedback = m.optString("feedback", "none"),
                            createdAt = m.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = m.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
                val mems = root.optJSONArray("memories") ?: JSONArray()
                for (i in 0 until mems.length()) {
                    val mem = mems.getJSONObject(i)
                    val memId = mem.optString("id").ifBlank { "mem_${UUID.randomUUID().toString().take(12)}" }
                    memoryDao.upsert(
                        MemoryEntity(
                            id = memId,
                            accountId = accountId,
                            title = mem.optString("title", "Memory"),
                            encryptedContent = KeystoreCryptoManager.encrypt(mem.optString("content", "")),
                            category = mem.optString("category", "General"),
                            createdAt = mem.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = mem.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                    importedCount++
                }
                Result.success(importedCount)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun clearAllHistory(accountId: String) = withContext(Dispatchers.IO) {
        msgDao.deleteAllForAccount(accountId)
        convDao.deleteAllForAccount(accountId)
        memoryDao.deleteAllForAccount(accountId)
        mediaDao.deleteAllForAccount(accountId)
        if (isCloudAccount(accountId)) {
            firestoreSync.clearAllUserData()
        }
    }

    suspend fun syncCloudProfile(displayName: String, email: String?, photoUrl: String?) {
        firestoreSync.upsertUserProfile(displayName, email, photoUrl)
    }

    private fun ProviderConfigEntity.toDomain(): AiProvider {
        val type = ProviderType.entries.firstOrNull { it.name == providerType } ?: ProviderType.CUSTOM_OPENAI
        val plainKey = KeystoreCryptoManager.decrypt(encryptedApiKey)
        val hasKey = plainKey.isNotBlank()
        val statusEnum = ProviderConnectionStatus.entries.firstOrNull { it.name == status }
            ?: ProviderConnectionStatus.UNCONFIGURED
        val models = DefaultModelCatalog.builtInModelsFor(
            providerId = id,
            type = type,
            customModelsCsv = customModelsCsv,
            supportsVideoGen = supportsVideoGen,
            supportsImageToVideo = supportsImageToVideo,
            maxVideoDurationSec = maxVideoDurationSec
        )
        return AiProvider(
            id = id,
            accountId = accountId,
            type = type,
            displayName = displayName,
            baseUrl = baseUrl,
            apiKeyMasked = KeystoreCryptoManager.maskKey(plainKey),
            hasApiKey = hasKey,
            defaultModelId = defaultModelId,
            models = models,
            supportsImageGen = supportsImageGen,
            supportsVideoGen = supportsVideoGen,
            supportsImageToVideo = supportsImageToVideo,
            maxVideoDurationSec = maxVideoDurationSec,
            status = statusEnum,
            lastStatusMessage = lastStatusMessage
        )
    }

    private fun MessageEntity.toDecrypted() = DecryptedMessage(
        id = id,
        conversationId = conversationId,
        role = role,
        content = KeystoreCryptoManager.decrypt(encryptedContent),
        providerId = providerId,
        modelId = modelId,
        feedback = feedback,
        attachmentPath = attachmentPath,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        const val GUEST_ACCOUNT_ID = "guest"
    }
}
