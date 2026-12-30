package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalStudioAccent
import com.example.ui.theme.LocalStudioSettings
import kotlinx.coroutines.delay

private sealed interface MarkdownBlock {
    data class TextBlock(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
}

private fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val lines = raw.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val textBuf = StringBuilder()
    var inCode = false
    var codeLang = ""
    val codeBuf = StringBuilder()

    for (line in lines) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                if (textBuf.isNotEmpty()) {
                    blocks.add(MarkdownBlock.TextBlock(textBuf.toString().trimEnd()))
                    textBuf.clear()
                }
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
            } else {
                blocks.add(MarkdownBlock.CodeBlock(codeLang, codeBuf.toString().trimEnd()))
                codeBuf.clear()
                codeLang = ""
                inCode = false
            }
        } else if (inCode) {
            codeBuf.appendLine(line)
        } else {
            textBuf.appendLine(line)
        }
    }
    if (inCode && codeBuf.isNotEmpty()) {
        blocks.add(MarkdownBlock.CodeBlock(codeLang, codeBuf.toString().trimEnd()))
    }
    if (textBuf.isNotEmpty()) {
        blocks.add(MarkdownBlock.TextBlock(textBuf.toString().trimEnd()))
    }
    return blocks
}

@Composable
fun MarkdownMessageView(
    markdown: String,
    isStreaming: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val accent = LocalStudioAccent.current
    val settings = LocalStudioSettings.current
    val animate = shouldAnimate(settings)
    val cursorPhase = rememberConditionalInfinitePhase(
        enabled = isStreaming && animate,
        durationMillis = 700,
        label = "stream_cursor"
    )

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blocks.forEachIndexed { index, block ->
                val isLast = index == blocks.lastIndex
                when (block) {
                    is MarkdownBlock.CodeBlock -> {
                        HighlightedCodeBlock(
                            language = block.language,
                            code = block.code
                        )
                    }
                    is MarkdownBlock.TextBlock -> {
                        val showCursor = isStreaming && isLast && (!animate || kotlin.math.sin(cursorPhase.value) >= -0.2f)
                        val suffix = if (showCursor) " ▍" else if (isStreaming && isLast) "  " else ""
                        val styled = remember(block.text, suffix, textColor, accent.gradientStart) {
                            renderInlineMarkdown(
                                text = block.text + suffix,
                                baseColor = textColor,
                                accentColor = accent.gradientStart
                            )
                        }
                        Text(
                            text = styled,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightedCodeBlock(
    language: String,
    code: String
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    val codeBg = Color(0xFF0A0F1D)
    val headerBg = Color(0xFF131B31)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(codeBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = language.ifBlank { "code" }.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8AA4D6),
                fontFamily = JetBrainsMonoFamily
            )
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                }
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy code",
                    tint = if (copied) Color(0xFF22C55E) else Color(0xFF9FB4DC),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        val highlighted = remember(code) { syntaxHighlightCode(code) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = highlighted,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

private fun syntaxHighlightCode(code: String): AnnotatedString {
    val keywords = setOf(
        "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum",
        "suspend", "return", "if", "else", "when", "for", "while", "try", "catch",
        "import", "package", "private", "public", "override", "def", "async", "await",
        "const", "let", "function", "export", "true", "false", "null", "None"
    )
    val tokenRegex = Regex(
        "(//[^\\n]*|#[^\\n]*)|(\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*')|(\\b\\d+(\\.\\d+)?\\b)|(\\b[A-Za-z_][A-Za-z0-9_]*\\b)"
    )
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(code)) {
            if (match.range.first > cursor) {
                withStyle(SpanStyle(color = Color(0xFFE2E8F0))) {
                    append(code.substring(cursor, match.range.first))
                }
            }
            val token = match.value
            val color = when {
                match.groups[1] != null -> Color(0xFF64748B) // comment
                match.groups[2] != null -> Color(0xFF86EFAC) // string
                match.groups[5] != null -> Color(0xFFFBBF24) // number
                token in keywords -> Color(0xFFC084FC) // keyword
                token.firstOrNull()?.isUpperCase() == true -> Color(0xFF38BDF8) // Type
                else -> Color(0xFFE2E8F0)
            }
            withStyle(SpanStyle(color = color)) {
                append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < code.length) {
            withStyle(SpanStyle(color = Color(0xFFE2E8F0))) {
                append(code.substring(cursor))
            }
        }
    }
}

private fun renderInlineMarkdown(
    text: String,
    baseColor: Color,
    accentColor: Color
): AnnotatedString {
    return buildAnnotatedString {
        val lines = text.lines()
        lines.forEachIndexed { idx, rawLine ->
            var line = rawLine
            var isHeading = false
            when {
                line.startsWith("### ") -> {
                    line = line.removePrefix("### ")
                    isHeading = true
                }
                line.startsWith("## ") -> {
                    line = line.removePrefix("## ")
                    isHeading = true
                }
                line.startsWith("# ") -> {
                    line = line.removePrefix("# ")
                    isHeading = true
                }
                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                    val indent = line.takeWhile { it == ' ' }
                    line = "$indent• " + line.trimStart().drop(2)
                }
            }

            if (isHeading) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, color = accentColor)) {
                    append(line)
                }
            } else {
                val pattern = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`|\\*[^*]+\\*)")
                var pos = 0
                for (m in pattern.findAll(line)) {
                    if (m.range.first > pos) {
                        withStyle(SpanStyle(color = baseColor)) {
                            append(line.substring(pos, m.range.first))
                        }
                    }
                    val seg = m.value
                    when {
                        seg.startsWith("**") && seg.endsWith("**") -> {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)) {
                                append(seg.drop(2).dropLast(2))
                            }
                        }
                        seg.startsWith("`") && seg.endsWith("`") -> {
                            withStyle(
                                SpanStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    background = accentColor.copy(alpha = 0.14f),
                                    color = accentColor
                                )
                            ) {
                                append(" ${seg.drop(1).dropLast(1)} ")
                            }
                        }
                        seg.startsWith("*") && seg.endsWith("*") -> {
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = baseColor)) {
                                append(seg.drop(1).dropLast(1))
                            }
                        }
                    }
                    pos = m.range.last + 1
                }
                if (pos < line.length) {
                    withStyle(SpanStyle(color = baseColor)) {
                        append(line.substring(pos))
                    }
                }
            }
            if (idx < lines.lastIndex) append("\n")
        }
    }
}
