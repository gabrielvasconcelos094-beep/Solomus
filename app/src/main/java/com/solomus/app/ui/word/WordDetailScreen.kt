package com.solomus.app.ui.word

import com.solomus.app.ui.components.FitText
import com.solomus.app.ui.components.image
import com.solomus.app.ui.components.WordImageView
import com.solomus.app.ui.components.ImageViewer
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import com.solomus.app.ui.components.RichTextView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.offset
import com.solomus.app.ui.components.Tape
import com.solomus.app.ui.components.PostmarkStamp
import com.solomus.app.ui.components.LanguageLine
import com.solomus.app.ui.components.HandNote
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.RelatedWordRow
import com.solomus.app.data.db.WordFull
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.catalogNumber
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.CategoryTag
import com.solomus.app.ui.components.BotanicalArt
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.OrnamentDivider
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.Tag
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.util.Dates
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WordDetailState(
    val loading: Boolean = true,
    val word: WordFull? = null,
    val number: Int? = null,
    val relations: List<RelatedWordRow> = emptyList(),
    val suggestions: List<WordFull> = emptyList(),
    val allWords: List<WordFull> = emptyList(),
    val collections: List<CollectionWithCount> = emptyList(),
    val relationTypes: List<com.solomus.app.data.db.RelationTypeEntity> = emptyList(),
) {
    fun typeLabel(key: String): String = relationTypes.firstOrNull { it.key == key }?.label ?: RelationType.fromKey(key).label
}

class WordDetailViewModel(private val c: AppContainer, private val id: Long) : ViewModel() {
    val state: StateFlow<WordDetailState> = combine(
        c.library.observeWord(id),
        c.library.observeRelations(id),
        c.library.observeWords(),
        c.library.observeCatalogNumbers(),
        combine(c.library.observeCollections(), c.library.observeRelationTypes()) { a, b -> a to b },
    ) { word, relations, all, numbers, (collections, types) ->
        WordDetailState(
            relationTypes = types,
            loading = false,
            word = word,
            number = numbers[id],
            relations = relations,
            suggestions = word?.let { RelatedSuggestions.compute(it, all, relations.map { r -> r.word.id }.toSet()) }.orEmpty(),
            allWords = all,
            collections = collections,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WordDetailState())

    fun toggleFavorite() = viewModelScope.launch {
        state.value.word?.let { c.library.setFavorite(id, !it.word.favorite) }
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch { c.library.deleteWord(id); onDone() }

    fun setCollections(selected: Set<Long>) = viewModelScope.launch {
        val current = state.value.word?.collections?.map { it.id }?.toSet().orEmpty()
        (selected - current).forEach { c.library.addToCollection(it, listOf(id)) }
        (current - selected).forEach { c.library.removeFromCollection(it, id) }
    }

    fun createCollectionAndAdd(name: String) = viewModelScope.launch {
        val cid = c.library.saveCollection(null, name, null, "moss", "leaf")
        c.library.addToCollection(cid, listOf(id))
    }

    fun addRelation(otherId: Long, type: String, note: String?, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        onResult(c.library.addRelation(id, otherId, type, note))
    }

    fun removeRelation(relationId: Long) = viewModelScope.launch { c.library.deleteRelation(relationId) }
}

/** Sugestões automáticas de vizinhança: mesma coleção, categoria ou idioma (sem serviços externos). */
object RelatedSuggestions {
    fun compute(target: WordFull, all: List<WordFull>, exclude: Set<Long>, limit: Int = 6): List<WordFull> {
        val cols = target.collections.map { it.id }.toSet()
        val cats = target.categories.map { it.id }.toSet()
        return all.asSequence()
            .filter { it.word.id != target.word.id && it.word.id !in exclude }
            .map { w ->
                val score = w.collections.count { it.id in cols } * 3 +
                    w.categories.count { it.id in cats } * 4 +
                    (if (target.word.languageId != null && w.word.languageId == target.word.languageId) 1 else 0)
                w to score
            }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<WordFull, Int>> { it.second }.thenByDescending { it.first.word.createdAt })
            .take(limit)
            .map { it.first }
            .toList()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordDetailScreen(
    wordId: Long,
    onBack: () -> Unit,
    openWord: (Long) -> Unit,
    openEdit: (Long) -> Unit,
    openCollection: (Long) -> Unit,
) {
    val vm = solomusViewModel(key = "word-$wordId") { WordDetailViewModel(it, wordId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalActions.current
    val p = Solomus.palette
    val t = Solomus.type

    var confirmDelete by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var showCollections by remember { mutableStateOf(false) }
    var showRelation by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var viewImage by remember { mutableStateOf(false) }

    val item = state.word
    LaunchedEffect(state.loading, item) {
        if (!state.loading && item == null) onBack()
    }
    if (item == null) {
        Box(Modifier.fillMaxSize().notebookPage()); return
    }
    val w = item.word

    Column(Modifier.fillMaxSize().notebookPage()) {
        // Barra superior discreta
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundAction(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", onBack)
            Spacer(Modifier.weight(1f))
            RoundAction(
                if (w.favorite) Icons.Filled.LocalFlorist else Icons.Outlined.LocalFlorist,
                if (w.favorite) "Remover dos favoritos" else "Marcar como favorita",
                vm::toggleFavorite, tint = if (w.favorite) p.secondary else p.ink,
            )
            RoundAction(Icons.Outlined.Share, "Compartilhar", { showShare = true })
            Box {
                RoundAction(Icons.Outlined.MoreVert, "Mais ações", { menuOpen = true })
                DropdownMenu(menuOpen, { menuOpen = false }) {
                    DropdownMenuItem({ Text("Editar") }, { menuOpen = false; openEdit(w.id) }, leadingIcon = { Icon(Icons.Outlined.Edit, null) })
                    DropdownMenuItem({ Text("Coleções") }, { menuOpen = false; showCollections = true }, leadingIcon = { Icon(Icons.Outlined.CollectionsBookmark, null) })
                    DropdownMenuItem({ Text("Relacionar palavra") }, { menuOpen = false; showRelation = true }, leadingIcon = { Icon(Icons.Outlined.Add, null) })
                    DropdownMenuItem({ Text("Excluir", color = p.wine) }, { menuOpen = false; confirmDelete = true }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = p.wine) })
                }
            }
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp).navigationBarsPadding(),
        ) {
            // ----- Cabeça da ficha -----
            Box(Modifier.fillMaxWidth()) {
                BotanicalArt(Botanical.forSeed(w.id), 150.dp, Modifier.align(Alignment.TopEnd).padding(top = 4.dp), alpha = 0.32f)
                Column(Modifier.padding(top = 26.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        item.language?.let { LanguageLine(it, showEndonym = true) } ?: SmallCaps("Palavra", color = p.secondary)
                    }
                    state.number?.let {
                        HandNote("nº $it", Modifier.padding(top = 6.dp), color = p.inkFaint, size = 20.sp, rotation = -2f)
                    }
                    Spacer(Modifier.height(10.dp))
                    FitText(w.headword, t.wordHero.copy(fontSize = 72.sp), p.ink, Modifier.semantics { heading() })
                    val script = w.romanization.orEmpty()
                    if (script.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(script, style = t.titleItalic.copy(fontSize = 24.sp), color = p.inkSoft)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RoundAction(
                            Icons.AutoMirrored.Outlined.VolumeUp, "Ouvir a pronúncia",
                            { actions.speak(w, item.language) }, tint = p.accent, outlined = true, size = 44.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(w.ipa?.let { "/${it.trim('/', '[', ']')}/" } ?: "ouvir", style = t.mono, color = if (w.ipa != null) p.accent else p.inkFaint)
                    }
                }
            }
            w.image()?.let { img ->
                Spacer(Modifier.height(24.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    WordImageView(img, 260.dp, onClick = { viewImage = true })
                }
            }
            Spacer(Modifier.height(26.dp))
            OrnamentDivider()
            Spacer(Modifier.height(10.dp))

            // ----- Conteúdo: só campos preenchidos -----
            w.translation?.let {
                Field("Tradução") { Text(it, style = t.titleItalic.copy(fontSize = 26.sp), color = p.ink) }
            }
            w.definition?.let { Field("Definição") { RichTextView(it, t.body, p.ink) } }
            w.example?.let { Field("Exemplo") { Quote(it, null) } }
            if (w.foundSentence != null || w.source != null) {
                Field("Onde foi encontrada") { Quote(w.foundSentence, w.source) }
            }
            w.note?.let { NoteSlip(it) }
            if (item.categories.isNotEmpty()) {
                Field("Categorias") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.categories.forEach { CategoryTag(it) }
                    }
                }
            }
            Field("Coleções", action = "editar" to { showCollections = true }) {
                if (item.collections.isEmpty()) {
                    Text("Esta palavra ainda não pertence a nenhuma coleção.", style = t.bodySmall, color = p.inkFaint)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.collections.forEach { col ->
                            FilterPill(col.name, false, { openCollection(col.id) }, dotColor = CollectionColors.of(col.colorKey))
                        }
                    }
                }
            }
            Field("Relações", action = "relacionar" to { showRelation = true }) {
                if (state.relations.isEmpty()) {
                    Text("Relacione esta palavra a outras por significado, sonoridade, origem, tema ou memória.", style = t.bodySmall, color = p.inkFaint)
                }
                state.relations.forEach { r -> RelationRow(r, state.typeLabel(r.type), { openWord(r.word.id) }, { vm.removeRelation(r.relationId) }) }
            }
            if (state.suggestions.isNotEmpty()) {
                Field("Palavras próximas") {
                    Text("Da mesma coleção, categoria ou idioma.", style = t.metaSmall, color = p.inkFaint)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.suggestions.forEach { s -> Tag(s.word.headword, color = p.ink, onClick = { openWord(s.word.id) }) }
                    }
                }
            }

            Spacer(Modifier.height(30.dp))
            Box(Modifier.fillMaxWidth()) {
                SpecimenLabel(item, state.number)
                PostmarkStamp(
                    top = "recolhida", center = Dates.short(w.createdAt), bottom = "solomus",
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-22).dp),
                )
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir “${w.text}”?", style = t.wordSmall) },
            text = { Text("A palavra será removida da biblioteca, das coleções e das relações. Esta ação não pode ser desfeita.", style = t.bodySmall) },
            confirmButton = {
                TextButton({ confirmDelete = false; vm.delete { actions.message("“${w.text}” foi excluída."); onBack() } }) {
                    Text("Excluir", color = p.wine)
                }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancelar") } },
            containerColor = p.surfaceRaised,
        )
    }
    if (viewImage) w.image()?.let { ImageViewer(it) { viewImage = false } }
    if (showShare) ShareSheet(item, state.number, state.relations, onDismiss = { showShare = false })
    if (showCollections) {
        CollectionPickerSheet(
            collections = state.collections,
            selected = item.collections.map { it.id }.toSet(),
            onDismiss = { showCollections = false },
            onConfirm = { vm.setCollections(it); showCollections = false },
            onCreate = { vm.createCollectionAndAdd(it) },
        )
    }
    if (showRelation) {
        RelationDialog(
            types = state.relationTypes,
            source = item,
            candidates = state.allWords.filter { it.word.id != w.id },
            onDismiss = { showRelation = false },
            onConfirm = { other, type, note ->
                vm.addRelation(other, type, note) { ok -> if (!ok) actions.message("Esta relação já existe.") }
                showRelation = false
            },
        )
    }
}

@Composable
private fun Field(label: String, action: Pair<String, () -> Unit>? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        SectionLabel(label) {
            if (action != null) {
                Text(
                    action.first, style = Solomus.type.metaSmall, color = Solomus.palette.accent,
                    modifier = Modifier.clickable(role = Role.Button, onClick = action.second).padding(8.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

/** Anotação pessoal: um bilhete de papel colado na página com fita, escrito à mão. */
@Composable
private fun NoteSlip(text: String) {
    val p = Solomus.palette
    Box(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp)) {
        Column(
            Modifier
                .padding(horizontal = 6.dp)
                .rotate(-1.2f)
                .shadow(1.5.dp, RoundedCornerShape(2.dp))
                .background(p.surfaceRaised, RoundedCornerShape(2.dp))
                .padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 16.dp)
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { },
        ) {
            SmallCaps("anotação pessoal", color = p.inkFaint)
            Spacer(Modifier.height(6.dp))
            HandNote(text, color = p.accent, rotation = 0f, size = 22.sp)
        }
        Tape(Modifier.align(Alignment.TopCenter).offset(y = (-10).dp), rotation = 2f)
    }
}

@Composable
private fun Quote(text: String?, source: String?) {
    val p = Solomus.palette
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(p.botanical))
        Column(Modifier.padding(start = 16.dp)) {
            text?.let { Text("“$it”", style = Solomus.type.quote, color = p.ink) }
            source?.let {
                if (text != null) Spacer(Modifier.height(6.dp))
                Text("— $it", style = Solomus.type.metaSmall, color = p.inkSoft)
            }
        }
    }
}

@Composable
private fun RelationRow(r: RelatedWordRow, typeLabel: String, onClick: () -> Unit, onRemove: () -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${r.word.headword}, relação por ${typeLabel.lowercase()}" }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SmallCaps(typeLabel, color = p.secondary)
            Text(r.word.headword, style = t.wordSmall, color = p.ink)
            r.note?.let { Text(it, style = t.metaSmall.copy(fontStyle = FontStyle.Italic), color = p.inkSoft) }
        }
        RoundAction(Icons.Outlined.Close, "Remover relação com ${r.word.headword}", onRemove, tint = p.inkFaint, size = 40.dp)
    }
    HairLine(Modifier.fillMaxWidth())
}

/** Etiqueta de espécime, como nas folhas de herbário. */
@Composable
private fun SpecimenLabel(item: WordFull, number: Int?) {
    val p = Solomus.palette
    val t = Solomus.type
    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxWidth(0.74f)
            .border(1.dp, p.inkFaint.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
            .padding(4.dp)
            .border(1.dp, p.rule, RoundedCornerShape(2.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("REGISTRO", style = t.label, color = p.ink)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(5.dp).clip(CircleShape).background(p.botanical))
            Spacer(Modifier.width(6.dp))
            Text("SOLOMUS", style = t.label, color = p.inkFaint)
        }
        Spacer(Modifier.height(10.dp))
        LabelLine("Palavra", item.word.headword)
        item.word.romanization?.let { LabelLine("Transliteração", it) }
        item.language?.let { LabelLine("Língua", it.name) }
        number?.let { LabelLine("Catálogo", catalogNumber(it)) }
        LabelLine("Recolhida em", Dates.long(item.word.createdAt))
        if (item.word.updatedAt - item.word.createdAt > 60_000) LabelLine("Revista em", Dates.long(item.word.updatedAt))
        item.word.source?.let { LabelLine("Procedência", it) }
    }
}

@Composable
private fun LabelLine(label: String, value: String) {
    val t = Solomus.type
    val p = Solomus.palette
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = t.metaSmall, color = p.inkFaint, modifier = Modifier.width(104.dp))
        Text(value, style = t.bodySmall.copy(fontStyle = FontStyle.Italic), color = p.ink)
    }
}
