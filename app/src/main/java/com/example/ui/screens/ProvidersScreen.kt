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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiProvider
import com.example.ai.ProviderType
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.ProviderStatusBadge
import com.example.ui.components.performStudioHaptic
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.viewmodel.MainViewModel

@Composable
fun ProvidersScreen(
    mainViewModel: MainViewModel,
    activeProviderId: String,
    activeModelId: String,
    onOpenDrawer: () -> Unit
) {
    val providers by mainViewModel.providers.collectAsStateWithLifecycle()
    val testingId by mainViewModel.testingProviderId.collectAsStateWithLifecycle()
    val testMsg by mainViewModel.testResultMessage.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val view = LocalView.current

    var editingProvider by remember { mutableStateOf<AiProvider?>(null) }
    var creatingCustom by remember { mutableStateOf(false) }
    var modelSearch by remember { mutableStateOf("") }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                    }
                    Column {
                        Text("AI Providers", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Keystore-Encrypted Keys & Endpoints",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart
                        )
                    }
                }
                Button(
                    onClick = { creatingCustom = true },
                    modifier = Modifier.testTag("add_custom_provider_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom")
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
                placeholder = { Text("Search providers or models...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        val filtered = providers.filter { p ->
            val q = modelSearch.trim().lowercase()
            q.isEmpty() ||
                p.displayName.lowercase().contains(q) ||
                p.models.any { it.id.lowercase().contains(q) || it.displayName.lowercase().contains(q) }
        }

        items(filtered, key = { it.id }) { provider ->
            GlassStudioCard(
                highlightBorder = provider.id == activeProviderId,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(provider.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                text = provider.type.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        ProviderStatusBadge(provider.status)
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

                    if (provider.lastStatusMessage.isNotBlank()) {
                        Text(
                            text = provider.lastStatusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Model chips for quick default selection
                    val matchingModels = provider.models.filter { m ->
                        val q = modelSearch.trim().lowercase()
                        q.isEmpty() || m.id.lowercase().contains(q) || m.displayName.lowercase().contains(q) || provider.displayName.lowercase().contains(q)
                    }.take(12)

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        matchingModels.forEach { model ->
                            val isActive = provider.id == activeProviderId && model.id == activeModelId
                            FilterChip(
                                selected = isActive,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    mainViewModel.selectProviderAndModel(provider.id, model.id)
                                },
                                label = { Text(model.displayName) },
                                leadingIcon = if (isActive) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                view.performStudioHaptic(settings)
                                mainViewModel.testProviderConnection(provider)
                            },
                            enabled = testingId != provider.id,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (testingId == provider.id) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Test")
                        }

                        if (provider.type != ProviderType.FIREBASE_GEMINI) {
                            OutlinedButton(
                                onClick = { editingProvider = provider },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (provider.hasApiKey) "Edit Key" else "Add Key")
                            }
                        }

                        if (provider.hasApiKey) {
                            IconButton(onClick = { mainViewModel.deleteApiKey(provider.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete API Key", tint = MaterialTheme.colorScheme.error)
                            }
                        } else if (provider.type == ProviderType.CUSTOM_OPENAI) {
                            IconButton(onClick = { mainViewModel.deleteCustomProvider(provider.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete Custom Provider", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingProvider != null || creatingCustom) {
        ProviderEditorDialog(
            existing = editingProvider,
            onDismiss = {
                editingProvider = null
                creatingCustom = false
            },
            onSave = { name, baseUrl, keyInput, defaultModel, customModels, imgGen, vidGen, i2v, maxDur ->
                val target = editingProvider
                mainViewModel.saveProvider(
                    existingId = target?.id,
                    type = target?.type ?: ProviderType.CUSTOM_OPENAI,
                    displayName = name,
                    baseUrl = baseUrl,
                    plainApiKey = keyInput,
                    defaultModelId = defaultModel,
                    customModelsCsv = customModels,
                    supportsImageGen = imgGen,
                    supportsVideoGen = vidGen,
                    supportsImageToVideo = i2v,
                    maxVideoDurationSec = maxDur
                )
                editingProvider = null
                creatingCustom = false
            }
        )
    }
}

@Composable
private fun ProviderEditorDialog(
    existing: AiProvider?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        baseUrl: String,
        keyInput: String?,
        defaultModel: String,
        customModels: String,
        imgGen: Boolean,
        vidGen: Boolean,
        i2v: Boolean,
        maxDur: Int
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.displayName ?: "Custom Endpoint") }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: "https://api.example.com/v1") }
    var apiKey by remember { mutableStateOf("") }
    var defaultModel by remember { mutableStateOf(existing?.defaultModelId ?: "gpt-4o-mini") }
    var customModels by remember {
        mutableStateOf(
            existing?.models?.joinToString(", ") { it.id } ?: "gpt-4o-mini"
        )
    }
    var supportsImg by remember { mutableStateOf(existing?.supportsImageGen ?: false) }
    var supportsVid by remember { mutableStateOf(existing?.supportsVideoGen ?: false) }
    var supportsI2V by remember { mutableStateOf(existing?.supportsImageToVideo ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Custom Endpoint" else "Configure ${existing.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Provider Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("HTTPS Base URL") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = {
                        Text(
                            if (existing?.hasApiKey == true) "New API Key (leave blank to keep)"
                            else "API Key"
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = defaultModel,
                    onValueChange = { defaultModel = it },
                    label = { Text("Default Model ID") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = customModels,
                    onValueChange = { customModels = it },
                    label = { Text("Model IDs (comma separated)") },
                    maxLines = 2
                )
                if (existing == null || existing.type == ProviderType.CUSTOM_OPENAI || existing.type == ProviderType.OPENAI) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Supports Image Gen", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = supportsImg, onCheckedChange = { supportsImg = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Supports Video Gen", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = supportsVid, onCheckedChange = { supportsVid = it })
                    }
                    if (supportsVid) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Supports Image-to-Video", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = supportsI2V, onCheckedChange = { supportsI2V = it })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val keyToSave = if (apiKey.isBlank() && existing?.hasApiKey == true) null else apiKey
                    onSave(name, baseUrl, keyToSave, defaultModel, customModels, supportsImg, supportsVid, supportsI2V, 10)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
