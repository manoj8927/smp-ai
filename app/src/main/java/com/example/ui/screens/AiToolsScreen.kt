package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ui.components.CuteAiRobotIllustration
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.GradientNeonButton
import com.example.ui.components.MarkdownMessageView
import com.example.ui.components.ThinkingIndicator
import com.example.ui.components.performStudioHaptic
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.TileAmberStart
import com.example.ui.theme.TileBlueStart
import com.example.ui.theme.TileCyanStart
import com.example.ui.theme.TileGreenStart
import com.example.ui.theme.TilePinkStart
import com.example.ui.theme.TilePurpleStart
import com.example.viewmodel.StudiosViewModel
import com.example.viewmodel.ToolRunState
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch

private enum class ToolCategory(val label: String) {
    ALL("All"),
    PRODUCTIVITY("Productivity"),
    CREATIVE("Creative"),
    UTILITIES("Utilities")
}

private enum class StudioToolSpec(
    val title: String,
    val subtitle: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val tileColor: Color,
    val systemPrompt: String,
    val placeholder: String
) {
    SUMMARIZE(
        title = "Summarize\nText",
        subtitle = "Concise executive & bullet summaries",
        category = ToolCategory.PRODUCTIVITY,
        icon = Icons.Rounded.Summarize,
        tileColor = TileBlueStart,
        systemPrompt = "Summarize the text clearly with key takeaways, bullet points, and action items.",
        placeholder = "Paste an article, transcript, or long notes to summarize..."
    ),
    GRAMMAR_CHECK(
        title = "Grammar\nCheck",
        subtitle = "Fix grammar, spelling & polish tone",
        category = ToolCategory.PRODUCTIVITY,
        icon = Icons.Rounded.Spellcheck,
        tileColor = TilePurpleStart,
        systemPrompt = "Correct all grammar, punctuation, and clarity issues in the text. Show the polished version first, followed by concise bullet points explaining key fixes.",
        placeholder = "Paste an email, essay, or paragraph to proofread..."
    ),
    CODE_HELPER(
        title = "Code\nHelper",
        subtitle = "Write, refactor & debug clean code",
        category = ToolCategory.PRODUCTIVITY,
        icon = Icons.Rounded.Code,
        tileColor = TileGreenStart,
        systemPrompt = "You are a principal software architect. Provide clean, production-grade code with explanations inside markdown code blocks.",
        placeholder = "Describe a feature, paste an error trace, or code to refactor..."
    ),
    NOTE_MAKER(
        title = "Note\nMaker",
        subtitle = "Turn rough ideas into structured study notes",
        category = ToolCategory.PRODUCTIVITY,
        icon = Icons.Rounded.NoteAlt,
        tileColor = TileAmberStart,
        systemPrompt = "Convert the user's input into well-structured markdown notes with headings, key concepts, and quick review points.",
        placeholder = "Enter lecture notes, meeting ideas, or topics..."
    ),
    QR_GENERATOR(
        title = "QR\nGenerator",
        subtitle = "Create instant scannable QR codes",
        category = ToolCategory.CREATIVE,
        icon = Icons.Rounded.QrCode2,
        tileColor = SmpNeonPink,
        systemPrompt = "",
        placeholder = "Enter URL, Wi-Fi info, or text to encode as QR..."
    ),
    IMAGE_TOOLS(
        title = "Image\nTools",
        subtitle = "Rotate, filter & run AI Vision analysis",
        category = ToolCategory.CREATIVE,
        icon = Icons.Rounded.Image,
        tileColor = TileCyanStart,
        systemPrompt = "Analyze this image thoroughly: describe subjects, extract any text/OCR, and suggest improvements.",
        placeholder = "Optional question for AI Vision analysis..."
    ),
    WRITING_ASSISTANT(
        title = "Writing\nAssistant",
        subtitle = "Essays, blogs, emails & social copy",
        category = ToolCategory.CREATIVE,
        icon = Icons.Rounded.EditNote,
        tileColor = SmpNeonPurple,
        systemPrompt = "You are a creative professional writer. Draft engaging, well-paced content tailored to the requested topic and tone.",
        placeholder = "What would you like to write? Specify topic and tone..."
    ),
    TRANSLATE(
        title = "Translate",
        subtitle = "Accurate multilingual translation",
        category = ToolCategory.UTILITIES,
        icon = Icons.Rounded.Translate,
        tileColor = TileBlueStart,
        systemPrompt = "Translate accurately while preserving tone and meaning.",
        placeholder = "Enter text to translate..."
    ),
    PDF_TOOLS(
        title = "PDF\nTools",
        subtitle = "Inspect pages & summarize PDFs with AI",
        category = ToolCategory.UTILITIES,
        icon = Icons.Rounded.PictureAsPdf,
        tileColor = TilePinkStart,
        systemPrompt = "Inspect the rendered PDF document page carefully. Summarize its content, extract key tables/facts, and answer any user question.",
        placeholder = "Optional question about the selected PDF page..."
    ),
    MATH_SOLVER(
        title = "Math\nSolver",
        subtitle = "Step-by-step algebra, calculus & logic",
        category = ToolCategory.UTILITIES,
        icon = Icons.Rounded.Calculate,
        tileColor = TilePurpleStart,
        systemPrompt = "Solve the math problem step-by-step, verify each step clearly, and highlight the final answer.",
        placeholder = "Type an equation, word problem, or upload a photo of a math problem..."
    )
}

@Composable
fun AiToolsScreen(
    viewModel: StudiosViewModel,
    activeProvider: AiProvider?,
    activeModel: AiModelInfo?,
    onOpenDrawer: () -> Unit
) {
    val toolState by viewModel.toolState.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    var selectedCategory by remember { mutableStateOf(ToolCategory.ALL) }
    var activeTool by remember { mutableStateOf<StudioToolSpec?>(null) }

    var inputText by remember { mutableStateOf("") }
    var targetTranslateLang by remember { mutableStateOf("Hindi") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pdfTotalPages by remember { mutableIntStateOf(0) }
    var pdfPageIndex by remember { mutableIntStateOf(0) }
    var pdfUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = activeTool != null) {
        activeTool = null
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                selectedBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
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

    fun renderPdfPage(uri: android.net.Uri, pageIdx: Int) {
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pdfTotalPages = renderer.pageCount
                    if (renderer.pageCount > 0) {
                        val safeIdx = pageIdx.coerceIn(0, renderer.pageCount - 1)
                        pdfPageIndex = safeIdx
                        renderer.openPage(safeIdx).use { page ->
                            val w = (page.width * 1.5f).toInt().coerceIn(500, 1400)
                            val h = (page.height * 1.5f).toInt().coerceIn(650, 1900)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            selectedBitmap = bmp
                        }
                    }
                }
            }
        }.onFailure {
            actionFeedback = "Could not open PDF: ${it.localizedMessage}"
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pdfUri = uri
            renderPdfPage(uri, 0)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screen 8 Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeTool != null) {
                        IconButton(onClick = { activeTool = null }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to tools grid")
                        }
                    } else {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                        }
                    }
                    CuteAiRobotIllustration(size = 32.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = activeTool?.title?.replace("\n", " ") ?: "AI Tools",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeTool?.subtitle ?: "Productivity • Creative • Utilities",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.gradientStart
                        )
                    }
                }
            }
        }

        if (activeTool == null) {
            // Category Pills (All, Productivity, Creative, Utilities)
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                view.performStudioHaptic(settings)
                                selectedCategory = cat
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            // 3-Column Neon Grid matching Screen 8 Reference
            val visibleTools = StudioToolSpec.entries.filter {
                selectedCategory == ToolCategory.ALL || it.category == selectedCategory
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    visibleTools.chunked(3).forEach { rowTools ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTools.forEach { tool ->
                                GlassStudioCard(
                                    highlightBorder = true,
                                    cornerRadius = 18.dp,
                                    onClick = {
                                        view.performStudioHaptic(settings)
                                        actionFeedback = null
                                        activeTool = tool
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_tile_${tool.name.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(tool.tileColor, SmpNeonPurple)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = tool.icon,
                                                contentDescription = tool.title,
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Text(
                                            text = tool.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center,
                                            minLines = 2,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowTools.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else {
            val currentTool = activeTool!!

            // Dedicated Working Interface for the Selected Tool
            item {
                GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (currentTool) {
                            StudioToolSpec.QR_GENERATOR -> {
                                OutlinedTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    label = { Text("URL, Wi-Fi, or Text for QR") },
                                    placeholder = { Text(currentTool.placeholder) },
                                    minLines = 2,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_input")
                                )
                                GradientNeonButton(
                                    onClick = {
                                        view.performStudioHaptic(settings, strong = true)
                                        actionFeedback = null
                                        runCatching {
                                            qrBitmap = generateQrBitmap(inputText.trim(), 512)
                                        }.onFailure {
                                            actionFeedback = "QR generation failed: ${it.localizedMessage}"
                                        }
                                    },
                                    enabled = inputText.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_run_button")
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generate Scannable QR", fontWeight = FontWeight.Bold)
                                }

                                if (qrBitmap != null) {
                                    Image(
                                        bitmap = qrBitmap!!.asImageBitmap(),
                                        contentDescription = "Generated QR code",
                                        modifier = Modifier
                                            .size(220.dp)
                                            .align(Alignment.CenterHorizontally)
                                            .clip(RoundedCornerShape(16.dp))
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val res = viewModel.saveBitmapToGallery(qrBitmap!!, "QR_${inputText.take(20)}")
                                                    actionFeedback = if (res.isSuccess) "Saved QR to Pictures/SMP AI Studio" else "Save failed"
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save QR")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val uri = viewModel.createShareUri(qrBitmap!!)
                                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "image/png"
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(Intent.createChooser(intent, "Share QR Code"))
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Share")
                                        }
                                    }
                                }
                            }

                            StudioToolSpec.IMAGE_TOOLS -> {
                                OutlinedButton(
                                    onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (selectedBitmap == null) "Pick Image to Edit or Analyze" else "Change Image")
                                }
                                if (selectedBitmap != null) {
                                    Image(
                                        bitmap = selectedBitmap!!.asImageBitmap(),
                                        contentDescription = "Edited image preview",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 240.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = false,
                                            onClick = { selectedBitmap = rotateBitmap(selectedBitmap!!, 90f) },
                                            leadingIcon = { Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text("Rotate 90°") }
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = { selectedBitmap = applyGrayscale(selectedBitmap!!) },
                                            label = { Text("Grayscale") }
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = { selectedBitmap = applySepia(selectedBitmap!!) },
                                            label = { Text("Sepia") }
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                scope.launch {
                                                    val res = viewModel.saveBitmapToGallery(selectedBitmap!!, "Edited_Image")
                                                    actionFeedback = if (res.isSuccess) "Saved edited image!" else "Save failed"
                                                }
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text("Save") }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    placeholder = { Text(currentTool.placeholder) },
                                    minLines = 2,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_input")
                                )
                                GradientNeonButton(
                                    onClick = {
                                        if (activeProvider != null && activeModel != null) {
                                            viewModel.runAiTool(
                                                provider = activeProvider,
                                                modelId = activeModel.id,
                                                systemInstruction = currentTool.systemPrompt,
                                                userInput = inputText.ifBlank { "Analyze this image in detail." },
                                                imageBitmap = selectedBitmap
                                            )
                                        }
                                    },
                                    enabled = selectedBitmap != null && activeProvider != null,
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_run_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Analyze with AI Vision", fontWeight = FontWeight.Bold)
                                }
                            }

                            StudioToolSpec.PDF_TOOLS -> {
                                OutlinedButton(
                                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (pdfUri == null) "Select PDF Document" else "Change PDF ($pdfTotalPages pages)")
                                }
                                if (pdfUri != null && selectedBitmap != null) {
                                    Image(
                                        bitmap = selectedBitmap!!.asImageBitmap(),
                                        contentDescription = "PDF page preview",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 220.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    if (pdfTotalPages > 1) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = { renderPdfPage(pdfUri!!, pdfPageIndex - 1) },
                                                enabled = pdfPageIndex > 0
                                            ) { Text("Prev Page") }
                                            Text("Page ${pdfPageIndex + 1} / $pdfTotalPages", style = MaterialTheme.typography.labelLarge)
                                            OutlinedButton(
                                                onClick = { renderPdfPage(pdfUri!!, pdfPageIndex + 1) },
                                                enabled = pdfPageIndex < pdfTotalPages - 1
                                            ) { Text("Next Page") }
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    placeholder = { Text(currentTool.placeholder) },
                                    minLines = 2,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_input")
                                )
                                GradientNeonButton(
                                    onClick = {
                                        if (activeProvider != null && activeModel != null) {
                                            viewModel.runAiTool(
                                                provider = activeProvider,
                                                modelId = activeModel.id,
                                                systemInstruction = currentTool.systemPrompt,
                                                userInput = inputText.ifBlank { "Summarize page ${pdfPageIndex + 1} of this PDF and extract key data." },
                                                imageBitmap = selectedBitmap
                                            )
                                        }
                                    },
                                    enabled = selectedBitmap != null && activeProvider != null,
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_run_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Analyze PDF Page with AI", fontWeight = FontWeight.Bold)
                                }
                            }

                            else -> {
                                if (currentTool == StudioToolSpec.TRANSLATE) {
                                    Text("Target Language", style = MaterialTheme.typography.labelLarge)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("Hindi", "Bengali", "Spanish", "French", "German", "Japanese", "Arabic", "English").forEach { lang ->
                                            FilterChip(
                                                selected = targetTranslateLang == lang,
                                                onClick = { targetTranslateLang = lang },
                                                label = { Text(lang) }
                                            )
                                        }
                                    }
                                }
                                if (currentTool == StudioToolSpec.MATH_SOLVER) {
                                    OutlinedButton(
                                        onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.Image, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (selectedBitmap == null) "Attach Math Photo (Optional)" else "Photo Attached")
                                    }
                                }
                                OutlinedTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    placeholder = { Text(currentTool.placeholder) },
                                    minLines = 3,
                                    maxLines = 7,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_input")
                                )
                                GradientNeonButton(
                                    onClick = {
                                        view.performStudioHaptic(settings, strong = true)
                                        if (activeProvider != null && activeModel != null) {
                                            val sys = if (currentTool == StudioToolSpec.TRANSLATE) {
                                                "Translate the user's text naturally into $targetTranslateLang. Provide the translation first and brief pronunciation/notes if helpful."
                                            } else currentTool.systemPrompt
                                            viewModel.runAiTool(
                                                provider = activeProvider,
                                                modelId = activeModel.id,
                                                systemInstruction = sys,
                                                userInput = inputText,
                                                imageBitmap = if (currentTool == StudioToolSpec.MATH_SOLVER) selectedBitmap else null
                                            )
                                        }
                                    },
                                    enabled = (inputText.isNotBlank() || (currentTool == StudioToolSpec.MATH_SOLVER && selectedBitmap != null)) && activeProvider != null,
                                    modifier = Modifier.fillMaxWidth().testTag("ai_tools_run_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Run ${currentTool.title.replace("\n", " ")}", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (actionFeedback != null) {
                            Text(actionFeedback!!, style = MaterialTheme.typography.bodySmall, color = accent.gradientStart)
                        }
                    }
                }
            }

            // Streaming / Completed AI Tool Output
            item {
                when (val st = toolState) {
                    is ToolRunState.Idle -> Unit
                    is ToolRunState.Loading -> {
                        GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                            Box(modifier = Modifier.padding(16.dp)) {
                                ThinkingIndicator(label = "Running ${currentTool.title.replace("\n", " ")}...")
                            }
                        }
                    }
                    is ToolRunState.Streaming -> {
                        GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                MarkdownMessageView(markdown = st.text, isStreaming = true)
                            }
                        }
                    }
                    is ToolRunState.Success -> {
                        GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                MarkdownMessageView(markdown = st.text)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(st.text)) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy")
                                    }
                                    OutlinedButton(onClick = {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, st.text)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Tool Output"))
                                    }) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                    if (currentTool == StudioToolSpec.NOTE_MAKER) {
                                        OutlinedButton(onClick = {
                                            viewModel.addMemory(
                                                title = inputText.lineSequence().firstOrNull()?.take(36).orEmpty().ifBlank { "AI Note" },
                                                content = st.text.take(600),
                                                category = "Note"
                                            )
                                            actionFeedback = "Saved note to AI Memory Vault!"
                                        }) {
                                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is ToolRunState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(st.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
            bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
        }
    }
    return bmp
}

private fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun applyGrayscale(source: Bitmap): Bitmap {
    val bmp = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint().apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    }
    canvas.drawBitmap(source, 0f, 0f, paint)
    return bmp
}

private fun applySepia(source: Bitmap): Bitmap {
    val bmp = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cm = ColorMatrix().apply {
        setSaturation(0f)
        val sepia = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, 35f,
                0f, 0.95f, 0f, 0f, 18f,
                0f, 0f, 0.78f, 0f, -15f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        postConcat(sepia)
    }
    val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
    canvas.drawBitmap(source, 0f, 0f, paint)
    return bmp
}
