package com.solomus.app.ui.stats

import androidx.compose.foundation.Canvas
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.CategoryUsage
import com.solomus.app.data.db.WordFull
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.EmptyState
import com.solomus.app.ui.components.FolioHeader
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.util.Dates
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class StatsState(
    val loading: Boolean = true,
    val total: Int = 0,
    val favorites: Int = 0,
    val byLanguage: List<Pair<String, Int>> = emptyList(),
    val categories: List<CategoryUsage> = emptyList(),
    val growth: List<Pair<YearMonth, Int>> = emptyList(),
    val firstAt: Long? = null,
    val recent: List<WordFull> = emptyList(),
    val relations: Int = 0,
)

object CollectionStats {
    /** Total acumulado por mês, do primeiro mês com palavras até o mês atual (no máximo 24 meses). */
    fun growth(createdAt: List<Long>, now: LocalDate = LocalDate.now()): List<Pair<YearMonth, Int>> {
        if (createdAt.isEmpty()) return emptyList()
        val months = createdAt.map { YearMonth.from(Dates.toLocalDate(it)) }
        val end = YearMonth.from(now)
        var start = months.min()
        if (start.plusMonths(23).isBefore(end)) start = end.minusMonths(23)
        val perMonth = months.groupingBy { it }.eachCount()
        var running = months.count { it.isBefore(start) }
        val out = mutableListOf<Pair<YearMonth, Int>>()
        var m = start
        while (!m.isAfter(end)) {
            running += perMonth[m] ?: 0
            out += m to running
            m = m.plusMonths(1)
        }
        return out
    }

    fun byLanguage(words: List<WordFull>): List<Pair<String, Int>> =
        words.groupingBy { it.language?.name ?: "Sem idioma" }.eachCount().toList().sortedByDescending { it.second }
}

class StatsViewModel(c: AppContainer) : ViewModel() {
    val state: StateFlow<StatsState> = combine(
        c.library.observeWords(), c.library.observeCategoryUsage(), c.database.relationDao().observeCount(),
    ) { words, cats, relations ->
        StatsState(
            loading = false,
            total = words.size,
            favorites = words.count { it.word.favorite },
            byLanguage = CollectionStats.byLanguage(words),
            categories = cats.take(8),
            growth = CollectionStats.growth(words.map { it.word.createdAt }),
            firstAt = words.minOfOrNull { it.word.createdAt },
            recent = words.take(5),
            relations = relations,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsState())
}

@Composable
fun StatsScreen(onBack: () -> Unit, openWord: (Long) -> Unit) {
    val vm = solomusViewModel { StatsViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val p = Solomus.palette
    val t = Solomus.type

    Column(Modifier.fillMaxSize().notebookPage()) {
        Row(Modifier.statusBarsPadding().padding(8.dp)) { RoundAction(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", onBack) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding()) {
            FolioHeader("Estatísticas", "Notas sobre a coleção", subtitle = "Um retrato discreto do que foi recolhido.", art = Botanical.SEEDHEAD)
            Spacer(Modifier.height(26.dp))
            if (!s.loading && s.total == 0) {
                EmptyState(Botanical.LEAF, "Ainda não há o que contar", "As estatísticas aparecem quando a biblioteca tiver palavras.")
                return@Column
            }

            // Números principais, como numeração editorial
            Row(Modifier.fillMaxWidth()) {
                Figure("${s.total}", "palavras", Modifier.weight(1f))
                Figure("${s.byLanguage.count { it.first != "Sem idioma" }}", "idiomas", Modifier.weight(1f))
                Figure("${s.favorites}", "favoritas", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            HairLine(Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            s.firstAt?.let { Text("Primeira palavra guardada em ${Dates.long(it)}.", style = t.bodySmall, color = p.inkSoft) }
            s.byLanguage.firstOrNull { it.first != "Sem idioma" }?.let {
                Text("O idioma mais presente é o ${it.first.lowercase()}, com ${it.second} ${if (it.second == 1) "palavra" else "palavras"}.", style = t.bodySmall, color = p.inkSoft)
            }
            if (s.relations > 0) Text("${s.relations} ${if (s.relations == 1) "relação" else "relações"} entre palavras.", style = t.bodySmall, color = p.inkSoft)

            Spacer(Modifier.height(30.dp))
            SectionLabel("Por idioma")
            Spacer(Modifier.height(14.dp))
            val max = s.byLanguage.maxOfOrNull { it.second } ?: 1
            s.byLanguage.forEach { (name, count) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) { contentDescription = "$name: $count" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, style = t.meta, color = p.ink, modifier = Modifier.width(110.dp), maxLines = 1)
                    Box(Modifier.weight(1f).height(10.dp)) {
                        Box(
                            Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / max)
                                .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(p.accent),
                        )
                    }
                    Text("$count", style = t.mono, color = p.inkSoft, modifier = Modifier.width(44.dp).padding(start = 10.dp))
                }
            }

            if (s.growth.size > 1) {
                Spacer(Modifier.height(30.dp))
                SectionLabel("Evolução da coleção")
                Spacer(Modifier.height(14.dp))
                GrowthChart(s.growth)
            }

            if (s.categories.isNotEmpty()) {
                Spacer(Modifier.height(30.dp))
                SectionLabel("Categorias mais usadas")
                Spacer(Modifier.height(8.dp))
                s.categories.forEachIndexed { i, c ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}.", style = t.mono, color = p.inkFaint, modifier = Modifier.width(32.dp))
                        Text(c.name, style = t.titleItalic.copy(fontSize = 19.sp), color = p.ink, modifier = Modifier.weight(1f))
                        Text("${c.uses}", style = t.mono, color = p.inkSoft)
                    }
                    HairLine(Modifier.fillMaxWidth())
                }
            }

            Spacer(Modifier.height(30.dp))
            SectionLabel("Adicionadas recentemente")
            Spacer(Modifier.height(8.dp))
            s.recent.forEach { w ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { openWord(w.word.id) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(w.word.headword, style = t.wordSmall, color = p.ink, modifier = Modifier.weight(1f))
                    Text(Dates.short(w.word.createdAt), style = t.mono.copy(fontSize = 12.sp), color = p.inkFaint)
                }
                HairLine(Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = Solomus.type.wordLarge, color = Solomus.palette.ink)
        Text(label, style = Solomus.type.titleItalic.copy(fontSize = 16.sp), color = Solomus.palette.inkSoft)
    }
}

/** Linha do total acumulado: série única, linha de 2dp, área muito leve, rótulos só nas extremidades. */
@Composable
private fun GrowthChart(points: List<Pair<YearMonth, Int>>) {
    val p = Solomus.palette
    val t = Solomus.type
    val max = points.maxOf { it.second }.coerceAtLeast(1)
    val description = "Total acumulado: de ${points.first().second} em ${Dates.shortMonth(points.first().first.atDay(1))} " +
        "para ${points.last().second} em ${Dates.shortMonth(points.last().first.atDay(1))}."
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val w = size.width
            val h = size.height
            val step = w / (points.size - 1)
            fun pt(i: Int) = Offset(i * step, h - (points[i].second.toFloat() / max) * (h - 8.dp.toPx()))
            for (g in 1..3) {
                val y = h * g / 4f
                drawLine(p.rule.copy(alpha = 0.6f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            drawLine(p.inkFaint, Offset(0f, h), Offset(w, h), strokeWidth = 1f)
            val line = Path().apply { points.indices.forEach { i -> if (i == 0) moveTo(pt(i).x, pt(i).y) else lineTo(pt(i).x, pt(i).y) } }
            val area = Path().apply { addPath(line); lineTo(w, h); lineTo(0f, h); close() }
            drawPath(area, p.accent.copy(alpha = 0.10f))
            drawPath(line, p.accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(p.paper, 6.dp.toPx(), pt(points.lastIndex))
            drawCircle(p.accent, 4.dp.toPx(), pt(points.lastIndex))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(Dates.shortMonth(points.first().first.atDay(1)), style = t.metaSmall, color = p.inkFaint)
            Spacer(Modifier.weight(1f))
            Text("${points.last().second} hoje", style = t.metaSmall, color = p.inkSoft)
        }
    }
}
