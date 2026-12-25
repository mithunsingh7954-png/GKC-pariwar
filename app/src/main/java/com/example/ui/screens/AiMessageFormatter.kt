package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

private sealed interface AiBlock {
    data class Heading(val level: Int, val text: String) : AiBlock
    data class Bullet(val marker: String, val text: String) : AiBlock
    data class CodeOrMath(val code: String) : AiBlock
    data class Paragraph(val text: String) : AiBlock
}

internal fun splitForTtsChunks(raw: String): List<String> {
    val cleaned = raw
        .replace(Regex("```[\\s\\S]*?```")) { match ->
            match.value.removePrefix("```").removeSuffix("```").trim()
        }
        .replace(Regex("[*_`#>~]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    if (cleaned.isBlank()) return emptyList()

    val rawSentences = cleaned.split(Regex("(?<=[.!?।\\n])\\s+"))
    val chunks = mutableListOf<String>()
    val current = StringBuilder()
    for (sentence in rawSentences) {
        val s = sentence.trim()
        if (s.isEmpty()) continue
        if (current.isNotEmpty() && current.length + s.length + 1 > 220) {
            chunks += current.toString().trim()
            current.clear()
        }
        if (s.length > 260) {
            if (current.isNotEmpty()) {
                chunks += current.toString().trim()
                current.clear()
            }
            s.chunked(220).forEach { part -> chunks += part.trim() }
        } else {
            if (current.isNotEmpty()) current.append(' ')
            current.append(s)
        }
    }
    if (current.isNotEmpty()) {
        chunks += current.toString().trim()
    }
    return chunks
}

private fun parseAiBlocks(raw: String): List<AiBlock> {
    val blocks = mutableListOf<AiBlock>()
    val lines = raw.lines()
    var i = 0
    val paragraphBuffer = StringBuilder()

    fun flushParagraph() {
        val content = paragraphBuffer.toString().trim()
        if (content.isNotEmpty()) {
            blocks += AiBlock.Paragraph(content)
            paragraphBuffer.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val codeBuf = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                codeBuf.append(lines[i])
                i++
            }
            blocks += AiBlock.CodeOrMath(codeBuf.toString().trim())
            i++
            continue
        }
        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }
        val headingMatch = Regex("^(#{1,3})\\s+(.+)$").matchEntire(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            blocks += AiBlock.Heading(
                level = headingMatch.groupValues[1].length,
                text = headingMatch.groupValues[2].trim()
            )
            i++
            continue
        }
        val bulletMatch = Regex("^([•\\-*]|\\d+[.)])\\s+(.+)$").matchEntire(trimmed)
        if (bulletMatch != null) {
            flushParagraph()
            val rawMarker = bulletMatch.groupValues[1]
            val marker = if (rawMarker in listOf("-", "*", "•")) "•" else rawMarker
            blocks += AiBlock.Bullet(marker = marker, text = bulletMatch.groupValues[2].trim())
            i++
            continue
        }
        if (paragraphBuffer.isNotEmpty()) paragraphBuffer.append('\n')
        paragraphBuffer.append(trimmed)
        i++
    }
    flushParagraph()
    return blocks
}

private fun formatInlineMarkdown(text: String, accentColor: Color): AnnotatedString =
    buildAnnotatedString {
        var idx = 0
        while (idx < text.length) {
            when {
                text.startsWith("**", idx) -> {
                    val end = text.indexOf("**", idx + 2)
                    if (end > idx + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(text.substring(idx + 2, end))
                        }
                        idx = end + 2
                    } else {
                        append("**")
                        idx += 2
                    }
                }
                text[idx] == '`' -> {
                    val end = text.indexOf('`', idx + 1)
                    if (end > idx + 1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                        ) {
                            append(text.substring(idx + 1, end))
                        }
                        idx = end + 1
                    } else {
                        append('`')
                        idx += 1
                    }
                }
                else -> {
                    append(text[idx])
                    idx += 1
                }
            }
        }
    }

@Composable
fun FormattedAiResponseText(
    text: String,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val blocks = remember(text) { parseAiBlocks(text) }
    val accent = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val outlineColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is AiBlock.Heading -> {
                    Text(
                        text = formatInlineMarkdown(block.text, accent),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleMedium
                            2 -> MaterialTheme.typography.titleSmall
                            else -> MaterialTheme.typography.labelLarge
                        },
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                is AiBlock.Bullet -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = formatInlineMarkdown(block.text, accent),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is AiBlock.CodeOrMath -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = codeBg,
                        border = BorderStroke(1.dp, outlineColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = block.code,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = textColor,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is AiBlock.Paragraph -> {
                    Text(
                        text = formatInlineMarkdown(block.text, accent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                }
            }
        }
    }
}
