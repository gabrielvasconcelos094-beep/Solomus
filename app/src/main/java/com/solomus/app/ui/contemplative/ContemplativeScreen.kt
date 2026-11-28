package com.solomus.app.ui.contemplative

import com.solomus.app.ui.components.FitText
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.WordFull
import com.solomus.app.domain.WordOrder
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.BotanicalArt
import com.solomus.app.ui.components.EmptyState
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.random.Random

data class ContemplativeOptions(
    val order: WordOrder = WordOrder.RANDOM,
    val languageId: Long? = null,
    val collectionId: Long? = null,
    val seed: Long = Random.nextLong(),
)

data class ContemplativeState(
    val loading: Boolean = true,
    val words: List<WordFull> = emptyList(),
    val options: ContemplativeOptions = ContemplativeOptions(),
    val showDefinition: Boolean = false,
    val languages: List<LanguageEntity> = emptyList(),
    val collections: List<CollectionWithCount> = emptyList(),
)

class ContemplativeViewModel(private val c: AppContainer, collectionId: Long?) : ViewModel() {
    private val options = MutableStateFlow(ContemplativeOptions(collectionId = collectionId))

    val state: StateFlow<ContemplativeState> = combine(
        c.library.observeWords(), options, c.settings.settings, c.library.observeLanguages(), c.library.observeCollections(),
    ) { words, o, s, langs, cols ->
        val filtered = words
            .filter { o.languageId == null || it.word.languageId == o.languageId }
            .filter { o.collectionId == null || it.collections.any { col -> col.id == o.collectionId } }
            .sortedBy { it.word.createdAt }
        ContemplativeState(
            loading = false,
            words = if (o.order == WordOrder.RANDOM) filtered.shuffled(Random(o.seed)) else filtered,
            options = o,
            showDefinition = s.contemplativeShowDefinition,
            languages = langs,
            collections = cols,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContemplativeState())

    fun setOrder(order: WordOrder) = options.update { it.copy(order = order, seed = Random.nextLong()) }
    fun setLanguage(id: Long?) = options.update { it.copy(languageId = id) }
    fun setCollection(id: Long?) = options.update { it.copy(collectionId = id) }
    fun setShowDefinition(v: Boolean) = viewModelScope.launch { c.settings.setContemplativeShowDefinition(v) }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ContemplativeScreen(collectionId: Long?, onClose: () -> Unit, openWord: (Long) -> Unit) {
    val vm = solomusViewModel(key = "contemplate-$collectionId") { ContemplativeViewModel(it, collectionId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val p = Solomus.palette
    val t = Solomus.type
    val scope = rememberCoroutineScope()
    var settingsOpen by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    val pager = rememberPagerState { state.words.size }

    Box(Modifier.fillMaxSize().notebookPage()) {
        if (!state.loading && state.words.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                EmptyState(Botanical.SEEDHEAD, "Nada para contemplar", "Nenhuma palavra corresponde a estes filtros.")
            }
        }
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            key = { if (it < state.words.size) state.words[it].word.id else it },
        ) { page ->
            val w = state.words.getOrNull(page) ?: return@HorizontalPager
            val offset = (pager.currentPage - page + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - offset * 0.85f; translationY = offset * 40f }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { chromeVisible = !chromeVisible }
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                BotanicalArt(Botanical.forSeed(w.word.id), 96.dp, alpha = 0.55f)
                Spacer(Modifier.height(28.dp))
                w.language?.let { com.solomus.app.ui.components.LanguageLine(it, showEndonym = true, color = p.inkFaint) }
                Spacer(Modifier.height(18.dp))
                FitText(
                    w.word.headword, t.wordHero.copy(fontSize = 76.sp), p.ink,
                    Modifier.clickable(role = Role.Button) { openWord(w.word.id) }, textAlign = TextAlign.Center,
                )
                w.romanization?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, style = t.titleItalic.copy(fontSize = 26.sp), color = p.inkSoft, textAlign = TextAlign.Center)
                }
                AnimatedVisibility(
                    state.showDefinition && (w.word.definition != null || w.word.translation != null),
                    enter = fadeIn(tween(600)), exit = fadeOut(tween(400)),
                ) {
                    Column(Modifier.padding(top = 28.dp).widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        HairLine(Modifier.fillMaxWidth(0.2f), color = p.botanical)
                        Spacer(Modifier.height(20.dp))
                        w.word.translation?.let { Text(it, style = t.titleItalic, color = p.ink, textAlign = TextAlign.Center) }
                        w.word.definition?.let {
                            Spacer(Modifier.height(10.dp))
                            val hasList = com.solomus.app.domain.RichText.blocks(it).any { b -> b.kind != com.solomus.app.domain.RichText.LineKind.Plain }
                            com.solomus.app.ui.components.RichTextView(it, t.body, p.inkSoft, Modifier.fillMaxWidth(), textAlign = if (hasList) TextAlign.Start else TextAlign.Center)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(chromeVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundAction(Icons.Outlined.Close, "Sair do modo contemplativo", onClose)
                Spacer(Modifier.weight(1f))
                if (state.words.isNotEmpty()) {
                    // Numeração de página, como no pé de um livro.
                    com.solomus.app.ui.components.HandNote("— ${pager.currentPage + 1} —", color = p.inkFaint, rotation = 0f)
                }
                Spacer(Modifier.weight(1f))
                RoundAction(Icons.Outlined.Tune, "Opções", { settingsOpen = true })
            }
        }
        AnimatedVisibility(chromeVisible && state.words.size > 1, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(Modifier.navigationBarsPadding().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundAction(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Palavra anterior", {
                    scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }
                }, outlined = true)
                Spacer(Modifier.padding(horizontal = 18.dp))
                RoundAction(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Próxima palavra", {
                    scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(state.words.lastIndex)) }
                }, outlined = true)
            }
        }
    }

    if (settingsOpen) {
        ModalBottomSheet(onDismissRequest = { settingsOpen = false }, containerColor = p.paper) {
            ContemplativeOptionsSheet(state, vm, onChanged = { scope.launch { pager.scrollToPage(0) } })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContemplativeOptionsSheet(state: ContemplativeState, vm: ContemplativeViewModel, onChanged: () -> Unit) {
    val p = Solomus.palette
    Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
        SmallCaps("Ordem")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WordOrder.entries.forEach { o -> FilterPill(o.label, state.options.order == o, { vm.setOrder(o); onChanged() }) }
        }
        Spacer(Modifier.height(18.dp))
        SmallCaps("Idioma")
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Todos", state.options.languageId == null, { vm.setLanguage(null); onChanged() })
            state.languages.forEach { l -> FilterPill(l.name, state.options.languageId == l.id, { vm.setLanguage(l.id); onChanged() }) }
        }
        if (state.collections.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            SmallCaps("Coleção")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill("Todas", state.options.collectionId == null, { vm.setCollection(null); onChanged() })
                state.collections.forEach { c ->
                    FilterPill(c.collection.name, state.options.collectionId == c.collection.id, { vm.setCollection(c.collection.id); onChanged() })
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Switch) { vm.setShowDefinition(!state.showDefinition) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Mostrar definição e tradução", style = Solomus.type.meta, color = p.ink, modifier = Modifier.weight(1f))
            Switch(state.showDefinition, null, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
        }
    }
}
