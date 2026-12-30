package com.example.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiProvider
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.GradientNeonButton
import com.example.ui.components.ThinkingIndicator
import com.example.ui.components.performStudioHaptic
import com.example.ui.components.rememberConditionalInfinitePhase
import com.example.ui.components.shouldAnimate
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.viewmodel.StudiosViewModel
import com.example.viewmodel.VideoStudioState

@Composable
fun VideoStudioScreen(
    viewModel: StudiosViewModel,
    providers: List<AiProvider>,
    onOpenDrawer: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenHistory: () -> Unit = {}
) {
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val history by viewModel.videoHistory.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    val view = LocalView.current

    val videoModels = remember(providers) {
        providers.filter { it.supportsVideoGen }.flatMap { p ->
            p.models.filter { it.supportsVideoGen }.map { p to it }
        }
    }
    var selectedPair by remember(videoModels) { mutableStateOf(videoModels.firstOrNull()) }
    var isImageToVideoMode by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    var aspectRatio by remember { mutableStateOf("9:16") }
    var durationSec by remember { mutableIntStateOf(10) }
    var startFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var downloadMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                startFrameBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screen 5 Header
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
                        Text("Video Generator", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Real AI Video Synthesis",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart
                        )
                    }
                }
                IconButton(onClick = onOpenProviders) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Configure video providers")
                }
            }
        }

        // Mode Switcher: Text to Video | Image to Video
        item {
            GlassStudioCard(cornerRadius = 50.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { isImageToVideoMode = false },
                        shape = RoundedCornerShape(50),
                        color = if (!isImageToVideoMode) SmpNeonPurple else Color.Transparent,
                        contentColor = if (!isImageToVideoMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "Text to Video",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (!isImageToVideoMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        onClick = { isImageToVideoMode = true },
                        shape = RoundedCornerShape(50),
                        color = if (isImageToVideoMode) SmpNeonPurple else Color.Transparent,
                        contentColor = if (isImageToVideoMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "Image to Video",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isImageToVideoMode) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (videoModels.isEmpty()) {
            item {
                GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Configure Video API Provider", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "SMP AI Studio never shows fake or simulated video results. Add your OpenAI (Sora-enabled) or Custom Video endpoint key in AI Providers to unlock real video generation.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GradientNeonButton(onClick = onOpenProviders, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Tune, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open AI Providers", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            val activeProvider = selectedPair?.first
            val activeModel = selectedPair?.second
            val maxProviderDuration = (activeModel?.maxVideoDurationSec ?: 12).coerceIn(5, 60)

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    videoModels.forEach { pair ->
                        val isSel = selectedPair?.second?.id == pair.second.id && selectedPair?.first?.id == pair.first.id
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                view.performStudioHaptic(settings)
                                selectedPair = pair
                            },
                            label = { Text("${pair.second.displayName} (${pair.first.displayName})") }
                        )
                    }
                }
            }

            item {
                GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (activeProvider != null && !activeProvider.hasApiKey && activeProvider.type.requiresApiKey) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = accent.gradientStart.copy(alpha = 0.14f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Add API key for ${activeProvider.displayName} to submit real video jobs.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(onClick = onOpenProviders) { Text("Add Key") }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text("Describe your video...") },
                            placeholder = { Text("e.g. a glowing neon forest waterfall in cinematic 4K") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SmpNeonPurple,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("video_studio_prompt")
                        )

                        if (isImageToVideoMode) {
                            val supportsI2V = activeProvider?.supportsImageToVideo == true && activeModel?.supportsImageToVideo == true
                            if (!supportsI2V) {
                                Text(
                                    text = "${activeProvider?.displayName ?: "Selected provider"} does not support Image-to-Video for this model.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = {
                                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (startFrameBitmap == null) "Pick Keyframe Image" else "Change Keyframe")
                                    }
                                    if (startFrameBitmap != null) {
                                        IconButton(onClick = { startFrameBitmap = null }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove keyframe")
                                        }
                                    }
                                }
                                if (startFrameBitmap != null) {
                                    Image(
                                        bitmap = startFrameBitmap!!.asImageBitmap(),
                                        contentDescription = "Video keyframe",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }
                            }
                        }

                        // Duration pills matching Screen 5: 5s, 10s, 15s, 30s, 60s
                        Text(
                            text = "Duration (Provider max: ${maxProviderDuration}s):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(5, 10, 15, 30, 60).forEach { sec ->
                                val supported = sec <= maxProviderDuration
                                FilterChip(
                                    selected = durationSec == sec,
                                    enabled = supported,
                                    onClick = {
                                        view.performStudioHaptic(settings)
                                        durationSec = sec
                                    },
                                    label = { Text("${sec}s") }
                                )
                            }
                        }

                        // Aspect Ratio pills matching Screen 5: 9:16, 16:9, 1:1
                        Text("Aspect Ratio:", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("9:16", "16:9", "1:1").forEach { ratio ->
                                FilterChip(
                                    selected = aspectRatio == ratio,
                                    onClick = {
                                        view.performStudioHaptic(settings)
                                        aspectRatio = ratio
                                    },
                                    label = { Text(ratio) }
                                )
                            }
                        }

                        GradientNeonButton(
                            onClick = {
                                view.performStudioHaptic(settings, strong = true)
                                downloadMsg = null
                                if (activeProvider != null && activeModel != null) {
                                    viewModel.generateVideo(
                                        provider = activeProvider,
                                        modelId = activeModel.id,
                                        prompt = prompt,
                                        aspectRatio = aspectRatio,
                                        durationSec = durationSec.coerceAtMost(maxProviderDuration),
                                        sourceImage = if (isImageToVideoMode) startFrameBitmap else null
                                    )
                                }
                            },
                            enabled = prompt.isNotBlank() && videoState !is VideoStudioState.Loading &&
                                (!isImageToVideoMode || startFrameBitmap != null),
                            colors = listOf(SmpNeonPurple, SmpElectricBlue, SmpNeonPink),
                            modifier = Modifier.fillMaxWidth().testTag("video_studio_generate_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Create Video ✨", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Video Status & Real Playback with Animated Loading & Preview Transition
        item {
            val animate = shouldAnimate(settings)
            val loadingPhase = rememberConditionalInfinitePhase(
                enabled = animate && videoState is VideoStudioState.Loading,
                durationMillis = 1600,
                targetValue = 1f,
                label = "video_progress"
            )

            AnimatedContent(
                targetState = videoState,
                transitionSpec = {
                    (fadeIn(tween(if (animate) 280 else 0)) + scaleIn(initialScale = 0.94f)) togetherWith
                        fadeOut(tween(if (animate) 180 else 0))
                },
                label = "video_state_anim"
            ) { st ->
                when (st) {
                    is VideoStudioState.Idle -> Unit
                    is VideoStudioState.Loading -> {
                        GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            rotate(degrees = loadingPhase.value * 360f) {
                                                drawArc(
                                                    brush = Brush.sweepGradient(listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink, SmpGlowCyan)),
                                                    startAngle = 0f,
                                                    sweepAngle = 270f,
                                                    useCenter = false,
                                                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                                                )
                                            }
                                        }
                                    }
                                    ThinkingIndicator(label = st.statusText)
                                }
                                // Moving Neon Gradient Progress Bar
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                ) {
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.12f),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                    val barW = size.width * 0.42f
                                    val x = (size.width + barW) * loadingPhase.value - barW
                                    drawRoundRect(
                                        brush = Brush.horizontalGradient(
                                            listOf(SmpGlowCyan, SmpElectricBlue, SmpNeonPurple, SmpNeonPink),
                                            startX = x,
                                            endX = x + barW
                                        ),
                                        topLeft = Offset(x, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                }
                            }
                        }
                    }
                    is VideoStudioState.Success -> {
                        var isPlaying by remember(st.videoUrl) { mutableStateOf(true) }
                        var videoViewRef by remember(st.videoUrl) { mutableStateOf<VideoView?>(null) }

                        GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(14.dp))
                                ) {
                                    AndroidView(
                                        factory = { ctx ->
                                            VideoView(ctx).apply {
                                                val controller = MediaController(ctx)
                                                controller.setAnchorView(this)
                                                setMediaController(controller)
                                                setVideoURI(Uri.parse(st.videoUrl))
                                                setOnPreparedListener { mp ->
                                                    mp.isLooping = true
                                                    start()
                                                    isPlaying = true
                                                }
                                                videoViewRef = this
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        onClick = {
                                            val vv = videoViewRef
                                            if (vv != null) {
                                                if (isPlaying) {
                                                    vv.pause()
                                                    isPlaying = false
                                                } else {
                                                    vv.start()
                                                    isPlaying = true
                                                }
                                            }
                                        },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.56f),
                                        contentColor = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Crossfade(targetState = isPlaying, label = "play_pause_morph") { playing ->
                                                Icon(
                                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (playing) "Pause video" else "Play video",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                            val req = DownloadManager.Request(Uri.parse(st.videoUrl))
                                                .setTitle("SMP AI Video")
                                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "SMP_AI_${System.currentTimeMillis()}.mp4")
                                            dm.enqueue(req)
                                            downloadMsg = "Downloading video to Movies folder..."
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, st.videoUrl)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Video Link"))
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Share")
                                    }
                                }
                                if (downloadMsg != null) {
                                    Text(downloadMsg!!, style = MaterialTheme.typography.bodySmall, color = accent.gradientStart)
                                }
                            }
                        }
                    }
                    is VideoStudioState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = st.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // "Your Videos" Gallery
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Your Videos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (history.isNotEmpty()) {
                    TextButton(onClick = onOpenHistory) { Text("See All >") }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = SmpNeonPurple, modifier = Modifier.size(30.dp))
                        Text(
                            "Your real generated videos will appear here once synthesized by a configured Video API.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    history.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                GlassStudioCard(
                                    enableTilt = true,
                                    onClick = {
                                        view.performStudioHaptic(settings)
                                        onOpenHistory()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(82.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Brush.linearGradient(listOf(SmpElectricBlue, SmpNeonPurple))),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = item.prompt,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.durationSec}s • ${item.aspectRatio}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent.gradientStart
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
