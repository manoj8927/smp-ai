package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatEngine
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ai.ApiFormat
import com.example.ai.ConnectionTestResult
import com.example.ai.CustomHeaderEntry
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

    private val _isRefreshingCatalogs = MutableStateFlow(false)
    val isRefreshingCatalogs: StateFlow<Boolean> = _isRefreshingCatalogs.asStateFlow()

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
            ?: provider.models.firstOrNull { it.id == provider.defaultModelId }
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

    suspend fun loadDecryptedCustomHeaders(providerId: String): List<CustomHeaderEntry> {
        return repository.getDecryptedCustomHeaders(providerId)
    }

    fun saveProvider(
        existingId: String?,
        type: ProviderType,
        apiFormat: ApiFormat = type.defaultApiFormat,
        displayName: String,
        baseUrl: String,
        modelCatalogUrl: String = "",
        plainApiKey: String?,
        customHeaders: List<CustomHeaderEntry>? = null,
        defaultModelId: String,
        customModelsCsv: String,
        supportsImageGen: Boolean,
        supportsVideoGen: Boolean,
        supportsImageToVideo: Boolean,
        maxVideoDurationSec: Int,
        fallbackProviderId: String? = null,
        fallbackModelId: String? = null,
        testAfterSave: Boolean = false,
        onCompleted: ((Result<String>) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val savedId = repository.saveProviderConfig(
                    accountId = accountId,
                    existingId = existingId,
                    type = type,
                    apiFormat = apiFormat,
                    displayName = displayName,
                    baseUrl = baseUrl,
                    modelCatalogUrl = modelCatalogUrl,
                    plainApiKey = plainApiKey,
                    customHeaders = customHeaders,
                    defaultModelId = defaultModelId,
                    customModelsCsv = customModelsCsv,
                    supportsImageGen = supportsImageGen,
                    supportsVideoGen = supportsVideoGen,
                    supportsImageToVideo = supportsImageToVideo,
                    maxVideoDurationSec = maxVideoDurationSec,
                    fallbackProviderId = fallbackProviderId,
                    fallbackModelId = fallbackModelId
                )
                if (testAfterSave) {
                    val savedProvider = repository.getProviderById(savedId)
                    if (savedProvider != null) {
                        testProviderConnectionSync(savedProvider)
                    }
                }
                onCompleted?.invoke(Result.success(savedId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _testResultMessage.value = e.localizedMessage ?: "Failed to save provider configuration."
                onCompleted?.invoke(Result.failure(e))
            }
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
            testProviderConnectionSync(provider)
        }
    }

    private suspend fun testProviderConnectionSync(provider: AiProvider) {
        _testingProviderId.value = provider.id
        _testResultMessage.value = null
        try {
            val key = repository.getDecryptedApiKey(provider.id)
            val headers = repository.getDecryptedCustomHeaders(provider.id)
            val result: ConnectionTestResult = aiChatEngine.testConnectionAndFetchModels(provider, key, headers)
            repository.updateProviderTestResult(
                providerId = provider.id,
                status = result.status,
                message = result.message,
                discoveredModels = result.discoveredModels,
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

    fun refreshAllGatewayCatalogs() {
        viewModelScope.launch {
            _isRefreshingCatalogs.value = true
            try {
                val eligible = providers.value.filter {
                    it.type.supportsDynamicCatalog && (it.hasApiKey || !it.type.requiresApiKey)
                }
                if (eligible.isEmpty()) {
                    _testResultMessage.value = "Configure an API key on a provider or gateway first to fetch its live model catalog."
                    return@launch
                }
                var updatedCount = 0
                eligible.forEach { p ->
                    val key = repository.getDecryptedApiKey(p.id)
                    val headers = repository.getDecryptedCustomHeaders(p.id)
                    val result = aiChatEngine.testConnectionAndFetchModels(p, key, headers)
                    repository.updateProviderTestResult(
                        providerId = p.id,
                        status = result.status,
                        message = result.message,
                        discoveredModels = result.discoveredModels,
                        discoveredModelIds = result.discoveredModelIds
                    )
                    if (result.ok) updatedCount++
                }
                _testResultMessage.value = "Refreshed $updatedCount of ${eligible.size} dynamic catalogs."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _testResultMessage.value = e.localizedMessage ?: "Catalog refresh failed."
            } finally {
                _isRefreshingCatalogs.value = false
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
    fun updateBackgroundEffectsEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateBackgroundEffectsEnabled(enabled) }
    fun updateParticleEffectsEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateParticleEffectsEnabled(enabled) }
    fun updateReduceMotion(reduce: Boolean) = viewModelScope.launch { settingsStore.updateReduceMotion(reduce) }
    fun updateNeonIntensity(intensity: Float) = viewModelScope.launch { settingsStore.updateNeonIntensity(intensity) }
    fun updateHapticsEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateHapticsEnabled(enabled) }
    fun updateFontSizePreset(preset: FontSizePreset) = viewModelScope.launch { settingsStore.updateFontSizePreset(preset) }
    fun updateAutoScroll(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAutoScroll(enabled) }
    fun updateStreamingEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateStreamingEnabled(enabled) }
    fun updateNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateNotificationsEnabled(enabled) }
    fun updateAppLock(enabled: Boolean, pin: String? = null) = viewModelScope.launch { settingsStore.updateAppLock(enabled, pin) }
    fun updateAppLanguage(langTag: String) = viewModelScope.launch { settingsStore.updateAppLanguage(langTag) }
    fun updateSystemPrompt(prompt: String) = viewModelScope.launch { settingsStore.updateSystemPrompt(prompt) }
    fun updateGuestMode(enabled: Boolean) = viewModelScope.launch { settingsStore.updateGuestMode(enabled) }
}
