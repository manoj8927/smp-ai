package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ai.AiProvider
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.GradientNeonButton
import com.example.ui.components.ShimmerLoadingCard
import com.example.ui.components.SmpCrownLogo
import com.example.ui.components.StudioAnimatedToast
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
import com.example.ui.theme.TileAmberStart
import com.example.ui.theme.TileBlueStart
import com.example.ui.theme.TileGreenStart
import com.example.ui.theme.TilePinkStart
import com.example.ui.theme.TilePurpleStart
import com.example.viewmodel.ImageStudioState
import com.example.viewmodel.StudiosViewModel
import kotlinx.coroutines.launch
import java.io.File

private enum class ImageStyleOption(
    val label: String,
    val promptSuffix: String,
    val colorStart: Color,
    val colorEnd: Color
) {
    REALISTIC("Realistic", "photorealistic, ultra detailed 8k photography, natural lighting", TileBlueStart, SmpGlowCyan),
    ANIME("Anime", "vibrant anime illustration, crisp cel shading, studio quality art", TilePinkStart, SmpNeonPurple),
    THREE_D("3D", "3D Octane render, soft studio lighting, isometric depth, PBR materials", TilePurpleStart, SmpElectricBlue),
    ARTISTIC("Artistic", "expressive digital oil painting, rich brushstrokes, vivid palette", TileAmberStart, TilePinkStart),
    CINEMATIC("Cinematic", "anamorphic film still, dramatic lighting, volumetric atmosphere", TileGreenStart, SmpElectricBlue)
}

@Composable
fun ImageStudioScreen(
    viewModel: StudiosViewModel,
    providers: List<AiProvider>,
    onOpenDrawer: () -> Unit,
    onOpenProviders: () -> Unit
) {
    val imageState by viewModel.imageState.collectAsStateWithLifecycle()
    val history by viewModel.imageHistory.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    val imageModels = remember(providers) {
        providers.flatMap { p -> p.models.filter { it.supportsImageGen }.map { p to it } }
    }
    var selectedPair by remember(imageModels) { mutableStateOf(imageModels.firstOrNull()) }
    var prompt by remember { mutableStateOf("") }
    var negativePrompt by remember { mutableStateOf("") }
    var aspectRatio by remember { mutableStateOf("1:1") }
    var selectedStyle by remember { mutableStateOf<ImageStyleOption?>(ImageStyleOption.REALISTIC) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewFilePath by remember { mutableStateOf<String?>(null) }
    var previewTitle by remember { mutableStateOf("") }
    val animate = shouldAnimate(settings)
    val styleBorderPhase = rememberConditionalInfinitePhase(
        enabled = animate && selectedStyle != null,
        durationMillis = 2400,
        label = "style_border_flow"
    )

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                referenceBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        // Screen 4 Header with Crown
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
                    SmpCrownLogo(size = 28.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Image Generator", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Text-to-Image & Image-to-Image",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart
                        )
                    }
                }
            }
        }

        // Model Selector Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                imageModels.forEach { pair ->
                    val isSel = selectedPair?.second?.id == pair.second.id && selectedPair?.first?.id == pair.first.id
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            view.performStudioHaptic(settings)
                            selectedPair = pair
                        },
                        label = { Text(pair.second.displayName) }
                    )
                }
            }
        }

        // Prompt + Negative Prompt + Aspect Ratio + Generate CTA
        item {
            GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Describe your image...") },
                        placeholder = { Text("A beautiful sunset over the glowing ocean...") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SmpNeonPurple,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("image_studio_prompt")
                    )

                    OutlinedTextField(
                        value = negativePrompt,
                        onValueChange = { negativePrompt = it },
                        label = { Text("Negative Prompt (Optional)") },
                        placeholder = { Text("blur, low quality, distortion, watermark...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("1:1", "9:16", "16:9", "4:3").forEach { ratio ->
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (referenceBitmap == null) "Image-to-Image (Upload)" else "Change Reference")
                        }
                        if (referenceBitmap != null) {
                            IconButton(onClick = { referenceBitmap = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear reference image")
                            }
                        }
                    }

                    if (referenceBitmap != null) {
                        Image(
                            bitmap = referenceBitmap!!.asImageBitmap(),
                            contentDescription = "Reference image for editing",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 150.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    val pair = selectedPair
                    GradientNeonButton(
                        onClick = {
                            view.performStudioHaptic(settings, strong = true)
                            saveFeedback = null
                            if (pair != null) {
                                val styleSuffix = selectedStyle?.promptSuffix?.let { ", $it" }.orEmpty()
                                val negDirective = if (negativePrompt.isNotBlank()) " (Avoid: ${negativePrompt.trim()})" else ""
                                val composedPrompt = "${prompt.trim()}$styleSuffix$negDirective"
                                viewModel.generateImage(
                                    provider = pair.first,
                                    modelId = pair.second.id,
                                    prompt = composedPrompt,
                                    aspectRatio = aspectRatio,
                                    sourceImage = referenceBitmap
                                )
                            }
                        },
                        enabled = prompt.isNotBlank() && pair != null && imageState !is ImageStudioState.Loading,
                        modifier = Modifier.fillMaxWidth().testTag("image_studio_generate_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (referenceBitmap != null) "Remix Image ✨" else "Generate ✨",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Style Options Grid (Realistic, Anime, 3D, Artistic, Cinematic)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Style Options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ImageStyleOption.entries) { style ->
                        val selected = selectedStyle == style
                        val cardScale by animateFloatAsState(
                            targetValue = if (selected && animate) 1.07f else 1f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                            label = "style_scale"
                        )
                        val animatedBorderBrush = if (selected) {
                            val shift = kotlin.math.sin(styleBorderPhase.value) > 0f
                            Brush.linearGradient(
                                if (shift) listOf(SmpGlowCyan, SmpNeonPurple, SmpNeonPink)
                                else listOf(SmpNeonPink, SmpElectricBlue, SmpGlowCyan)
                            )
                        } else null

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(78.dp)
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    view.performStudioHaptic(settings)
                                    selectedStyle = if (selected) null else style
                                }
                                .padding(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(style.colorStart, style.colorEnd)))
                                    .then(
                                        if (animatedBorderBrush != null) {
                                            Modifier.border(2.5.dp, animatedBorderBrush, RoundedCornerShape(16.dp))
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = style.label.take(2).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) accent.gradientStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Generated Image Preview
        item {
            when (val st = imageState) {
                is ImageStudioState.Idle -> Unit
                is ImageStudioState.Loading -> {
                    ShimmerLoadingCard(height = 240.dp, label = "Synthesizing high-resolution artwork...")
                }
                is ImageStudioState.Success -> {
                    var revealed by remember(st.bitmap) { mutableStateOf(!animate) }
                    androidx.compose.runtime.LaunchedEffect(st.bitmap) { revealed = true }
                    AnimatedVisibility(
                        visible = revealed,
                        enter = scaleIn(
                            initialScale = 0.88f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                        ) + fadeIn(tween(if (animate) 300 else 0))
                    ) {
                        GlassStudioCard(
                            highlightBorder = true,
                            enableTilt = true,
                            onClick = {
                                previewBitmap = st.bitmap
                                previewFilePath = null
                                previewTitle = st.prompt
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Image(
                                    bitmap = st.bitmap.asImageBitmap(),
                                    contentDescription = st.prompt,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                                Text(
                                    text = "${st.modelId} • ${st.prompt} (Tap to expand)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val res = viewModel.saveBitmapToGallery(st.bitmap, st.prompt)
                                            saveFeedback = if (res.isSuccess) "Downloaded to Pictures/SMP AI Studio" else "Save failed: ${res.exceptionOrNull()?.message}"
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val uri = viewModel.createShareUri(st.bitmap)
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "image/png"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Generated Image"))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share")
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(st.prompt))
                                        saveFeedback = "Prompt copied!"
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                            }
                            if (saveFeedback != null) {
                                Text(saveFeedback!!, style = MaterialTheme.typography.bodySmall, color = accent.gradientStart)
                            }
                        }
                    }
                    }
                }
                is ImageStudioState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(onClick = onOpenProviders) { Text("Check AI Providers") }
                        }
                    }
                }
            }
        }

        // Generation History
        if (history.isNotEmpty()) {
            item {
                Text("Generation History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(history, key = { it.id }) { item ->
                        GlassStudioCard(
                            enableTilt = true,
                            onClick = {
                                if (!item.localFilePath.isNullOrBlank() && File(item.localFilePath).exists()) {
                                    previewBitmap = null
                                    previewFilePath = item.localFilePath
                                    previewTitle = item.prompt
                                }
                            },
                            modifier = Modifier.width(164.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                if (!item.localFilePath.isNullOrBlank() && File(item.localFilePath).exists()) {
                                    AsyncImage(
                                        model = File(item.localFilePath),
                                        contentDescription = item.prompt,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { viewModel.toggleFavoriteMedia(item.id) }) {
                                        Icon(
                                            Icons.Rounded.Favorite,
                                            contentDescription = "Favorite image",
                                            tint = if (item.favorite) SmpNeonPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = item.modelId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent.gradientStart,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

        StudioAnimatedToast(
            message = saveFeedback,
            tone = if (saveFeedback?.contains("failed", ignoreCase = true) == true) ToastTone.ERROR else ToastTone.SUCCESS,
            onDismiss = { saveFeedback = null },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (previewBitmap != null || previewFilePath != null) {
            Dialog(
                onDismissRequest = {
                    previewBitmap = null
                    previewFilePath = null
                },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                var zoomVisible by remember { mutableStateOf(false) }
                androidx.compose.runtime.LaunchedEffect(Unit) { zoomVisible = true }
                AnimatedVisibility(
                    visible = zoomVisible,
                    enter = scaleIn(
                        initialScale = 0.80f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(tween(240)),
                    exit = scaleOut(targetScale = 0.85f) + fadeOut(tween(180))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.94f))
                            .clickable {
                                previewBitmap = null
                                previewFilePath = null
                            }
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap!!.asImageBitmap(),
                                    contentDescription = previewTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .clip(RoundedCornerShape(22.dp))
                                )
                            } else if (previewFilePath != null) {
                                AsyncImage(
                                    model = File(previewFilePath!!),
                                    contentDescription = previewTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .clip(RoundedCornerShape(22.dp))
                                )
                            }
                            if (previewTitle.isNotBlank()) {
                                Text(
                                    text = previewTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(onClick = {
                                previewBitmap = null
                                previewFilePath = null
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text("Close Preview", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
