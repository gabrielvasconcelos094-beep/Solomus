package com.solomus.app.ui.collections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.solomus.app.data.settings.BookPrefs
import com.solomus.app.data.settings.ThemeKey
import com.solomus.app.share.BookAssembler
import com.solomus.app.share.BookSpec
import com.solomus.app.share.Sharing
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.HandNote
import com.solomus.app.ui.components.InkButton
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.components.UnderlineField
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Montagem do livro com todas as coleções: título, subtítulo, assinatura, tema e poucas opções.
 * As escolhas ficam guardadas para a próxima vez.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookSheet(onDismiss: () -> Unit) {
    val actions = LocalActions.current
    val c = actions.container
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    val t = Solomus.type
    var prefs by remember { mutableStateOf<BookPrefs?>(null) }
    var summary by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        prefs = c.settings.current().book
        val cols = c.database.collectionDao().getAll()
        val words = c.database.wordDao().getAllFull()
        val loose = words.count { it.collections.isEmpty() }
        summary = "${cols.size} ${if (cols.size == 1) "coleção" else "coleções"} · ${words.size} palavras" +
            if (loose > 0) " · $loose fora de coleções" else ""
    }

    fun generate(b: BookPrefs) {
        busy = true
        scope.launch {
            c.settings.setBookPrefs(b)
            val result = runCatching {
                withContext(Dispatchers.Default) {
                    val chapters = BookAssembler.chapters(c.database.collectionDao().getAll(), c.database.wordDao().getAllFull(), b.loose)
                    require(chapters.isNotEmpty()) { "Crie ao menos uma coleção para montar o livro." }
                    val spec = BookSpec(
                        title = b.title.ifBlank { "Caderno de palavras" }, subtitle = b.subtitle.ifBlank { null },
                        signature = b.signature.ifBlank { null }, theme = b.theme, includeCover = b.cover, includeToc = b.toc,
                        onePerPage = b.onePerPage, includeGallery = b.gallery,
                    )
                    c.pdf.renderBook(spec, chapters, c.library.observeCatalogNumbers().first())
                }
            }
            busy = false
            result.onSuccess { file -> Sharing.sharePdf(context, file, b.title); onDismiss() }
                .onFailure { actions.message(it.message ?: "Não foi possível montar o livro.") }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.paper) {
        val b = prefs ?: return@ModalBottomSheet
        Column(Modifier.padding(horizontal = 24.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()) {
            SmallCaps("Livro em PDF", color = p.secondary)
            Spacer(Modifier.height(4.dp))
            Text("Todas as coleções, como capítulos", style = t.wordSmall, color = p.ink)
            HandNote(summary, color = p.inkSoft, rotation = 0f)
            Spacer(Modifier.height(18.dp))
            UnderlineField(b.title, { prefs = b.copy(title = it) }, "Título", placeholder = "Caderno de palavras", textStyle = t.titleItalic)
            Spacer(Modifier.height(14.dp))
            UnderlineField(b.subtitle, { prefs = b.copy(subtitle = it) }, "Subtítulo (opcional)", placeholder = "palavras recolhidas pelo caminho")
            Spacer(Modifier.height(14.dp))
            UnderlineField(b.signature, { prefs = b.copy(signature = it) }, "Assinatura (opcional)", placeholder = "seu nome, aparece na capa")
            Spacer(Modifier.height(20.dp))
            SectionLabel("Tema")
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeKey.entries.filter { it != ThemeKey.NOTURNO }.forEach { th -> FilterPill(th.label, b.theme == th, { prefs = b.copy(theme = th) }) }
            }
            Spacer(Modifier.height(18.dp))
            SectionLabel("Composição")
            Option("Capa e colofão", "Página de abertura com título e uma página final", b.cover) { prefs = b.copy(cover = it) }
            Option("Sumário geral", "Capítulos e palavras com o número da página", b.toc) { prefs = b.copy(toc = it) }
            Option("Uma palavra por página", "Fichas completas; desligado, os verbetes seguem em sequência", b.onePerPage) { prefs = b.copy(onePerPage = it) }
            Option("Pranchas de fotografias", "Quando um capítulo tem duas ou mais fotos", b.gallery) { prefs = b.copy(gallery = it) }
            Option("Palavras fora de coleções", "Reunidas num capítulo final", b.loose) { prefs = b.copy(loose = it) }
            Spacer(Modifier.height(22.dp))
            InkButton(if (busy) "Compondo o livro…" else "Montar o livro", { if (!busy) generate(b) }, Modifier.fillMaxWidth(), icon = Icons.Outlined.PictureAsPdf, enabled = !busy)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Option(title: String, description: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val p = Solomus.palette
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!value) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Solomus.type.meta, color = p.ink)
            Text(description, style = Solomus.type.metaSmall, color = p.inkFaint)
        }
        Switch(value, null, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
    }
}
