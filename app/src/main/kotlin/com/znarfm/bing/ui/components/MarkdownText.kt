package com.znarfm.bing.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class BulletItem(val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

sealed interface MarkdownInlineSpan {
    data class Text(val text: String) : MarkdownInlineSpan
    data class Bold(val text: String) : MarkdownInlineSpan
    data class Italic(val text: String) : MarkdownInlineSpan
    data class Code(val text: String) : MarkdownInlineSpan
    data class Link(val label: String, val url: String) : MarkdownInlineSpan
}

object MarkdownParser {
    private val HEADING_REGEX = Regex("""^(#{1,3})\s+(.+)$""")
    private val BULLET_REGEX = Regex("""^\s*[-*]\s+(.+)$""")
    private val BARE_URL_REGEX = Regex("""https?://[^\s<>)\]]+""")

    fun parseBlocks(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraphLines = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphLines.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(paragraphLines.joinToString(" ")))
                paragraphLines.clear()
            }
        }

        markdown
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) {
                    flushParagraph()
                    return@forEach
                }

                val headingMatch = HEADING_REGEX.matchEntire(line)
                if (headingMatch != null) {
                    flushParagraph()
                    blocks.add(
                        MarkdownBlock.Heading(
                            level = headingMatch.groupValues[1].length,
                            text = headingMatch.groupValues[2].trim()
                        )
                    )
                    return@forEach
                }

                val bulletMatch = BULLET_REGEX.matchEntire(rawLine)
                if (bulletMatch != null) {
                    flushParagraph()
                    blocks.add(MarkdownBlock.BulletItem(bulletMatch.groupValues[1].trim()))
                    return@forEach
                }

                paragraphLines.add(line)
            }

        flushParagraph()
        return blocks
    }

    fun parseInlines(text: String): List<MarkdownInlineSpan> {
        if (text.isEmpty()) return emptyList()
        val spans = mutableListOf<MarkdownInlineSpan>()
        val buffer = StringBuilder()
        var i = 0

        fun flushText() {
            if (buffer.isNotEmpty()) {
                spans.add(MarkdownInlineSpan.Text(buffer.toString()))
                buffer.clear()
            }
        }

        while (i < text.length) {
            // Markdown link: [label](url)
            if (text[i] == '[') {
                val closeBracket = text.indexOf(']', i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = text.substring(i + 1, closeBracket)
                        val url = text.substring(closeBracket + 2, closeParen).trim()
                        if (isSafeHttpUrl(url)) {
                            flushText()
                            spans.add(MarkdownInlineSpan.Link(label = label, url = url))
                            i = closeParen + 1
                            continue
                        }
                    }
                }
            }

            // Inline code: `code`
            if (text[i] == '`') {
                val closeTick = text.indexOf('`', i + 1)
                if (closeTick > i + 1) {
                    flushText()
                    spans.add(MarkdownInlineSpan.Code(text.substring(i + 1, closeTick)))
                    i = closeTick + 1
                    continue
                }
            }

            // Bold: **text**
            if (text.startsWith("**", i)) {
                val closeBold = text.indexOf("**", i + 2)
                if (closeBold > i + 2) {
                    flushText()
                    spans.add(MarkdownInlineSpan.Bold(text.substring(i + 2, closeBold)))
                    i = closeBold + 2
                    continue
                }
            }

            // Italic: *text* (not followed by another * or space)
            if (text[i] == '*' && i + 1 < text.length && text[i + 1] != '*' && text[i + 1] != ' ') {
                val closeItalic = text.indexOf('*', i + 1)
                if (closeItalic > i + 1 && text[closeItalic - 1] != ' ') {
                    flushText()
                    spans.add(MarkdownInlineSpan.Italic(text.substring(i + 1, closeItalic)))
                    i = closeItalic + 1
                    continue
                }
            }

            // Bare URL: https://... or http://...
            if (text.startsWith("https://", i) || text.startsWith("http://", i)) {
                val urlMatch = BARE_URL_REGEX.find(text, i)
                if (urlMatch != null && urlMatch.range.first == i) {
                    val rawUrl = urlMatch.value
                    val trimmedUrl = rawUrl.trimEnd('.', ',', ';', ':')
                    if (trimmedUrl.isNotEmpty() && isSafeHttpUrl(trimmedUrl)) {
                        flushText()
                        spans.add(MarkdownInlineSpan.Link(label = trimmedUrl, url = trimmedUrl))
                        i += trimmedUrl.length
                        continue
                    }
                }
            }

            buffer.append(text[i])
            i++
        }

        flushText()
        return spans
    }

    fun isSafeHttpUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { MarkdownParser.parseBlocks(markdown) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBgColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    val linkStyles = remember(primaryColor) {
        TextLinkStyles(
            style = SpanStyle(
                color = primaryColor,
                textDecoration = TextDecoration.Underline,
                fontWeight = FontWeight.Medium
            )
        )
    }

    fun buildInlineAnnotatedString(text: String): AnnotatedString = buildAnnotatedString {
        MarkdownParser.parseInlines(text).forEach { span ->
            when (span) {
                is MarkdownInlineSpan.Text -> append(span.text)
                is MarkdownInlineSpan.Bold -> {
                    val start = length
                    append(span.text)
                    addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = onSurfaceColor), start, length)
                }
                is MarkdownInlineSpan.Italic -> {
                    val start = length
                    append(span.text)
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
                }
                is MarkdownInlineSpan.Code -> {
                    val start = length
                    append(" ${span.text} ")
                    addStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBgColor,
                            color = onSurfaceColor
                        ),
                        start,
                        length
                    )
                }
                is MarkdownInlineSpan.Link -> {
                    val start = length
                    append(span.label)
                    addLink(LinkAnnotation.Url(url = span.url, styles = linkStyles), start, length)
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    Text(
                        text = buildInlineAnnotatedString(block.text),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            else -> MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        },
                        color = onSurfaceColor,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = primaryColor,
                            modifier = Modifier.width(14.dp)
                        )
                        Text(
                            text = buildInlineAnnotatedString(block.text),
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariantColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineAnnotatedString(block.text),
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariantColor
                    )
                }
            }
        }
    }
}
