package com.solomus.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solomus.app.data.settings.PageStyle
import com.solomus.app.ui.theme.Solomus
import kotlin.math.sin

/**
 * Página de caderno: papel, grão sutil, o tipo de folha escolhido (lisa, pontilhada,
 * pautada, quadriculada) e a margem dupla de lápis à esquerda.
 *
 * @param marginAt posição da margem; telas com anotações de margem usam uma margem mais larga.
 */
fun Modifier.notebookPage(marginAt: Dp = 14.dp, topOffset: Dp = 0.dp): Modifier = composed {
    val p = Solomus.palette
    val a = Solomus.appearance
    this
        .paper()
        .drawWithCache {
            val step = 22.dp.toPx()
            val top = topOffset.toPx()
            val dots = mutableListOf<Offset>()
            if (a.pageStyle == PageStyle.DOTTED) {
                var y = top + step
                while (y < size.height) {
                    var x = step * 0.75f
                    while (x < size.width) {
                        dots += Offset(x, y); x += step
                    }
                    y += step
                }
            }
            val lineColor = p.lines
            val margin = marginAt.toPx()
            onDrawBehind {
                when (a.pageStyle) {
                    PageStyle.PLAIN -> Unit
                    PageStyle.DOTTED -> drawPoints(dots, PointMode.Points, lineColor, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    PageStyle.RULED -> {
                        var y = top + step * 1.4f
                        while (y < size.height) {
                            drawLine(lineColor.copy(alpha = 0.75f), Offset(0f, y), Offset(size.width, y), 1f); y += step * 1.3f
                        }
                    }
                    PageStyle.GRID -> {
                        var y = top + step * 0.5f
                        while (y < size.height) {
                            drawLine(lineColor.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), 1f); y += step
                        }
                        var x = step * 0.5f
                        while (x < size.width) {
                            drawLine(lineColor.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, size.height), 1f); x += step
                        }
                    }
                }
                if (a.marginLine) {
                    drawLine(p.margin.copy(alpha = 0.55f), Offset(margin, 0f), Offset(margin, size.height), 1.2f)
                    drawLine(p.margin.copy(alpha = 0.3f), Offset(margin + 3.dp.toPx(), 0f), Offset(margin + 3.dp.toPx(), size.height), 1f)
                }
            }
        }
}

/** Anotação à mão, levemente inclinada, como escrita na margem. */
@Composable
fun HandNote(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Solomus.palette.secondary,
    rotation: Float = -2f,
    size: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) {
    val style = Solomus.type.hand.let { if (size != TextUnit.Unspecified) it.copy(fontSize = size) else it }
    Text(text, style = style, color = color, modifier = modifier.rotate(rotation), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** Sublinhado à mão: um traço levemente ondulado, como de caneta-tinteiro. */
fun Modifier.handUnderline(color: Color, fraction: Float = 1f, offset: Dp = 2.dp): Modifier = drawBehind {
    val y = size.height + offset.toPx()
    val w = size.width * fraction
    val path = Path().apply {
        moveTo(0f, y)
        var x = 0f
        while (x <= w) {
            lineTo(x, y + sin(x / 23f) * 1.2f + (x / w) * 1.5f); x += 6f
        }
    }
    drawPath(path, color, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
}

/** Fita adesiva de papel (washi), com pontas serrilhadas. */
private val TapeShape = GenericShape { size, _ ->
    val teeth = 6
    val h = size.height / teeth
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    for (i in 0 until teeth) {
        lineTo(size.width - (if (i % 2 == 0) 3f else 0f), h * (i + 0.5f)); lineTo(size.width, h * (i + 1))
    }
    lineTo(0f, size.height)
    for (i in teeth - 1 downTo 0) {
        lineTo(if (i % 2 == 0) 3f else 0f, h * (i + 0.5f)); lineTo(0f, h * i)
    }
    close()
}

@Composable
fun Tape(modifier: Modifier = Modifier, width: Dp = 76.dp, rotation: Float = -4f, color: Color = Solomus.palette.tape) {
    Box(
        modifier
            .rotate(rotation)
            .size(width, 22.dp)
            .background(color.copy(alpha = 0.78f), TapeShape)
            .clearAndSetSemantics { },
    )
}

/**
 * Carimbo postal circular: anel duplo, rótulo superior e inferior e um valor central.
 * Usado para a data em que a palavra foi recolhida.
 */
@Composable
fun PostmarkStamp(
    top: String,
    center: String,
    bottom: String,
    modifier: Modifier = Modifier,
    color: Color = Solomus.palette.secondary,
    diameter: Dp = 92.dp,
    rotation: Float = -9f,
) {
    val measurer = rememberTextMeasurer()
    val label = Solomus.type.label.copy(fontSize = 7.5.sp, color = color)
    val mid = Solomus.type.hand.copy(fontSize = 19.sp, color = color)
    Canvas(
        modifier
            .size(diameter)
            .rotate(rotation)
            .semantics { contentDescription = "$top $center $bottom" },
    ) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(color.copy(alpha = 0.85f), r - 1.dp.toPx(), c, style = Stroke(1.3.dp.toPx()))
        drawCircle(color.copy(alpha = 0.6f), r - 4.dp.toPx(), c, style = Stroke(0.7.dp.toPx()))
        // faixas horizontais que atravessam o carimbo
        val band = r * 0.32f
        drawLine(color.copy(alpha = 0.6f), Offset(c.x - r * 0.86f, c.y - band), Offset(c.x + r * 0.86f, c.y - band), 0.8.dp.toPx())
        drawLine(color.copy(alpha = 0.6f), Offset(c.x - r * 0.86f, c.y + band), Offset(c.x + r * 0.86f, c.y + band), 0.8.dp.toPx())
        fun centered(text: String, style: TextStyle, y: Float) {
            val layout = measurer.measure(text, style)
            drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, y - layout.size.height / 2f))
        }
        centered(top.uppercase(), label, c.y - r * 0.56f)
        centered(center, mid, c.y)
        centered(bottom.uppercase(), label, c.y + r * 0.56f)
    }
}

/** Linha de sumário: título, pontilhado de guia e número, como em índice de livro. */
@Composable
fun LeaderRow(
    leading: @Composable () -> Unit,
    trailing: String,
    modifier: Modifier = Modifier,
) {
    val p = Solomus.palette
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        leading()
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.weight(1f).padding(bottom = 7.dp).size(1.dp, 2.dp)) {
            var x = 0f
            while (x < size.width) {
                drawCircle(p.inkFaint, 1.dp.toPx() / 1.4f, Offset(x, size.height / 2)); x += 5.dp.toPx()
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(trailing, style = Solomus.type.mono, color = p.inkSoft)
    }
}

/** Pequena marca de canto de página (cantoneira), desenhada como dobra de papel. */
fun Modifier.dogEar(color: Color, size: Dp = 18.dp): Modifier = drawBehind {
    val s = size.toPx()
    val path = Path().apply {
        moveTo(this@drawBehind.size.width - s, 0f)
        lineTo(this@drawBehind.size.width, s)
        lineTo(this@drawBehind.size.width - s, s)
        close()
    }
    drawPath(path, color)
}

