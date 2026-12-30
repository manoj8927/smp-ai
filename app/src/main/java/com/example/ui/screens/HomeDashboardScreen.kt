package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.data.local.ConversationEntity
import com.example.data.local.MediaHistoryEntity
import com.example.data.repository.DecryptedMemory
import com.example.ui.components.CreatorAnimeAvatar
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.ProviderStatusBadge
import com.example.ui.components.SmpCrownLogo
import com.example.ui.components.performStudioHaptic
import com.example.ui.components.rememberConditionalInfinitePhase
import com.example.ui.components.shouldAnimate
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.TileAmberEnd
import com.example.ui.theme.TileAmberStart
import com.example.ui.theme.TileBlueEnd
import com.example.ui.theme.TileBlueStart
import com.example.ui.theme.TileCyanEnd
import com.example.ui.theme.TileCyanStart
import com.example.ui.theme.TileGreenEnd
import com.example.ui.theme.TileGreenStart
import com.example.ui.theme.TilePinkEnd
import com.example.ui.theme.TilePinkStart
import com.example.ui.theme.TilePurpleEnd
import com.example.ui.theme.TilePurpleStart
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    userDisplayName: String,
    userPhotoUrl: String?,
    isGuest: Boolean,
    activeProvider: AiProvider?,
    activeModel: AiModelInfo?,
    recentConversations: List<ConversationEntity>,
    recentImages: List<MediaHistoryEntity>,
    memories: List<DecryptedMemory>,
    onOpenDrawer: () -> Unit,
    onOpenModelSelector: () -> Unit,
    onNewChat: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onNavigateRoute: (String) -> Unit
) {
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val view = LocalView.current
    val animate = shouldAnimate(settings)

    var visible by remember { mutableStateOf(!animate) }
    var tilesVisible by remember { mutableStateOf(!animate) }
    var recentVisible by remember { mutableStateOf(!animate) }
    var searchQuery by remember { mutableStateOf("") }
    var showMoreWorkspaces by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(animate) {
        visible = true
        if (animate) {
            kotlinx.coroutines.delay(90L)
            tilesVisible = true
            kotlinx.coroutines.delay(100L)
            recentVisible = true
        } else {
            tilesVisible = true
            recentVisible = true
        }
    }

    val floatPhaseState = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = (3800 / settings.animationIntensity.speedMultiplier).toInt().coerceIn(2000, 7500),
        label = "home_tile_float"
    )

    val heroName = remember(userDisplayName, isGuest) {
        when {
            userDisplayName.isBlank() || userDisplayName == "Creator" -> "Sanjoy"
            else -> userDisplayName.substringBefore(" ")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Bar (Menu | Crown + Title + Branding | Bell + Profile)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = {
                            view.performStudioHaptic(settings)
                            onOpenDrawer()
                        },
                        modifier = Modifier.testTag("home_drawer_button")
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Open navigation drawer")
                    }
                    SmpCrownLogo(size = 32.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "SMP AI Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.gradientStart
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            view.performStudioHaptic(settings)
                            showNotificationsDialog = true
                        },
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = "Notifications")
                    }
                    IconButton(
                        onClick = {
                            view.performStudioHaptic(settings)
                            onNavigateRoute("profile")
                        },
                        modifier = Modifier.testTag("home_profile_button")
                    ) {
                        CreatorAnimeAvatar(photoUrl = userPhotoUrl, size = 32.dp)
                    }
                }
            }
        }

        // Developer Welcome Banner (Cosmic Navy-Purple Card + "Hello, Sanjoy!" + Anime Avatar)
        item {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + slideInVertically { it / 5 }
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    contentColor = Color.White,
                    border = BorderStroke(
                        1.5.dp,
                        Brush.linearGradient(listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF101944),
                                        Color(0xFF1E1B5E),
                                        Color(0xFF32175E)
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hello, $heroName! 👋",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Your AI Partner • Always with you",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD6E0FA)
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = {
                                            view.performStudioHaptic(settings, strong = true)
                                            onNewChat()
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = Color.Transparent,
                                        contentColor = Color.White,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Brush.horizontalGradient(listOf(SmpElectricBlue, SmpNeonPurple)))
                                            .testTag("home_new_chat_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "New Chat",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = onOpenModelSelector,
                                        shape = RoundedCornerShape(50),
                                        color = Color.White.copy(alpha = 0.14f),
                                        contentColor = SmpGlowCyan,
                                        modifier = Modifier.testTag("home_active_model_card")
                                    ) {
                                        Text(
                                            text = activeModel?.displayName ?: "Gemini 4",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SmpGlowCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            CreatorAnimeAvatar(photoUrl = userPhotoUrl, size = 76.dp)
                        }
                    }
                }
            }
        }

        // Interactive "Search anything..." Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search anything... chats, tools, images, memory") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search anything") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(26.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SmpNeonPurple,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input")
            )
        }

        // Live Unified Search Results if query is non-blank
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim()
            val matchedConvs = recentConversations.filter {
                it.title.contains(q, true) || it.lastMessagePreview.contains(q, true)
            }.take(4)
            val matchedMems = memories.filter {
                it.title.contains(q, true) || it.content.contains(q, true)
            }.take(3)
            val matchedImages = recentImages.filter { it.prompt.contains(q, true) }.take(3)

            item {
                GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Search Results for \"$q\"",
                            style = MaterialTheme.typography.titleMedium,
                            color = accent.gradientStart
                        )
                        if (matchedConvs.isEmpty() && matchedMems.isEmpty() && matchedImages.isEmpty()) {
                            Text(
                                text = "No local matches yet. Tap below to ask AI directly!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = onNewChat) {
                                Text("Ask SMP AI about \"$q\"")
                            }
                        } else {
                            matchedConvs.forEach { c ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenConversation(c.id) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = accent.gradientStart, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(c.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            matchedMems.forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onNavigateRoute("memory") }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = SmpNeonPurple, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Memory: ${m.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            matchedImages.forEach { img ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onNavigateRoute("image_studio") }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = SmpNeonPink, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Image: ${img.prompt}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2x3 Vivid Gradient Studio Grid (Exact Screen 2 layout & vibrant palette + floating & icon motion)
        item {
            val tiles = listOf(
                HomeGradientTile("Chat with AI", Icons.Rounded.ChatBubble, TileBlueStart, TileBlueEnd, "chat"),
                HomeGradientTile("Image\nGenerator", Icons.Rounded.Image, TilePurpleStart, TilePurpleEnd, "image_studio"),
                HomeGradientTile("Video\nGenerator", Icons.Rounded.Videocam, TilePinkStart, TilePinkEnd, "video_studio"),
                HomeGradientTile("Voice\nStudio", Icons.Rounded.GraphicEq, TileGreenStart, TileGreenEnd, "voice_studio"),
                HomeGradientTile("AI Tools", Icons.Rounded.Build, TileCyanStart, TileCyanEnd, "ai_tools"),
                HomeGradientTile("More Tools\n→", Icons.Rounded.Apps, TileAmberStart, TileAmberEnd, "more_hub")
            )
            AnimatedVisibility(
                visible = tilesVisible,
                enter = fadeIn() + slideInVertically(
                    initialOffsetY = { it / 6 },
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    tiles.chunked(2).forEachIndexed { rowIndex, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEachIndexed { colIndex, tile ->
                                val tileIdx = rowIndex * 2 + colIndex
                                GlassStudioCard(
                                    cornerRadius = 20.dp,
                                    enableTilt = true,
                                    onClick = {
                                        view.performStudioHaptic(settings)
                                        if (tile.route == "more_hub") {
                                            showMoreWorkspaces = true
                                        } else {
                                            onNavigateRoute(tile.route)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            if (animate) {
                                                translationY = kotlin.math.sin(floatPhaseState.value + tileIdx * 0.85f) * 3.2f
                                            }
                                        }
                                        .testTag("studio_tile_${tile.route}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Brush.linearGradient(listOf(tile.start, tile.end)))
                                            .padding(horizontal = 14.dp, vertical = 16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.White.copy(alpha = 0.22f),
                                                contentColor = Color.White,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .graphicsLayer {
                                                        if (animate) {
                                                            val s = 1f + 0.06f * kotlin.math.sin(floatPhaseState.value * 1.4f + tileIdx)
                                                            scaleX = s
                                                            scaleY = s
                                                            rotationZ = kotlin.math.cos(floatPhaseState.value + tileIdx) * 5f
                                                        }
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = tile.icon,
                                                        contentDescription = tile.title,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = tile.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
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

        // Active Provider & Model Status Strip
        if (activeProvider != null) {
            item {
                GlassStudioCard(
                    onClick = onOpenModelSelector,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Selected Model: ${activeModel?.displayName ?: "Gemini 4 Hydrogen"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeProvider.displayName} • ${if (isGuest) "Guest Mode" else "Synced"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = accent.gradientStart
                            )
                        }
                        ProviderStatusBadge(activeProvider.status)
                    }
                }
            }
        }

        // Recent Chats Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Chats", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { onNavigateRoute("history") }) {
                    Text("See All")
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (recentConversations.isEmpty()) {
            item {
                GlassStudioCard(onClick = onNewChat, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = accent.gradientStart)
                        Column {
                            Text("No chats yet — Start a conversation", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Real streaming Markdown, code highlighting & attachments.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentConversations.take(6), key = { it.id }) { conv ->
                        GlassStudioCard(
                            highlightBorder = conv.pinned,
                            onClick = {
                                view.performStudioHaptic(settings)
                                onOpenConversation(conv.id)
                            },
                            modifier = Modifier.width(185.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = conv.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = conv.lastMessagePreview.ifBlank { conv.modelId },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Images Section (Requested in Section 3)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Images", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { onNavigateRoute("image_studio") }) {
                    Text("Create")
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (recentImages.isEmpty()) {
            item {
                GlassStudioCard(
                    onClick = { onNavigateRoute("image_studio") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = SmpNeonPink)
                        Column {
                            Text("Generate your first AI artwork", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Powered by Nano Banana & connected Image models.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            item {
                AnimatedVisibility(
                    visible = recentVisible,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentImages.take(8), key = { it.id }) { img ->
                            GlassStudioCard(
                                enableTilt = true,
                                onClick = { onNavigateRoute("image_studio") },
                                modifier = Modifier.width(128.dp)
                            ) {
                                Column(modifier = Modifier.padding(6.dp)) {
                                    if (!img.localFilePath.isNullOrBlank() && File(img.localFilePath).exists()) {
                                        AsyncImage(
                                            model = File(img.localFilePath),
                                            contentDescription = img.prompt,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Text(
                                        text = img.prompt,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    // More Tools & Studio Workspaces Bottom Sheet
    if (showMoreWorkspaces) {
        ModalBottomSheet(onDismissRequest = { showMoreWorkspaces = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("More Tools & Workspaces", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                val extras = listOf(
                    Triple("All 10 AI Tools", "Productivity, Creative & Utilities", "ai_tools") to Icons.Rounded.Build,
                    Triple("AI Providers & API Keys", "Gemini, OpenAI, Groq, OpenRouter, Custom", "providers") to Icons.Rounded.Key,
                    Triple("AI Memory Vault", "Smart persistent context & backups", "memory") to Icons.Rounded.Psychology,
                    Triple("Favorites", "Starred chats & generated artworks", "favorites") to Icons.Rounded.Favorite,
                    Triple("All History", "Chats, images & video timeline", "history") to Icons.Rounded.History,
                    Triple("Settings", "Theme, animations, App Lock, backup", "settings") to Icons.Rounded.Settings,
                    Triple("About SMP AI Studio", "Developer: 𝗦𝗮𝗻𝗷𝗼𝘆 𝗧𝗲𝗰𝗵 ⚡", "about") to Icons.Rounded.Info
                )
                extras.forEach { (info, icon) ->
                    GlassStudioCard(
                        onClick = {
                            showMoreWorkspaces = false
                            onNavigateRoute(info.third)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = accent.gradientStart)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(info.first, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(info.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Studio Status & Alerts") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "• Active Provider: ${activeProvider?.displayName ?: "Google Gemini"} (${activeProvider?.status?.label ?: "Ready"})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "• Encryption: Android Keystore AES-256-GCM active for API keys, chats & memories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "• All AI Studios unlocked free of charge — zero paywalls or ads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent.gradientStart
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text("Got it") }
            }
        )
    }
}

private data class HomeGradientTile(
    val title: String,
    val icon: ImageVector,
    val start: Color,
    val end: Color,
    val route: String
)
