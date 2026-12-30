package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatEngine
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ai.ConnectionTestResult
import com.example.ai.ProviderType
import com.example.data.prefs.AccentPreset
import com.example.data.prefs.AnimationIntensity
import com.example.data.prefs.AppSettingsDataStore
import com.example.data.prefs.FontSizePreset
import com.example.data.prefs.StudioSettings
import com.example.data.prefs.ThemeMode
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val accountId: String,
    private val repository: StudioRepository,
    private val settingsStore: AppSettingsDataStore,
    private val aiChatEngine: AiChatEngine
) : ViewModel() {

    val settings: StateFlow<StudioSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudioSettings())

    val providers: StateFlow<List<AiProvider>> = repository.observeProviders(accountId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _testingProviderId = MutableStateFlow<String?>(null)
    val testingProviderId: StateFlow<String?> = _testingProviderId.asStateFlow()

    private val _testResultMessage = MutableStateFlow<String?>(null)
    val testResultMessage: StateFlow<String?> = _testResultMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultProviders(accountId)
        }
    }

    fun activeProviderAndModel(
        providerList: List<AiProvider>,
        currentSettings: StudioSettings
    ): Pair<AiProvider?, AiModelInfo?> {
        if (providerList.isEmpty()) return null to null
        val provider = providerList.firstOrNull {
            it.id == currentSettings.activeProviderId ||
                it.id.endsWith(currentSettings.activeProviderId)
        } ?: providerList.first()
        val model = provider.models.firstOrNull { it.id == currentSettings.activeModelId }
            ?: provider.models.firstOrNull { it.supportsChat }
            ?: provider.models.firstOrNull()
        return provider to model
    }

    fun selectProviderAndModel(providerId: String, modelId: String) {
        viewModelScope.launch {
            settingsStore.updateActiveProviderAndModel(providerId, modelId)
            repository.setDefaultModelForProvider(providerId, modelId)
        }
    }

    fun saveProvider(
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
    ) {
        viewModelScope.launch {
            repository.saveProviderConfig(
                accountId = accountId,
                existingId = existingId,
                type = type,
                displayName = displayName,
                baseUrl = baseUrl,
                plainApiKey = plainApiKey,
                defaultModelId = defaultModelId,
                customModelsCsv = customModelsCsv,
                supportsImageGen = supportsImageGen,
                supportsVideoGen = supportsVideoGen,
                supportsImageToVideo = supportsImageToVideo,
                maxVideoDurationSec = maxVideoDurationSec
            )
        }
    }

    fun deleteApiKey(providerId: String) {
        viewModelScope.launch {
            repository.deleteApiKey(providerId)
        }
    }

    fun deleteCustomProvider(providerId: String) {
        viewModelScope.launch {
            repository.deleteCustomProvider(providerId)
        }
    }

    fun testProviderConnection(provider: AiProvider) {
        viewModelScope.launch {
            _testingProviderId.value = provider.id
            _testResultMessage.value = null
            try {
                val key = repository.getDecryptedApiKey(provider.id)
                val result: ConnectionTestResult = aiChatEngine.testConnectionAndFetchModels(provider, key)
                repository.updateProviderTestResult(
                    providerId = provider.id,
                    status = result.status,
                    message = result.message,
                    discoveredModelIds = result.discoveredModelIds
                )
                _testResultMessage.value = "${provider.displayName}: ${result.message}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _testResultMessage.value = "${provider.displayName}: ${e.localizedMessage ?: "Test failed"}"
            } finally {
                _testingProviderId.value = null
            }
        }
    }

    fun dismissTestMessage() {
        _testResultMessage.value = null
    }

    fun updateThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsStore.updateThemeMode(mode) }
    fun updateAccentPreset(preset: AccentPreset) = viewModelScope.launch { settingsStore.updateAccentPreset(preset) }
    fun updateAnimationsEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAnimationsEnabled(enabled) }
    fun updateAnimationIntensity(intensity: AnimationIntensity) = viewModelScope.launch { settingsStore.updateAnimationIntensity(intensity) }
    fun updateReduceMotion(reduce: Boolean) = viewModelScope.launch { settingsStore.updateReduceMotion(reduce) }
    fun updateNeonIntensity(intensity: Float) = viewModelScope.launch { settingsStore.updateNeonIntensity(intensity) }
    fun updateHapticsEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateHapticsEnabled(enabled) }
    fun updateFontSizePreset(preset: FontSizePreset) = viewModelScope.launch { settingsStore.updateFontSizePreset(preset) }
    fun updateAutoScroll(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAutoScroll(enabled) }
    fun updateNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateNotificationsEnabled(enabled) }
    fun updateAppLock(enabled: Boolean, pin: String? = null) = viewModelScope.launch { settingsStore.updateAppLock(enabled, pin) }
    fun updateAppLanguage(langTag: String) = viewModelScope.launch { settingsStore.updateAppLanguage(langTag) }
    fun updateSystemPrompt(prompt: String) = viewModelScope.launch { settingsStore.updateSystemPrompt(prompt) }
    fun updateGuestMode(enabled: Boolean) = viewModelScope.launch { settingsStore.updateGuestMode(enabled) }
}
