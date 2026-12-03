package com.solomus.app.ui.word

import androidx.compose.foundation.Image
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.WordFull
import com.solomus.app.domain.LibraryFilter
import com.solomus.app.domain.LibraryQuery
import com.solomus.app.domain.LibrarySort
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.catalogNumber
import com.solomus.app.share.ShareCardContent
import com.solomus.app.share.Sharing
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.InkButton
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.UnderlineField
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(item: WordFull, number: Int?, relations: List<com.solomus.app.data.db.RelatedWordRow>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val actions = LocalActions.current
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    val hasMeaning = item.word.definition != null || item.word.translation != null

    fun content(withDefinition: Boolean) = ShareCardContent(
        word = item.headword, language = item.language?.name, originalScript = item.romanization,
        ipa = item.word.ipa, definition = item.word.definition, translation = item.word.translation,
        catalogLabel = number?.let { catalogNumber(it) }, includeDefinition = withDefinition,
        languageCode = item.language?.code, collectedAt = item.word.createdAt, artSeed = item.word.id,
        imageFile = item.word.imageFile, imageCaption = item.word.imageCaption,
    )

    LaunchedEffect(item) {
        preview = withContext(Dispatchers.Default) {
            val theme = actions.container.settings.current().theme
            actions.container.shareCards.render(content(true), theme).asImageBitmap()
        }
    }

    fun shareCard(withDefinition: Boolean) {
        scope.launch {
            val file = withContext(Dispatchers.Default) {
                val theme = actions.container.settings.current().theme
                val bmp = actions.container.shareCards.render(content(withDefinition), theme)
                actions.container.shareCards.saveToCache(bmp, item.word.headword)
            }
            Sharing.shareImage(context, file, "Compartilhar “${item.word.headword}”", if (withDefinition) null else item.word.headword)
            onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.paper) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding()) {
            SmallCaps("Compartilhar", color = p.secondary)
            Spacer(Modifier.height(6.dp))
            Text(item.word.headword, style = Solomus.type.wordMedium, color = p.ink)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth(0.55f).aspectRatio(1080f / 1350f).align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(6.dp)).border(1.dp, p.rule, RoundedCornerShape(6.dp)).background(p.paperDeep),
            ) {
                preview?.let { Image(it, "Prévia do cartão", Modifier.fillMaxWidth()) }
            }
            Spacer(Modifier.height(18.dp))
            ShareOption(Icons.Outlined.Image, "Cartão em imagem", if (hasMeaning) "a palavra e um significado breve" else "a palavra, o idioma e a grafia") { shareCard(true) }
            if (hasMeaning) ShareOption(Icons.Outlined.Image, "Cartão só com a palavra", "imagem minimalista") { shareCard(false) }
            ShareOption(Icons.Outlined.PictureAsPdf, "Ficha completa em PDF", "todas as informações, diagramadas como uma página do caderno") {
                scope.launch {
                    val file = withContext(Dispatchers.Default) {
                        val theme = actions.container.settings.current().theme
                        val labels = actions.container.database.relationTypeDao().getAll().associate { it.key to it.label }
                        actions.container.pdf.renderWord(item, relations, number, theme, labels)
                    }
                    Sharing.sharePdf(context, file, "Ficha de “${item.word.headword}”")
                    onDismiss()
                }
            }
            ShareOption(Icons.AutoMirrored.Outlined.Subject, "Palavra com definição", "texto") {
                Sharing.shareText(context, Sharing.wordWithDefinition(item), item.word.headword); onDismiss()
            }
            ShareOption(Icons.AutoMirrored.Outlined.ShortText, "Somente a palavra", "texto") {
                Sharing.shareText(context, Sharing.wordOnly(item), item.word.headword); onDismiss()
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ShareOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val p = Solomus.palette
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = Solomus.type.meta, color = p.ink)
            Text(subtitle, style = Solomus.type.metaSmall, color = p.inkFaint)
        }
    }
    HairLine(Modifier.fillMaxWidth())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionPickerSheet(
    collections: List<CollectionWithCount>,
    selected: Set<Long>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Long>) -> Unit,
    onCreate: (String) -> Unit,
) {
    val p = Solomus.palette
    var current by remember(selected) { mutableStateOf(selected) }
    var newName by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.paper) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding()) {
            SmallCaps("Coleções", color = p.secondary)
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(collections, key = { it.collection.id }) { c ->
                    val checked = c.collection.id in current
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Checkbox) {
                            current = if (checked) current - c.collection.id else current + c.collection.id
                        }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(CollectionColors.of(c.collection.colorKey)))
                        Spacer(Modifier.width(14.dp))
                        Text(c.collection.name, style = Solomus.type.wordSmall.copy(fontSize = Solomus.type.wordSmall.fontSize * 0.9f), color = p.ink, modifier = Modifier.weight(1f))
                        Checkbox(checked, null, colors = CheckboxDefaults.colors(checkedColor = p.accent, uncheckedColor = p.inkFaint))
                    }
                }
            }
            if (collections.isEmpty()) {
                Text("Você ainda não tem coleções.", style = Solomus.type.bodySmall, color = p.inkFaint)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                UnderlineField(newName, { newName = it }, "Nova coleção", Modifier.weight(1f), placeholder = "Palavras sobre o tempo")
                TextButton(onClick = { if (newName.isNotBlank()) { onCreate(newName); newName = "" } }, enabled = newName.isNotBlank()) {
                    Text("Criar")
                }
            }
            Spacer(Modifier.height(20.dp))
            InkButton("Confirmar", { onConfirm(current) }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Check)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelationDialog(
    source: WordFull,
    candidates: List<WordFull>,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String?) -> Unit,
    types: List<com.solomus.app.data.db.RelationTypeEntity> = emptyList(),
) {
    val p = Solomus.palette
    val t = Solomus.type
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<WordFull?>(null) }
    val options = types.ifEmpty { RelationType.entries.mapIndexed { i, r -> com.solomus.app.data.db.RelationTypeEntity(r.key, r.label, i, true) } }
    var type by remember(options) { mutableStateOf(options.firstOrNull { it.key == RelationType.THEME.key }?.key ?: options.first().key) }
    var note by remember { mutableStateOf("") }
    val index = remember(candidates) { LibraryFilter.index(candidates) }
    val results = remember(index, query) {
        LibraryFilter.apply(index, LibraryQuery(text = query, sort = LibrarySort.ALPHABETICAL)).take(30)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surfaceRaised,
        title = { Text("Relacionar “${source.word.headword}”", style = t.wordSmall, color = p.ink) },
        text = {
            Column {
                if (chosen == null) {
                    UnderlineField(query, { query = it }, "Procurar palavra", placeholder = "comece a digitar…")
                    Spacer(Modifier.height(8.dp))
                    if (candidates.isEmpty()) {
                        Text("Guarde outras palavras para poder relacioná-las.", style = t.bodySmall, color = p.inkFaint)
                    }
                    LazyColumn(Modifier.heightIn(max = 260.dp)) {
                        items(results, key = { it.word.id }) { w ->
                            Text(
                                w.word.headword, style = t.wordSmall, color = p.ink,
                                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { chosen = w }.padding(vertical = 8.dp),
                            )
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(chosen!!.word.headword, style = t.wordMedium, color = p.ink, modifier = Modifier.weight(1f))
                        TextButton({ chosen = null }) { Text("trocar") }
                    }
                    Spacer(Modifier.height(12.dp))
                    SmallCaps("Tipo de relação")
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        options.forEach { r -> FilterPill(r.label, r.key == type, { type = r.key }) }
                    }
                    Spacer(Modifier.height(14.dp))
                    UnderlineField(note, { note = it }, "Observação (opcional)", placeholder = "ex.: natureza, solidão")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { chosen?.let { onConfirm(it.word.id, type, note) } }, enabled = chosen != null) { Text("Relacionar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
