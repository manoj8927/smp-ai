package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiProvider
import com.example.ai.ProviderConnectionStatus
import com.example.ai.ProviderType
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.ProviderStatusBadge
import com.example.ui.components.performStudioHaptic
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.StatusSuccess
import com.example.viewmodel.MainViewModel
import java.text.DateFormat
import java.util.Date

private enum class ProviderFilterScope(val label: String) {
    ALL("All"),
    GATEWAYS("AI Gateways"),
    DIRECT("Direct Providers")
}

@Composable
fun ProvidersScreen(
    mainViewModel: MainViewModel,
    activeProviderId: String,
    activeModelId: String,
    onOpenDrawer: () -> Unit,
    onAddGateway: () -> Unit,
    onConfigureProvider: (String) -> Unit,
    onOpenModelExplorer: (String?) -> Unit
) {
    val providers by mainViewModel.providers.collectAsStateWithLifecycle()
    val testingId by mainViewModel.testingProviderId.collectAsStateWithLifecycle()
    val testMsg by mainViewModel.testResultMessage.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val view = LocalView.current

    var modelSearch by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf(ProviderFilterScope.ALL) }

    val filtered = remember(providers, modelSearch, scopeFilter) {
        val q = modelSearch.trim().lowercase()
        providers.filter { p ->
            val scopeOk = when (scopeFilter) {
                ProviderFilterScope.ALL -> true
                ProviderFilterScope.GATEWAYS -> p.isGateway
                ProviderFilterScope.DIRECT -> !p.isGateway
            }
            val searchOk = q.isEmpty() ||
                p.displayName.lowercase().contains(q) ||
                p.baseUrl.lowercase().contains(q) ||
                p.models.any { it.id.lowercase().contains(q) || it.displayName.lowercase().contains(q) }
            scopeOk && searchOk
        }
    }

    val gatewayProviders = remember(filtered) { filtered.filter { it.isGateway } }
    val directProviders = remember(filtered) { filtered.filter { !it.isGateway } }
    val connectedCount = remember(providers) {
        providers.count { it.status == ProviderConnectionStatus.CONNECTED || it.status == ProviderConnectionStatus.READY }
    }
    val totalModelsCount = remember(providers) { providers.sumOf { it.models.size } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                    }
                    Column {
                        Text("Providers & Gateways", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "$connectedCount active • $totalModelsCount models indexed",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart
                        )
                    }
                }
                Button(
                    onClick = onAddGateway,
                    modifier = Modifier.testTag("add_gateway_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Gateway")
                }
            }
        }

        // Quick action bar: Explore All Models + Scope Filter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onOpenModelExplorer(null) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_model_explorer_button")
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Model Explorer")
                }
                OutlinedButton(
                    onClick = { mainViewModel.refreshAllGatewayCatalogs() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("refresh_all_catalogs_button")
                ) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync Catalogs")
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
                        Text(testMsg!!, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { mainViewModel.dismissTestMessage() }) { Text("OK") }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = modelSearch,
                onValueChange = { modelSearch = it },
                placeholder = { Text("Search gateways, direct providers, or models...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("providers_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProviderFilterScope.entries.forEach { scope ->
                    FilterChip(
                        selected = scopeFilter == scope,
                        onClick = { scopeFilter = scope },
                        label = { Text(scope.label) }
                    )
                }
            }
        }

        if (gatewayProviders.isNotEmpty()) {
            item {
                Text(
                    text = "Third-Party AI Gateways",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent.gradientStart
                )
            }
            items(gatewayProviders, key = { it.id }) { provider ->
                ProviderDashboardCard(
                    provider = provider,
                    isSelectedProvider = provider.id == activeProviderId,
                    activeModelId = activeModelId,
                    isTesting = testingId == provider.id,
                    searchQuery = modelSearch,
                    onSelectModel = { modelId ->
                        view.performStudioHaptic(settings)
                        mainViewModel.selectProviderAndModel(provider.id, modelId)
                    },
                    onTest = {
                        view.performStudioHaptic(settings)
                        mainViewModel.testProviderConnection(provider)
                    },
                    onConfigure = { onConfigureProvider(provider.id) },
                    onBrowseModels = { onOpenModelExplorer(provider.id) },
                    onDeleteKey = { mainViewModel.deleteApiKey(provider.id) },
                    onDeleteCustomProvider = { mainViewModel.deleteCustomProvider(provider.id) }
                )
            }
        }

        if (directProviders.isNotEmpty()) {
            item {
                Text(
                    text = "Direct Providers",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent.gradientStart
                )
            }
            items(directProviders, key = { it.id }) { provider ->
                ProviderDashboardCard(
                    provider = provider,
                    isSelectedProvider = provider.id == activeProviderId,
                    activeModelId = activeModelId,
                    isTesting = testingId == provider.id,
                    searchQuery = modelSearch,
                    onSelectModel = { modelId ->
                        view.performStudioHaptic(settings)
                        mainViewModel.selectProviderAndModel(provider.id, modelId)
                    },
                    onTest = {
                        view.performStudioHaptic(settings)
                        mainViewModel.testProviderConnection(provider)
                    },
                    onConfigure = { onConfigureProvider(provider.id) },
                    onBrowseModels = { onOpenModelExplorer(provider.id) },
                    onDeleteKey = { mainViewModel.deleteApiKey(provider.id) },
                    onDeleteCustomProvider = { mainViewModel.deleteCustomProvider(provider.id) }
                )
            }
        }
    }
}

@Composable
private fun ProviderDashboardCard(
    provider: AiProvider,
    isSelectedProvider: Boolean,
    activeModelId: String,
    isTesting: Boolean,
    searchQuery: String,
    onSelectModel: (String) -> Unit,
    onTest: () -> Unit,
    onConfigure: () -> Unit,
    onBrowseModels: () -> Unit,
    onDeleteKey: () -> Unit,
    onDeleteCustomProvider: () -> Unit
) {
    val accent = LocalStudioAccent.current
    val selectedModelForCard = if (isSelectedProvider) activeModelId else provider.defaultModelId
    val lastTestedText = remember(provider.lastConnectedAt) {
        if (provider.lastConnectedAt > 0L) {
            "Last verified: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(provider.lastConnectedAt))}"
        } else {
            "Last verified: Not tested yet"
        }
    }

    GlassStudioCard(
        highlightBorder = isSelectedProvider,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_card_${provider.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (provider.isGateway) {
                            Icon(Icons.Rounded.Hub, contentDescription = null, tint = SmpGlowCyan, modifier = Modifier.size(18.dp))
                        }
                        Text(provider.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "${provider.apiFormat.label} • ${provider.baseUrl}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                ProviderStatusBadge(provider.status)
            }

            // Dashboard Telemetry Row: Selected Model • Model Count • Headers
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DashboardPill(
                    label = "Models: ${provider.models.size}",
                    color = accent.gradientStart
                )
                if (selectedModelForCard.isNotBlank()) {
                    DashboardPill(
                        label = "Selected: $selectedModelForCard",
                        color = StatusSuccess
                    )
                }
                if (provider.customHeadersCount > 0) {
                    DashboardPill(
                        label = "${provider.customHeadersCount} Encrypted Header(s)",
                        color = SmpNeonPurple
                    )
                }
                if (!provider.fallbackProviderId.isNullOrBlank()) {
                    DashboardPill(
                        label = "Fallback Ready",
                        color = accent.gradientStart
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent.gradientStart)
                Text(
                    text = if (provider.type == ProviderType.FIREBASE_GEMINI) {
                        "Secured via Firebase App Check"
                    } else {
                        "API Key: ${provider.apiKeyMasked}"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Text(
                text = buildString {
                    append(lastTestedText)
                    if (provider.totalRequests > 0) {
                        append("  •  Requests: ${provider.totalRequests}")
                        if (provider.totalPromptTokens > 0L || provider.totalCompletionTokens > 0L) {
                            append(" (${provider.totalPromptTokens} in / ${provider.totalCompletionTokens} out tokens)")
                        }
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (provider.lastStatusMessage.isNotBlank()) {
                Text(
                    text = provider.lastStatusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (provider.status == ProviderConnectionStatus.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val q = searchQuery.trim().lowercase()
            val matchingModels = provider.models.filter { m ->
                q.isEmpty() || m.id.lowercase().contains(q) || m.displayName.lowercase().contains(q) || provider.displayName.lowercase().contains(q)
            }.take(10)

            if (matchingModels.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    matchingModels.forEach { model ->
                        val isActive = isSelectedProvider && model.id == activeModelId
                        FilterChip(
                            selected = isActive,
                            onClick = { onSelectModel(model.id) },
                            label = { Text(model.displayName) },
                            leadingIcon = if (isActive) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onTest,
                    enabled = !isTesting,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Test")
                }

                if (provider.models.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onBrowseModels,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Models")
                    }
                }

                if (provider.type != ProviderType.FIREBASE_GEMINI) {
                    OutlinedButton(
                        onClick = onConfigure,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (provider.hasApiKey) "Configure" else "Setup")
                    }
                }

                if (provider.hasApiKey) {
                    IconButton(onClick = onDeleteKey) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete API Key", tint = MaterialTheme.colorScheme.error)
                    }
                } else if (provider.id.contains("_gw_") || provider.type in listOf(
                        ProviderType.CUSTOM_OPENAI,
                        ProviderType.CUSTOM_ANTHROPIC,
                        ProviderType.CUSTOM_GATEWAY,
                        ProviderType.TOGETHER,
                        ProviderType.FIREWORKS
                    )
                ) {
                    IconButton(onClick = onDeleteCustomProvider) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete Gateway", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardPill(label: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        contentColor = color
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
