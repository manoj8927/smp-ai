package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiModelInfo
import com.example.ai.AiProvider
import com.example.ui.components.GlassStudioCard
import com.example.ui.components.GradientNeonButton
import com.example.ui.components.ThinkingIndicator
import com.example.ui.components.VoiceWaveformCanvas
import com.example.ui.components.performStudioHaptic
import com.example.ui.components.rememberConditionalInfinitePhase
import com.example.ui.components.shouldAnimate
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import com.example.ui.theme.SmpElectricBlue
import com.example.ui.theme.SmpGlowCyan
import com.example.ui.theme.SmpNeonPink
import com.example.ui.theme.SmpNeonPurple
import com.example.ui.theme.TileGreenStart
import com.example.viewmodel.StudiosViewModel
import com.example.viewmodel.ToolRunState
import java.io.File
import java.util.Locale

private val VOICE_LANGUAGES = listOf(
    "en-US" to "English (US)",
    "hi-IN" to "Hindi (IN)",
    "bn-IN" to "Bengali (IN)",
    "es-ES" to "Spanish",
    "fr-FR" to "French",
    "de-DE" to "German",
    "ja-JP" to "Japanese"
)

private enum class VoiceStudioMode(val title: String, val icon: ImageVector) {
    VOICE_CHAT("Voice Chat", Icons.Rounded.RecordVoiceOver),
    VOICE_TRANSLATE("Voice Translate", Icons.Rounded.Translate),
    TEXT_TO_SPEECH("Text to Speech", Icons.Rounded.PlayArrow),
    SPEECH_TO_TEXT("Speech to Text", Icons.Rounded.Mic)
}

@Composable
fun VoiceStudioScreen(
    viewModel: StudiosViewModel,
    activeProvider: AiProvider?,
    activeModel: AiModelInfo?,
    onOpenDrawer: () -> Unit
) {
    val replyState by viewModel.voiceReplyState.collectAsStateWithLifecycle()
    val settings = LocalStudioSettings.current
    val accent = LocalStudioAccent.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    val animate = shouldAnimate(settings)

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var activeMode by remember { mutableStateOf(VoiceStudioMode.VOICE_CHAT) }
    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0.14f) }
    var transcript by remember { mutableStateOf("") }
    var statusError by remember { mutableStateOf<String?>(null) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    var selectedLang by remember(settings.voiceLanguageTag) { mutableStateOf(settings.voiceLanguageTag) }
    var targetTranslateLang by remember { mutableStateOf("hi-IN") }
    var speechRate by remember(settings.voiceSpeechRate) { mutableFloatStateOf(settings.voiceSpeechRate) }
    var speechPitch by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { isSpeaking = true }
                    override fun onDone(utteranceId: String?) {
                        isSpeaking = false
                        if (utteranceId?.startsWith("smp_export_") == true) {
                            exportStatus = "Audio exported successfully (.wav)"
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { isSpeaking = false }
                })
            }
        }
        instance
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
            tts.stop()
            tts.shutdown()
        }
    }

    fun speakOut(text: String, langTag: String = selectedLang) {
        if (!ttsReady || text.isBlank()) return
        tts.language = Locale.forLanguageTag(langTag)
        tts.setSpeechRate(speechRate)
        tts.setPitch(speechPitch)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "smp_voice_${System.currentTimeMillis()}")
    }

    fun exportWavAndShare(text: String, langTag: String = selectedLang) {
        if (!ttsReady || text.isBlank()) return
        val dir = File(context.cacheDir, "audio").apply { mkdirs() }
        val outFile = File(dir, "smp_voice_${System.currentTimeMillis()}.wav")
        tts.language = Locale.forLanguageTag(langTag)
        tts.setSpeechRate(speechRate)
        tts.setPitch(speechPitch)
        val res = tts.synthesizeToFile(text, null, outFile, "smp_export_${System.currentTimeMillis()}")
        if (res == TextToSpeech.SUCCESS) {
            exportStatus = "Generating WAV audio..."
            val uri = viewModel.createShareUriForFile(outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/wav"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Save / Share Audio (.wav)"))
        } else {
            exportStatus = "Audio export unavailable for this TTS engine."
        }
    }

    fun processTranscriptForMode(spoken: String) {
        if (activeProvider == null || activeModel == null) return
        when (activeMode) {
            VoiceStudioMode.VOICE_CHAT -> {
                viewModel.askVoiceAssistant(activeProvider, activeModel.id, spoken) { reply ->
                    speakOut(reply, selectedLang)
                }
            }
            VoiceStudioMode.VOICE_TRANSLATE -> {
                val targetName = VOICE_LANGUAGES.firstOrNull { it.first == targetTranslateLang }?.second ?: targetTranslateLang
                val translatePrompt = "Translate the following phrase naturally into $targetName and output ONLY the translated text ready to be spoken aloud:\n$spoken"
                viewModel.askVoiceAssistant(activeProvider, activeModel.id, translatePrompt) { reply ->
                    speakOut(reply, targetTranslateLang)
                }
            }
            VoiceStudioMode.TEXT_TO_SPEECH -> speakOut(spoken, selectedLang)
            VoiceStudioMode.SPEECH_TO_TEXT -> { /* Live transcript already captured */ }
        }
    }

    fun startListening() {
        val recognizer = speechRecognizer ?: run {
            statusError = "On-device SpeechRecognizer service is not available on this device."
            return
        }
        statusError = null
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0.18f, 1.0f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
                rmsLevel = 0.14f
            }
            override fun onError(error: Int) {
                isListening = false
                rmsLevel = 0.14f
                statusError = "Voice input stopped (code $error). Try speaking again or type below."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    transcript = spoken
                    processTranscriptForMode(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) transcript = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLang)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) startListening()
        else statusError = "Microphone permission is required for voice input."
    }

    val activeVoicePhase = rememberConditionalInfinitePhase(
        enabled = animate,
        durationMillis = if (isListening || isSpeaking) 1300 else 2800,
        targetValue = 1f,
        label = "voice_orb_wave"
    )
    val orbStartColor by animateColorAsState(
        targetValue = when {
            isListening -> SmpGlowCyan
            isSpeaking -> TileGreenStart
            else -> SmpElectricBlue
        },
        animationSpec = tween(280),
        label = "voice_orb_start"
    )
    val orbEndColor by animateColorAsState(
        targetValue = when {
            isListening -> SmpElectricBlue
            isSpeaking -> SmpNeonPurple
            else -> SmpNeonPink
        },
        animationSpec = tween(280),
        label = "voice_orb_end"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screen 6 Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(SmpNeonPurple, SmpElectricBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Voice Studio", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${activeMode.title} • $selectedLang",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent.gradientStart
                    )
                }
            }
        }

        // Centered Animated Voice Orb & Expanding Concentric Sound Waves (Screen 6 centerpiece)
        item {
            GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(188.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val maxRadius = size.minDimension / 2f
                            val wavePhase = activeVoicePhase.value
                            val ringCount = if (isListening || isSpeaking) 3 else 2
                            for (i in 0 until ringCount) {
                                val progress = (wavePhase + i.toFloat() / ringCount) % 1f
                                val radius = maxRadius * (0.48f + 0.50f * progress)
                                val alpha = (1f - progress) * (if (isListening || isSpeaking) 0.65f else 0.30f) * accent.neonIntensity
                                drawCircle(
                                    color = (if (i % 2 == 0) orbStartColor else orbEndColor).copy(alpha = alpha.coerceIn(0.05f, 0.85f)),
                                    radius = radius,
                                    style = Stroke(width = if (isListening || isSpeaking) 4.5f else 2.5f)
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                view.performStudioHaptic(settings, strong = true)
                                if (isListening) {
                                    speechRecognizer?.stopListening()
                                    isListening = false
                                } else if (hasAudioPerm) {
                                    startListening()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            shape = CircleShape,
                            color = Color.Transparent,
                            contentColor = Color.White,
                            modifier = Modifier
                                .size(96.dp)
                                .graphicsLayer {
                                    if (animate && (isListening || isSpeaking)) {
                                        val s = 1f + 0.08f * kotlin.math.sin(activeVoicePhase.value * 2f * kotlin.math.PI.toFloat())
                                        scaleX = s
                                        scaleY = s
                                    }
                                }
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(orbStartColor, SmpNeonPurple, orbEndColor))
                                )
                                .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                .testTag("voice_mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = if (isListening) "Stop listening" else "Tap to speak",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = when {
                            isListening -> "Listening in $selectedLang..."
                            isSpeaking -> "Speaking AI Audio..."
                            else -> "Tap to speak..."
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Speak, and let AI do the magic!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    VoiceWaveformCanvas(
                        amplitude = if (isSpeaking) 0.78f else rmsLevel,
                        isActive = isListening || isSpeaking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    )

                    if (statusError != null) {
                        Text(statusError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // 2x2 Voice Modes Grid (Voice Chat, Voice Translate, Text to Speech, Speech to Text)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VoiceStudioMode.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { mode ->
                            val selected = activeMode == mode
                            GlassStudioCard(
                                highlightBorder = selected,
                                onClick = {
                                    view.performStudioHaptic(settings)
                                    activeMode = mode
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val iconTint = if (accent.isDark) Color.White else if (selected) SmpNeonPurple else SmpElectricBlue
                                    Surface(
                                        shape = CircleShape,
                                        color = (if (selected) SmpNeonPurple else SmpElectricBlue).copy(alpha = 0.22f),
                                        contentColor = iconTint,
                                        border = BorderStroke(1.dp, if (selected) accent.gradientStart else Color.Transparent),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(mode.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive Input + Play / Pause / Download Controls
        item {
            GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = transcript,
                        onValueChange = { transcript = it },
                        label = { Text("${activeMode.title} Input / Transcript") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("voice_transcript_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientNeonButton(
                            onClick = { processTranscriptForMode(transcript) },
                            enabled = transcript.isNotBlank() && activeProvider != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when (activeMode) {
                                    VoiceStudioMode.VOICE_TRANSLATE -> "Translate & Speak"
                                    VoiceStudioMode.TEXT_TO_SPEECH -> "Speak Now"
                                    else -> "Run Voice AI"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (isSpeaking) {
                                    tts.stop()
                                    isSpeaking = false
                                } else {
                                    speakOut(transcript, selectedLang)
                                }
                            },
                            enabled = transcript.isNotBlank()
                        ) {
                            Icon(if (isSpeaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(transcript)) },
                            enabled = transcript.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = { exportWavAndShare(transcript, selectedLang) },
                            enabled = transcript.isNotBlank() && ttsReady,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Audio")
                        }
                    }
                    if (exportStatus != null) {
                        Text(exportStatus!!, style = MaterialTheme.typography.labelSmall, color = accent.gradientStart)
                    }
                }
            }
        }

        // AI Voice Response Card
        item {
            when (val st = replyState) {
                is ToolRunState.Idle -> Unit
                is ToolRunState.Loading -> {
                    GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.padding(16.dp)) { ThinkingIndicator("Synthesizing response...") }
                    }
                }
                is ToolRunState.Streaming -> {
                    GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                        Text(st.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
                    }
                }
                is ToolRunState.Success -> {
                    val outLang = if (activeMode == VoiceStudioMode.VOICE_TRANSLATE) targetTranslateLang else selectedLang
                    GlassStudioCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("AI Voice Output", style = MaterialTheme.typography.labelLarge, color = accent.gradientStart)
                            Text(st.text, style = MaterialTheme.typography.bodyLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    if (isSpeaking) {
                                        tts.stop()
                                        isSpeaking = false
                                    } else {
                                        speakOut(st.text, outLang)
                                    }
                                }, modifier = Modifier.weight(1f)) {
                                    Icon(if (isSpeaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isSpeaking) "Pause" else "Play")
                                }
                                OutlinedButton(onClick = { exportWavAndShare(st.text, outLang) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export .wav")
                                }
                            }
                        }
                    }
                }
                is ToolRunState.Error -> {
                    Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Language, Target Language (Translate), Speed & Pitch
        item {
            GlassStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice Language", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VOICE_LANGUAGES.forEach { (tag, label) ->
                            FilterChip(
                                selected = selectedLang == tag,
                                onClick = {
                                    selectedLang = tag
                                    viewModel.updateVoiceSettings(tag, speechRate, speechPitch)
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (activeMode == VoiceStudioMode.VOICE_TRANSLATE) {
                        Text("Translate To:", style = MaterialTheme.typography.labelLarge, color = accent.gradientStart)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VOICE_LANGUAGES.forEach { (tag, label) ->
                                FilterChip(
                                    selected = targetTranslateLang == tag,
                                    onClick = { targetTranslateLang = tag },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    Text("Speech Speed: ${"%.2f".format(speechRate)}x", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = speechRate,
                        onValueChange = { speechRate = it },
                        onValueChangeFinished = { viewModel.updateVoiceSettings(selectedLang, speechRate, speechPitch) },
                        valueRange = 0.6f..1.8f
                    )
                    Text("Voice Pitch: ${"%.2f".format(speechPitch)}x", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = speechPitch,
                        onValueChange = { speechPitch = it },
                        onValueChangeFinished = { viewModel.updateVoiceSettings(selectedLang, speechRate, speechPitch) },
                        valueRange = 0.6f..1.5f
                    )
                }
            }
        }
    }
}
