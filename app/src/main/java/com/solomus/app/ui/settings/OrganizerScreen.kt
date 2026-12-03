package com.solomus.app.ui.settings

import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.RelationTypeEntity
import com.solomus.app.data.repo.OrganizerRepository
import com.solomus.app.domain.LanguageNames
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.BotanicalSymbol
import com.solomus.app.ui.components.CategoryMark
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.LanguageSeal
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.SymbolIcon
import com.solomus.app.ui.components.UnderlineField
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.launch

private enum class OrgTab(val label: String) { LANGUAGES("Idiomas"), CATEGORIES("Categorias"), CHAPTERS("Capítulos"), RELATIONS("Relações") }

/** Linha genérica: marca à esquerda, nome e detalhe, ações à direita (alvos de 48dp). */
@Composable
private fun OrgRow(
    title: String,
    detail: String?,
    leading: (@Composable () -> Unit)? = null,
    onEdit: (() -> Unit)?,
    onUp: (() -> Unit)?,
    onDown: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val p = Solomus.palette
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // Colunas fixas: marca, ações e setas ficam alinhadas em todas as linhas, mesmo quando
        // uma linha não tem símbolo ou não pode subir/descer (primeira e última).
        leading?.let { Box(Modifier.widthIn(min = 30.dp), contentAlignment = Alignment.Center) { it() }; Spacer(Modifier.width(10.dp)) }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
            Text(title, style = Solomus.type.wordSmall, color = p.ink, maxLines = 2)
            detail?.let { Text(it, style = Solomus.type.metaSmall, color = p.inkFaint, maxLines = 2) }
        }
        onEdit?.let { RoundAction(Icons.Outlined.Edit, "Editar $title", it, tint = p.inkSoft) } ?: Spacer(Modifier.width(48.dp))
        onUp?.let { RoundAction(Icons.Outlined.KeyboardArrowUp, "Subir $title", it, tint = p.inkSoft) } ?: Spacer(Modifier.width(48.dp))
        onDown?.let { RoundAction(Icons.Outlined.KeyboardArrowDown, "Descer $title", it, tint = p.inkSoft) } ?: Spacer(Modifier.width(48.dp))
        onDelete?.let { RoundAction(Icons.Outlined.Delete, "Excluir $title", it, tint = p.wine) } ?: Spacer(Modifier.width(48.dp))
    }
    HairLine(Modifier.fillMaxWidth())
}

private fun plural(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrganizerScreen(onBack: () -> Unit) {
    val actions = LocalActions.current
    val c = actions.container
    val org = c.organizer
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    var tab by remember { mutableStateOf(OrgTab.LANGUAGES) }

    val languages by c.library.observeLanguages().collectAsState(initial = emptyList())
    val langUsage by org.observeLanguageUsage().collectAsState(initial = emptyList())
    val categories by c.library.observeCategories().collectAsState(initial = emptyList())
    val catUsage by org.observeCategoryCounts().collectAsState(initial = emptyList())
    val collections by c.library.observeCollections().collectAsState(initial = emptyList())
    val types by org.observeRelationTypes().collectAsState(initial = emptyList())
    val typeUsage by org.observeRelationTypeUsage().collectAsState(initial = emptyList())

    var editLanguage by remember { mutableStateOf<LanguageEntity?>(null) }
    var newLanguage by remember { mutableStateOf(false) }
    var deleteLanguage by remember { mutableStateOf<LanguageEntity?>(null) }
    var editCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var newCategory by remember { mutableStateOf(false) }
    var deleteCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var merge by remember { mutableStateOf<Pair<Long, OrganizerRepository.Result.NameTaken>?>(null) }
    var editType by remember { mutableStateOf<RelationTypeEntity?>(null) }
    var newType by remember { mutableStateOf(false) }
    var deleteType by remember { mutableStateOf<RelationTypeEntity?>(null) }

    fun report(r: OrganizerRepository.Result, onTaken: ((OrganizerRepository.Result.NameTaken) -> Unit)? = null): Boolean = when (r) {
        OrganizerRepository.Result.Ok -> true
        is OrganizerRepository.Result.Invalid -> { actions.message(r.message); false }
        is OrganizerRepository.Result.NameTaken -> {
            if (onTaken != null) onTaken(r) else actions.message("Já existe “${r.otherName}”.")
            false
        }
    }

    SettingsSubpage("Organizar a biblioteca", onBack = onBack) {
        Text(
            "Renomear não desfaz nenhum vínculo: as palavras continuam ligadas aos seus idiomas, categorias e coleções. " +
                "Excluir nunca apaga palavras.",
            style = Solomus.type.bodySmall, color = p.inkSoft,
        )
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OrgTab.entries.forEach { FilterPill(it.label, tab == it, { tab = it }) }
        }
        Spacer(Modifier.height(18.dp))
        when (tab) {
            OrgTab.LANGUAGES -> {
                GhostButton("Novo idioma", { newLanguage = true }, icon = Icons.Outlined.Add)
                Spacer(Modifier.height(10.dp))
                languages.forEachIndexed { i, l ->
                    val n = langUsage.firstOrNull { it.id == l.id }?.uses ?: 0
                    OrgRow(
                        l.name,
                        listOfNotNull(plural(n, "palavra", "palavras"), LanguageNames.endonym(l.code)?.takeIf { !it.equals(l.name, true) }).joinToString(" · "),
                        leading = { LanguageSeal(l) },
                        onEdit = { editLanguage = l },
                        onUp = if (i > 0) ({ scope.launch { org.moveLanguage(l.id, -1) } }) else null,
                        onDown = if (i < languages.lastIndex) ({ scope.launch { org.moveLanguage(l.id, 1) } }) else null,
                        onDelete = { deleteLanguage = l },
                    )
                }
            }
            OrgTab.CATEGORIES -> {
                GhostButton("Nova categoria", { newCategory = true }, icon = Icons.Outlined.Add)
                Spacer(Modifier.height(10.dp))
                if (categories.isEmpty()) Text("Nenhuma categoria ainda. Elas também nascem ao cadastrar uma palavra.", style = Solomus.type.bodySmall, color = p.inkFaint)
                categories.forEachIndexed { i, cat ->
                    val n = catUsage.firstOrNull { it.id == cat.id }?.uses ?: 0
                    OrgRow(
                        cat.name, plural(n, "palavra", "palavras"),
                        leading = { CategoryMark(cat) },
                        onEdit = { editCategory = cat },
                        onUp = if (i > 0) ({ scope.launch { org.moveCategory(cat.id, -1) } }) else null,
                        onDown = if (i < categories.lastIndex) ({ scope.launch { org.moveCategory(cat.id, 1) } }) else null,
                        onDelete = { deleteCategory = cat },
                    )
                }
            }
            OrgTab.CHAPTERS -> {
                Text("A ordem dos capítulos vale para a estante, o sumário da tela inicial e o livro em PDF.", style = Solomus.type.metaSmall, color = p.inkFaint)
                Spacer(Modifier.height(10.dp))
                if (collections.isEmpty()) Text("Nenhuma coleção ainda.", style = Solomus.type.bodySmall, color = p.inkFaint)
                collections.forEachIndexed { i, col ->
                    OrgRow(
                        col.collection.name, plural(col.wordCount, "palavra", "palavras"),
                        leading = {
                            BotanicalSymbol.fromKey(col.collection.symbolKey)?.let { SymbolIcon(it, CollectionColors.ink(col.collection.colorKey), 22.dp) }
                                ?: Box(Modifier.size(12.dp).clip(CircleShape).background(CollectionColors.of(col.collection.colorKey)))
                        },
                        onEdit = null,
                        onUp = if (i > 0) ({ scope.launch { org.moveCollection(col.collection.id, -1) } }) else null,
                        onDown = if (i < collections.lastIndex) ({ scope.launch { org.moveCollection(col.collection.id, 1) } }) else null,
                        onDelete = null,
                    )
                }
            }
            OrgTab.RELATIONS -> {
                GhostButton("Novo tipo de relação", { newType = true }, icon = Icons.Outlined.Add)
                Spacer(Modifier.height(10.dp))
                types.forEachIndexed { i, ty ->
                    val n = typeUsage.firstOrNull { it.key == ty.key }?.uses ?: 0
                    OrgRow(
                        ty.label, plural(n, "relação", "relações"),
                        onEdit = { editType = ty },
                        onUp = if (i > 0) ({ scope.launch { org.moveRelationType(ty.key, -1) } }) else null,
                        onDown = if (i < types.lastIndex) ({ scope.launch { org.moveRelationType(ty.key, 1) } }) else null,
                        onDelete = if (types.size > 1) ({ deleteType = ty }) else null,
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------ diálogos de idioma
    if (newLanguage || editLanguage != null) {
        val l = editLanguage
        NameCodeDialog(
            title = if (l == null) "Novo idioma" else "Editar idioma",
            name = l?.name.orEmpty(), code = l?.code.orEmpty(),
            onDismiss = { newLanguage = false; editLanguage = null },
        ) { name, code ->
            scope.launch {
                if (report(org.saveLanguage(l?.id, name, code))) { newLanguage = false; editLanguage = null }
            }
        }
    }
    deleteLanguage?.let { l ->
        val n = langUsage.firstOrNull { it.id == l.id }?.uses ?: 0
        ReassignDialog(
            title = "Excluir “${l.name}”?",
            message = if (n == 0) "Nenhuma palavra usa este idioma." else "${plural(n, "palavra usa", "palavras usam")} este idioma. Para onde levá-las?",
            options = if (n == 0) emptyList() else listOf<Pair<Long?, String>>(null to "Deixar sem idioma") + languages.filter { it.id != l.id }.map { it.id to it.name },
            onDismiss = { deleteLanguage = null },
        ) { target ->
            scope.launch { org.deleteLanguage(l.id, target); deleteLanguage = null; actions.message("“${l.name}” excluído. Nenhuma palavra foi apagada.") }
        }
    }

    // ------------------------------------------------------------ diálogos de categoria
    if (newCategory || editCategory != null) {
        val cat = editCategory
        CategoryDialog(cat, onDismiss = { newCategory = false; editCategory = null }) { name, color, symbol ->
            scope.launch {
                val r = org.saveCategory(cat?.id, name, color, symbol)
                val ok = report(r) { taken -> if (cat != null) merge = cat.id to taken else actions.message("Já existe “${taken.otherName}”.") }
                if (ok || r is OrganizerRepository.Result.NameTaken) { newCategory = false; editCategory = null }
            }
        }
    }
    merge?.let { (from, taken) ->
        val fromName = categories.firstOrNull { it.id == from }?.name.orEmpty()
        AlertDialog(
            onDismissRequest = { merge = null }, containerColor = p.surfaceRaised,
            title = { Text("Mesclar categorias?", style = Solomus.type.wordSmall) },
            text = { Text("Já existe “${taken.otherName}”. As palavras de “$fromName” passarão para ela, e “$fromName” deixará de existir.", style = Solomus.type.bodySmall) },
            confirmButton = { TextButton({ scope.launch { org.mergeCategories(from, taken.otherId); merge = null } }) { Text("Mesclar") } },
            dismissButton = { TextButton({ merge = null }) { Text("Cancelar") } },
        )
    }
    deleteCategory?.let { cat ->
        val n = catUsage.firstOrNull { it.id == cat.id }?.uses ?: 0
        AlertDialog(
            onDismissRequest = { deleteCategory = null }, containerColor = p.surfaceRaised,
            title = { Text("Excluir “${cat.name}”?", style = Solomus.type.wordSmall) },
            text = {
                Text(
                    if (n == 0) "Nenhuma palavra usa esta categoria." else "${plural(n, "palavra perderá", "palavras perderão")} esta categoria e continuarão na biblioteca. Para juntá-la a outra, edite o nome para o da outra categoria.",
                    style = Solomus.type.bodySmall,
                )
            },
            confirmButton = { TextButton({ scope.launch { org.deleteCategory(cat.id); deleteCategory = null } }) { Text("Excluir", color = p.wine) } },
            dismissButton = { TextButton({ deleteCategory = null }) { Text("Cancelar") } },
        )
    }

    // ------------------------------------------------------------ diálogos de relação
    if (newType || editType != null) {
        val ty = editType
        NameCodeDialog(
            title = if (ty == null) "Novo tipo de relação" else "Renomear tipo",
            name = ty?.label.orEmpty(), code = null, onDismiss = { newType = false; editType = null },
        ) { name, _ ->
            scope.launch { if (report(org.saveRelationType(ty?.key, name))) { newType = false; editType = null } }
        }
    }
    deleteType?.let { ty ->
        val n = typeUsage.firstOrNull { it.key == ty.key }?.uses ?: 0
        ReassignDialog(
            title = "Excluir “${ty.label}”?",
            message = if (n == 0) "Nenhuma relação usa este tipo." else "${plural(n, "relação usa", "relações usam")} este tipo. O que fazer com elas?",
            options = if (n == 0) emptyList() else listOf<Pair<String?, String>>(null to "Remover essas relações") + types.filter { it.key != ty.key }.map { it.key to "Passar para “${it.label}”" },
            onDismiss = { deleteType = null },
        ) { target ->
            scope.launch { report(org.deleteRelationType(ty.key, target)); deleteType = null }
        }
    }
}

@Composable
private fun NameCodeDialog(title: String, name: String, code: String?, onDismiss: () -> Unit, onConfirm: (String, String?) -> Unit) {
    var n by remember { mutableStateOf(name) }
    var c by remember { mutableStateOf(code.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Solomus.palette.surfaceRaised,
        title = { Text(title, style = Solomus.type.wordSmall) },
        text = {
            Column {
                UnderlineField(n, { n = it }, "Nome", textStyle = Solomus.type.titleItalic)
                if (code != null) {
                    Spacer(Modifier.height(16.dp))
                    UnderlineField(
                        c, { c = it }, "Código para a voz (opcional)", placeholder = "ar, cy, sa, ru…",
                        capitalization = KeyboardCapitalization.None,
                        supporting = "Código ISO 639 do idioma: escolhe a voz da pronúncia e o selo.",
                    )
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(n, if (code != null) c else null) }, enabled = n.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(existing: CategoryEntity?, onDismiss: () -> Unit, onConfirm: (String, String?, String?) -> Unit) {
    val p = Solomus.palette
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var color by remember { mutableStateOf(existing?.colorKey) }
    var symbol by remember { mutableStateOf(existing?.symbolKey) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised,
        title = { Text(if (existing == null) "Nova categoria" else "Editar categoria", style = Solomus.type.wordSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                UnderlineField(name, { name = it }, "Nome", placeholder = "natureza, tempo, sentimentos…", textStyle = Solomus.type.titleItalic)
                Spacer(Modifier.height(16.dp))
                SmallCaps("Cor")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).border(if (color == null) 2.dp else 1.dp, if (color == null) p.accent else p.rule, CircleShape)
                            .clickable(role = Role.RadioButton) { color = null }.semantics { contentDescription = "Sem cor" },
                    )
                    CollectionColors.palette.forEach { cc ->
                        val sel = cc.key == color
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(cc.color)
                                .border(if (sel) 3.dp else 0.dp, if (sel) CollectionColors.ink(cc.key) else cc.color, CircleShape)
                                .clickable(role = Role.RadioButton) { color = cc.key }
                                .semantics { contentDescription = cc.label + if (sel) ", selecionada" else "" },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                SmallCaps("Símbolo (opcional)")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterPill("Nenhum", symbol == null, { symbol = null })
                    BotanicalSymbol.entries.forEach { s ->
                        val sel = s.key == symbol
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).border(1.dp, if (sel) p.accent else p.rule, CircleShape)
                                .background(if (sel) p.accentSoft else p.surfaceRaised)
                                .clickable(role = Role.RadioButton) { symbol = s.key }
                                .semantics { contentDescription = s.label + if (sel) ", selecionado" else "" },
                            contentAlignment = Alignment.Center,
                        ) { SymbolIcon(s, color?.let { CollectionColors.ink(it) } ?: p.inkSoft, 22.dp) }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(name, color, symbol) }, enabled = name.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

/** Confirmação de exclusão com escolha de destino para os registros associados. */
@Composable
private fun <T> ReassignDialog(title: String, message: String, options: List<Pair<T?, String>>, onDismiss: () -> Unit, onConfirm: (T?) -> Unit) {
    val p = Solomus.palette
    var choice by remember { mutableStateOf(options.firstOrNull()?.first) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised,
        title = { Text(title, style = Solomus.type.wordSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(message, style = Solomus.type.bodySmall, color = p.ink)
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { choice = value }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(choice == value, null, colors = RadioButtonDefaults.colors(selectedColor = p.accent))
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = Solomus.type.meta, color = p.ink)
                    }
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(choice) }) { Text("Excluir", color = p.wine) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
