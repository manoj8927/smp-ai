package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.ConversationEntity
import com.example.data.local.MediaHistoryEntity
import com.example.ui.components.GlassStudioCard
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.StudiosViewModel
import java.io.File
import java.text.DateFormat
import java.util.Date

enum class HistoryTab(val label: String) {
    ALL("All"),
    CHATS("Chats"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    FAVORITES("Favorites")
}

private sealed interface HistoryTimelineEntry {
    val sortTimestamp: Long

    data class ChatEntry(val conversation: ConversationEntity) : HistoryTimelineEntry {
        override val sortTimestamp: Long get() = conversation.updatedAt
    }

    data class MediaEntry(val media: MediaHistoryEntity) : HistoryTimelineEntry {
        override val sortTimestamp: Long get() = media.createdAt
    }
}

@Composable
fun HistoryScreen(
    chatViewModel: ChatViewModel,
    studiosViewModel: StudiosViewModel,
    initialTab: HistoryTab = HistoryTab.ALL,
    onOpenDrawer: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onNavigateRoute: (String) -> Unit
) {
    val conversations by chatViewModel.conversations.collectAsStateWithLifecycle()
    val allMedia by studiosViewModel.allMediaHistory.collectAsStateWithLifecycle()
    val accent = LocalStudioAccent.current

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    val entries = remember(conversations, allMedia, selectedTab, searchQuery) {
        val q = searchQuery.trim()
        val chatItems = conversations
            .filter { conv ->
                (q.isBlank() || conv.title.contains(q, true) || conv.lastMessagePreview.contains(q, true))
            }
            .map { HistoryTimelineEntry.ChatEntry(it) }

        val imageItems = allMedia
            .filter { it.mediaType == "image" && (q.isBlank() || it.prompt.contains(q, true) || it.modelId.contains(q, true)) }
            .map { HistoryTimelineEntry.MediaEntry(it) }

        val videoItems = allMedia
            .filter { it.mediaType == "video" && (q.isBlank() || it.prompt.contains(q, true) || it.modelId.contains(q, true)) }
            .map { HistoryTimelineEntry.MediaEntry(it) }

        when (selectedTab) {
            HistoryTab.ALL -> (chatItems + imageItems + videoItems).sortedByDescending { it.sortTimestamp }
            HistoryTab.CHATS -> chatItems.sortedWith(
                compareByDescending<HistoryTimelineEntry.ChatEntry> { it.conversation.pinned }
                    .thenByDescending { it.sortTimestamp }
            )
            HistoryTab.IMAGES -> imageItems.sortedByDescending { it.sortTimestamp }
            HistoryTab.VIDEOS -> videoItems.sortedByDescending { it.sortTimestamp }
            HistoryTab.FAVORITES -> (
                chatItems.filter { it.conversation.favorite } +
                    imageItems.filter { it.media.favorite } +
                    videoItems.filter { it.media.favorite }
                ).sortedByDescending { it.sortTimestamp }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                        Text(
                            text = if (selectedTab == HistoryTab.FAVORITES) "Favorites" else "Chat History",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Chats, Images & Videos • ${entries.size} items",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart
                        )
                    }
                }
                IconButton(
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    },
                    modifier = Modifier.testTag("history_search_toggle")
                ) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search history"
                    )
                }
            }
        }

        if (searchExpanded) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search chats, image prompts, video prompts...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
            }
        }

        // Category Tabs (All | Chats | Images | Videos | Favorites)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SmpNeonPurple.copy(alpha = 0.25f),
                            selectedLabelColor = accent.gradientStart
                        ),
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("history_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = accent.gradientStart,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (selectedTab == HistoryTab.FAVORITES) "No favorites starred yet" else "No history items yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Start a chat, generate AI art, or create a video to see your history here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = entries,
                key = {
                    when (it) {
                        is HistoryTimelineEntry.ChatEntry -> "chat_${it.conversation.id}"
                        is HistoryTimelineEntry.MediaEntry -> "media_${it.media.id}"
                    }
                }
            ) { entry ->
                when (entry) {
                    is HistoryTimelineEntry.ChatEntry -> {
                        val conv = entry.conversation
                        var showMenu by remember { mutableStateOf(false) }
                        GlassStudioCard(
                            highlightBorder = conv.pinned || conv.favorite,
                            onClick = { onOpenConversation(conv.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_chat_card_${conv.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(listOf(SmpElectricBlue, SmpNeonPurple))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChatBubble,
                                        contentDescription = "Chat conversation",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (conv.pinned) {
                                            Icon(
                                                Icons.Rounded.PushPin,
                                                contentDescription = "Pinned",
                                                tint = accent.gradientStart,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        if (conv.favorite) {
                                            Icon(
                                                Icons.Rounded.Favorite,
                                                contentDescription = "Favorite",
                                                tint = SmpNeonPink,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    if (conv.lastMessagePreview.isNotBlank()) {
                                        Text(
                                            text = conv.lastMessagePreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${dateFormatter.format(Date(conv.updatedAt))} • ${conv.messageCount} msgs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent.gradientStart
                                    )
                                }
                                Box {
                                    IconButton(onClick = { showMenu = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Conversation actions")
                                    }
                                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                renamingConv = conv
                                                renameDraft = conv.title
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (conv.pinned) "Unpin" else "Pin") },
                                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                chatViewModel.togglePin(conv.id)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (conv.favorite) "Remove Favorite" else "Add to Favorites") },
                                            leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                chatViewModel.toggleFavorite(conv.id)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showMenu = false
                                                chatViewModel.deleteConversation(conv.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is HistoryTimelineEntry.MediaEntry -> {
                        val media = entry.media
                        val isImage = media.mediaType == "image"
                        var showMenu by remember { mutableStateOf(false) }
                        GlassStudioCard(
                            highlightBorder = media.favorite,
                            onClick = { onNavigateRoute(if (isImage) "image_studio" else "video_studio") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_media_card_${media.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (isImage && !media.localFilePath.isNullOrBlank() && File(media.localFilePath).exists()) {
                                    AsyncImage(
                                        model = File(media.localFilePath),
                                        contentDescription = media.prompt,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    if (isImage) listOf(SmpNeonPurple, SmpNeonPink)
                                                    else listOf(SmpNeonPink, SmpElectricBlue)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isImage) Icons.Rounded.Image else Icons.Rounded.Videocam,
                                            contentDescription = media.mediaType,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val badgeAccent = if (isImage) SmpNeonPurple else SmpNeonPink
                                        val badgeText = if (accent.isDark) Color.White else badgeAccent
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = badgeAccent.copy(alpha = 0.20f),
                                            contentColor = badgeText
                                        ) {
                                            Text(
                                                text = if (isImage) "IMAGE" else "VIDEO ${media.durationSec}s",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeText,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (media.favorite) {
                                            Icon(
                                                Icons.Rounded.Favorite,
                                                contentDescription = "Favorite",
                                                tint = SmpNeonPink,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = media.prompt,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${dateFormatter.format(Date(media.createdAt))} • ${media.aspectRatio} • ${media.modelId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent.gradientStart,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Box {
                                    IconButton(onClick = { showMenu = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Media actions")
                                    }
                                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text(if (media.favorite) "Remove Favorite" else "Add to Favorites") },
                                            leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null) },
                                            onClick = {
                                                showMenu = false
                                                studiosViewModel.toggleFavoriteMedia(media.id)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showMenu = false
                                                studiosViewModel.deleteMediaItem(media.id)
                                            }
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

    if (renamingConv != null) {
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = renamingConv
                        renamingConv = null
                        if (target != null && renameDraft.isNotBlank()) {
                            chatViewModel.renameConversation(target.id, renameDraft)
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text("Cancel") }
            }
        )
    }
}
