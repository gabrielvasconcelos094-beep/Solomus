package com.solomus.app.ui.editor

import androidx.compose.foundation.clickable
import com.solomus.app.ui.components.RichTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.solomus.app.AppContainer
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.WordEntity
import com.solomus.app.domain.TextNormalizer
import com.solomus.app.domain.WordDraft
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.InkButton
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.Tag
import com.solomus.app.ui.components.UnderlineField
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.solomusViewModel
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WordEditorViewModel(
    private val c: AppContainer,
    private val wordId: Long?,
    prefillText: String?,
    prefillLanguage: Long?,
) : ViewModel() {
    private val _draft = MutableStateFlow(WordDraft(text = prefillText.orEmpty(), languageId = prefillLanguage))
    val draft: StateFlow<WordDraft> = _draft.asStateFlow()
    private val _loaded = MutableStateFlow(wordId == null)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val _duplicates = MutableStateFlow<List<WordEntity>>(emptyList())
    val duplicates: StateFlow<List<WordEntity>> = _duplicates.asStateFlow()

    val languages: StateFlow<List<LanguageEntity>> = c.library.observeLanguages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val collections: StateFlow<List<CollectionWithCount>> = c.library.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val categories: StateFlow<List<CategoryEntity>> = c.library.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (wordId != null) viewModelScope.launch {
            c.library.draftFor(wordId)?.let { _draft.value = it }
            _loaded.value = true
        }
        checkDuplicates()
    }

    fun update(transform: (WordDraft) -> WordDraft) {
        val before = _draft.value.text
        _draft.update(transform)
        if (_draft.value.text != before) checkDuplicates()
    }

    private fun checkDuplicates() = viewModelScope.launch {
        val text = _draft.value.text
        _duplicates.value = if (text.isBlank()) emptyList() else c.library.findDuplicates(text, wordId)
    }

    fun addLanguage(name: String, code: String?) = viewModelScope.launch {
        val id = c.library.addLanguage(name, code)
        update { it.copy(languageId = id) }
    }

    fun save(onSaved: (Long) -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        try {
            onSaved(c.library.saveWord(_draft.value))
        } catch (e: IllegalArgumentException) {
            onError(e.message ?: "Não foi possível salvar.")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordEditorScreen(
    wordId: Long?,
    prefillText: String?,
    prefillLanguage: Long?,
    onClose: () -> Unit,
    onSaved: (Long) -> Unit,
) {
    val vm = solomusViewModel(key = "edit-$wordId-$prefillText") { WordEditorViewModel(it, wordId, prefillText, prefillLanguage) }
    val draft by vm.draft.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val languages by vm.languages.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val duplicates by vm.duplicates.collectAsStateWithLifecycle()
    val actions = LocalActions.current
    val p = Solomus.palette
    val t = Solomus.type
    var addLanguage by remember { mutableStateOf(false) }
    var categoryInput by remember { mutableStateOf("") }

    fun commitCategory() {
        val parts = categoryInput.split(',', ';').map(TextNormalizer::categoryName).filter { it.isNotEmpty() }
        if (parts.isNotEmpty()) vm.update { d -> d.copy(categories = (d.categories + parts).distinctBy { it.lowercase() }) }
        categoryInput = ""
    }

    fun save() {
        commitCategory()
        vm.save(onSaved = { id ->
            actions.message(if (wordId == null) "“${draft.text.trim()}” foi guardada." else "Ficha atualizada.")
            onSaved(id)
        }, onError = actions::message)
    }

    Column(Modifier.fillMaxSize().notebookPage().imePadding()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundAction(Icons.Outlined.Close, "Fechar sem salvar", onClose)
            Spacer(Modifier.weight(1f))
            SmallCaps(if (wordId == null) "Nova ficha" else "Editar ficha")
            Spacer(Modifier.weight(1f))
            RoundAction(Icons.Outlined.Check, "Salvar", ::save, tint = if (draft.text.isBlank()) p.inkFaint else p.accent)
        }
        if (!loaded) return@Column
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding(),
        ) {
            Spacer(Modifier.height(16.dp))
            UnderlineField(
                draft.text, { v -> vm.update { it.copy(text = v) } }, "Palavra",
                placeholder = "Komorebi", textStyle = t.wordLarge, capitalization = KeyboardCapitalization.None,
                supporting = "Apenas a palavra é obrigatória. O restante pode ser preenchido depois.",
            )
            if (duplicates.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Já existe uma ficha com esta palavra na biblioteca.", style = t.metaSmall, color = p.secondary)
            }
            Spacer(Modifier.height(26.dp))
            SectionLabel("Idioma")
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill("Sem idioma", draft.languageId == null, { vm.update { it.copy(languageId = null) } })
                languages.forEach { l ->
                    FilterPill(l.name, draft.languageId == l.id, { vm.update { it.copy(languageId = l.id) } })
                }
                FilterPill("Outro idioma", false, { addLanguage = true }, leading = Icons.Outlined.Add)
            }

            Group("Escrita e som") {
                UnderlineField(draft.originalScript, { v -> vm.update { it.copy(originalScript = v) } }, "Grafia original", placeholder = "木漏れ日 · μεράκι · Sehnsucht", textStyle = t.titleItalic, capitalization = KeyboardCapitalization.None)
                Spacer(Modifier.height(18.dp))
                UnderlineField(draft.transliteration, { v -> vm.update { it.copy(transliteration = v) } }, "Transliteração", placeholder = "komorebi", capitalization = KeyboardCapitalization.None)
                Spacer(Modifier.height(18.dp))
                UnderlineField(draft.ipa, { v -> vm.update { it.copy(ipa = v) } }, "Pronúncia (IPA)", placeholder = "ko̞mo̞ɾe̞bi", textStyle = t.mono.copy(fontSize = 16.sp), capitalization = KeyboardCapitalization.None)
            }
            Group("Sentido") {
                UnderlineField(draft.translation, { v -> vm.update { it.copy(translation = v) } }, "Tradução para o português", placeholder = "luz entre as folhas", textStyle = t.titleItalic)
                Spacer(Modifier.height(18.dp))
                RichTextField(draft.definition, { v -> vm.update { it.copy(definition = v) } }, "Definição", placeholder = "A luz do sol que se filtra através das folhas.")
            }
            Group("Contexto") {
                UnderlineField(draft.example, { v -> vm.update { it.copy(example = v) } }, "Exemplo de uso", singleLine = false, placeholder = "Uma frase com a palavra")
                Spacer(Modifier.height(18.dp))
                UnderlineField(draft.foundSentence, { v -> vm.update { it.copy(foundSentence = v) } }, "Frase em que foi encontrada", singleLine = false, placeholder = "A frase original")
                Spacer(Modifier.height(18.dp))
                UnderlineField(draft.source, { v -> vm.update { it.copy(source = v) } }, "Fonte ou contexto", placeholder = "um livro, um filme, uma conversa…")
            }
            Group("Anotação pessoal") {
                UnderlineField(draft.note, { v -> vm.update { it.copy(note = v) } }, "Observação", singleLine = false, minLines = 3, placeholder = "Por que esta palavra merece ser guardada?", textStyle = t.quote)
            }
            Group("Organização") {
                SmallCaps("Categorias")
                Spacer(Modifier.height(8.dp))
                if (draft.categories.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        draft.categories.forEach { cat ->
                            Tag("$cat  ✕", color = p.ink, onClick = { vm.update { d -> d.copy(categories = d.categories - cat) } })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                UnderlineField(
                    categoryInput, { v -> if (v.endsWith(",")) { categoryInput = v; commitCategory() } else categoryInput = v },
                    "Adicionar categoria", placeholder = "natureza, tempo, sentimentos…",
                    imeAction = ImeAction.Done, onImeAction = ::commitCategory,
                )
                val suggestions = categories.filter { c -> draft.categories.none { it.equals(c.name, true) } }
                    .filter { categoryInput.isBlank() || TextNormalizer.fold(it.name).contains(TextNormalizer.fold(categoryInput)) }
                    .take(10)
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { s -> Tag("+ ${s.name}", onClick = { vm.update { d -> d.copy(categories = d.categories + s.name) }; categoryInput = "" }) }
                    }
                }
                Spacer(Modifier.height(22.dp))
                SmallCaps("Coleções")
                Spacer(Modifier.height(8.dp))
                if (collections.isEmpty()) {
                    Text("Crie coleções na aba Coleções para agrupar palavras.", style = t.bodySmall, color = p.inkFaint)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    collections.forEach { c ->
                        val sel = c.collection.id in draft.collectionIds
                        FilterPill(c.collection.name, sel, {
                            vm.update { d -> d.copy(collectionIds = if (sel) d.collectionIds - c.collection.id else d.collectionIds + c.collection.id) }
                        }, dotColor = CollectionColors.of(c.collection.colorKey))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Switch) { vm.update { it.copy(favorite = !it.favorite) } }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Icon(Icons.Outlined.LocalFlorist, null, tint = p.secondary)
                    Spacer(Modifier.width(12.dp))
                    Text("Favorita", style = t.meta, color = p.ink, modifier = Modifier.weight(1f))
                    Switch(draft.favorite, null, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
                }
            }
            Spacer(Modifier.height(30.dp))
            InkButton(if (wordId == null) "Guardar palavra" else "Salvar alterações", ::save, Modifier.fillMaxWidth(), icon = Icons.Outlined.Check, enabled = draft.text.isNotBlank())
            Spacer(Modifier.height(40.dp))
        }
    }

    if (addLanguage) {
        AddLanguageDialog(onDismiss = { addLanguage = false }, onConfirm = { name, code -> vm.addLanguage(name, code); addLanguage = false })
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(30.dp))
    SectionLabel(title)
    Spacer(Modifier.height(14.dp))
    content()
}

@Composable
fun AddLanguageDialog(onDismiss: () -> Unit, onConfirm: (String, String?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val p = Solomus.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surfaceRaised,
        title = { Text("Novo idioma", style = Solomus.type.wordSmall) },
        text = {
            Column {
                UnderlineField(name, { name = it }, "Nome", placeholder = "Galês, Sânscrito, Tupi…")
                Spacer(Modifier.height(16.dp))
                UnderlineField(
                    code, { code = it }, "Código para a voz (opcional)", placeholder = "cy, sa, ru…",
                    capitalization = KeyboardCapitalization.None,
                    supporting = "Código ISO do idioma, usado para escolher a voz da pronúncia.",
                )
            }
        },
        confirmButton = { TextButton({ onConfirm(name, code.ifBlank { null }) }, enabled = name.isNotBlank()) { Text("Adicionar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
