package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiProvider
import com.example.ai.ApiFormat
import com.example.ai.CustomHeaderEntry
import com.example.ai.GatewayUrlResolver
import com.example.ai.ProviderType
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.GradientNeonButton
import com.example.ui.components.performStudioHaptic
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.StatusSuccess
import com.example.viewmodel.MainViewModel

private data class HeaderDraft(
    val name: String = "",
    val value: String = ""
)

private val GATEWAY_PRESETS = listOf(
    ProviderType.XKIRO,
    ProviderType.OPENROUTER,
    ProviderType.TOGETHER,
    ProviderType.FIREWORKS,
    ProviderType.CUSTOM_OPENAI,
    ProviderType.CUSTOM_ANTHROPIC,
    ProviderType.CUSTOM_GATEWAY
)

@Composable
fun GatewayConfigScreen(
    mainViewModel: MainViewModel,
    existingProviderId: String? = null,
    onBack: () -> Unit,
    onOpenModelExplorer: (String) -> Unit
) {
    val providers by mainViewModel.providers.collectAsStateWithLifecycle()
    val testingId by mainViewModel.testingProviderId.collectAsStateWithLifecycle()
    val testMsg by mainViewModel.testResultMessage.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val view = LocalView.current

    val existing: AiProvider? = remember(providers, existingProviderId) {
        existingProviderId?.let { id -> providers.firstOrNull { it.id == id } }
    }

    var selectedType by remember(existing?.id) {
        mutableStateOf(existing?.type ?: ProviderType.XKIRO)
    }
    var gatewayName by remember(existing?.id) {
        mutableStateOf(existing?.displayName ?: ProviderType.XKIRO.label)
    }
    var baseUrl by remember(existing?.id) {
        mutableStateOf(existing?.baseUrl ?: ProviderType.XKIRO.defaultBaseUrl)
    }
    var apiFormat by remember(existing?.id) {
        mutableStateOf(existing?.apiFormat ?: ProviderType.XKIRO.defaultApiFormat)
    }
    var apiKeyInput by remember(existing?.id) { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var modelCatalogUrl by remember(existing?.id) {
        mutableStateOf(existing?.modelCatalogUrl.orEmpty())
    }
    var customModelsInput by remember(existing?.id) {
        mutableStateOf(existing?.customModelsCsv?.ifBlank { existing.defaultModelId }.orEmpty())
    }
    var fallbackProviderId by remember(existing?.id) {
        mutableStateOf(existing?.fallbackProviderId)
    }
    var fallbackModelId by remember(existing?.id) {
        mutableStateOf(existing?.fallbackModelId.orEmpty())
    }
    var supportsImg by remember(existing?.id) {
        mutableStateOf(existing?.supportsImageGen ?: false)
    }
    var supportsVid by remember(existing?.id) {
        mutableStateOf(existing?.supportsVideoGen ?: false)
    }

    val customHeaders = remember(existing?.id) { mutableStateListOf<HeaderDraft>() }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var lastSavedId by remember(existing?.id) { mutableStateOf(existing?.id) }

    LaunchedEffect(existing?.id) {
        if (existing != null && existing.customHeadersCount > 0) {
            val loaded = mainViewModel.loadDecryptedCustomHeaders(existing.id)
            customHeaders.clear()
            loaded.forEach { customHeaders.add(HeaderDraft(it.name, it.value)) }
        }
    }

    fun selectPreset(preset: ProviderType) {
        selectedType = preset
        gatewayName = preset.label
        baseUrl = preset.defaultBaseUrl
        apiFormat = preset.defaultApiFormat
        validationError = null
    }

    fun submit(testConnection: Boolean) {
        val cleanName = gatewayName.trim()
        if (cleanName.isEmpty()) {
            validationError = "Gateway name is required."
            return
        }
        val cleanBaseUrl = baseUrl.trim()
        val urlValidation = runCatching {
            if (selectedType != ProviderType.FIREBASE_GEMINI) {
                GatewayUrlResolver.validateHttpsBaseUrl(cleanBaseUrl)
            }
            if (modelCatalogUrl.isNotBlank()) {
                GatewayUrlResolver.validateHttpsBaseUrl(modelCatalogUrl)
            }
        }
        if (urlValidation.isFailure) {
            validationError = urlValidation.exceptionOrNull()?.localizedMessage ?: "Invalid HTTPS URL."
            return
        }

        validationError = null
        isSaving = true

        val parsedModels = customModelsInput.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val primaryCustomModel = parsedModels.firstOrNull() ?: existing?.defaultModelId.orEmpty()
        val keyToSave = if (apiKeyInput.isBlank() && existing?.hasApiKey == true) null else apiKeyInput.trim()
        val headerEntries = customHeaders
            .map { CustomHeaderEntry(it.name.trim(), it.value.trim()) }
            .filter { it.name.isNotEmpty() && it.value.isNotEmpty() }

        mainViewModel.saveProvider(
            existingId = existing?.id ?: lastSavedId,
            type = selectedType,
            apiFormat = apiFormat,
            displayName = cleanName,
            baseUrl = cleanBaseUrl,
            modelCatalogUrl = modelCatalogUrl.trim(),
            plainApiKey = keyToSave,
            customHeaders = headerEntries,
            defaultModelId = primaryCustomModel,
            customModelsCsv = parsedModels.joinToString(","),
            supportsImageGen = supportsImg,
            supportsVideoGen = supportsVid,
            supportsImageToVideo = supportsVid,
            maxVideoDurationSec = existing?.maxVideoDurationSec ?: 10,
            fallbackProviderId = fallbackProviderId,
            fallbackModelId = fallbackModelId.trim().takeIf { it.isNotEmpty() },
            testAfterSave = testConnection,
            onCompleted = { res ->
                isSaving = false
                res.onSuccess { savedId ->
                    lastSavedId = savedId
                }.onFailure { err ->
                    validationError = err.localizedMessage ?: "Failed to save gateway."
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .testTag("gateway_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("gateway_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = if (existing == null) "Add AI Gateway" else "Configure Gateway",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "AES-256-GCM Keystore Encrypted Credentials",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.gradientStart
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = StatusSuccess.copy(alpha = 0.14f),
                    contentColor = StatusSuccess
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(14.dp))
                        Text("Keystore", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                    }
                }
            }
        }

        if (existing == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gateway Provider Preset", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GATEWAY_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = selectedType == preset,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    selectPreset(preset)
                                },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("gateway_preset_${preset.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        if (validationError != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        if (testMsg != null) {
            item {
                GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(testMsg!!, style = MaterialTheme.typography.bodySmall)
                            val savedTarget = lastSavedId
                            if (savedTarget != null) {
                                TextButton(
                                    onClick = {
                                        mainViewModel.dismissTestMessage()
                                        onOpenModelExplorer(savedTarget)
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Browse Fetched Models →")
                                }
                            }
                        }
                        TextButton(onClick = { mainViewModel.dismissTestMessage() }) { Text("OK") }
                    }
                }
            }
        }

        item {
            GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Endpoint & Authentication", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    OutlinedTextField(
                        value = gatewayName,
                        onValueChange = { gatewayName = it },
                        label = { Text("Gateway Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gateway_name_input")
                    )

                    if (selectedType != ProviderType.FIREBASE_GEMINI) {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("API Base URL (HTTPS)") },
                            placeholder = { Text("https://api.xkiro.com/v1") },
                            supportingText = {
                                Text("Chats & model catalog routes automatically from this base URL.")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gateway_base_url_input")
                        )

                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            label = {
                                Text(
                                    if (existing?.hasApiKey == true) "API Key (configured: ${existing.apiKeyMasked} • leave blank to keep)"
                                    else "API Key"
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle API key visibility"
                                    )
                                }
                            },
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gateway_api_key_input")
                        )
                    }

                    Text("API Format", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val availableFormats = if (selectedType == ProviderType.GEMINI_API_KEY) {
                            listOf(ApiFormat.GEMINI_REST, ApiFormat.OPENAI)
                        } else {
                            listOf(ApiFormat.OPENAI, ApiFormat.ANTHROPIC)
                        }
                        availableFormats.forEach { fmt ->
                            FilterChip(
                                selected = apiFormat == fmt,
                                onClick = {
                                    apiFormat = fmt
                                    if (fmt == ApiFormat.ANTHROPIC && existing == null && baseUrl == ProviderType.CUSTOM_OPENAI.defaultBaseUrl) {
                                        baseUrl = ProviderType.CUSTOM_ANTHROPIC.defaultBaseUrl
                                    }
                                },
                                label = { Text(fmt.label) },
                                modifier = Modifier.testTag("gateway_format_${fmt.wireName}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = modelCatalogUrl,
                        onValueChange = { modelCatalogUrl = it },
                        label = { Text("Model Catalog URL (Optional)") },
                        placeholder = { Text("Default: <Base URL>/models") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gateway_catalog_url_input")
                    )

                    OutlinedTextField(
                        value = customModelsInput,
                        onValueChange = { customModelsInput = it },
                        label = { Text("Custom Model ID(s) (optional, comma-separated)") },
                        placeholder = { Text("e.g. openai/gpt-4o, anthropic/claude-3.5-sonnet") },
                        supportingText = {
                            Text("Keep full prefixed model IDs. Dynamic catalogs merge automatically on test.")
                        },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gateway_custom_models_input")
                    )
                }
            }
        }

        // Custom Headers Card
        item {
            GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Custom Encrypted Headers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Useful for proxies, org IDs, HTTP-Referer, or custom gateway tokens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { customHeaders.add(HeaderDraft()) },
                            modifier = Modifier.testTag("gateway_add_header_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Header")
                        }
                    }

                    if (customHeaders.isEmpty()) {
                        Text(
                            text = "No custom headers configured.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customHeaders.forEachIndexed { idx, draft ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = draft.name,
                                    onValueChange = { customHeaders[idx] = draft.copy(name = it) },
                                    label = { Text("Header Name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("gateway_header_name_$idx")
                                )
                                OutlinedTextField(
                                    value = draft.value,
                                    onValueChange = { customHeaders[idx] = draft.copy(value = it) },
                                    label = { Text("Value") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("gateway_header_value_$idx")
                                )
                                IconButton(
                                    onClick = { customHeaders.removeAt(idx) }
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove header", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Explicit Fallback & Capabilities
        item {
            GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Explicit Provider Fallback (Optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Only triggers if primary requests fail and you explicitly choose a fallback target.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val candidateFallbacks = providers.filter { it.id != existing?.id }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = fallbackProviderId == null,
                            onClick = {
                                fallbackProviderId = null
                                fallbackModelId = ""
                            },
                            label = { Text("None") }
                        )
                        candidateFallbacks.forEach { fb ->
                            FilterChip(
                                selected = fallbackProviderId == fb.id,
                                onClick = {
                                    fallbackProviderId = fb.id
                                    if (fallbackModelId.isBlank()) {
                                        fallbackModelId = fb.defaultModelId.ifBlank { fb.models.firstOrNull()?.id.orEmpty() }
                                    }
                                },
                                label = { Text(fb.displayName) }
                            )
                        }
                    }
                    if (fallbackProviderId != null) {
                        OutlinedTextField(
                            value = fallbackModelId,
                            onValueChange = { fallbackModelId = it },
                            label = { Text("Fallback Model ID") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gateway_fallback_model_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Supports Image Generation Route", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = supportsImg, onCheckedChange = { supportsImg = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Supports Video Generation Route", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = supportsVid, onCheckedChange = { supportsVid = it })
                    }
                }
            }
        }

        // Actions
        item {
            val isBusy = isSaving || (testingId != null && testingId == (existing?.id ?: lastSavedId))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientNeonButton(
                    onClick = {
                        view.performStudioHaptic(settings)
                        submit(testConnection = true)
                    },
                    enabled = !isBusy,
                    colors = listOf(SmpElectricBlue, SmpNeonPurple, SmpNeonPink),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gateway_save_test_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Saving & Testing...", color = Color.White, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Save & Test Connection", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            view.performStudioHaptic(settings)
                            submit(testConnection = false)
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gateway_save_only_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }

                    if (existing?.hasApiKey == true) {
                        OutlinedButton(
                            onClick = {
                                mainViewModel.deleteApiKey(existing.id)
                                apiKeyInput = ""
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Remove Key", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                if (existing != null && existing.id.contains("_gw_") || existing?.type in listOf(
                        ProviderType.CUSTOM_OPENAI,
                        ProviderType.CUSTOM_ANTHROPIC,
                        ProviderType.CUSTOM_GATEWAY,
                        ProviderType.TOGETHER,
                        ProviderType.FIREWORKS
                    )
                ) {
                    if (existing != null) {
                        Button(
                            onClick = {
                                mainViewModel.deleteCustomProvider(existing.id)
                                onBack()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gateway_delete_button")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Delete Custom Gateway")
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
