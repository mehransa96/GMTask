package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.ChatMarkdown

/**
 * Shows an assistant reply with its Markdown rendered: headings, bullet and numbered lists,
 * **bold**, *italic* and `code`. Parsing is remembered per text, so recomposition is cheap.
 */
@Composable
fun ChatMarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    persianDigits: Boolean = true
) {
    val lines = remember(text, persianDigits) { ChatMarkdown.parse(text, persianDigits) }
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    val body = MaterialTheme.typography.bodyMedium.copy(color = color, lineHeight = 22.sp)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lines.forEach { line ->
            val styled = remember(line, codeBackground) { line.toAnnotated(codeBackground) }
            when (line.kind) {
                ChatMarkdown.Kind.BLANK -> Spacer(Modifier.height(6.dp))
                ChatMarkdown.Kind.HEADING -> Text(
                    styled,
                    style = MaterialTheme.typography.titleSmall.copy(color = color),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp)
                )
                ChatMarkdown.Kind.BULLET, ChatMarkdown.Kind.NUMBERED -> Row {
                    Text(
                        line.marker,
                        style = body,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.widthIn(min = 18.dp).padding(end = 6.dp)
                    )
                    Text(styled, style = body)
                }
                ChatMarkdown.Kind.PARAGRAPH -> Text(styled, style = body)
            }
        }
    }
}

private fun ChatMarkdown.Line.toAnnotated(codeBackground: Color): AnnotatedString = buildAnnotatedString {
    spans.forEach { span ->
        val style = SpanStyle(
            fontWeight = if (span.bold) FontWeight.Bold else null,
            fontStyle = if (span.italic) FontStyle.Italic else null,
            fontFamily = if (span.code) FontFamily.Monospace else null,
            background = if (span.code) codeBackground else Color.Unspecified
        )
        withStyle(style) { append(span.text) }
    }
}
