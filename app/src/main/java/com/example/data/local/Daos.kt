package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE accountId = :accountId ORDER BY pinned DESC, updatedAt DESC")
    fun observeConversations(accountId: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE accountId = :accountId")
    suspend fun getAllForAccount(accountId: String): List<ConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM conversations WHERE accountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessagesForConversation(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE accountId = :accountId ORDER BY createdAt ASC")
    suspend fun getAllForAccount(accountId: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteForConversation(conversationId: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId AND createdAt > :afterTimestamp")
    suspend fun deleteAfter(conversationId: String, afterTimestamp: Long)

    @Query("DELETE FROM messages WHERE accountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}

@Dao
interface ProviderConfigDao {
    @Query("SELECT * FROM provider_configs WHERE accountId = :accountId ORDER BY updatedAt ASC")
    fun observeProviders(accountId: String): Flow<List<ProviderConfigEntity>>

    @Query("SELECT * FROM provider_configs WHERE accountId = :accountId")
    suspend fun getProviders(accountId: String): List<ProviderConfigEntity>

    @Query("SELECT * FROM provider_configs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProviderConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(provider: ProviderConfigEntity)

    @Query("DELETE FROM provider_configs WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface GatewayModelDao {
    @Query("SELECT * FROM gateway_models WHERE accountId = :accountId ORDER BY providerId ASC, displayName ASC")
    fun observeForAccount(accountId: String): Flow<List<CachedGatewayModelEntity>>

    @Query("SELECT * FROM gateway_models WHERE providerId = :providerId ORDER BY displayName ASC")
    suspend fun getForProvider(providerId: String): List<CachedGatewayModelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(models: List<CachedGatewayModelEntity>)

    @Query("DELETE FROM gateway_models WHERE providerId = :providerId")
    suspend fun deleteForProvider(providerId: String)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories WHERE accountId = :accountId ORDER BY updatedAt DESC")
    fun observeMemories(accountId: String): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE accountId = :accountId ORDER BY updatedAt DESC")
    suspend fun getMemories(accountId: String): List<MemoryEntity>

    @Query("SELECT * FROM memories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM memories WHERE accountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}

@Dao
interface MediaHistoryDao {
    @Query("SELECT * FROM media_history WHERE accountId = :accountId AND mediaType = :mediaType ORDER BY createdAt DESC")
    fun observeByType(accountId: String, mediaType: String): Flow<List<MediaHistoryEntity>>

    @Query("SELECT * FROM media_history WHERE accountId = :accountId ORDER BY createdAt DESC")
    fun observeAllForAccount(accountId: String): Flow<List<MediaHistoryEntity>>

    @Query("SELECT * FROM media_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaHistoryEntity?

    @Query("SELECT * FROM media_history WHERE accountId = :accountId ORDER BY createdAt DESC")
    suspend fun getAllForAccount(accountId: String): List<MediaHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaHistoryEntity)

    @Query("DELETE FROM media_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM media_history WHERE accountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}
