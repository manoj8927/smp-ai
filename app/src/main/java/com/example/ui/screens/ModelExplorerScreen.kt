package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ai.ModelCategory
import com.example.ai.PricingTier
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.performStudioHaptic
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelExplorerScreen(
    mainViewModel: MainViewModel,
    activeProviderId: String,
    activeModelId: String,
    initialProviderId: String? = null,
    onBack: () -> Unit,
    onAddGateway: () -> Unit,
    onModelSelected: () -> Unit = {}
) {
    val providers by mainViewModel.providers.collectAsStateWithLifecycle()
    val isRefreshing by mainViewModel.isRefreshingCatalogs.collectAsStateWithLifecycle()
    val testingId by mainViewModel.testingProviderId.collectAsStateWithLifecycle()
    val testMsg by mainViewModel.testResultMessage.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val view = LocalView.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedProviderFilter by remember(initialProviderId) {
        mutableStateOf<String?>(initialProviderId?.takeIf { it.isNotBlank() })
    }
    var selectedCategory by remember { mutableStateOf(ModelCategory.ALL) }

    val catalogEntries: List<Pair<AiProvider, AiModelInfo>> = remember(
        providers,
        searchQuery,
        selectedProviderFilter,
        selectedCategory
    ) {
        val q = searchQuery.trim().lowercase()
        providers
            .filter { p -> selectedProviderFilter == null || p.id == selectedProviderFilter }
            .flatMap { p ->
                p.models.filter { m ->
                    val catOk = when (selectedCategory) {
                        ModelCategory.ALL -> true
                        ModelCategory.CHAT -> m.supportsChat
                        ModelCategory.VISION -> m.supportsVision
                        ModelCategory.REASONING -> m.category.equals("Reasoning", ignoreCase = true)
                        ModelCategory.TOOLS -> m.supportsTools
                        ModelCategory.IMAGE -> m.supportsImageGen
                        ModelCategory.VIDEO -> m.supportsVideoGen
                    }
                    val queryOk = q.isEmpty() ||
                        m.displayName.lowercase().contains(q) ||
                        m.id.lowercase().contains(q) ||
                        p.displayName.lowercase().contains(q)
                    catOk && queryOk
                }.map { m -> p to m }
            }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("explorer_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = "Model Explorer",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${catalogEntries.size} models indexed across ${providers.size} providers",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        view.performStudioHaptic(settings)
                        val targeted = selectedProviderFilter?.let { pid ->
                            providers.firstOrNull { it.id == pid }
                        }
                        if (targeted != null) {
                            mainViewModel.testProviderConnection(targeted)
                        } else {
                            mainViewModel.refreshAllGatewayCatalogs()
                        }
                    },
                    enabled = !isRefreshing && testingId == null,
                    modifier = Modifier.testTag("explorer_refresh_button")
                ) {
                    if (isRefreshing || testingId != null) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh")
                }
            }
        }

        if (testMsg != null) {
            item {
                GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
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
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search models by name or prefixed ID (e.g. openai/gpt-4o)...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explorer_search_input")
            )
        }

        // Provider / Gateway filter row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Provider / Gateway", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedProviderFilter == null,
                        onClick = { selectedProviderFilter = null },
                        label = { Text("All Providers") }
                    )
                    providers.forEach { provider ->
                        FilterChip(
                            selected = selectedProviderFilter == provider.id,
                            onClick = { selectedProviderFilter = provider.id },
                            leadingIcon = if (provider.isGateway) {
                                { Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(15.dp)) }
                            } else null,
                            label = {
                                Text("${provider.displayName} (${provider.models.size})")
                            },
                            modifier = Modifier.testTag("explorer_provider_${provider.id}")
                        )
                    }
                }
            }
        }

        // Category filter row
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModelCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("explorer_category_${cat.name.lowercase()}")
                    )
                }
            }
        }

        if (catalogEntries.isEmpty()) {
            item {
                GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SmpNeonPurple,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No Models Loaded Yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Gateways like xKiro and OpenRouter load their real model catalog after you add your API key and run Test / Refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onAddGateway) { Text("Add Gateway") }
                            OutlinedButton(onClick = { mainViewModel.refreshAllGatewayCatalogs() }) {
                                Text("Fetch Catalogs")
                            }
                        }
                    }
                }
            }
        }

        items(catalogEntries, key = { "${it.first.id}_${it.second.id}" }) { (provider, model) ->
            val isActive = provider.id == activeProviderId && model.id == activeModelId
            val isProviderDefault = provider.defaultModelId == model.id
            GlassStudioCard(
                highlightBorder = isActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explorer_model_${model.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = model.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = model.id,
                                style = MaterialTheme.typography.bodySmall,
                                color = accent.gradientStart
                            )
                            Text(
                                text = "${provider.displayName} • ${if (provider.isGateway) "Gateway" else "Direct"} (${provider.apiFormat.label})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        // Verified pricing badge ONLY when verified from provider data
                        when (model.pricingTier) {
                            PricingTier.VERIFIED_FREE -> {
                                MetadataBadge(
                                    label = "Free",
                                    color = StatusSuccess,
                                    modifier = Modifier.testTag("pricing_badge_${model.id}")
                                )
                            }
                            PricingTier.PAID -> {
                                MetadataBadge(
                                    label = "Paid",
                                    color = StatusWarning,
                                    modifier = Modifier.testTag("pricing_badge_${model.id}")
                                )
                            }
                            PricingTier.UNKNOWN -> Unit
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        model.formatContextWindow()?.let { ctx ->
                            MetadataBadge(label = ctx, color = accent.gradientStart)
                        }
                        model.formatPricingSummary()?.let { price ->
                            MetadataBadge(label = price, color = SmpNeonPurple)
                        }
                        if (model.supportsVision) {
                            MetadataBadge(label = "Vision", color = accent.gradientStart)
                        }
                        if (model.supportsTools) {
                            MetadataBadge(label = "Tools", color = accent.gradientStart)
                        }
                        if (model.supportsImageGen) {
                            MetadataBadge(label = "Image", color = accent.gradientStart)
                        }
                        if (model.supportsVideoGen) {
                            MetadataBadge(label = "Video", color = accent.gradientStart)
                        }
                        if (isProviderDefault && !isActive) {
                            MetadataBadge(label = "Provider Default", color = StatusSuccess)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isActive) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = StatusSuccess.copy(alpha = 0.16f),
                                contentColor = StatusSuccess
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                    Text("Active Model", style = MaterialTheme.typography.labelMedium, color = StatusSuccess)
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    mainViewModel.selectProviderAndModel(provider.id, model.id)
                                    onModelSelected()
                                },
                                modifier = Modifier.testTag("explorer_select_${model.id}")
                            ) {
                                Text("Set Default")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataBadge(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        contentColor = color,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
