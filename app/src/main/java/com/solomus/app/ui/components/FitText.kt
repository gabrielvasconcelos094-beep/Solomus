package com.solomus.app.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign

/**
 * Texto de palavra que nunca é quebrado no meio: palavras únicas ficam em uma linha
 * e diminuem até caber; expressões com espaços podem ocupar até [maxLines] linhas.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = if (text.trim().contains(' ')) 2 else 1,
    minScale: Float = 0.45f,
    textAlign: TextAlign? = null,
) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    var ready by remember(text, style) { mutableStateOf(false) }
    Text(
        text = text,
        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
        color = color,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        textAlign = textAlign,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { result ->
            val overflow = result.hasVisualOverflow || result.didOverflowWidth ||
                (maxLines > 1 && (0 until result.lineCount).any { line ->
                    // Evita cortar uma palavra entre linhas.
                    val end = result.getLineEnd(line, visibleEnd = true)
                    end in 1 until text.length && !text[end - 1].isWhitespace() && !text[end].isWhitespace()
                })
            if (overflow && scale > minScale) scale = (scale * 0.92f).coerceAtLeast(minScale) else ready = true
        },
    )
}
