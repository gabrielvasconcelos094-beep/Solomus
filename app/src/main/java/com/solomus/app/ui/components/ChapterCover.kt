package com.solomus.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solomus.app.domain.Roman
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import kotlin.random.Random

/**
 * Capa de capítulo: tecido na cor da coleção, lombada pespontada e uma etiqueta de papel
 * colada com o símbolo, o número romano e o nome — a identidade própria de cada coleção.
 */
@Composable
fun ChapterCover(
    name: String,
    description: String?,
    colorKey: String?,
    symbolKey: String?,
    chapter: Int?,
    modifier: Modifier = Modifier,
    footer: String? = null,
    compact: Boolean = false,
) {
    val p = Solomus.palette
    val t = Solomus.type
    val fill = CollectionColors.of(colorKey)
    val ink = CollectionColors.ink(colorKey)
    val onFill = CollectionColors.onFill(colorKey)
    val symbol = BotanicalSymbol.fromKey(symbolKey)
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = if (compact) 150.dp else 210.dp)
            .shadow(2.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(fill)
            .drawBehind {
                // Trama de tecido muito sutil.
                val r = Random(7)
                repeat(900) {
                    drawCircle(Color.Black.copy(alpha = r.nextFloat() * 0.05f), 0.6.dp.toPx(), Offset(r.nextFloat() * size.width, r.nextFloat() * size.height))
                }
            }
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(chapter?.let { "Capítulo ${Roman.of(it)}" }, name, description).joinToString(". ")
            },
    ) {
        // Lombada com pesponto.
        Box(Modifier.width(if (compact) 12.dp else 18.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.12f))) {
            Canvas(Modifier.fillMaxHeight().width(if (compact) 12.dp else 18.dp)) {
                drawLine(
                    onFill.copy(alpha = 0.55f), Offset(size.width - 5.dp.toPx(), 6.dp.toPx()), Offset(size.width - 5.dp.toPx(), size.height - 6.dp.toPx()),
                    strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
                )
            }
        }
        Box(Modifier.weight(1f).padding(horizontal = if (compact) 10.dp else 22.dp, vertical = if (compact) 14.dp else 20.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Etiqueta de papel colada na capa.
                Column(
                    Modifier
                        .rotate(-1f)
                        .shadow(1.dp, RoundedCornerShape(2.dp))
                        .background(p.surfaceRaised, RoundedCornerShape(2.dp))
                        .border(0.8.dp, ink.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                        .padding(4.dp)
                        .border(0.6.dp, ink.copy(alpha = 0.25f), RoundedCornerShape(1.dp))
                        .padding(horizontal = if (compact) 10.dp else 18.dp, vertical = if (compact) 10.dp else 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    symbol?.let { SymbolIcon(it, ink, if (compact) 26.dp else 34.dp) }
                    chapter?.let {
                        Spacer(Modifier.height(6.dp))
                        Text("CAPÍTULO ${Roman.of(it)}", style = t.label, color = ink)
                    }
                    Spacer(Modifier.height(4.dp))
                    // O nome nunca é cortado no meio de uma palavra: diminui até caber.
                    FitText(
                        name.ifBlank { "Nova coleção" }, if (compact) t.wordSmall.copy(fontSize = 20.sp) else t.wordMedium, p.ink,
                        maxLines = 3, textAlign = TextAlign.Center,
                    )
                    if (!description.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(description, style = t.titleItalic.copy(fontSize = 15.sp), color = p.inkSoft, textAlign = TextAlign.Center, maxLines = if (compact) 2 else 4)
                    }
                }
                footer?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, style = t.hand.copy(fontSize = 18.sp), color = onFill)
                }
            }
        }
    }
}
