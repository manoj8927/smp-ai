package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.data.local.ConversationEntity
import com.example.data.repository.DecryptedMessage
import com.example.ui.components.AiOrbState
import com.example.ui.components.AiStatusOrb
import com.example.ui.components.CreatorAnimeAvatar
import com.example.ui.components.CuteAiRobotIllustration
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.MarkdownMessageView
import com.example.ui.components.StudioAnimatedToast
import com.example.ui.components.ThinkingIndicator
import com.example.ui.components.ToastTone
import com.example.ui.components.performStudioHaptic
import com.example.ui.components.rememberConditionalInfinitePhase
import com.example.ui.components.shouldAnimate
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.StatusSuccess
import com.example.viewmodel.ChatStreamState
import com.example.viewmodel.ChatViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    activeProvider: AiProvider?,
    activeModel: AiModelInfo?,
    userPhotoUrl: String?,
    onOpenDrawer: () -> Unit,
    onOpenModelSelector: () -> Unit,
    onToggleStreaming: ((Boolean) -> Unit)? = null,
    onNavigateRoute: (String) -> Unit
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamState by viewModel.streamState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current

    var inputPrompt by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachmentLabel by remember { mutableStateOf<String?>(null) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<DecryptedMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var renamingConv by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var isVoiceRecording by remember { mutableStateOf(false) }
    var voiceStatusError by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    val animate = shouldAnimate(settings)

    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                attachedBitmap = bmp
                attachmentLabel = "Image attached"
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val file = pendingCameraFile
        if (captured && file != null && file.exists()) {
            runCatching {
                val uri = Uri.fromFile(file)
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                attachedBitmap = bmp
                attachmentLabel = "Camera photo attached"
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val pageCount = renderer.pageCount
                        if (pageCount > 0) {
                            renderer.openPage(0).use { page ->
                                val w = (page.width * 1.5f).toInt().coerceIn(480, 1400)
                                val h = (page.height * 1.5f).toInt().coerceIn(640, 1900)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                attachedBitmap = bmp
                                attachmentLabel = "PDF ($pageCount page${if (pageCount == 1) "" else "s"} • p.1 preview)"
                            }
                        }
                    }
                }
            }.onFailure {
                voiceStatusError = "Could not open PDF: ${it.localizedMessage}"
            }
        }
    }

    // Inline Voice-to-Text Recognition in Chat
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }
    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun startChatDictation() {
        val recognizer = speechRecognizer ?: run {
            voiceStatusError = "Speech recognition unavailable on this device."
            return
        }
        voiceStatusError = null
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isVoiceRecording = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isVoiceRecording = false }
            override fun onError(error: Int) {
                isVoiceRecording = false
                voiceStatusError = "Voice input stopped (code $error)."
            }
            override fun onResults(results: Bundle?) {
                isVoiceRecording = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    inputPrompt = if (inputPrompt.isBlank()) spoken else "$inputPrompt $spoken"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    inputPrompt = partial
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.voiceLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startChatDictation()
        else voiceStatusError = "Microphone permission is needed for voice input."
    }

    LaunchedEffect(messages.size, streamState, settings.autoScrollEnabled) {
        if (settings.autoScrollEnabled && (messages.isNotEmpty() || streamState is ChatStreamState.Streaming)) {
            val target = (messages.size + if (streamState is ChatStreamState.Idle) 0 else 1).coerceAtLeast(1) - 1
            listState.animateScrollToItem(target)
        }
    }

    val isGenerating = streamState is ChatStreamState.Thinking || streamState is ChatStreamState.Streaming
    val orbState = when {
        streamState is ChatStreamState.Error -> AiOrbState.ERROR
        streamState is ChatStreamState.Thinking -> AiOrbState.THINKING
        streamState is ChatStreamState.Streaming -> AiOrbState.GENERATING
        isVoiceRecording -> AiOrbState.SPEAKING
        else -> AiOrbState.IDLE
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Screen 3 Reference Header: Multi-state AI Orb + Robot Avatar + SMP AI Studio + Voice Call + More
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                    }
                    Box(contentAlignment = Alignment.Center) {
                        AiStatusOrb(state = orbState, size = 40.dp)
                        CuteAiRobotIllustration(size = 28.dp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SMP AI Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(StatusSuccess)
                        )
                        Text(
                            text = "${activeProvider?.displayName ?: "Provider"} • ${activeModel?.displayName ?: activeProvider?.defaultModelId?.ifBlank { "Select Model" } ?: "Select Model"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clickable(onClick = onOpenModelSelector)
                                .testTag("chat_model_selector_pill")
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onNavigateRoute("voice_studio") },
                    modifier = Modifier.testTag("chat_voice_studio_button")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = "Open Voice Studio")
                }
                IconButton(
                    onClick = { showHistorySheet = true },
                    modifier = Modifier.testTag("chat_history_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search conversations")
                }
                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("chat_more_menu")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options")
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("New Chat") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.startNewChat()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Select Model / Provider") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onOpenModelSelector()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Model Explorer") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onNavigateRoute("model_explorer")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("AI Providers & Gateways") },
                            leadingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onNavigateRoute("providers")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add AI Gateway") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onNavigateRoute("add_gateway")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Conversation") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                val shareText = messages.joinToString("\n\n") {
                                    "${if (it.role == "user") "User" else "SMP AI"}:\n${it.content}"
                                }
                                if (shareText.isNotBlank()) {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Conversation"))
                                }
                            }
                        )
                    }
                }
            }
        }

        // Message Feed
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && streamState is ChatStreamState.Idle) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CuteAiRobotIllustration(size = 86.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "How can SMP AI help today?",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Connected to ${activeProvider?.displayName ?: "Google Gemini"} • ${activeModel?.displayName ?: "Gemini 4 Hydrogen"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    val starters = listOf(
                        "Create a beautiful nature wallpaper prompt",
                        "Explain Kotlin Coroutines & StateFlow cleanly",
                        "Audit my REST API security checklist"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        starters.forEach { starter ->
                            GlassStudioCard(
                                onClick = {
                                    if (activeProvider != null && activeModel != null) {
                                        viewModel.sendMessage(starter, activeProvider, activeModel.id, settings)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = starter,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.role == "user"
                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(if (animate) 220 else 0),
                                placementSpec = tween(if (animate) 220 else 0)
                            )
                        ) {
                            ChatBubbleItem(
                                message = msg,
                                userPhotoUrl = userPhotoUrl,
                                isLastAssistant = !isUser && msg.id == messages.lastOrNull { it.role == "assistant" }?.id,
                                onCopy = {
                                    view.performStudioHaptic(settings)
                                    clipboard.setText(AnnotatedString(msg.content))
                                    toastMsg = "Copied to clipboard"
                                },
                            onShare = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg.content)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Message"))
                            },
                            onEdit = {
                                editingMessage = msg
                                editDraft = msg.content
                            },
                            onRegenerate = {
                                if (activeProvider != null && activeModel != null) {
                                    viewModel.regenerateLastResponse(activeProvider, activeModel.id, settings)
                                }
                            },
                            onLike = {
                                view.performStudioHaptic(settings)
                                viewModel.setMessageFeedback(msg, "like")
                            },
                            onDislike = {
                                view.performStudioHaptic(settings)
                                viewModel.setMessageFeedback(msg, "dislike")
                            }
                        )
                        }
                    }

                    when (val st = streamState) {
                        is ChatStreamState.Thinking -> {
                            item(key = "thinking") {
                                GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                                    Box(modifier = Modifier.padding(14.dp)) {
                                        ThinkingIndicator(label = "${activeModel?.displayName ?: "SMP AI"} is typing...")
                                    }
                                }
                            }
                        }
                        is ChatStreamState.Streaming -> {
                            item(key = "streaming") {
                                GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = st.modelId,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent.gradientStart
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        MarkdownMessageView(markdown = st.partialText, isStreaming = true)
                                    }
                                }
                            }
                        }
                        is ChatStreamState.Error -> {
                            item(key = "error") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = st.message,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { viewModel.clearError() }) {
                                            Text("Dismiss")
                                        }
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Composer + Quick Action Chips (Screen 3 Style)
        Surface(
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (voiceStatusError != null) {
                    Text(
                        text = voiceStatusError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                if (attachedBitmap != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Image(
                            bitmap = attachedBitmap!!.asImageBitmap(),
                            contentDescription = "Attached media preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = attachmentLabel ?: "Attachment ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            attachedBitmap = null
                            attachmentLabel = null
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove attachment")
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            modifier = Modifier.testTag("chat_attach_image_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Attach image, camera photo, or PDF")
                        }
                        DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Photo Gallery") },
                                leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null) },
                                onClick = {
                                    showAttachMenu = false
                                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Camera Photo") },
                                leadingIcon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null) },
                                onClick = {
                                    showAttachMenu = false
                                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                                    val photoFile = File(dir, "cam_${System.currentTimeMillis()}.jpg")
                                    pendingCameraFile = photoFile
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                                    cameraLauncher.launch(uri)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("PDF Document") },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showAttachMenu = false
                                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inputPrompt,
                        onValueChange = { inputPrompt = it },
                        placeholder = { Text("Ask anything...") },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SmpNeonPurple,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (isVoiceRecording) {
                                        speechRecognizer?.stopListening()
                                        isVoiceRecording = false
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) startChatDictation()
                                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isVoiceRecording) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = "Voice input",
                                    tint = if (isVoiceRecording) MaterialTheme.colorScheme.error else accent.gradientStart
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_prompt_input")
                    )

                    if (isGenerating) {
                        Surface(
                            onClick = {
                                view.performStudioHaptic(settings, strong = true)
                                viewModel.stopGeneration()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error,
                            contentColor = Color.White,
                            modifier = Modifier.size(48.dp).testTag("chat_stop_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Stop generation", tint = Color.White)
                            }
                        }
                    } else {
                        val canSend = (inputPrompt.isNotBlank() || attachedBitmap != null) && activeProvider != null && activeModel != null
                        val sendGlowPhase = rememberConditionalInfinitePhase(
                            enabled = animate && canSend,
                            durationMillis = 1600,
                            label = "chat_send_glow"
                        )
                        Surface(
                            onClick = {
                                if (canSend) {
                                    view.performStudioHaptic(settings)
                                    val prompt = if (attachmentLabel?.startsWith("PDF") == true && inputPrompt.isBlank()) {
                                        "Summarize and extract key insights from this $attachmentLabel."
                                    } else {
                                        inputPrompt
                                    }
                                    val bmp = attachedBitmap
                                    inputPrompt = ""
                                    attachedBitmap = null
                                    attachmentLabel = null
                                    viewModel.sendMessage(
                                        prompt = prompt,
                                        provider = activeProvider!!,
                                        modelId = activeModel!!.id,
                                        settings = settings,
                                        attachmentBitmap = bmp
                                    )
                                }
                            },
                            shape = CircleShape,
                            color = Color.Transparent,
                            contentColor = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .drawBehind {
                                    if (canSend) {
                                        val pulse = 0.25f + 0.18f * kotlin.math.sin(sendGlowPhase.value)
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                listOf(
                                                    SmpNeonPurple.copy(alpha = (pulse * accent.neonIntensity).coerceAtMost(0.65f)),
                                                    Color.Transparent
                                                )
                                            ),
                                            radius = size.maxDimension * 0.72f
                                        )
                                    }
                                }
                                .clip(CircleShape)
                                .background(
                                    if (canSend) Brush.linearGradient(listOf(SmpElectricBlue, SmpNeonPurple, SmpNeonPink))
                                    else Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
                                )
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Bottom quick Studio chips matching Screen 3
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { onNavigateRoute("image_studio") },
                        leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Image") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onNavigateRoute("video_studio") },
                        leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Video") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onNavigateRoute("ai_tools") },
                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Research & Tools") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenModelSelector,
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(activeProvider?.displayName?.substringBefore(" ") ?: "Provider") }
                    )
                    if (onToggleStreaming != null) {
                        FilterChip(
                            selected = settings.streamingEnabled,
                            onClick = { onToggleStreaming(!settings.streamingEnabled) },
                            label = { Text(if (settings.streamingEnabled) "Stream: ON" else "Stream: OFF") },
                            modifier = Modifier.testTag("chat_streaming_chip")
                        )
                    }
                }
            }
        }
        }

        StudioAnimatedToast(
            message = toastMsg,
            tone = ToastTone.SUCCESS,
            onDismiss = { toastMsg = null },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    // Conversations Search & Management Sheet
    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text("Conversations", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Search chats...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                val filtered = conversations.filter {
                    searchQuery.isBlank() ||
                        it.title.contains(searchQuery, ignoreCase = true) ||
                        it.lastMessagePreview.contains(searchQuery, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { conv ->
                        GlassStudioCard(
                            highlightBorder = conv.id == activeConvId,
                            onClick = {
                                viewModel.selectConversation(conv.id)
                                showHistorySheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${conv.messageCount} msgs • ${conv.modelId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleFavorite(conv.id) }) {
                                    Icon(
                                        Icons.Rounded.Favorite,
                                        contentDescription = "Favorite",
                                        tint = if (conv.favorite) SmpNeonPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { viewModel.togglePin(conv.id) }) {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = "Pin",
                                        tint = if (conv.pinned) accent.gradientStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = {
                                    renamingConv = conv
                                    renameDraft = conv.title
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingMessage != null) {
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit & Resend") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = editingMessage
                        editingMessage = null
                        if (target != null && activeProvider != null && activeModel != null) {
                            viewModel.editAndResend(target, editDraft, activeProvider, activeModel.id, settings)
                        }
                    }
                ) { Text("Resend") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            }
        )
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
                TextButton(onClick = {
                    val target = renamingConv
                    renamingConv = null
                    if (target != null) viewModel.renameConversation(target.id, renameDraft)
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatBubbleItem(
    message: DecryptedMessage,
    userPhotoUrl: String?,
    isLastAssistant: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit
) {
    val isUser = message.role == "user"
    val accent = LocalStudioAccent.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 290.dp)
                        .clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                        .background(Brush.linearGradient(listOf(SmpNeonPurple, SmpElectricBlue)))
                        .padding(14.dp)
                ) {
                    Column {
                        if (!message.attachmentPath.isNullOrBlank() && File(message.attachmentPath).exists()) {
                            AsyncImage(
                                model = File(message.attachmentPath),
                                contentDescription = "User attachment",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                    }
                }
                CreatorAnimeAvatar(photoUrl = userPhotoUrl, size = 28.dp)
            }
            Row(horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy prompt", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit and resend", modifier = Modifier.size(16.dp))
                }
            }
        } else {
            GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CuteAiRobotIllustration(size = 24.dp)
                        Text(
                            text = message.modelId,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.gradientStart
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    MarkdownMessageView(markdown = message.content)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row {
                            IconButton(onClick = onCopy) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy response", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onShare) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share response", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onLike) {
                                Icon(
                                    Icons.Rounded.ThumbUp,
                                    contentDescription = "Like",
                                    tint = if (message.feedback == "like") accent.gradientStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = onDislike) {
                                Icon(
                                    Icons.Rounded.ThumbDown,
                                    contentDescription = "Dislike",
                                    tint = if (message.feedback == "dislike") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (isLastAssistant) {
                            IconButton(onClick = onRegenerate) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
