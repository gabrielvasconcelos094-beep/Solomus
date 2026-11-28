package com.solomus.app.ui.home

import com.solomus.app.ui.components.FitText
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.WordFull
import com.solomus.app.data.repo.SampleLibrary
import com.solomus.app.domain.Roman
import com.solomus.app.domain.catalogNumber
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.BotanicalArt
import com.solomus.app.ui.components.BotanicalSymbol
import com.solomus.app.ui.components.EmptyState
import com.solomus.app.ui.components.HandNote
import com.solomus.app.ui.components.LanguageLine
import com.solomus.app.ui.components.LeaderRow
import com.solomus.app.ui.components.Tape
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.InkButton
import com.solomus.app.ui.components.OrnamentDivider
import com.solomus.app.ui.components.PaperCard
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.SymbolIcon
import com.solomus.app.ui.components.WordChipCard
import com.solomus.app.ui.components.a11y
import com.solomus.app.ui.components.summary
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.util.Dates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

private val inscriptions = listOf(
    "Cada palavra é uma pequena descoberta.",
    "Recolher palavras como quem recolhe folhas pelo caminho.",
    "O que se nomeia com cuidado não se perde.",
    "Uma palavra guardada é uma paisagem guardada.",
    "Há palavras que só florescem em outra língua.",
    "Ler devagar, colher devagar.",
    "Toda língua é um jardim que ninguém termina.",
)

data class HomeState(
    val loading: Boolean = true,
    val total: Int = 0,
    val featured: WordFull? = null,
    val recent: List<WordFull> = emptyList(),
    val collections: List<CollectionWithCount> = emptyList(),
    val firstAddedAt: Long? = null,
    val numbers: Map<Long, Int> = emptyMap(),
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val featuredSeed = MutableStateFlow(Random.nextLong())

    val state: StateFlow<HomeState> = combine(
        c.library.observeWords(),
        c.library.observeCollections(),
        c.library.observeCatalogNumbers(),
        featuredSeed,
    ) { words, collections, numbers, seed ->
        HomeState(
            loading = false,
            total = words.size,
            featured = if (words.isEmpty()) null else words[Random(seed).nextInt(words.size)],
            recent = words.take(8),
            collections = collections,
            firstAddedAt = words.minOfOrNull { it.word.createdAt },
            numbers = numbers,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun reshuffle() {
        featuredSeed.value = Random.nextLong()
    }

    fun installSamples() {
        viewModelScope.launch { SampleLibrary.install(c.library) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    openWord: (Long) -> Unit,
    openLibrary: () -> Unit,
    openCollection: (Long) -> Unit,
    openCollections: () -> Unit,
    openContemplative: () -> Unit,
    openStats: () -> Unit,
) {
    val vm = solomusViewModel { HomeViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalActions.current
    val p = Solomus.palette
    val t = Solomus.type

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 24.dp, end = 24.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
        ),
    ) {
        // ----- Folha de rosto do caderno -----
        item(key = "masthead") {
            Column(Modifier.statusBarsPadding().padding(top = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallCaps("Caderno de palavras")
                    Spacer(Modifier.weight(1f))
                    Text("VOL. I · ${LocalDate.now().year}", style = t.mono.copy(fontSize = 11.sp), color = p.inkFaint)
                }
                Spacer(Modifier.height(10.dp))
                HairLine(Modifier.fillMaxWidth(), color = p.ink.copy(alpha = 0.55f))
                Spacer(Modifier.height(3.dp))
                HairLine(Modifier.fillMaxWidth(), color = p.ink.copy(alpha = 0.25f))
                Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    BotanicalArt(Botanical.QUILL, 128.dp, Modifier.align(Alignment.TopEnd), alpha = 0.9f)
                    Column(Modifier.padding(top = 44.dp, end = 64.dp)) {
                        Text(
                            "Solomus",
                            style = t.wordHero.copy(fontSize = 76.sp, fontWeight = FontWeight.Light, fontStyle = FontStyle.Italic),
                            color = p.ink,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("caderno de palavras recolhidas", style = t.titleItalic, color = p.inkSoft, modifier = Modifier.padding(end = 40.dp))
                    }
                }
                Spacer(Modifier.height(26.dp))
                // "Este caderno pertence a…", como na primeira folha de um caderno de verdade.
                LeaderRow(
                    leading = { SmallCaps("este caderno pertence a") },
                    trailing = "",
                )
                HandNote("quem recolhe palavras pelo caminho", Modifier.padding(start = 6.dp, top = 2.dp), color = p.accent, rotation = -1.5f)
                Spacer(Modifier.height(22.dp))
                Text(
                    "“" + inscriptions[(LocalDate.now().toEpochDay() % inscriptions.size).toInt()] + "”",
                    style = t.quote, color = p.inkSoft,
                )
                Spacer(Modifier.height(22.dp))
                OrnamentDivider()
            }
        }

        if (!state.loading && state.total == 0) {
            item(key = "empty") {
                EmptyState(
                    art = Botanical.SEEDHEAD,
                    title = "O caderno está em branco",
                    message = "Guarde a primeira palavra que encontrar em um livro, uma conversa ou um filme. Basta escrevê-la — o resto pode vir depois.",
                ) {
                    InkButton("Guardar a primeira palavra", onClick = { actions.openQuickAdd(null) })
                    Spacer(Modifier.height(10.dp))
                    GhostButton("Começar com palavras de exemplo", onClick = vm::installSamples)
                }
            }
            return@LazyColumn
        }

        // ----- Contagem -----
        item(key = "count") {
            Row(Modifier.padding(vertical = 22.dp), verticalAlignment = Alignment.Bottom) {
                Text("${state.total}", style = t.wordHero.copy(fontSize = 56.sp), color = p.accent)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.padding(bottom = 6.dp)) {
                    Text(if (state.total == 1) "palavra guardada" else "palavras guardadas", style = t.titleItalic, color = p.ink)
                    state.firstAddedAt?.let { HandNote("desde ${Dates.monthYear(it)}", color = p.inkSoft, rotation = 0f, size = 18.sp) }
                }
            }
        }

        // ----- Em destaque -----
        state.featured?.let { featured ->
            item(key = "featured") {
                SectionLabel("Em destaque") {
                    Icon(
                        Icons.Outlined.Shuffle, "Outra palavra",
                        Modifier.clickable(role = Role.Button, onClick = vm::reshuffle).padding(8.dp),
                        tint = p.inkSoft,
                    )
                }
                Spacer(Modifier.height(14.dp))
                AnimatedContent(featured, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "featured") { w ->
                    FeaturedCard(w, state.numbers[w.word.id]) { openWord(w.word.id) }
                }
                Spacer(Modifier.height(18.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("Biblioteca", openLibrary, icon = Icons.AutoMirrored.Outlined.MenuBook)
                    GhostButton("Contemplar", openContemplative, icon = Icons.Outlined.AutoAwesome)
                    GhostButton("Estatísticas", openStats, icon = Icons.Outlined.BarChart)
                }
                Spacer(Modifier.height(30.dp))
            }
        }

        // ----- Recém-colhidas -----
        if (state.recent.isNotEmpty()) {
            item(key = "recent") {
                SectionLabel("Recém-colhidas")
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.recent, key = { it.word.id }) { w -> WordChipCard(w, onClick = { openWord(w.word.id) }) }
                }
                Spacer(Modifier.height(30.dp))
            }
        }

        // ----- Capítulos -----
        item(key = "chapters") {
            SectionLabel("Sumário") {
                Text(
                    "ver todos", style = t.metaSmall, color = p.accent,
                    modifier = Modifier.clickable(role = Role.Button, onClick = openCollections).padding(8.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
            if (state.collections.isEmpty()) {
                Text(
                    "Agrupe palavras em coleções — palavras da natureza, palavras intraduzíveis, palavras sobre o tempo.",
                    style = t.bodySmall, color = p.inkSoft, modifier = Modifier.padding(vertical = 12.dp),
                )
                GhostButton("Criar uma coleção", openCollections)
            }
        }
        items(state.collections.take(5), key = { "c" + it.collection.id }) { c ->
            ChapterRow(index = state.collections.indexOf(c) + 1, item = c, onClick = { openCollection(c.collection.id) })
        }
        item(key = "end") {
            Spacer(Modifier.height(30.dp))
            OrnamentDivider()
        }
    }
}

@Composable
private fun FeaturedCard(w: WordFull, number: Int?, onClick: () -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    Box(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        PaperCard(
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "Em destaque: " + w.a11y() },
            onClick = onClick,
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                w.language?.let { LanguageLine(it) } ?: SmallCaps("Palavra", color = p.secondary)
                Spacer(Modifier.weight(1f))
                number?.let { HandNote(catalogNumber(it).replace("Nº ", "nº "), color = p.inkFaint, size = 18.sp, rotation = 3f) }
            }
            Spacer(Modifier.height(16.dp))
            FitText(w.word.headword, t.wordHero, p.ink)
            val sub = w.romanization.orEmpty()
            if (sub.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(sub, style = t.titleItalic, color = p.inkSoft)
            }
            w.word.ipa?.let {
                Spacer(Modifier.height(6.dp))
                Text("/${it.trim('/', '[', ']')}/", style = t.mono, color = p.accent)
            }
            w.summary()?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, style = t.body, color = p.inkSoft, maxLines = 3)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HandNote("abrir a ficha", color = p.accent, rotation = 0f, size = 19.sp)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = p.accent, modifier = Modifier.padding(top = 1.dp).width(16.dp))
            }
        }
        // Fita adesiva prendendo a ficha à página.
        Tape(Modifier.align(Alignment.TopCenter).offset(y = (-10).dp), rotation = -3f)
    }
}

/** Capítulo como linha de sumário: numeral romano, título, pontilhado de guia e número de palavras. */
@Composable
fun ChapterRow(index: Int, item: CollectionWithCount, onClick: () -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    val color = CollectionColors.ink(item.collection.colorKey)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Capítulo ${Roman.of(index)}, ${item.collection.name}, ${item.wordCount} palavras"
            }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(Roman.of(index), style = t.titleItalic, color = color, modifier = Modifier.width(46.dp).padding(top = 2.dp))
        Column(Modifier.weight(1f)) {
            LeaderRow(
                leading = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BotanicalSymbol.fromKey(item.collection.symbolKey)?.let {
                            SymbolIcon(it, color, 18.dp); Spacer(Modifier.width(8.dp))
                        }
                        Text(item.collection.name, style = t.wordSmall, color = p.ink, maxLines = 2)
                    }
                },
                trailing = "${item.wordCount}",
            )
            item.collection.description?.let {
                Text(it, style = t.bodySmall.copy(fontStyle = FontStyle.Italic), color = p.inkSoft, maxLines = 2, modifier = Modifier.padding(top = 2.dp, end = 32.dp))
            }
        }
    }
}
