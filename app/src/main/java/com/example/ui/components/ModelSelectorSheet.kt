package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ai.PricingTier
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

private enum class SelectorScope(val label: String) {
    ALL("All"),
    DIRECT("Direct"),
    GATEWAYS("Gateways")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectorBottomSheet(
    providers: List<AiProvider>,
    activeProviderId: String,
    activeModelId: String,
    streamingEnabled: Boolean = true,
    onToggleStreaming: ((Boolean) -> Unit)? = null,
    filterChatOnly: Boolean = true,
    onSelect: (provider: AiProvider, model: AiModelInfo) -> Unit,
    onManageProviders: () -> Unit,
    onOpenModelExplorer: (() -> Unit)? = null,
    onAddGateway: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(SelectorScope.ALL) }
    val accent = LocalStudioAccent.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select AI Model",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    if (onOpenModelExplorer != null) {
                        TextButton(onClick = {
                            onDismiss()
                            onOpenModelExplorer()
                        }) {
                            Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Explorer")
                        }
                    }
                    TextButton(onClick = {
                        onDismiss()
                        onManageProviders()
                    }) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Providers")
                    }
                }
            }

            if (onToggleStreaming != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Streaming Responses", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (streamingEnabled) "Live SSE token streaming ON" else "Single-shot completion response",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = streamingEnabled,
                        onCheckedChange = onToggleStreaming,
                        modifier = Modifier.testTag("selector_streaming_switch")
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SelectorScope.entries.forEach { tab ->
                    FilterChip(
                        selected = scope == tab,
                        onClick = { scope = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("selector_scope_${tab.name.lowercase()}")
                    )
                }
                if (onAddGateway != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onAddGateway()
                        },
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gateway", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search models, gateways, or providers...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("model_search_input")
            )

            Spacer(Modifier.height(12.dp))

            val filteredEntries = remember(providers, query, scope, filterChatOnly) {
                val q = query.trim().lowercase()
                providers
                    .filter { provider ->
                        when (scope) {
                            SelectorScope.ALL -> true
                            SelectorScope.DIRECT -> !provider.isGateway
                            SelectorScope.GATEWAYS -> provider.isGateway
                        }
                    }
                    .flatMap { provider ->
                        provider.models
                            .filter { if (filterChatOnly) it.supportsChat else true }
                            .filter {
                                q.isEmpty() ||
                                    it.displayName.lowercase().contains(q) ||
                                    it.id.lowercase().contains(q) ||
                                    provider.displayName.lowercase().contains(q)
                            }
                            .map { provider to it }
                    }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredEntries.isEmpty()) {
                    item {
                        Text(
                            text = if (scope == SelectorScope.GATEWAYS) {
                                "No gateway models loaded yet. Open Providers or Add Gateway and test your connection to fetch models."
                            } else {
                                "No matching models found."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                }
                items(filteredEntries, key = { "${it.first.id}_${it.second.id}" }) { (provider, model) ->
                    val isSelected = provider.id == activeProviderId && model.id == activeModelId
                    GlassStudioCard(
                        highlightBorder = isSelected,
                        onClick = {
                            onSelect(provider, model)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (provider.isGateway) Icons.Rounded.Hub else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (isSelected) accent.gradientStart else if (provider.isGateway) SmpGlowCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = model.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${provider.displayName} • ${model.id}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val metaLine = listOfNotNull(
                                        model.formatContextWindow(),
                                        model.formatPricingSummary()
                                    ).joinToString(" • ")
                                    if (metaLine.isNotBlank()) {
                                        Text(
                                            text = metaLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent.gradientStart
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (model.pricingTier == PricingTier.VERIFIED_FREE) {
                                    Surface(shape = RoundedCornerShape(50), color = StatusSuccess.copy(alpha = 0.16f), contentColor = StatusSuccess) {
                                        Text(
                                            text = "Free",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusSuccess,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                } else if (model.pricingTier == PricingTier.PAID) {
                                    Surface(shape = RoundedCornerShape(50), color = StatusWarning.copy(alpha = 0.16f), contentColor = StatusWarning) {
                                        Text(
                                            text = "Paid",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusWarning,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accent.gradientStart.copy(alpha = 0.14f),
                                    contentColor = accent.gradientStart
                                ) {
                                    Text(
                                        text = if (provider.isGateway) "Gateway" else model.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent.gradientStart,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (isSelected) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = accent.gradientStart,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
