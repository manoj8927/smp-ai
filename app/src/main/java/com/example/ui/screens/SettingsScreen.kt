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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.prefs.AccentPreset
import com.example.data.prefs.AnimationIntensity
import com.example.data.prefs.FontSizePreset
import com.example.data.prefs.NeonGlowLevel
import com.example.data.prefs.ThemeMode
import com.example.security.KeystoreCryptoManager
import com.example.ui.components.CreatorAnimeAvatar
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.performStudioHaptic
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpGlowCyan
import com.example.viewmodel.MainViewModel
import com.google.firebase.auth.FirebaseUser
import kotlin.math.roundToInt

private val APP_LANGUAGES = listOf(
    "en-US" to "English",
    "hi-IN" to "हिन्दी (Hindi)",
    "bn-IN" to "বাংলা (Bengali)",
    "es-ES" to "Español",
    "fr-FR" to "Français",
    "ja-JP" to "日本語"
)

@Composable
fun SettingsScreen(
    mainViewModel: MainViewModel,
    currentUser: FirebaseUser?,
    isGuest: Boolean,
    onOpenDrawer: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onExitGuestToAuth: () -> Unit
) {
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var systemPromptDraft by remember(settings.systemPrompt) { mutableStateOf(settings.systemPrompt) }
    var authStatusMsg by remember { mutableStateOf<String?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val keystoreReady = remember { KeystoreCryptoManager.isHardwareBackedAvailable() }

    fun matches(vararg terms: String): Boolean {
        val q = searchQuery.trim()
        return q.isBlank() || terms.any { it.contains(q, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("SMP AI Studio V1 Configuration", style = MaterialTheme.typography.bodySmall, color = accent.gradientStart)
                    }
                }
                IconButton(
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    }
                ) {
                    Icon(if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = "Search settings")
                }
            }
        }

        if (searchExpanded) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter settings...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Screen 10 Profile Header Card
        if (matches("profile", "account", "sanjoy", "google")) {
            item {
                GlassStudioCard(
                    highlightBorder = true,
                    onClick = { onNavigateRoute("profile") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CreatorAnimeAvatar(photoUrl = currentUser?.photoUrl?.toString(), size = 54.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = currentUser?.email ?: if (isGuest) "Guest Mode (Local Encrypted)" else "sanjotech@gmail.com",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open Profile")
                    }
                }
            }
        }

        // Account & Security
        if (matches("account", "security", "google", "logout", "switch")) {
            item {
                SettingsSectionCard(title = "Account & Security", icon = Icons.Rounded.Security) {
                    Text(
                        text = if (keystoreReady) "Android Keystore AES-256-GCM encryption: Active"
                        else "Local encryption fallback active",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent.gradientStart
                    )
                    if (currentUser != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = { authStatusMsg = "Switched account to ${it?.email ?: "Google User"}" },
                                        onAuthError = { authStatusMsg = it },
                                        scope = scope
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.SwitchAccount, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Switch")
                            }
                            Button(
                                onClick = {
                                    signOut(credentialManager, scope) { mainViewModel.updateGuestMode(false) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_logout_button")
                            ) {
                                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Logout")
                            }
                        }
                    } else {
                        Button(onClick = onExitGuestToAuth, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google / Switch Session")
                        }
                    }
                    if (authStatusMsg != null) {
                        Text(authStatusMsg!!, style = MaterialTheme.typography.bodySmall, color = accent.gradientStart)
                    }
                }
            }
        }

        // Appearance, Accent, Font & Neon Glow Intensity
        if (matches("appearance", "theme", "dark", "light", "accent", "font", "neon", "glow")) {
            item {
                SettingsSectionCard(title = "Appearance & Neon Style", icon = Icons.Rounded.Palette) {
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    mainViewModel.updateThemeMode(mode)
                                },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccentPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.accentPreset == preset,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    mainViewModel.updateAccentPreset(preset)
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }

                    val currentNeonPreset = NeonGlowLevel.fromIntensity(settings.neonIntensity)
                    Text(
                        text = "Neon Glow (${currentNeonPreset.label} • ${(settings.neonIntensity * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeonGlowLevel.entries.forEach { level ->
                            FilterChip(
                                selected = currentNeonPreset == level,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    mainViewModel.updateNeonIntensity(level.intensity)
                                },
                                label = { Text(level.label) },
                                modifier = Modifier.testTag("settings_neon_${level.name.lowercase()}")
                            )
                        }
                    }
                    Slider(
                        value = settings.neonIntensity,
                        onValueChange = { mainViewModel.updateNeonIntensity(it) },
                        valueRange = 0.4f..1.5f
                    )

                    Text("Font Size", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontSizePreset.entries.forEach { fp ->
                            FilterChip(
                                selected = settings.fontSizePreset == fp,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    mainViewModel.updateFontSizePreset(fp)
                                },
                                label = { Text(fp.label) }
                            )
                        }
                    }
                }
            }
        }

        // Animations & Haptics (All Animations + Slow / Normal / Fast + Background + Particles + Reduce Motion)
        if (matches("animation", "speed", "motion", "haptic", "slow", "normal", "fast", "background", "particle", "neon")) {
            item {
                SettingsSectionCard(title = "Animations & Haptics", icon = Icons.Rounded.Animation) {
                    SettingsToggleRow(
                        title = "All Animations",
                        subtitle = "Master switch for UI motion, transitions & rings",
                        checked = settings.animationsEnabled,
                        onCheckedChange = {
                            view.performStudioHaptic(settings)
                            mainViewModel.updateAnimationsEnabled(it)
                        },
                        testTag = "settings_animations_switch"
                    )
                    Text("Animation Speed", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimationIntensity.entries.forEach { intensity ->
                            FilterChip(
                                selected = settings.animationIntensity == intensity,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    mainViewModel.updateAnimationIntensity(intensity)
                                },
                                enabled = settings.animationsEnabled && !settings.reduceMotion,
                                label = { Text(intensity.label) },
                                modifier = Modifier.testTag("settings_speed_${intensity.name.lowercase()}")
                            )
                        }
                    }
                    SettingsToggleRow(
                        title = "Background Effects",
                        subtitle = "Dynamic cosmic aurora gradients & light waves",
                        checked = settings.backgroundEffectsEnabled,
                        onCheckedChange = {
                            view.performStudioHaptic(settings)
                            mainViewModel.updateBackgroundEffectsEnabled(it)
                        },
                        testTag = "settings_bg_effects_switch"
                    )
                    SettingsToggleRow(
                        title = "Particle Effects",
                        subtitle = "Floating neon particles across studios & splash",
                        checked = settings.particleEffectsEnabled,
                        onCheckedChange = {
                            view.performStudioHaptic(settings)
                            mainViewModel.updateParticleEffectsEnabled(it)
                        },
                        testTag = "settings_particles_switch"
                    )
                    SettingsToggleRow(
                        title = "Reduce Motion",
                        subtitle = "Minimize continuous motion for accessibility",
                        checked = settings.reduceMotion,
                        onCheckedChange = {
                            view.performStudioHaptic(settings)
                            mainViewModel.updateReduceMotion(it)
                        },
                        testTag = "settings_reduce_motion_switch"
                    )
                    SettingsToggleRow(
                        title = "Haptic Feedback",
                        subtitle = "Tactile response on buttons and AI actions",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { mainViewModel.updateHapticsEnabled(it) },
                        testTag = "settings_haptics_switch"
                    )
                }
            }
        }

        // Language, Notifications, Auto Scroll & App Lock (Matching Screen 10)
        if (matches("language", "notifications", "scroll", "lock", "pin")) {
            item {
                SettingsSectionCard(title = "Preferences & Controls", icon = Icons.Rounded.Notifications) {
                    Text("Language", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        APP_LANGUAGES.forEach { (tag, label) ->
                            FilterChip(
                                selected = settings.appLanguageTag == tag,
                                onClick = { mainViewModel.updateAppLanguage(tag) },
                                leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(label) }
                            )
                        }
                    }

                    SettingsToggleRow(
                        title = "Notifications",
                        subtitle = "Generation completion & provider alerts",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { mainViewModel.updateNotificationsEnabled(it) },
                        testTag = "settings_notifications_switch"
                    )
                    SettingsToggleRow(
                        title = "Auto Scroll",
                        subtitle = "Follow live streaming AI tokens automatically",
                        checked = settings.autoScrollEnabled,
                        onCheckedChange = { mainViewModel.updateAutoScroll(it) },
                        testTag = "settings_autoscroll_switch"
                    )
                    SettingsToggleRow(
                        title = "App Lock (PIN)",
                        subtitle = if (settings.appLockEnabled) "Protected with encrypted 4-digit PIN" else "Require PIN on app launch",
                        checked = settings.appLockEnabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled) {
                                showPinDialog = true
                            } else {
                                mainViewModel.updateAppLock(enabled = false, pin = "")
                            }
                        },
                        testTag = "settings_applock_switch"
                    )
                    if (settings.appLockEnabled) {
                        OutlinedButton(onClick = { showPinDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Change App Lock PIN")
                        }
                    }
                }
            }
        }

        // AI Providers & System Instruction
        if (matches("provider", "api", "key", "model", "prompt", "system")) {
            item {
                SettingsSectionCard(title = "AI Providers & System Prompt", icon = Icons.Rounded.Key) {
                    OutlinedButton(
                        onClick = { onNavigateRoute("providers") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("API Configuration (Gemini, OpenAI, Groq, Custom)")
                    }
                    OutlinedTextField(
                        value = systemPromptDraft,
                        onValueChange = { systemPromptDraft = it },
                        label = { Text("Global System Instruction") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            view.performStudioHaptic(settings)
                            mainViewModel.updateSystemPrompt(systemPromptDraft)
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save System Prompt")
                    }
                }
            }
        }

        // Quick Action Links (Backup & Restore, Memory Settings, About App, Privacy Policy)
        if (matches("backup", "restore", "memory", "about", "privacy")) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsNavTile(
                        icon = Icons.Rounded.Backup,
                        title = "Backup & Restore",
                        subtitle = "Export or import encrypted JSON workspace",
                        onClick = { onNavigateRoute("memory") }
                    )
                    SettingsNavTile(
                        icon = Icons.Rounded.Psychology,
                        title = "Memory Settings",
                        subtitle = "Manage persistent facts & preferences",
                        onClick = { onNavigateRoute("memory") }
                    )
                    SettingsNavTile(
                        icon = Icons.Rounded.Info,
                        title = "About App",
                        subtitle = "SMP AI Studio v1.0.0 • 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡",
                        onClick = { onNavigateRoute("about") }
                    )
                    SettingsNavTile(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "Privacy Policy",
                        subtitle = "Encrypted storage, zero tracking, zero ads",
                        onClick = { showPrivacyDialog = true }
                    )
                }
            }
        }

        // Exact Developer Branding
        item {
            GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("App Name: SMP AI Studio", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Version: 1.0 • Package: com.smp.aistudio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Developer: 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent.gradientStart,
                        modifier = Modifier.testTag("developer_branding_text")
                    )
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showPinDialog) {
        var pinDraft by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit App Lock PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter a 4-digit PIN. Your PIN is encrypted via Android Keystore.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinDraft = it },
                        label = { Text("PIN (4–6 digits)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Text(pinError!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinDraft.length < 4) {
                            pinError = "Please enter at least 4 digits."
                        } else {
                            mainViewModel.updateAppLock(enabled = true, pin = pinDraft)
                            showPinDialog = false
                        }
                    }
                ) { Text("Enable Lock") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    "SMP AI Studio keeps your API keys, App Lock PIN, conversations, and AI memories encrypted using Android Keystore AES-256-GCM. No third-party ad SDKs or behavioral trackers are included."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Got it") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val accent = LocalStudioAccent.current
    GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = accent.gradientStart, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
private fun SettingsNavTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val accent = LocalStudioAccent.current
    GlassStudioCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent.gradientStart, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
