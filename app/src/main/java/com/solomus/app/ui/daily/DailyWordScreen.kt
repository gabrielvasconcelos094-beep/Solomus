package com.solomus.app.ui.daily

import com.solomus.app.ui.components.FitText
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import com.solomus.app.ui.components.RichTextView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.DailyWordRow
import com.solomus.app.data.db.WordFull
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.BotanicalArt
import com.solomus.app.ui.components.EmptyState
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.HandNote
import com.solomus.app.ui.components.LanguageLine
import com.solomus.app.ui.components.OrnamentDivider
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.util.Dates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DailyState(
    val loading: Boolean = true,
    val day: LocalDate = LocalDate.now(),
    val word: WordFull? = null,
    val history: List<DailyWordRow> = emptyList(),
    val libraryEmpty: Boolean = false,
    val previousDay: LocalDate? = null,
    val nextDay: LocalDate? = null,
)

class DailyViewModel(private val c: AppContainer) : ViewModel() {
    private val selected = MutableStateFlow(LocalDate.now())

    init {
        // Escolhe a palavra de hoje assim que houver palavras (inclusive se a primeira for adicionada agora).
        // Também escolhe outra se a palavra de hoje for excluída (o registro some em cascata).
        viewModelScope.launch {
            combine(c.daily.observeHistory(), c.library.observeCount()) { history, count ->
                count > 0 && history.none { it.day == LocalDate.now().toString() }
            }.distinctUntilChanged().collect { missing ->
                if (missing) c.daily.wordIdFor(LocalDate.now(), c.settings.current().dailyPrefersFavorites)
            }
        }
    }

    val state: StateFlow<DailyState> = combine(selected, c.daily.observeHistory(), c.library.observeWords()) { day, history, words ->
        val entry = history.firstOrNull { it.day == day.toString() }
        val days = history.map { LocalDate.parse(it.day) }.sorted()
        DailyState(
            loading = false,
            day = day,
            word = entry?.let { e -> words.firstOrNull { it.word.id == e.word.id } },
            history = history,
            libraryEmpty = words.isEmpty(),
            previousDay = days.lastOrNull { it < day },
            nextDay = days.firstOrNull { it > day },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyState())

    fun select(day: LocalDate) {
        selected.value = day
    }
}

@Composable
fun DailyWordScreen(contentPadding: PaddingValues, openWord: (Long) -> Unit, onAdd: () -> Unit) {
    val vm = solomusViewModel { DailyViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalActions.current
    val p = Solomus.palette
    val t = Solomus.type
    val today = LocalDate.now()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = contentPadding.calculateBottomPadding() + 96.dp),
    ) {
        item {
            Spacer(Modifier.statusBarsPadding().height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundAction(
                    Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Dia anterior",
                    { state.previousDay?.let(vm::select) }, tint = if (state.previousDay != null) p.ink else p.rule,
                )
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    SmallCaps(if (state.day == today) "Palavra do dia" else "Palavra de outro dia", color = p.secondary)
                    Spacer(Modifier.height(2.dp))
                    // Como a data no alto de uma página de diário.
                    HandNote(Dates.weekday(state.day).lowercase() + ",", color = p.ink, rotation = -1.5f, size = 26.sp)
                    HandNote(Dates.long(state.day), color = p.inkSoft, rotation = -1.5f, size = 19.sp)
                }
                RoundAction(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Dia seguinte",
                    { state.nextDay?.let(vm::select) }, tint = if (state.nextDay != null) p.ink else p.rule,
                )
            }
            Spacer(Modifier.height(18.dp))
            HairLine(Modifier.fillMaxWidth())
        }

        item {
            AnimatedContent(state.word, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "daily") { w ->
                when {
                    w != null -> DailyCard(w, onListen = { actions.speak(w.word, w.language) }, onOpen = { openWord(w.word.id) })
                    state.loading -> Spacer(Modifier.height(300.dp))
                    state.libraryEmpty -> EmptyState(
                        Botanical.FLOWER, "Ainda não há palavra do dia",
                        "A cada dia, uma palavra da sua própria biblioteca será escolhida aqui. Comece guardando uma.",
                    ) { GhostButton("Guardar uma palavra", onAdd) }
                    else -> EmptyState(Botanical.LEAF, "Nenhuma palavra neste dia", "O caderno não foi aberto neste dia.")
                }
            }
        }

        if (state.day != today && state.history.any { it.day == today.toString() }) {
            item {
                GhostButton("Voltar para hoje", { vm.select(today) }, Modifier.padding(vertical = 8.dp))
            }
        }

        val past = state.history.filter { it.day != state.day.toString() }
        if (past.isNotEmpty()) {
            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("Dias anteriores")
                Spacer(Modifier.height(4.dp))
            }
            items(past, key = { it.day }) { row ->
                val date = LocalDate.parse(row.day)
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { vm.select(date) }
                        .semantics(mergeDescendants = true) { contentDescription = "${Dates.long(date)}: ${row.word.headword}" }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Dates.short(date), style = t.mono.copy(fontSize = 12.sp), color = p.inkFaint, modifier = Modifier.width(104.dp))
                    Text(row.word.headword, style = t.wordSmall, color = p.ink, modifier = Modifier.weight(1f))
                }
                HairLine(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun DailyCard(w: WordFull, onListen: () -> Unit, onOpen: () -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    Column(Modifier.fillMaxWidth().padding(top = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BotanicalArt(Botanical.forSeed(w.word.id), 120.dp, alpha = 0.7f)
        Spacer(Modifier.height(18.dp))
        w.language?.let { LanguageLine(it, showEndonym = true) }
        Spacer(Modifier.height(14.dp))
        FitText(w.word.headword, t.wordHero.copy(fontSize = 70.sp), p.ink, textAlign = TextAlign.Center)
        val script = w.romanization.orEmpty()
        if (script.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(script, style = t.titleItalic, color = p.inkSoft, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundAction(Icons.AutoMirrored.Outlined.VolumeUp, "Ouvir a pronúncia", onListen, tint = p.accent, outlined = true, size = 44.dp)
            w.word.ipa?.let {
                Spacer(Modifier.width(12.dp))
                Text("/${it.trim('/', '[', ']')}/", style = t.mono, color = p.accent)
            }
        }
        Spacer(Modifier.height(22.dp))
        OrnamentDivider()
        Spacer(Modifier.height(18.dp))
        w.word.translation?.let {
            Text(it, style = t.titleItalic.copy(fontSize = 24.sp), color = p.ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
        }
        w.word.definition?.let {
            // Listas ficam alinhadas à esquerda; parágrafos simples, centralizados.
            val hasList = com.solomus.app.domain.RichText.blocks(it).any { b -> b.kind != com.solomus.app.domain.RichText.LineKind.Plain }
            RichTextView(it, t.body, p.inkSoft, Modifier.fillMaxWidth(), textAlign = if (hasList) TextAlign.Start else TextAlign.Center)
            Spacer(Modifier.height(12.dp))
        }
        w.word.note?.let {
            Spacer(Modifier.height(6.dp))
            SmallCaps("Anotação")
            Spacer(Modifier.height(6.dp))
            Text(it, style = t.quote, color = p.inkSoft, textAlign = TextAlign.Center)
        }
        if (w.word.translation == null && w.word.definition == null && w.word.note == null) {
            Text("Esta ficha ainda guarda apenas a palavra. Que tal completá-la?", style = t.bodySmall, color = p.inkFaint, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(22.dp))
        Box(Modifier.clickable(role = Role.Button, onClick = onOpen).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("abrir a ficha completa", style = t.meta, color = p.accent)
                Spacer(Modifier.width(6.dp))
                androidx.compose.material3.Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = p.accent)
            }
        }
    }
}
