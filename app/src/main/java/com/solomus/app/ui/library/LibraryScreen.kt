package com.solomus.app.ui.library

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.WordFull
import com.solomus.app.data.settings.LibraryView
import com.solomus.app.domain.LibraryFilter
import com.solomus.app.domain.LibraryQuery
import com.solomus.app.domain.LibrarySort
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.components.EmptyState
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.UnderlineField
import com.solomus.app.ui.components.WordGridCard
import com.solomus.app.ui.components.WordListRow
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class LibraryState(
    val loading: Boolean = true,
    val total: Int = 0,
    val results: List<WordFull> = emptyList(),
    val query: LibraryQuery = LibraryQuery(),
    val view: LibraryView = LibraryView.LIST,
    val languages: List<LanguageEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val collections: List<CollectionWithCount> = emptyList(),
    val numbers: Map<Long, Int> = emptyMap(),
)

class LibraryViewModel(private val c: AppContainer) : ViewModel() {
    private val query = MutableStateFlow(LibraryQuery())
    private val sortInitialized = MutableStateFlow(false)
    private val index = c.library.observeWords().map { LibraryFilter.index(it) }

    init {
        viewModelScope.launch {
            val s = c.settings.current()
            query.update { it.copy(sort = s.librarySort, randomSeed = Random.nextLong()) }
            sortInitialized.value = true
        }
    }

    private val meta = combine(
        c.library.observeLanguages(), c.library.observeCategories(), c.library.observeCollections(), c.library.observeCatalogNumbers(),
    ) { l, cat, col, n -> Meta(l, cat, col, n) }

    private data class Meta(
        val languages: List<LanguageEntity>,
        val categories: List<CategoryEntity>,
        val collections: List<CollectionWithCount>,
        val numbers: Map<Long, Int>,
    )

    val state: StateFlow<LibraryState> = combine(index, query, c.settings.settings, meta, sortInitialized) { idx, q, s, m, ready ->
        val effective = q.copy(favoritesFirst = s.favoritesFirst)
        LibraryState(
            loading = !ready,
            total = idx.size,
            results = LibraryFilter.apply(idx, effective),
            query = q,
            view = s.libraryView,
            languages = m.languages,
            categories = m.categories,
            collections = m.collections,
            numbers = m.numbers,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    fun setText(v: String) = query.update { it.copy(text = v) }
    fun setLanguage(id: Long?) = query.update { it.copy(languageId = id) }
    fun setCategory(id: Long?) = query.update { it.copy(categoryId = id) }
    fun setCollection(id: Long?) = query.update { it.copy(collectionId = id) }
    fun toggleFavorites() = query.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun toggleRecent() = query.update { it.copy(recentOnly = !it.recentOnly) }
    fun setSort(sort: LibrarySort) = query.update { it.copy(sort = sort, randomSeed = Random.nextLong()) }
    fun clearFilters() = query.update { LibraryQuery(sort = it.sort, randomSeed = it.randomSeed) }
    fun setView(v: LibraryView) = viewModelScope.launch { c.settings.setLibraryView(v) }
}

@Composable
fun LibraryScreen(contentPadding: PaddingValues, openWord: (Long) -> Unit, onAdd: () -> Unit) {
    val vm = solomusViewModel { LibraryViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val p = Solomus.palette
    val t = Solomus.type
    val bottom = contentPadding.calculateBottomPadding() + 96.dp
    val hPad = if (state.view == LibraryView.GRID) 6.dp else 24.dp

    val header: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = hPad)) {
            Spacer(Modifier.statusBarsPadding().height(18.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    SmallCaps("Biblioteca", color = p.secondary)
                    Spacer(Modifier.height(6.dp))
                    Text("Todas as palavras", style = t.title, color = p.ink)
                }
                SortMenu(state.query.sort, vm::setSort)
                RoundAction(
                    if (state.view == LibraryView.LIST) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                    if (state.view == LibraryView.LIST) "Ver em grade" else "Ver em lista",
                    onClick = { vm.setView(if (state.view == LibraryView.LIST) LibraryView.GRID else LibraryView.LIST) },
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Icon(Icons.Outlined.Search, null, tint = p.inkFaint, modifier = Modifier.padding(bottom = 10.dp, end = 10.dp).size(20.dp))
                UnderlineField(
                    value = state.query.text,
                    onValueChange = vm::setText,
                    label = "Procurar",
                    placeholder = "palavra, definição, tradução, nota…",
                    textStyle = t.titleItalic,
                    imeAction = ImeAction.Search,
                    modifier = Modifier.weight(1f),
                )
                if (state.query.text.isNotEmpty()) {
                    RoundAction(Icons.Outlined.Close, "Limpar busca", onClick = { vm.setText("") }, size = 40.dp)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        FilterRow(state, vm, hPad)
        Row(Modifier.padding(horizontal = hPad, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.query.hasFilters) "${state.results.size} de ${state.total} palavras" else "${state.total} palavras",
                style = t.metaSmall, color = p.inkFaint, modifier = Modifier.weight(1f),
            )
            if (state.query.hasFilters) {
                Text("limpar filtros", style = t.metaSmall, color = p.accent,
                    modifier = Modifier.clickable(role = Role.Button, onClick = vm::clearFilters).padding(8.dp))
            }
        }
    }

    val empty: @Composable () -> Unit = {
        if (!state.loading) {
            if (state.total == 0) {
                EmptyState(Botanical.FERN, "Nenhuma palavra ainda", "Toque em “Guardar” para registrar a primeira palavra da sua coleção.") {
                    GhostButton("Guardar uma palavra", onAdd)
                }
            } else {
                EmptyState(Botanical.LEAF, "Nada encontrado", "Nenhuma palavra corresponde a esta busca ou a estes filtros.") {
                    GhostButton("Limpar filtros", vm::clearFilters)
                }
            }
        }
    }

    if (state.view == LibraryView.GRID) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(158.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
        ) {
            item(span = StaggeredGridItemSpan.FullLine, key = "header") { Column { header() } }
            if (state.results.isEmpty()) item(span = StaggeredGridItemSpan.FullLine, key = "empty") { empty() }
            items(state.results, key = { it.word.id }) { w ->
                WordGridCard(w, state.numbers[w.word.id], onClick = { openWord(w.word.id) }, modifier = Modifier.animateItem())
            }
        }
    } else {
        val alphabetical = state.query.sort == LibrarySort.ALPHABETICAL && state.query.text.isBlank()
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottom)) {
            item(key = "header") { header() }
            if (state.results.isEmpty()) item(key = "empty") { Box(Modifier.padding(horizontal = 24.dp)) { empty() } }
            var lastInitial: String? = null
            state.results.forEach { w ->
                if (alphabetical) {
                    val initial = LibraryFilter.initial(w.word.text)
                    if (initial != lastInitial) {
                        lastInitial = initial
                        item(key = "letter-$initial") { LetterHeader(initial) }
                    }
                }
                item(key = w.word.id) {
                    WordListRow(
                        w, state.numbers[w.word.id], onClick = { openWord(w.word.id) },
                        modifier = Modifier.padding(horizontal = 24.dp).animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun LetterHeader(letter: String) {
    val p = Solomus.palette
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(letter, style = Solomus.type.wordLarge, color = p.accent)
    }
}

@Composable
private fun FilterRow(state: LibraryState, vm: LibraryViewModel, hPad: androidx.compose.ui.unit.Dp) {
    var menu by remember { mutableStateOf<String?>(null) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = hPad),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.animateContentSize(),
    ) {
        item { FilterPill("Favoritas", state.query.favoritesOnly, vm::toggleFavorites, leading = Icons.Outlined.LocalFlorist) }
        item { FilterPill("Recentes", state.query.recentOnly, vm::toggleRecent, leading = Icons.Outlined.Schedule) }
        item {
            Box {
                val selected = state.languages.firstOrNull { it.id == state.query.languageId }
                FilterPill(selected?.name ?: "Idioma", selected != null, { menu = "lang" })
                DropdownMenu(menu == "lang", { menu = null }) {
                    DropdownMenuItem({ Text("Todos os idiomas") }, { vm.setLanguage(null); menu = null })
                    state.languages.forEach { l -> DropdownMenuItem({ Text(l.name) }, { vm.setLanguage(l.id); menu = null }) }
                }
            }
        }
        if (state.categories.isNotEmpty()) item {
            Box {
                val selected = state.categories.firstOrNull { it.id == state.query.categoryId }
                FilterPill(selected?.name ?: "Categoria", selected != null, { menu = "cat" })
                DropdownMenu(menu == "cat", { menu = null }) {
                    DropdownMenuItem({ Text("Todas as categorias") }, { vm.setCategory(null); menu = null })
                    state.categories.forEach { c -> DropdownMenuItem({ Text(c.name) }, { vm.setCategory(c.id); menu = null }) }
                }
            }
        }
        if (state.collections.isNotEmpty()) item {
            Box {
                val selected = state.collections.firstOrNull { it.collection.id == state.query.collectionId }
                FilterPill(
                    selected?.collection?.name ?: "Coleção", selected != null, { menu = "col" },
                    dotColor = selected?.let { CollectionColors.of(it.collection.colorKey) },
                )
                DropdownMenu(menu == "col", { menu = null }) {
                    DropdownMenuItem({ Text("Todas as coleções") }, { vm.setCollection(null); menu = null })
                    state.collections.forEach { c ->
                        DropdownMenuItem(
                            { Text(c.collection.name) }, { vm.setCollection(c.collection.id); menu = null },
                            leadingIcon = {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(CollectionColors.of(c.collection.colorKey)))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SortMenu(current: LibrarySort, onSelect: (LibrarySort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        RoundAction(Icons.AutoMirrored.Outlined.Sort, "Ordenar: ${current.label}", onClick = { open = true })
        DropdownMenu(open, { open = false }) {
            LibrarySort.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.label, color = if (s == current) Solomus.palette.accent else Solomus.palette.ink) },
                    onClick = { onSelect(s); open = false },
                )
            }
        }
    }
}
