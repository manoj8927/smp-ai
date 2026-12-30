package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatEngine
import com.example.ai.AiProvider
import com.example.ai.ChatTurn
import com.example.ai.StreamChunk
import com.example.data.local.ConversationEntity
import com.example.data.prefs.StudioSettings
import com.example.data.repository.DecryptedMessage
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Thinking : ChatStreamState
    data class Streaming(val messageId: String, val partialText: String, val modelId: String) : ChatStreamState
    data class Error(val message: String) : ChatStreamState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val accountId: String,
    private val repository: StudioRepository,
    private val aiChatEngine: AiChatEngine
) : ViewModel() {

    val conversations: StateFlow<List<ConversationEntity>> = repository.observeConversations(accountId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val messages: StateFlow<List<DecryptedMessage>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _streamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val streamState: StateFlow<ChatStreamState> = _streamState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var activeGenerationJob: Job? = null

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectConversation(conversationId: String?) {
        stopGeneration()
        _streamState.value = ChatStreamState.Idle
        _activeConversationId.value = conversationId
    }

    fun startNewChat() {
        stopGeneration()
        _streamState.value = ChatStreamState.Idle
        _activeConversationId.value = null
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        if (_streamState.value is ChatStreamState.Thinking || _streamState.value is ChatStreamState.Streaming) {
            _streamState.value = ChatStreamState.Idle
        }
    }

    fun clearError() {
        if (_streamState.value is ChatStreamState.Error) {
            _streamState.value = ChatStreamState.Idle
        }
    }

    fun sendMessage(
        prompt: String,
        provider: AiProvider,
        modelId: String,
        settings: StudioSettings,
        attachmentBitmap: Bitmap? = null
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() && attachmentBitmap == null) return
        stopGeneration()

        activeGenerationJob = viewModelScope.launch {
            try {
                val convId = _activeConversationId.value ?: repository.createConversation(
                    accountId = accountId,
                    title = cleanPrompt.lineSequence().firstOrNull()?.take(48).orEmpty().ifBlank { "New Chat" },
                    providerId = provider.id,
                    modelId = modelId
                ).id.also { _activeConversationId.value = it }

                val priorMessages = repository.getMessages(convId)
                    .filter { it.role == "user" || it.role == "assistant" }
                    .takeLast(20)
                    .map { ChatTurn(it.role, it.content) }

                val attachmentPath = if (attachmentBitmap != null) {
                    repository.saveGeneratedBitmapToAppFiles(attachmentBitmap)
                } else null

                repository.saveMessage(
                    accountId = accountId,
                    conversationId = convId,
                    role = "user",
                    plainContent = cleanPrompt.ifBlank { "Analyze the attached image." },
                    providerId = provider.id,
                    modelId = modelId,
                    attachmentPath = attachmentPath
                )

                executeAssistantGeneration(
                    convId = convId,
                    priorTurns = priorMessages,
                    userPrompt = cleanPrompt.ifBlank { "Analyze the attached image." },
                    provider = provider,
                    modelId = modelId,
                    settings = settings,
                    attachmentBitmap = attachmentBitmap
                )
            } catch (e: CancellationException) {
                _streamState.value = ChatStreamState.Idle
                throw e
            } catch (e: Exception) {
                _streamState.value = ChatStreamState.Error(e.localizedMessage ?: "Failed to generate response.")
            }
        }
    }

    fun regenerateLastResponse(
        provider: AiProvider,
        modelId: String,
        settings: StudioSettings
    ) {
        val convId = _activeConversationId.value ?: return
        stopGeneration()

        activeGenerationJob = viewModelScope.launch {
            try {
                val currentMsgs = repository.getMessages(convId)
                val lastUserIndex = currentMsgs.indexOfLast { it.role == "user" }
                if (lastUserIndex < 0) return@launch
                val lastUserMsg = currentMsgs[lastUserIndex]

                repository.deleteMessagesAfter(convId, lastUserMsg.createdAt)
                val priorTurns = currentMsgs.take(lastUserIndex)
                    .filter { it.role == "user" || it.role == "assistant" }
                    .takeLast(20)
                    .map { ChatTurn(it.role, it.content) }

                executeAssistantGeneration(
                    convId = convId,
                    priorTurns = priorTurns,
                    userPrompt = lastUserMsg.content,
                    provider = provider,
                    modelId = modelId,
                    settings = settings,
                    attachmentBitmap = null
                )
            } catch (e: CancellationException) {
                _streamState.value = ChatStreamState.Idle
                throw e
            } catch (e: Exception) {
                _streamState.value = ChatStreamState.Error(e.localizedMessage ?: "Failed to regenerate response.")
            }
        }
    }

    fun editAndResend(
        userMessage: DecryptedMessage,
        editedPrompt: String,
        provider: AiProvider,
        modelId: String,
        settings: StudioSettings
    ) {
        val convId = _activeConversationId.value ?: return
        val clean = editedPrompt.trim()
        if (clean.isEmpty()) return
        stopGeneration()

        activeGenerationJob = viewModelScope.launch {
            try {
                val currentMsgs = repository.getMessages(convId)
                val idx = currentMsgs.indexOfFirst { it.id == userMessage.id }
                if (idx < 0) return@launch

                repository.updateMessageContentAndFeedback(
                    accountId = accountId,
                    message = userMessage,
                    newContent = clean
                )
                repository.deleteMessagesAfter(convId, userMessage.createdAt)

                val priorTurns = currentMsgs.take(idx)
                    .filter { it.role == "user" || it.role == "assistant" }
                    .takeLast(20)
                    .map { ChatTurn(it.role, it.content) }

                executeAssistantGeneration(
                    convId = convId,
                    priorTurns = priorTurns,
                    userPrompt = clean,
                    provider = provider,
                    modelId = modelId,
                    settings = settings,
                    attachmentBitmap = null
                )
            } catch (e: CancellationException) {
                _streamState.value = ChatStreamState.Idle
                throw e
            } catch (e: Exception) {
                _streamState.value = ChatStreamState.Error(e.localizedMessage ?: "Failed to resend edited message.")
            }
        }
    }

    private suspend fun executeAssistantGeneration(
        convId: String,
        priorTurns: List<ChatTurn>,
        userPrompt: String,
        provider: AiProvider,
        modelId: String,
        settings: StudioSettings,
        attachmentBitmap: Bitmap?
    ) {
        val memories = repository.getMemoriesSnapshot(accountId)
        val memoryBlock = if (memories.isNotEmpty()) {
            "\n\nUser Memory Context:\n" + memories.take(12).joinToString("\n") { "- ${it.title}: ${it.content}" }
        } else ""
        val effectiveSystemPrompt = settings.systemPrompt + memoryBlock

        val apiKey = repository.getDecryptedApiKey(provider.id)
        val customHeaders = repository.getDecryptedCustomHeaders(provider.id)
        val fallbackProvider = provider.fallbackProviderId?.let { repository.getProviderById(it) }
        val fallbackApiKey = if (fallbackProvider != null) repository.getDecryptedApiKey(fallbackProvider.id) else ""
        val fallbackHeaders = if (fallbackProvider != null) repository.getDecryptedCustomHeaders(fallbackProvider.id) else emptyList()
        val fallbackModel = provider.fallbackModelId?.takeIf { it.isNotBlank() } ?: fallbackProvider?.defaultModelId

        val assistantMsgId = "msg_${System.currentTimeMillis()}"
        val buffer = StringBuilder()
        var resolvedModel = modelId

        _streamState.value = ChatStreamState.Thinking

        try {
            aiChatEngine.streamChat(
                provider = provider,
                apiKey = apiKey,
                modelId = modelId,
                systemPrompt = effectiveSystemPrompt,
                history = priorTurns,
                userPrompt = userPrompt,
                imageAttachment = attachmentBitmap,
                customHeaders = customHeaders,
                streaming = settings.streamingEnabled,
                fallbackProvider = fallbackProvider,
                fallbackApiKey = fallbackApiKey,
                fallbackHeaders = fallbackHeaders,
                fallbackModelId = fallbackModel
            ).collect { chunk ->
                when (chunk) {
                    is StreamChunk.Thinking -> {
                        _streamState.value = ChatStreamState.Thinking
                    }
                    is StreamChunk.Delta -> {
                        buffer.append(chunk.text)
                        resolvedModel = chunk.modelUsed
                        _streamState.value = ChatStreamState.Streaming(
                            messageId = assistantMsgId,
                            partialText = buffer.toString(),
                            modelId = resolvedModel
                        )
                    }
                    is StreamChunk.Done -> {
                        resolvedModel = chunk.modelUsed
                        val usedProviderId = chunk.providerIdUsed.ifBlank { provider.id }
                        val savedText = if (chunk.usedFallback) {
                            "${chunk.fullText}\n\n_Routed via configured fallback (${resolvedModel})_"
                        } else {
                            chunk.fullText
                        }
                        repository.saveMessage(
                            accountId = accountId,
                            conversationId = convId,
                            messageId = assistantMsgId,
                            role = "assistant",
                            plainContent = savedText,
                            providerId = usedProviderId,
                            modelId = resolvedModel
                        )
                        repository.recordProviderUsage(
                            providerId = usedProviderId,
                            promptTokens = chunk.promptTokens,
                            completionTokens = chunk.completionTokens
                        )
                        _streamState.value = ChatStreamState.Idle
                    }
                }
            }
        } catch (e: CancellationException) {
            if (buffer.isNotBlank()) {
                repository.saveMessage(
                    accountId = accountId,
                    conversationId = convId,
                    messageId = assistantMsgId,
                    role = "assistant",
                    plainContent = buffer.toString() + "\n\n_(Stopped)_",
                    providerId = provider.id,
                    modelId = resolvedModel,
                    syncToCloud = false
                )
            }
            _streamState.value = ChatStreamState.Idle
            throw e
        }
    }

    fun setMessageFeedback(message: DecryptedMessage, feedback: String) {
        viewModelScope.launch {
            val next = if (message.feedback == feedback) "none" else feedback
            repository.updateMessageContentAndFeedback(
                accountId = accountId,
                message = message,
                newFeedback = next
            )
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch { repository.renameConversation(accountId, conversationId, newTitle) }
    }

    fun togglePin(conversationId: String) {
        viewModelScope.launch { repository.togglePinConversation(accountId, conversationId) }
    }

    fun toggleFavorite(conversationId: String) {
        viewModelScope.launch { repository.toggleFavoriteConversation(conversationId) }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            repository.deleteConversation(accountId, conversationId)
        }
    }
}
