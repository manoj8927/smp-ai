package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatEngine
import com.example.ai.AiMediaEngine
import com.example.ai.AiProvider
import com.example.ai.StreamChunk
import com.example.data.local.MediaHistoryEntity
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.repository.DecryptedMemory
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ImageStudioState {
    data object Idle : ImageStudioState
    data object Loading : ImageStudioState
    data class Success(val bitmap: Bitmap, val prompt: String, val modelId: String) : ImageStudioState
    data class Error(val message: String) : ImageStudioState
}

sealed interface VideoStudioState {
    data object Idle : VideoStudioState
    data class Loading(val statusText: String) : VideoStudioState
    data class Success(val videoUrl: String, val prompt: String, val modelId: String) : VideoStudioState
    data class Error(val message: String) : VideoStudioState
}

sealed interface ToolRunState {
    data object Idle : ToolRunState
    data object Loading : ToolRunState
    data class Streaming(val text: String) : ToolRunState
    data class Success(val text: String) : ToolRunState
    data class Error(val message: String) : ToolRunState
}

class StudiosViewModel(
    private val accountId: String,
    private val repository: StudioRepository,
    private val settingsStore: AppSettingsDataStore,
    private val aiChatEngine: AiChatEngine,
    private val aiMediaEngine: AiMediaEngine
) : ViewModel() {

    val imageHistory: StateFlow<List<MediaHistoryEntity>> = repository.observeMediaHistory(accountId, "image")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val videoHistory: StateFlow<List<MediaHistoryEntity>> = repository.observeMediaHistory(accountId, "video")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allMediaHistory: StateFlow<List<MediaHistoryEntity>> = repository.observeAllMediaHistory(accountId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val memories: StateFlow<List<DecryptedMemory>> = repository.observeMemories(accountId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _imageState = MutableStateFlow<ImageStudioState>(ImageStudioState.Idle)
    val imageState: StateFlow<ImageStudioState> = _imageState.asStateFlow()

    private val _videoState = MutableStateFlow<VideoStudioState>(VideoStudioState.Idle)
    val videoState: StateFlow<VideoStudioState> = _videoState.asStateFlow()

    private val _toolState = MutableStateFlow<ToolRunState>(ToolRunState.Idle)
    val toolState: StateFlow<ToolRunState> = _toolState.asStateFlow()

    private val _voiceReplyState = MutableStateFlow<ToolRunState>(ToolRunState.Idle)
    val voiceReplyState: StateFlow<ToolRunState> = _voiceReplyState.asStateFlow()

    private var toolJob: Job? = null
    private var voiceJob: Job? = null

    fun generateImage(
        provider: AiProvider,
        modelId: String,
        prompt: String,
        aspectRatio: String,
        sourceImage: Bitmap?
    ) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _imageState.value = ImageStudioState.Loading
            try {
                val apiKey = repository.getDecryptedApiKey(provider.id)
                val result = aiMediaEngine.generateImage(
                    provider = provider,
                    apiKey = apiKey,
                    modelId = modelId,
                    prompt = clean,
                    aspectRatio = aspectRatio,
                    sourceImage = sourceImage
                )
                val localPath = repository.saveGeneratedBitmapToAppFiles(result.bitmap)
                repository.recordMediaHistory(
                    accountId = accountId,
                    mediaType = "image",
                    prompt = clean,
                    providerId = provider.id,
                    modelId = modelId,
                    aspectRatio = aspectRatio,
                    durationSec = 0,
                    localFilePath = localPath,
                    remoteUrl = result.remoteUrl,
                    status = "completed"
                )
                _imageState.value = ImageStudioState.Success(result.bitmap, clean, modelId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _imageState.value = ImageStudioState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    suspend fun saveBitmapToGallery(bitmap: Bitmap, title: String): Result<Uri> =
        repository.saveBitmapToGallery(bitmap, title)

    suspend fun createShareUri(bitmap: Bitmap): Uri =
        repository.getShareableFileUri(bitmap)

    fun createShareUriForFile(file: java.io.File): Uri =
        repository.getShareableFileUri(file)

    fun generateVideo(
        provider: AiProvider,
        modelId: String,
        prompt: String,
        aspectRatio: String,
        durationSec: Int,
        sourceImage: Bitmap?
    ) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _videoState.value = VideoStudioState.Loading("Connecting to ${provider.displayName}...")
            try {
                val apiKey = repository.getDecryptedApiKey(provider.id)
                val result = aiMediaEngine.generateVideo(
                    provider = provider,
                    apiKey = apiKey,
                    modelId = modelId,
                    prompt = clean,
                    aspectRatio = aspectRatio,
                    durationSec = durationSec,
                    sourceImage = sourceImage,
                    onStatusUpdate = { status ->
                        _videoState.value = VideoStudioState.Loading(status)
                    }
                )
                repository.recordMediaHistory(
                    accountId = accountId,
                    mediaType = "video",
                    prompt = clean,
                    providerId = provider.id,
                    modelId = modelId,
                    aspectRatio = aspectRatio,
                    durationSec = durationSec,
                    localFilePath = null,
                    remoteUrl = result.videoUrl,
                    status = "completed"
                )
                _videoState.value = VideoStudioState.Success(result.videoUrl, clean, modelId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _videoState.value = VideoStudioState.Error(e.localizedMessage ?: "Video generation failed.")
            }
        }
    }

    fun runAiTool(
        provider: AiProvider,
        modelId: String,
        systemInstruction: String,
        userInput: String,
        imageBitmap: Bitmap? = null
    ) {
        val clean = userInput.trim()
        if (clean.isEmpty() && imageBitmap == null) return
        toolJob?.cancel()
        toolJob = viewModelScope.launch {
            _toolState.value = ToolRunState.Loading
            try {
                val apiKey = repository.getDecryptedApiKey(provider.id)
                val headers = repository.getDecryptedCustomHeaders(provider.id)
                val buf = StringBuilder()
                aiChatEngine.streamChat(
                    provider = provider,
                    apiKey = apiKey,
                    modelId = modelId,
                    systemPrompt = systemInstruction,
                    history = emptyList(),
                    userPrompt = clean.ifBlank { "Analyze this image thoroughly." },
                    imageAttachment = imageBitmap,
                    customHeaders = headers
                ).collect { chunk ->
                    when (chunk) {
                        is StreamChunk.Thinking -> _toolState.value = ToolRunState.Loading
                        is StreamChunk.Delta -> {
                            buf.append(chunk.text)
                            _toolState.value = ToolRunState.Streaming(buf.toString())
                        }
                        is StreamChunk.Done -> {
                            repository.recordProviderUsage(
                                providerId = chunk.providerIdUsed.ifBlank { provider.id },
                                promptTokens = chunk.promptTokens,
                                completionTokens = chunk.completionTokens
                            )
                            _toolState.value = ToolRunState.Success(chunk.fullText)
                        }
                    }
                }
            } catch (e: CancellationException) {
                _toolState.value = ToolRunState.Idle
                throw e
            } catch (e: Exception) {
                _toolState.value = ToolRunState.Error(e.localizedMessage ?: "Tool execution failed.")
            }
        }
    }

    fun askVoiceAssistant(
        provider: AiProvider,
        modelId: String,
        spokenPrompt: String,
        onFinalReplyReady: (String) -> Unit
    ) {
        val clean = spokenPrompt.trim()
        if (clean.isEmpty()) return
        voiceJob?.cancel()
        voiceJob = viewModelScope.launch {
            _voiceReplyState.value = ToolRunState.Loading
            try {
                val apiKey = repository.getDecryptedApiKey(provider.id)
                val headers = repository.getDecryptedCustomHeaders(provider.id)
                val buf = StringBuilder()
                aiChatEngine.streamChat(
                    provider = provider,
                    apiKey = apiKey,
                    modelId = modelId,
                    systemPrompt = "You are SMP AI Studio Voice Assistant. Reply naturally and concisely for spoken audio output without markdown formatting.",
                    history = emptyList(),
                    userPrompt = clean,
                    customHeaders = headers
                ).collect { chunk ->
                    when (chunk) {
                        is StreamChunk.Thinking -> _voiceReplyState.value = ToolRunState.Loading
                        is StreamChunk.Delta -> {
                            buf.append(chunk.text)
                            _voiceReplyState.value = ToolRunState.Streaming(buf.toString())
                        }
                        is StreamChunk.Done -> {
                            repository.recordProviderUsage(
                                providerId = chunk.providerIdUsed.ifBlank { provider.id },
                                promptTokens = chunk.promptTokens,
                                completionTokens = chunk.completionTokens
                            )
                            _voiceReplyState.value = ToolRunState.Success(chunk.fullText)
                            onFinalReplyReady(chunk.fullText)
                        }
                    }
                }
            } catch (e: CancellationException) {
                _voiceReplyState.value = ToolRunState.Idle
                throw e
            } catch (e: Exception) {
                _voiceReplyState.value = ToolRunState.Error(e.localizedMessage ?: "Voice AI request failed.")
            }
        }
    }

    fun updateVoiceSettings(langTag: String, rate: Float, pitch: Float) {
        viewModelScope.launch { settingsStore.updateVoiceSettings(langTag, rate, pitch) }
    }

    fun addMemory(title: String, content: String, category: String) {
        viewModelScope.launch { repository.addMemory(accountId, title, content, category) }
    }

    fun updateMemory(memoryId: String, title: String, content: String, category: String) {
        viewModelScope.launch { repository.updateMemory(accountId, memoryId, title, content, category) }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch { repository.deleteMemory(accountId, memoryId) }
    }

    fun toggleFavoriteMedia(mediaId: String) {
        viewModelScope.launch { repository.toggleFavoriteMedia(mediaId) }
    }

    fun deleteMediaItem(mediaId: String) {
        viewModelScope.launch { repository.deleteMediaItem(mediaId) }
    }

    suspend fun exportJson(): String = repository.exportAccountBackupJson(accountId)
    suspend fun importJson(jsonText: String): Result<Int> = repository.importAccountBackupJson(accountId, jsonText)
    fun clearAllHistory() {
        viewModelScope.launch { repository.clearAllHistory(accountId) }
    }
}
