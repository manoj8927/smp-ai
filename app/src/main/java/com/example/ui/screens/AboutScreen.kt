package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.SmpCrownLogo
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showCommunityDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("About App", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }

        // Glowing SMP App Icon Card (Screen 11 Style)
        item {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0E1B4D), Color(0xFF32145F), Color(0xFF4C1159))
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink)),
                        shape = RoundedCornerShape(30.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SmpCrownLogo(size = 46.dp)
                    Text(
                        text = "SMP",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SMP AI Studio",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Version 1.0.0",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Think • Create • Innovate",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent.gradientStart,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "A powerful all-in-one AI assistant app\nbuilt with ❤️ by 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡\nfor a smarter, creative, and happier workflow.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Interactive Info & Community Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AboutActionRow(
                    icon = Icons.Rounded.Language,
                    iconTint = SmpGlowCyan,
                    title = "Website",
                    subtitle = "Explore SMP AI Studio capabilities & documentation",
                    onClick = {
                        showCommunityDialog = "SMP AI Studio Platform" to
                            "Developer: 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡\nPackage: com.smp.aistudio\nVersion: 1.0.0\n\nIncludes Multi-Provider AI Chat, Image Studio, Video Studio, Voice Studio, 10 AI Tools, Encrypted Memory Vault & Zero-Paywall access."
                    }
                )
                AboutActionRow(
                    icon = Icons.AutoMirrored.Rounded.Send,
                    iconTint = SmpElectricBlue,
                    title = "Telegram Channel",
                    subtitle = "Follow updates & prompt engineering tips",
                    onClick = {
                        showCommunityDialog = "Sanjoy Tech Updates" to
                            "Stay tuned for future releases by 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡. All core AI Studio features work 100% free in this app with your connected AI providers."
                    }
                )
                AboutActionRow(
                    icon = Icons.Rounded.SupportAgent,
                    iconTint = Color(0xFF22C55E),
                    title = "Creator Support",
                    subtitle = "Troubleshooting API keys & app setup",
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "SMP AI Studio v1.0.0 Support")
                            putExtra(Intent.EXTRA_TEXT, "Hello Sanjoy Tech,\n\nI'm using SMP AI Studio (com.smp.aistudio)...")
                        }
                        context.startActivity(Intent.createChooser(intent, "Contact Support"))
                    }
                )
                AboutActionRow(
                    icon = Icons.Rounded.Security,
                    iconTint = SmpNeonPurple,
                    title = "Privacy Policy & Security",
                    subtitle = "Android Keystore AES-256-GCM encryption details",
                    onClick = { showPrivacyDialog = true }
                )
            }
        }

        item {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Built with ❤️ by 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent.gradientStart,
                modifier = Modifier.testTag("about_developer_branding")
            )
            Text(
                text = "Package: com.smp.aistudio • Android 8–16",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Security") },
            text = {
                Text(
                    "• Your API keys are encrypted at rest with Android Keystore AES-256-GCM.\n" +
                        "• All chats and saved AI memories are isolated by account (Google Sign-In or Guest Mode).\n" +
                        "• Zero ads, zero tracking SDKs, zero paywalls, and strict HTTPS transport."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    showCommunityDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { showCommunityDialog = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = { showCommunityDialog = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GlassStudioCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}
