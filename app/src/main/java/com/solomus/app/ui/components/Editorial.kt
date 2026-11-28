package com.solomus.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solomus.app.R
import com.solomus.app.data.settings.CardStyle
import com.solomus.app.ui.theme.Solomus
import kotlin.random.Random

// ---------- Papel ----------

private var grainCache: Pair<Color, ImageBitmap>? = null

private fun grain(ink: Color): ImageBitmap {
    grainCache?.let { if (it.first == ink) return it.second }
    val size = 192
    val bitmap = ImageBitmap(size, size)
    val canvas = androidx.compose.ui.graphics.Canvas(bitmap)
    val random = Random(7)
    val paint = Paint()
    repeat(1400) {
        paint.color = ink.copy(alpha = random.nextFloat() * 0.05f + 0.01f)
        paint.strokeWidth = if (random.nextInt(9) == 0) 1.6f else 1f
        canvas.drawPoints(PointMode.Points, listOf(Offset(random.nextFloat() * size, random.nextFloat() * size)), paint)
    }
    grainCache = ink to bitmap
    return bitmap
}

/** Fundo de papel com grão muito sutil (desativável nas configurações). */
fun Modifier.paper(color: Color? = null): Modifier = composed {
    val p = Solomus.palette
    val texture = Solomus.appearance.paperTexture
    val base = this.background(color ?: p.paper)
    if (!texture) base else {
        val brush = remember(p.ink) { ShaderBrush(ImageShader(grain(p.ink), TileMode.Repeated, TileMode.Repeated)) }
        base.drawBehind { drawRect(brush) }
    }
}

// ---------- Tipografia editorial ----------

/** Rótulo em versalete espaçado, como em catálogos. */
@Composable
fun SmallCaps(text: String, modifier: Modifier = Modifier, color: Color = Solomus.palette.inkFaint) {
    Text(text.uppercase(), style = Solomus.type.label, color = color, modifier = modifier)
}

/** Cabeçalho de seção: versalete + filete. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().semantics { heading() }, verticalAlignment = Alignment.CenterVertically) {
        SmallCaps(text)
        Spacer(Modifier.width(12.dp))
        HairLine(Modifier.weight(1f))
        if (trailing != null) {
            Spacer(Modifier.width(8.dp)); trailing()
        }
    }
}

@Composable
fun HairLine(modifier: Modifier = Modifier, color: Color = Solomus.palette.rule) {
    Box(modifier.height(1.dp).background(color))
}

/** Divisória com pequeno ramo ao centro. */
@Composable
fun OrnamentDivider(modifier: Modifier = Modifier) {
    val p = Solomus.palette
    if (!Solomus.appearance.ornaments) {
        HairLine(modifier.fillMaxWidth()); return
    }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.width(220.dp).height(22.dp)) {
            Image(painterResource(R.drawable.art_divider_wash), null, Modifier.matchParentSize(), colorFilter = ColorFilter.tint(p.wash))
            Image(painterResource(R.drawable.art_divider_ink), null, Modifier.matchParentSize(), colorFilter = ColorFilter.tint(p.pen.copy(alpha = 0.8f)))
        }
    }
}

/** Cabeçalho de página: sobretítulo, título serifado e subtítulo em itálico. */
@Composable
fun FolioHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    art: Botanical? = null,
) {
    val p = Solomus.palette
    val t = Solomus.type
    Box(modifier.fillMaxWidth()) {
        if (art != null) {
            BotanicalArt(art, 108.dp, Modifier.align(Alignment.TopEnd).padding(top = 4.dp), alpha = 0.55f)
        }
        Column(Modifier.padding(end = if (art != null) 72.dp else 0.dp)) {
            HandNote(eyebrow.lowercase(), color = p.secondary, rotation = -1.5f)
            Spacer(Modifier.height(4.dp))
            Text(
                title, style = t.title.copy(fontSize = t.title.fontSize * 1.25f), color = p.ink,
                modifier = Modifier.semantics { heading() },
            )
            Box(Modifier.padding(top = 4.dp).width(64.dp).height(6.dp).handUnderline(p.secondary.copy(alpha = 0.55f), offset = 0.dp))
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = t.titleItalic.copy(fontSize = t.titleItalic.fontSize * 0.82f), color = p.inkSoft)
            }
        }
    }
}

// ---------- Superfícies ----------

/** Cartão cujo acabamento segue a preferência "Aparência dos cartões". */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accent: Color? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = Solomus.palette
    val style = Solomus.appearance.cardStyle
    val shape = RoundedCornerShape(
        when (style) {
            CardStyle.MINIMAL -> 2.dp
            CardStyle.INDEX -> 3.dp
            else -> 14.dp
        },
    )
    val bg = when (style) {
        CardStyle.INDEX -> p.surfaceRaised
        CardStyle.PAPER -> p.surface
        CardStyle.SOLID -> p.paperDeep
        CardStyle.MINIMAL -> Color.Transparent
    }
    val border = when (style) {
        CardStyle.PAPER -> BorderStroke(1.dp, p.rule)
        CardStyle.INDEX -> BorderStroke(0.8.dp, p.rule.copy(alpha = 0.8f))
        else -> null
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = bg,
        border = border,
        shadowElevation = if (style == CardStyle.INDEX) 1.5.dp else 0.dp,
        onClick = onClick ?: {},
        enabled = onClick != null,
    ) {
        Box(
            if (style == CardStyle.INDEX) {
                // Ficha de arquivo: filete duplo no topo, na cor da margem.
                Modifier.drawBehind {
                    drawRect(p.margin.copy(alpha = 0.75f), size = androidx.compose.ui.geometry.Size(size.width, 2.5.dp.toPx()))
                    drawRect(
                        p.margin.copy(alpha = 0.35f),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, 5.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()),
                    )
                }
            } else {
                Modifier
            },
        ) {
            if (accent != null) {
                Box(Modifier.align(Alignment.CenterStart).width(3.dp).height(36.dp).background(accent))
            }
            Column(Modifier.padding(contentPadding), content = content)
        }
        if (style == CardStyle.MINIMAL) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { HairLine(Modifier.fillMaxWidth()) }
        }
    }
}

// ---------- Etiquetas e filtros ----------

@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = Solomus.palette.inkSoft, onClick: (() -> Unit)? = null) {
    val p = Solomus.palette
    Text(
        text = text,
        style = Solomus.type.metaSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, p.rule, RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    dotColor: Color? = null,
) {
    val p = Solomus.palette
    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) p.ink else Color.Transparent)
            .border(1.dp, if (selected) p.ink else p.rule, RoundedCornerShape(50))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dotColor != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        if (leading != null) Icon(leading, null, Modifier.size(15.dp), tint = if (selected) p.paper else p.inkSoft)
        Text(text, style = Solomus.type.metaSmall, color = if (selected) p.paper else p.ink, maxLines = 1)
    }
}

// ---------- Campos ----------

/** Campo editorial: rótulo em versalete, texto serifado e sublinhado fino. */
@Composable
fun UnderlineField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    textStyle: TextStyle = Solomus.type.body,
    singleLine: Boolean = true,
    minLines: Int = 1,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    imeAction: ImeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    supporting: String? = null,
) {
    val p = Solomus.palette
    Column(modifier.fillMaxWidth()) {
        SmallCaps(label)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = textStyle.copy(color = p.ink),
            singleLine = singleLine,
            minLines = minLines,
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = imeAction),
            keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
            modifier = Modifier.fillMaxWidth().semantics { },
            decorationBox = { inner ->
                Column {
                    Box(Modifier.padding(vertical = 6.dp)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(placeholder, style = textStyle, color = p.inkFaint.copy(alpha = 0.7f))
                        }
                        inner()
                    }
                    HairLine(Modifier.fillMaxWidth(), color = if (value.isEmpty()) p.rule else p.inkFaint)
                }
            },
        )
        if (supporting != null) {
            Spacer(Modifier.height(4.dp))
            Text(supporting, style = Solomus.type.metaSmall, color = p.inkFaint)
        }
    }
}

// ---------- Estados vazios ----------

@Composable
fun EmptyState(
    art: Botanical,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    val p = Solomus.palette
    Column(modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BotanicalArt(art, 132.dp, alpha = 0.8f)
        Spacer(Modifier.height(18.dp))
        Text(title, style = Solomus.type.wordSmall, color = p.ink)
        Spacer(Modifier.height(8.dp))
        Text(
            message, style = Solomus.type.bodySmall, color = p.inkSoft,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(20.dp))
        actions()
    }
}

// ---------- Botões ----------

@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val p = Solomus.palette
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) p.ink else p.rule)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = p.paper); Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Solomus.type.meta.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = p.paper)
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = Solomus.palette.ink) {
    val p = Solomus.palette
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, p.rule, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = color); Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Solomus.type.meta, color = color)
    }
}

/** Botão de ação discreto, circular, com área de toque de 48dp. */
@Composable
fun RoundAction(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Solomus.palette.ink, size: Dp = 48.dp, outlined: Boolean = false) {
    val p = Solomus.palette
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .then(if (outlined) Modifier.border(1.dp, p.rule, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}
