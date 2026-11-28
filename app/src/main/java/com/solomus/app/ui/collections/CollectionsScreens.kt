package com.solomus.app.ui.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.solomus.app.ui.components.ChapterCover
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.WordFull
import com.solomus.app.domain.LibraryFilter
import com.solomus.app.domain.LibraryQuery
import com.solomus.app.domain.LibrarySort
import com.solomus.app.domain.Roman
import com.solomus.app.share.Sharing
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.BotanicalArt
import com.solomus.app.ui.components.BotanicalSymbol
import com.solomus.app.ui.components.EmptyState
import com.solomus.app.ui.components.FolioHeader
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.InkButton
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.SymbolIcon
import com.solomus.app.ui.components.UnderlineField
import com.solomus.app.ui.components.WordListRow
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.home.ChapterRow
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.util.Dates
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ------------------------------------------------------------------ Lista

class CollectionsViewModel(private val c: AppContainer) : ViewModel() {
    val collections: StateFlow<List<CollectionWithCount>?> = c.library.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(id: Long?, name: String, description: String?, color: String, symbol: String?, onError: (String) -> Unit) =
        viewModelScope.launch {
            try {
                c.library.saveCollection(id, name, description, color, symbol)
            } catch (e: IllegalArgumentException) {
                onError(e.message ?: "Não foi possível salvar.")
            }
        }
}

@Composable
fun CollectionsScreen(contentPadding: PaddingValues, openCollection: (Long) -> Unit) {
    val vm = solomusViewModel { CollectionsViewModel(it) }
    val collections by vm.collections.collectAsStateWithLifecycle()
    val actions = LocalActions.current
    var editing by remember { mutableStateOf(false) }
    var book by remember { mutableStateOf(false) }
    val p = Solomus.palette
    val list = collections

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = contentPadding.calculateBottomPadding() + 96.dp),
    ) {
        item {
            Spacer(Modifier.statusBarsPadding().height(18.dp))
            FolioHeader(
                eyebrow = "Coleções",
                title = "Capítulos do catálogo",
                subtitle = "Agrupe as palavras por afinidade — uma mesma palavra pode viver em vários capítulos.",
                art = Botanical.FERN,
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Nova coleção", { editing = true }, icon = Icons.Outlined.Add)
                if (!list.isNullOrEmpty()) GhostButton("Livro em PDF", { book = true }, icon = Icons.Outlined.PictureAsPdf)
            }
            Spacer(Modifier.height(12.dp))
            HairLine(Modifier.fillMaxWidth(), color = p.ink.copy(alpha = 0.5f))
        }
        if (list != null && list.isEmpty()) {
            item {
                EmptyState(
                    Botanical.OLIVE, "Nenhum capítulo ainda",
                    "Palavras da natureza, palavras intraduzíveis, palavras sobre o tempo, palavras que soam bonitas…",
                ) { InkButton("Criar a primeira coleção", { editing = true }) }
            }
        }
        // Estante: cada coleção com a sua capa.
        val rows = list.orEmpty().withIndex().chunked(2)
        items(rows.size, key = { "shelf-$it" }) { r ->
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                rows[r].forEach { (i, c) ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(4.dp))
                            .clickable(role = Role.Button, onClickLabel = "Abrir ${c.collection.name}") { openCollection(c.collection.id) },
                    ) {
                        ChapterCover(
                            name = c.collection.name, description = null, colorKey = c.collection.colorKey, symbolKey = c.collection.symbolKey,
                            chapter = i + 1, compact = true,
                            footer = "${c.wordCount} ${if (c.wordCount == 1) "palavra" else "palavras"}",
                        )
                    }
                }
                if (rows[r].size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }

    if (book) BookSheet { book = false }
    if (editing) {
        CollectionEditorDialog(null, onDismiss = { editing = false }) { name, desc, color, symbol ->
            vm.save(null, name, desc, color, symbol, actions::message); editing = false
        }
    }
}

// ------------------------------------------------------------------ Detalhe

data class CollectionDetailState(
    val loading: Boolean = true,
    val collection: CollectionEntity? = null,
    val index: Int = 0,
    val words: List<WordFull> = emptyList(),
    val all: List<WordFull> = emptyList(),
    val numbers: Map<Long, Int> = emptyMap(),
)

class CollectionDetailViewModel(private val c: AppContainer, private val id: Long) : ViewModel() {
    val state: StateFlow<CollectionDetailState> = combine(
        c.library.observeCollection(id),
        c.library.observeCollectionWords(id),
        c.library.observeWords(),
        c.library.observeCatalogNumbers(),
        c.library.observeCollections(),
    ) { col, words, all, numbers, cols ->
        CollectionDetailState(false, col, cols.indexOfFirst { it.collection.id == id } + 1, words, all, numbers)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionDetailState())

    fun save(name: String, description: String?, color: String, symbol: String?, onError: (String) -> Unit) = viewModelScope.launch {
        try {
            c.library.saveCollection(id, name, description, color, symbol)
        } catch (e: IllegalArgumentException) {
            onError(e.message ?: "Não foi possível salvar.")
        }
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch { c.library.deleteCollection(id); onDone() }
    fun addWords(ids: Set<Long>) = viewModelScope.launch { c.library.addToCollection(id, ids) }
    fun remove(wordId: Long) = viewModelScope.launch { c.library.removeFromCollection(id, wordId) }
}

@Composable
fun CollectionDetailScreen(
    collectionId: Long,
    onBack: () -> Unit,
    openWord: (Long) -> Unit,
    openContemplative: (Long) -> Unit,
) {
    val vm = solomusViewModel(key = "col-$collectionId") { CollectionDetailViewModel(it, collectionId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalActions.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    val t = Solomus.type
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }

    val col = state.collection
    LaunchedEffect(state.loading, col) { if (!state.loading && col == null) onBack() }
    if (col == null) {
        Box(Modifier.fillMaxSize().notebookPage()); return
    }

    Column(Modifier.fillMaxSize().notebookPage()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundAction(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", onBack)
            Spacer(Modifier.weight(1f))
            RoundAction(Icons.Outlined.AutoAwesome, "Contemplar esta coleção", { openContemplative(col.id) })
            Box {
                var shareMenu by remember { mutableStateOf(false) }
                RoundAction(Icons.Outlined.Share, "Compartilhar coleção", { shareMenu = true })
                DropdownMenu(shareMenu, { shareMenu = false }) {
                    DropdownMenuItem({ Text("Como texto") }, {
                        shareMenu = false
                        Sharing.shareText(context, Sharing.collectionText(col, state.words), col.name)
                    })
                    DropdownMenuItem({ Text("Como catálogo em PDF") }, {
                        shareMenu = false
                        scope.launch {
                            val file = withContext(Dispatchers.Default) {
                                actions.container.pdf.renderCollection(col, state.index, state.words, state.numbers, actions.container.settings.current().theme)
                            }
                            Sharing.sharePdf(context, file, col.name)
                        }
                    })
                }
            }
            Box {
                RoundAction(Icons.Outlined.MoreVert, "Mais ações", { menu = true })
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Editar coleção") }, { menu = false; editing = true }, leadingIcon = { Icon(Icons.Outlined.Edit, null) })
                    DropdownMenuItem({ Text("Adicionar palavras") }, { menu = false; picking = true }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, null) })
                    DropdownMenuItem({ Text("Excluir coleção", color = p.wine) }, { menu = false; confirmDelete = true }, leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = p.wine) })
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 120.dp)) {
            item {
                Spacer(Modifier.height(8.dp))
                ChapterCover(
                    name = col.name, description = col.description, colorKey = col.colorKey, symbolKey = col.symbolKey,
                    chapter = state.index.coerceAtLeast(1),
                    footer = "${state.words.size} ${if (state.words.size == 1) "palavra" else "palavras"} · desde ${Dates.short(col.createdAt)}",
                )
                Spacer(Modifier.height(18.dp))
                Spacer(Modifier.height(10.dp))
                HairLine(Modifier.fillMaxWidth())
                if (state.words.isEmpty()) {
                    EmptyState(Botanical.SEEDHEAD, "Capítulo em branco", "Adicione palavras da biblioteca a esta coleção.") {
                        GhostButton("Adicionar palavras", { picking = true }, icon = Icons.AutoMirrored.Outlined.PlaylistAdd)
                    }
                }
            }
            items(state.words, key = { it.word.id }) { w ->
                WordListRow(w, state.numbers[w.word.id], onClick = { openWord(w.word.id) })
            }
            if (state.words.isNotEmpty()) item {
                Spacer(Modifier.height(18.dp))
                GhostButton("Adicionar palavras", { picking = true }, icon = Icons.AutoMirrored.Outlined.PlaylistAdd)
            }
        }
    }

    if (editing) {
        CollectionEditorDialog(col, onDismiss = { editing = false }) { name, desc, c, s ->
            vm.save(name, desc, c, s, actions::message); editing = false
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = p.surfaceRaised,
            title = { Text("Excluir “${col.name}”?", style = t.wordSmall) },
            text = { Text("A coleção será excluída. As palavras continuam guardadas na biblioteca.", style = t.bodySmall) },
            confirmButton = { TextButton({ confirmDelete = false; vm.delete(onBack) }) { Text("Excluir", color = p.wine) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancelar") } },
        )
    }
    if (picking) {
        WordPickerDialog(
            words = state.all,
            already = state.words.map { it.word.id }.toSet(),
            onDismiss = { picking = false },
            onConfirm = { vm.addWords(it); picking = false },
        )
    }
}

@Composable
fun WordPickerDialog(words: List<WordFull>, already: Set<Long>, onDismiss: () -> Unit, onConfirm: (Set<Long>) -> Unit) {
    val p = Solomus.palette
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    val index = remember(words) { LibraryFilter.index(words.filter { it.word.id !in already }) }
    val results = remember(index, query) { LibraryFilter.apply(index, LibraryQuery(text = query, sort = LibrarySort.ALPHABETICAL)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surfaceRaised,
        title = { Text("Adicionar palavras", style = Solomus.type.wordSmall) },
        text = {
            Column {
                UnderlineField(query, { query = it }, "Procurar", placeholder = "palavra…")
                Spacer(Modifier.height(8.dp))
                if (results.isEmpty()) Text("Nenhuma palavra disponível.", style = Solomus.type.bodySmall, color = p.inkFaint)
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(results, key = { it.word.id }) { w ->
                        val checked = w.word.id in selected
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Checkbox) {
                                selected = if (checked) selected - w.word.id else selected + w.word.id
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked, null, colors = CheckboxDefaults.colors(checkedColor = p.accent))
                            Column {
                                Text(w.word.headword, style = Solomus.type.wordSmall, color = p.ink)
                                w.language?.let { Text(it.name, style = Solomus.type.metaSmall, color = p.inkFaint) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(selected) }, enabled = selected.isNotEmpty()) { Text("Adicionar (${selected.size})") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionEditorDialog(
    existing: CollectionEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, String, String?) -> Unit,
) {
    val p = Solomus.palette
    val t = Solomus.type
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var color by remember { mutableStateOf(existing?.colorKey ?: "moss") }
    var symbol by remember { mutableStateOf(existing?.symbolKey ?: "leaf") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surfaceRaised,
        title = { Text(if (existing == null) "Nova coleção" else "Editar coleção", style = t.wordSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // Prévia ao vivo da capa do capítulo.
                ChapterCover(name, description.ifBlank { null }, color, symbol, chapter = null, compact = true)
                Spacer(Modifier.height(18.dp))
                UnderlineField(name, { name = it }, "Nome", placeholder = "Palavras sobre o tempo", textStyle = t.titleItalic)
                Spacer(Modifier.height(16.dp))
                UnderlineField(description, { description = it }, "Descrição (opcional)", singleLine = false, placeholder = "O que une estas palavras?")
                Spacer(Modifier.height(18.dp))
                CollectionColors.families.forEach { family ->
                    SmallCaps(family)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CollectionColors.palette.filter { it.family == family }.forEach { c ->
                            val sel = c.key == color
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(c.color)
                                    .then(if (sel) Modifier.border(3.dp, p.surfaceRaised, CircleShape).border(5.dp, CollectionColors.ink(c.key), CircleShape) else Modifier.border(1.dp, p.rule, CircleShape))
                                    .clickable(role = Role.RadioButton) { color = c.key }
                                    .semantics { contentDescription = c.label + if (sel) ", selecionada" else "" },
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                SmallCaps("Símbolo")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BotanicalSymbol.entries.forEach { s ->
                        val sel = s.key == symbol
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (sel) CollectionColors.of(color).copy(alpha = 0.22f) else p.surfaceRaised)
                                .border(1.dp, if (sel) CollectionColors.ink(color) else p.rule, CircleShape)
                                .clickable(role = Role.RadioButton) { symbol = s.key }
                                .semantics { contentDescription = s.label + if (sel) ", selecionado" else "" },
                            contentAlignment = Alignment.Center,
                        ) { SymbolIcon(s, CollectionColors.ink(color), 22.dp) }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(name, description, color, symbol) }, enabled = name.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
