package com.solomus.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.rotate
import com.solomus.app.domain.WordDisplay
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import com.solomus.app.domain.RichText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solomus.app.data.db.WordFull
import com.solomus.app.domain.catalogNumber
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus

fun WordFull.summary(): String? = word.translation ?: RichText.plain(word.definition) ?: word.note

fun WordFull.a11y(): String = buildString {
    append(word.headword)
    word.romanization?.let { append(", ").append(it) }
    language?.let { append(", ").append(it.name) }
    if (word.favorite) append(", favorita")
    summary()?.let { append(". ").append(it) }
}

/** Linha da lista editorial: numeração, palavra serifada, idioma em itálico e resumo. */
@Composable
fun WordListRow(item: WordFull, number: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = Solomus.palette
    val t = Solomus.type
    Column(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = item.a11y() }
            .padding(vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            // Numeração escrita à mão na coluna da margem.
            HandNote(
                number?.toString() ?: "",
                Modifier.widthIn(min = 44.dp).padding(top = 6.dp),
                color = p.inkFaint, rotation = -3f, size = 19.sp,
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        item.word.headword, style = t.wordMedium, color = p.ink,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.word.favorite) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.LocalFlorist, null, Modifier.size(14.dp).padding(bottom = 2.dp), tint = p.secondary)
                    }
                }
                val meta = WordDisplay.identification(item.language?.name, item.romanization)
                if (meta.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        item.language?.let { LanguageSeal(it, color = p.inkFaint); Spacer(Modifier.width(7.dp)) }
                        Text(meta, style = t.titleItalic.copy(fontSize = t.titleItalic.fontSize * 0.78f), color = p.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                item.summary()?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = t.bodySmall, color = p.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            item.word.imageFile?.let { file ->
                WordThumbnail(file, 44.dp, Modifier.padding(start = 10.dp, top = 6.dp).rotate(3f))
            }
            if (item.collections.isNotEmpty()) {
                Row(Modifier.padding(top = 12.dp, start = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    item.collections.take(3).forEach {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(CollectionColors.of(it.colorKey)))
                    }
                }
            }
        }
    }
    HairLine(Modifier.fillMaxWidth())
}

/** Cartão de grade: composição de ficha, com pequena ilustração variável. */
@Composable
fun WordGridCard(item: WordFull, number: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = Solomus.palette
    val t = Solomus.type
    PaperCard(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = item.a11y() },
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    item.language?.let { LanguageSeal(it, color = p.secondary) }
                    Spacer(Modifier.weight(1f))
                    HandNote(number?.let { "nº $it" } ?: "", color = p.inkFaint, size = 17.sp, rotation = 3f)
                    Spacer(Modifier.width(4.dp))
                    if (item.word.favorite) Icon(Icons.Filled.LocalFlorist, "Favorita", Modifier.size(14.dp), tint = p.secondary)
                }
                item.word.image()?.let { img ->
                    Spacer(Modifier.height(12.dp))
                    val ratio = if (img.width > 0 && img.height > 0) (img.width.toFloat() / img.height).coerceIn(0.8f, 1.5f) else 1.25f
                    WordThumbnail(img.file, 200.dp, Modifier.fillMaxWidth(), ratio)
                }
                Spacer(Modifier.height(14.dp))
                FitText(item.word.headword, t.wordMedium, p.ink, Modifier.heightIn(min = 34.dp))
                val ident = WordDisplay.identification(item.language?.name, item.romanization)
                if (ident.isNotEmpty()) {
                    Text(ident, style = t.titleItalic.copy(fontSize = t.titleItalic.fontSize * 0.75f), color = p.inkSoft, maxLines = 2)
                }
                item.summary()?.let {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.width(30.dp).height(4.dp).handUnderline(p.secondary.copy(alpha = 0.6f), offset = 0.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = t.bodySmall.copy(fontSize = t.bodySmall.fontSize * 0.95f), color = p.inkSoft, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
            }
            if (Solomus.appearance.ornaments && item.word.imageFile == null) {
                BotanicalArt(
                    Botanical.forSeed(item.word.id), 46.dp,
                    Modifier.align(Alignment.BottomEnd).padding(top = 8.dp), alpha = 0.32f,
                )
            }
        }
    }
}

/** Pequeno cartão horizontal para listas de recentes. */
@Composable
fun WordChipCard(item: WordFull, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = Solomus.palette
    val t = Solomus.type
    PaperCard(
        modifier = modifier.width(168.dp).semantics(mergeDescendants = true) { contentDescription = item.a11y() },
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(item.word.headword, style = t.wordSmall, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            item.language?.name ?: "—", style = t.titleItalic.copy(fontSize = t.titleItalic.fontSize * 0.72f),
            color = p.inkSoft, maxLines = 1,
        )
    }
}
