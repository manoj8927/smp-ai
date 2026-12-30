package com.example.data.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository private constructor(
    private val dbProvider: () -> FirebaseFirestore
) {
    constructor(db: FirebaseFirestore) : this({ db })

    constructor(context: Context) : this({
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    })

    // Null-safe: with no google-services.json there is no FirebaseApp
    // and FirebaseFirestore.getInstance() / Firebase.auth both throw.
    // A missing Firebase makes cloud sync a no-op failure, never a crash.
    private val db: FirebaseFirestore? by lazy { runCatching { dbProvider() }.getOrNull() }
    private val auth: FirebaseAuth? by lazy { runCatching { Firebase.auth }.getOrNull() }

    private val firestore: FirebaseFirestore
        get() = db ?: throw IllegalStateException("Firebase is not configured")

    private fun requireUserId(): String {
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun upsertUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = firestore.collection("users").document(uid)
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Studio User" }.take(80)
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) updates["email"] = email.take(160)
                if (!photoUrl.isNullOrBlank()) updates["photoUrl"] = photoUrl.take(500)
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(160),
                    "photoUrl" to photoUrl?.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeConversations(userId: String): Flow<List<ConversationDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/conversations"
        emitAll(
            firestore.collection("users").document(uid).collection("conversations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ConversationDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertConversation(
        conversationId: String,
        title: String,
        providerId: String,
        modelId: String,
        pinned: Boolean,
        lastMessagePreview: String,
        messageCount: Int
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val safeId = sanitizeId(conversationId)
        val path = "users/$uid/conversations/$safeId"
        return try {
            val docRef = firestore.collection("users").document(uid)
                .collection("conversations").document(safeId)
            val existing = docRef.get().await()
            val safeTitle = title.trim().ifBlank { "New Chat" }.take(160)
            val safePreview = lastMessagePreview.take(400)
            val safeCount = messageCount.coerceIn(0, 50000)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "providerId" to providerId.take(64).ifBlank { "firebase_gemini" },
                        "modelId" to modelId.take(120).ifBlank { "gemini-4-hydrogen" },
                        "pinned" to pinned,
                        "lastMessagePreview" to safePreview,
                        "messageCount" to safeCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "providerId" to providerId.take(64).ifBlank { "firebase_gemini" },
                        "modelId" to modelId.take(120).ifBlank { "gemini-4-hydrogen" },
                        "pinned" to pinned,
                        "lastMessagePreview" to safePreview,
                        "messageCount" to safeCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val safeId = sanitizeId(conversationId)
        val path = "users/$uid/conversations/$safeId"
        return try {
            val convRef = firestore.collection("users").document(uid)
                .collection("conversations").document(safeId)
            val msgs = convRef.collection("messages").get().await()
            for (doc in msgs.documents) {
                doc.reference.delete().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMessage(
        conversationId: String,
        messageId: String,
        role: String,
        content: String,
        providerId: String,
        modelId: String,
        feedback: String
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val safeConvId = sanitizeId(conversationId)
        val safeMsgId = sanitizeId(messageId)
        val path = "users/$uid/conversations/$safeConvId/messages/$safeMsgId"
        return try {
            val docRef = firestore.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
                .collection("messages").document(safeMsgId)
            val existing = docRef.get().await()
            val safeRole = if (role in listOf("user", "assistant", "system")) role else "user"
            val safeFeedback = if (feedback in listOf("none", "like", "dislike")) feedback else "none"
            val safeContent = content.take(64000)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "content" to safeContent,
                        "feedback" to safeFeedback,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "conversationId" to safeConvId,
                        "role" to safeRole,
                        "content" to safeContent,
                        "providerId" to providerId.take(64).ifBlank { "firebase_gemini" },
                        "modelId" to modelId.take(120).ifBlank { "gemini-4-hydrogen" },
                        "feedback" to safeFeedback,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMessages(conversationId: String): Result<List<MessageDoc>> {
        val uid = auth?.currentUser?.uid ?: return Result.success(emptyList())
        val safeConvId = sanitizeId(conversationId)
        val path = "users/$uid/conversations/$safeConvId/messages"
        return try {
            val snap = firestore.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
                .collection("messages")
                .get().await()
            Result.success(
                snap.toObjects(
                    MessageDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeMemories(userId: String): Flow<List<MemoryDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/memories"
        emitAll(
            firestore.collection("users").document(uid).collection("memories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MemoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertMemory(
        memoryId: String,
        title: String,
        content: String,
        category: String
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val safeId = sanitizeId(memoryId)
        val path = "users/$uid/memories/$safeId"
        return try {
            val docRef = firestore.collection("users").document(uid)
                .collection("memories").document(safeId)
            val existing = docRef.get().await()
            val safeTitle = title.trim().ifBlank { "Memory" }.take(120)
            val safeContent = content.trim().ifBlank { "-" }.take(2000)
            val safeCategory = category.trim().ifBlank { "General" }.take(40)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCategory,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "content" to safeContent,
                        "category" to safeCategory,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val safeId = sanitizeId(memoryId)
        val path = "users/$uid/memories/$safeId"
        return try {
            firestore.collection("users").document(uid)
                .collection("memories").document(safeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMediaHistory(
        mediaId: String,
        mediaType: String,
        prompt: String,
        providerId: String,
        modelId: String,
        aspectRatio: String,
        status: String,
        remoteUrl: String?
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val safeId = sanitizeId(mediaId)
        val path = "users/$uid/mediaHistory/$safeId"
        return try {
            val safeType = if (mediaType in listOf("image", "video")) mediaType else "image"
            val safeStatus = if (status in listOf("completed", "failed")) status else "completed"
            val payload = mapOf(
                "userId" to uid,
                "mediaType" to safeType,
                "prompt" to prompt.trim().ifBlank { "Prompt" }.take(2000),
                "providerId" to providerId.take(64).ifBlank { "firebase_gemini" },
                "modelId" to modelId.take(120).ifBlank { "gemini-nano-banana-2.1" },
                "aspectRatio" to aspectRatio.take(16).ifBlank { "1:1" },
                "status" to safeStatus,
                "remoteUrl" to remoteUrl?.take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            firestore.collection("users").document(uid)
                .collection("mediaHistory").document(safeId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllUserData(): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid"
        return try {
            val userDoc = firestore.collection("users").document(uid)
            val convs = userDoc.collection("conversations").get().await()
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                for (m in msgs.documents) m.reference.delete().await()
                conv.reference.delete().await()
            }
            val mems = userDoc.collection("memories").get().await()
            for (m in mems.documents) m.reference.delete().await()
            val media = userDoc.collection("mediaHistory").get().await()
            for (m in media.documents) m.reference.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "doc_${System.currentTimeMillis()}" }.take(128)
    }
}
