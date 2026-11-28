package com.solomus.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.solomus.app.domain.RichText
import com.solomus.app.domain.RichText.Ink
import com.solomus.app.domain.RichText.Kind
import com.solomus.app.domain.RichText.LineKind
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.ui.theme.SolomusPalette

/** Cores das tintas e do marca-texto, ajustadas para papel claro e escuro. */
object RichColors {
    fun ink(ink: Ink, dark: Boolean): Color = when (ink) {
        Ink.AZUL -> if (dark) Color(0xFF9DB4D0) else Color(0xFF2F4A6B)
        Ink.TERRACOTA -> if (dark) Color(0xFFD99A7A) else Color(0xFFA4553A)
        Ink.VINHO -> if (dark) Color(0xFFD39096) else Color(0xFF7A3B3F)
        Ink.MUSGO -> if (dark) Color(0xFFB3C196) else Color(0xFF55693F)
        Ink.OCRE -> if (dark) Color(0xFFD9B26A) else Color(0xFF94661C)
    }

    fun mark(dark: Boolean): Color = if (dark) Color(0x80776327) else Color(0x8CF1DA7E)
}

private fun styleFor(s: RichText.CharStyle, p: SolomusPalette): SpanStyle = SpanStyle(
    fontWeight = if (s.bold) FontWeight.SemiBold else null,
    fontStyle = if (s.italic) FontStyle.Italic else null,
    textDecoration = if (s.underline) TextDecoration.Underline else null,
    background = if (s.mark) RichColors.mark(p.isDark) else Color.Unspecified,
    color = s.ink?.let { RichColors.ink(it, p.isDark) } ?: Color.Unspecified,
)

/** Texto formatado pronto para leitura: sem marcações, listas com recuo pendente. */
fun richReading(raw: String, p: SolomusPalette): AnnotatedString = buildAnnotatedString {
    for (block in RichText.blocks(raw)) {
        val prefix = when (val k = block.kind) {
            LineKind.Plain -> null
            LineKind.Bullet -> "•"
            is LineKind.Numbered -> "${k.number}."
        }
        val paragraph = if (prefix != null) {
            ParagraphStyle(textIndent = TextIndent(firstLine = 0.sp, restLine = 1.3.em))
        } else {
            ParagraphStyle()
        }
        withStyle(paragraph) {
            if (prefix != null) {
                withStyle(SpanStyle(color = p.secondary, fontWeight = FontWeight.SemiBold)) { append(prefix) }
                append(" ")
            }
            if (block.runs.isEmpty()) append(" ")
            block.runs.forEach { run -> withStyle(styleFor(run.style, p)) { append(run.text) } }
        }
    }
}

/** Pré-visualização ao vivo no editor: o mesmo texto bruto, com estilos aplicados e marcações esmaecidas. */
fun richEditing(raw: String, p: SolomusPalette): AnnotatedString {
    val a = RichText.analyze(raw)
    return buildAnnotatedString {
        append(raw)
        val faint = SpanStyle(color = p.inkFaint.copy(alpha = 0.55f), fontSize = 0.82.em, fontWeight = FontWeight.Normal, fontStyle = FontStyle.Normal)
        var i = 0
        while (i < raw.length) {
            var j = i
            if (a.hidden[i]) {
                while (j < raw.length && a.hidden[j]) j++
                addStyle(faint, i, j)
            } else {
                val s = a.styles[i]
                while (j < raw.length && !a.hidden[j] && a.styles[j] == s) j++
                if (s != RichText.CharStyle()) addStyle(styleFor(s, p), i, j)
            }
            i = j
        }
        a.lines.filter { it.kind != LineKind.Plain }.forEach {
            addStyle(SpanStyle(color = p.secondary, fontWeight = FontWeight.SemiBold), it.start, it.contentStart)
        }
    }
}

private class RichVisual(private val palette: SolomusPalette) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText = TransformedText(richEditing(text.text, palette), OffsetMapping.Identity)
    override fun equals(other: Any?) = other is RichVisual && other.palette == palette
    override fun hashCode() = palette.hashCode()
}

/** Exibe a definição formatada. */
@Composable
fun RichTextView(raw: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE) {
    val p = Solomus.palette
    val annotated = remember(raw, p) { richReading(raw, p) }
    Text(annotated, style = style, color = color, modifier = modifier, textAlign = textAlign, maxLines = maxLines)
}

/**
 * Campo de definição com formatação: barra de ferramentas (negrito, itálico, sublinhado,
 * marca-texto, tinta, listas, limpar) e pré-visualização ao vivo enquanto se escreve.
 */
@Composable
fun RichTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    textStyle: TextStyle = Solomus.type.body,
) {
    val p = Solomus.palette
    val t = Solomus.type
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    var reading by remember { mutableStateOf(false) }
    // Sincroniza quando o rascunho é carregado de fora (ex.: ao abrir uma ficha para edição).
    LaunchedEffect(value) {
        if (value != field.text) field = TextFieldValue(value, TextRange(value.length))
    }
    fun commit(edit: RichText.Edit) {
        field = TextFieldValue(edit.text, TextRange(edit.selStart, edit.selEnd))
        onValueChange(edit.text)
    }
    val sel = field.selection
    val active = remember(field.text, sel) { RichText.styleAt(field.text, sel.min, sel.max) }

    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallCaps(label, Modifier.weight(1f))
            Text(
                if (reading) "escrever" else "ler",
                style = t.hand.copy(fontSize = 18.sp), color = p.accent,
                modifier = Modifier.clickable(role = Role.Button, onClickLabel = if (reading) "Voltar a editar" else "Ver como ficará") { reading = !reading }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        if (!reading) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolButton("Negrito", active.bold, { commit(RichText.toggle(field.text, sel.min, sel.max, Kind.BOLD)) }) {
                    Text("B", style = t.wordSmall.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp), color = it)
                }
                ToolButton("Itálico", active.italic, { commit(RichText.toggle(field.text, sel.min, sel.max, Kind.ITALIC)) }) {
                    Text("I", style = t.wordSmall.copy(fontStyle = FontStyle.Italic, fontSize = 20.sp), color = it)
                }
                ToolButton("Sublinhado", active.underline, { commit(RichText.toggle(field.text, sel.min, sel.max, Kind.UNDERLINE)) }) {
                    Text("U", style = t.wordSmall.copy(textDecoration = TextDecoration.Underline, fontSize = 19.sp), color = it)
                }
                ToolButton("Marca-texto", active.mark, { commit(RichText.toggle(field.text, sel.min, sel.max, Kind.MARK)) }) {
                    Text(
                        "ab", style = t.wordSmall.copy(fontSize = 17.sp), color = it,
                        modifier = Modifier.background(RichColors.mark(p.isDark), RoundedCornerShape(2.dp)).padding(horizontal = 3.dp),
                    )
                }
                InkPicker(active.ink) { ink -> commit(RichText.applyInk(field.text, sel.min, sel.max, ink)) }
                Box(Modifier.width(1.dp).height(22.dp).background(p.rule))
                ToolButton("Lista numerada", false, { commit(RichText.toggleList(field.text, sel.min, sel.max, ordered = true)) }) {
                    Icon(Icons.Outlined.FormatListNumbered, null, tint = it, modifier = Modifier.size(20.dp))
                }
                ToolButton("Lista com marcadores", false, { commit(RichText.toggleList(field.text, sel.min, sel.max, ordered = false)) }) {
                    Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, null, tint = it, modifier = Modifier.size(20.dp))
                }
                ToolButton("Limpar formatação", false, { commit(RichText.clear(field.text, sel.min, sel.max)) }) {
                    Icon(Icons.Outlined.FormatClear, null, tint = it, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            BasicTextField(
                value = field,
                onValueChange = { next ->
                    val cont = RichText.continueList(field.text, next.text, next.selection.start)
                    if (cont != null && next.selection.collapsed) commit(cont) else {
                        field = next
                        if (next.text != value) onValueChange(next.text)
                    }
                },
                textStyle = textStyle.copy(color = p.ink),
                cursorBrush = SolidColor(p.accent),
                minLines = 4,
                visualTransformation = remember(p) { RichVisual(p) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                decorationBox = { inner ->
                    Column {
                        Box(Modifier.padding(vertical = 6.dp)) {
                            if (field.text.isEmpty() && placeholder != null) {
                                Text(placeholder, style = textStyle, color = p.inkFaint.copy(alpha = 0.7f))
                            }
                            inner()
                        }
                        HairLine(Modifier.fillMaxWidth(), color = if (field.text.isEmpty()) p.rule else p.inkFaint)
                    }
                },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Selecione um trecho e escolha um estilo. Para várias acepções, use a lista numerada.",
                style = t.metaSmall, color = p.inkFaint,
            )
        } else {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 96.dp)
                    .clip(RoundedCornerShape(4.dp)).background(p.surfaceRaised)
                    .border(1.dp, p.rule, RoundedCornerShape(4.dp)).padding(14.dp),
            ) {
                if (field.text.isBlank()) Text("Nada escrito ainda.", style = t.bodySmall, color = p.inkFaint)
                else RichTextView(field.text, textStyle, p.ink)
            }
        }
    }
}

@Composable
private fun ToolButton(description: String, active: Boolean, onClick: () -> Unit, content: @Composable (Color) -> Unit) {
    val p = Solomus.palette
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) p.accentSoft else Color.Transparent)
            .border(1.dp, if (active) p.accent.copy(alpha = 0.5f) else p.rule, RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description; selected = active },
        contentAlignment = Alignment.Center,
    ) { content(if (active) p.accent else p.ink) }
}

@Composable
private fun InkPicker(current: Ink?, onPick: (Ink?) -> Unit) {
    val p = Solomus.palette
    var open by remember { mutableStateOf(false) }
    Box {
        ToolButton("Cor da tinta" + (current?.let { ": ${it.label}" } ?: ""), current != null, { open = true }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("A", style = Solomus.type.wordSmall.copy(fontSize = 17.sp, lineHeight = 17.sp), color = it)
                Box(Modifier.width(18.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(current?.let { ink -> RichColors.ink(ink, p.isDark) } ?: p.inkFaint))
            }
        }
        DropdownMenu(open, { open = false }) {
            Ink.entries.forEach { ink ->
                DropdownMenuItem(
                    text = { Text(ink.label, color = RichColors.ink(ink, p.isDark)) },
                    leadingIcon = { Box(Modifier.size(14.dp).clip(CircleShape).background(RichColors.ink(ink, p.isDark))) },
                    onClick = { open = false; onPick(ink) },
                )
            }
            DropdownMenuItem(
                text = { Text("Sem cor", color = p.inkSoft) },
                leadingIcon = { Box(Modifier.size(14.dp).clip(CircleShape).border(1.dp, p.inkFaint, CircleShape)) },
                onClick = { open = false; onPick(null) },
            )
        }
    }
}
