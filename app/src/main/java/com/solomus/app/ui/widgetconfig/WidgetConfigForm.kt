package com.solomus.app.ui.widgetconfig

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solomus.app.R
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.WidgetConfigEntity
import com.solomus.app.data.settings.WIDGET_INTERVALS
import com.solomus.app.data.settings.WidgetDefaults
import com.solomus.app.data.settings.WidgetStyle
import com.solomus.app.data.settings.WidgetTheme
import com.solomus.app.data.settings.intervalLabel
import com.solomus.app.domain.WordOrder
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Fonts
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.widget.WidgetPalette

/** Valores editáveis de um widget (ou das preferências padrão de novos widgets). */
data class WidgetForm(
    val style: WidgetStyle,
    val theme: WidgetTheme,
    val intervalMinutes: Int,
    val order: WordOrder,
    val favoritesOnly: Boolean,
    val collectionId: Long?,
    val languageId: Long?,
    val showNumber: Boolean,
    val showNextButton: Boolean,
) {
    fun toDefaults() = WidgetDefaults(style, theme, intervalMinutes, order, favoritesOnly, collectionId, languageId, showNumber, showNextButton)
    fun applyTo(c: WidgetConfigEntity) = c.copy(
        style = style.key, theme = theme.key, intervalMinutes = intervalMinutes, order = order.key,
        favoritesOnly = favoritesOnly, collectionId = collectionId, languageId = languageId,
        showNumber = showNumber, showNextButton = showNextButton,
    )

    companion object {
        fun from(d: WidgetDefaults) = WidgetForm(d.style, d.theme, d.intervalMinutes, d.order, d.favoritesOnly, d.collectionId, d.languageId, d.showNumber, d.showNextButton)
        fun from(c: WidgetConfigEntity) = WidgetForm(
            WidgetStyle.fromKey(c.style), WidgetTheme.fromKey(c.theme), c.intervalMinutes, WordOrder.fromKey(c.order),
            c.favoritesOnly, c.collectionId, c.languageId, c.showNumber, c.showNextButton,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetConfigForm(
    form: WidgetForm,
    onChange: (WidgetForm) -> Unit,
    languages: List<LanguageEntity>,
    collections: List<CollectionWithCount>,
    sampleWord: String,
    sampleLanguage: String?,
) {
    val p = Solomus.palette
    val t = Solomus.type
    Column {
        WidgetPreview(form, sampleWord, sampleLanguage, collections.firstOrNull { it.collection.id == form.collectionId }?.collection?.name)
        Spacer(Modifier.height(26.dp))

        SectionLabel("Modelo")
        Spacer(Modifier.height(10.dp))
        WidgetStyle.entries.forEach { s ->
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onChange(form.copy(style = s)) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(18.dp).clip(RoundedCornerShape(50))
                        .border(1.5.dp, if (s == form.style) p.accent else p.inkFaint, RoundedCornerShape(50))
                        .padding(4.dp).clip(RoundedCornerShape(50)).background(if (s == form.style) p.accent else Color.Transparent),
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(s.label, style = t.wordSmall.copy(fontSize = 20.sp), color = p.ink)
                    Text(s.description, style = t.metaSmall, color = p.inkFaint)
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Fundo e tema")
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WidgetTheme.entries.forEach { th -> ThemeSwatch(th, th == form.theme) { onChange(form.copy(theme = th)) } }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Intervalo de troca")
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WIDGET_INTERVALS.forEach { m -> FilterPill(intervalLabel(m), form.intervalMinutes == m, { onChange(form.copy(intervalMinutes = m)) }) }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "O Android pode atrasar as trocas para economizar bateria (modo soneca, economia de energia). " +
                "Você sempre pode avançar manualmente tocando na seta do widget.",
            style = t.metaSmall, color = p.inkFaint,
        )

        Spacer(Modifier.height(22.dp))
        SectionLabel("Ordem e seleção")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WordOrder.entries.forEach { o -> FilterPill(o.label, form.order == o, { onChange(form.copy(order = o)) }) }
        }
        Spacer(Modifier.height(8.dp))
        ToggleRow("Somente favoritas", form.favoritesOnly) { onChange(form.copy(favoritesOnly = it)) }
        Spacer(Modifier.height(10.dp))
        SmallCaps("Coleção")
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Toda a biblioteca", form.collectionId == null, { onChange(form.copy(collectionId = null)) })
            collections.forEach { c ->
                FilterPill(c.collection.name, form.collectionId == c.collection.id, { onChange(form.copy(collectionId = c.collection.id)) }, dotColor = CollectionColors.of(c.collection.colorKey))
            }
        }
        Spacer(Modifier.height(14.dp))
        SmallCaps("Idioma")
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Todos", form.languageId == null, { onChange(form.copy(languageId = null)) })
            languages.forEach { l -> FilterPill(l.name, form.languageId == l.id, { onChange(form.copy(languageId = l.id)) }) }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Detalhes")
        ToggleRow("Mostrar numeração", form.showNumber) { onChange(form.copy(showNumber = it)) }
        ToggleRow("Botão de próxima palavra", form.showNextButton) { onChange(form.copy(showNextButton = it)) }
    }
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val p = Solomus.palette
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!value) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Solomus.type.meta, color = p.ink, modifier = Modifier.weight(1f))
        Switch(value, null, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
    }
}

private fun widgetBg(theme: WidgetTheme): Color = when (theme) {
    WidgetTheme.CADERNO -> Color(0xFFF6F1E6)
    WidgetTheme.HERBARIO -> Color(0xFFF3EEE2)
    WidgetTheme.PAPEL -> Color(0xFFEFE4CC)
    WidgetTheme.OLIVA -> Color(0xFFF2EEDF)
    WidgetTheme.TERRACOTA -> Color(0xFFF5EDE3)
    WidgetTheme.EDITORIAL -> Color(0xFFF6F5F1)
    WidgetTheme.KRAFT -> Color(0xFFE2CFAE)
    WidgetTheme.VIAGEM -> Color(0xFFF2F0E8)
    WidgetTheme.NOTURNO -> Color(0xFF1C211B)
    WidgetTheme.CLEAR_LIGHT -> Color(0x29000000)
    WidgetTheme.CLEAR_DARK -> Color(0x38FFFFFF)
}

/** Papel de parede ilustrativo para mostrar os fundos transparentes. */
private val wallpaper = Brush.linearGradient(listOf(Color(0xFF6F7F64), Color(0xFFB9A585), Color(0xFF51604F)))
private val wallpaperLight = Brush.linearGradient(listOf(Color(0xFFE9E1CC), Color(0xFFCAD3BE)))

@Composable
private fun ThemeSwatch(theme: WidgetTheme, selected: Boolean, onClick: () -> Unit) {
    val p = Solomus.palette
    val pal = WidgetPalette.of(theme)
    Column(
        Modifier.width(76.dp).clickable(role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = theme.label + if (selected) ", selecionado" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp, 44.dp).clip(RoundedCornerShape(10.dp))
                .background(if (theme == WidgetTheme.CLEAR_DARK) wallpaperLight else wallpaper)
                .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.rule, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(7.dp)).background(widgetBg(theme)), contentAlignment = Alignment.Center) {
                Text("Aa", fontFamily = Fonts.Cormorant, fontSize = 18.sp, color = Color(pal.word))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(theme.label, style = t11(), color = if (selected) p.ink else p.inkFaint, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun t11() = Solomus.type.metaSmall.copy(fontSize = 11.sp, lineHeight = 13.sp)

/** Prévia do widget com as mesmas cores, fontes e proporções do RemoteViews. */
@Composable
fun WidgetPreview(form: WidgetForm, word: String, language: String?, collection: String?) {
    val pal = WidgetPalette.of(form.theme)
    val wordColor = Color(pal.word)
    val meta = Color(pal.meta)
    val hand = Color(pal.hand)
    val accent = Color(pal.accent)
    val (w, h) = when (form.style) {
        WidgetStyle.ISOLATED -> 200.dp to 64.dp
        WidgetStyle.EDITORIAL, WidgetStyle.ROTATING -> 280.dp to 80.dp
        WidgetStyle.BOTANICAL -> 150.dp to 150.dp
    }
    Box(
        Modifier.fillMaxWidth().height(if (form.style == WidgetStyle.BOTANICAL) 200.dp else 150.dp).clip(RoundedCornerShape(18.dp))
            .background(if (form.theme == WidgetTheme.CLEAR_DARK) wallpaperLight else wallpaper),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(w, h).clip(RoundedCornerShape(18.dp)).background(widgetBg(form.theme))) {
            when (form.style) {
                WidgetStyle.ISOLATED -> Text(word, Modifier.align(Alignment.Center), color = wordColor, fontFamily = Fonts.Cormorant, fontSize = 30.sp, maxLines = 1)
                WidgetStyle.EDITORIAL -> Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Color(pal.margin)))
                    Spacer(Modifier.width(2.dp))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Color(pal.margin).copy(alpha = 0.5f)))
                    Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.Center) {
                        Text(word, color = wordColor, fontFamily = Fonts.Cormorant, fontSize = 28.sp, maxLines = 1, overflow = TextOverflow.Clip)
                        Row {
                            Text((language ?: "solomus").lowercase(), color = hand, fontFamily = Fonts.Hand, fontSize = 15.sp)
                            Spacer(Modifier.width(8.dp))
                            Text("木漏れ日", color = meta, fontFamily = Fonts.Cormorant, fontStyle = FontStyle.Italic, fontSize = 13.sp)
                        }
                    }
                    if (form.showNumber) Text("017", color = meta, fontFamily = Fonts.Mono, fontSize = 10.sp)
                }
                WidgetStyle.ROTATING -> Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 34.dp, top = 9.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (form.showNumber) Text("12 / 48", color = accent, fontFamily = Fonts.Mono, fontSize = 10.sp)
                        Spacer(Modifier.width(10.dp))
                        Text((collection ?: language ?: "").lowercase(), color = hand, fontFamily = Fonts.Hand, fontSize = 14.sp, maxLines = 1)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        Text(word, color = wordColor, fontFamily = Fonts.Cormorant, fontSize = 28.sp, maxLines = 1)
                    }
                }
                WidgetStyle.BOTANICAL -> Column(
                    Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(54.dp)) {
                        Image(painterResource(R.drawable.art_sprig_wash), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(Color(pal.wash)))
                        Image(painterResource(R.drawable.art_sprig_ink), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(Color(pal.pen)))
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(word, color = wordColor, fontFamily = Fonts.Cormorant, fontSize = 26.sp, maxLines = 1)
                    }
                    language?.let { Text(it.lowercase(), color = hand, fontFamily = Fonts.Hand, fontSize = 15.sp) }
                }
            }
            if (form.showNextButton) {
                Image(
                    painterResource(R.drawable.ic_widget_next), null,
                    Modifier.padding(8.dp).size(16.dp).align(if (form.style == WidgetStyle.ROTATING) Alignment.CenterEnd else Alignment.BottomEnd).alpha(0.6f),
                    colorFilter = ColorFilter.tint(accent),
                )
            }
        }
    }
}
