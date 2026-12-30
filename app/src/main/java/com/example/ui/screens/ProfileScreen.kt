package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOut
import com.example.ui.components.CreatorAnimeAvatar
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.GradientNeonButton
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.viewmodel.MainViewModel
import com.google.firebase.auth.FirebaseUser

@Composable
fun ProfileScreen(
    mainViewModel: MainViewModel,
    currentUser: FirebaseUser?,
    isGuest: Boolean,
    onOpenDrawer: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onExitGuestToAuth: () -> Unit
) {
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val displayName = currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: if (isGuest) "𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡ (Guest)" else "Sanjoy Tech ⚡"
    val emailText = currentUser?.email ?: if (isGuest) "Local encrypted workspace • Offline ready" else "sanjotech@gmail.com"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                }
                Text("Profile", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }

        // Screen 12 Profile Header
        item {
            GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CreatorAnimeAvatar(
                        photoUrl = currentUser?.photoUrl?.toString(),
                        size = 72.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = emailText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SmpNeonPurple.copy(alpha = 0.22f),
                            contentColor = accent.gradientStart
                        ) {
                            Text(
                                text = "Free User • All AI Unlocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent.gradientStart,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Screen 12 Navigation List
        item {
            val primaryAccent = accent.gradientStart
            val menuRows = listOf(
                Triple("Home", "Dashboard & quick AI studios", "home") to (Icons.Rounded.Home to primaryAccent),
                Triple("AI Tools", "10 productivity, creative & utility tools", "ai_tools") to (Icons.Rounded.Build to SmpNeonPink),
                Triple("Chat History", "Chats, images & generated videos", "history") to (Icons.Rounded.History to Color(0xFF3B82F6)),
                Triple("Favorites", "Starred conversations & artworks", "favorites") to (Icons.Rounded.Favorite to SmpNeonPink),
                Triple("AI Memory", "Manage your persistent AI context", "memory") to (Icons.Rounded.Psychology to SmpNeonPurple),
                Triple("AI Providers", "Manage Gemini, OpenAI, Groq & custom keys", "providers") to (Icons.Rounded.Key to Color(0xFF10B981)),
                Triple("Settings", "Appearance, animations, App Lock & security", "settings") to (Icons.Rounded.Settings to primaryAccent),
                Triple("Help & Support", "Quick guide & troubleshooting", "help") to (Icons.AutoMirrored.Rounded.HelpOutline to Color(0xFF06B6D4)),
                Triple("About App", "Version 1.0.0 • 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡", "about") to (Icons.Rounded.Info to SmpNeonPurple)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                menuRows.forEach { (info, visual) ->
                    ProfileMenuRow(
                        icon = visual.first,
                        tint = visual.second,
                        title = info.first,
                        subtitle = info.second,
                        onClick = {
                            if (info.third == "help") showHelpDialog = true
                            else onNavigateRoute(info.third)
                        }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            GradientNeonButton(
                onClick = {
                    if (currentUser != null) {
                        signOut(credentialManager, scope) {
                            mainViewModel.updateGuestMode(false)
                        }
                    } else {
                        onExitGuestToAuth()
                    }
                },
                colors = listOf(SmpNeonPurple, SmpNeonPink),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (currentUser != null) "Log Out" else "Sign In / Switch Account",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Help & Support") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Use Google Gemini directly with zero API key setup via Firebase AI Logic.")
                    Text("• Connect optional OpenAI, Groq, OpenRouter, or Custom OpenAI endpoints in AI Providers.")
                    Text("• Export encrypted JSON backups anytime from AI Memory.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Close") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "SMP AI Studio Feedback")
                    }
                    context.startActivity(Intent.createChooser(intent, "Send Feedback"))
                    showHelpDialog = false
                }) { Text("Contact") }
            }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GlassStudioCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.18f),
                contentColor = tint,
                modifier = Modifier.size(38.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}
