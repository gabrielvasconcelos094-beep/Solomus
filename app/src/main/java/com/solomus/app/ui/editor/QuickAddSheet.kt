package com.solomus.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.solomus.app.data.db.WordEntity
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.FilterPill
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.InkButton
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.theme.Solomus
import kotlinx.coroutines.launch

/**
 * Cadastro rápido: escrever a palavra e salvar em segundos. Idioma é opcional.
 * "Ficha completa" leva ao editor com o que já foi digitado.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    prefill: String?,
    onDismiss: () -> Unit,
    onSaved: (Long) -> Unit,
    onOpenFullEditor: (text: String, languageId: Long?) -> Unit,
) {
    val actions = LocalActions.current
    val repo = actions.container.library
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    val t = Solomus.type
    val languages by repo.observeLanguages().collectAsState(initial = emptyList())
    var text by remember { mutableStateOf(prefill.orEmpty()) }
    var languageId by remember { mutableStateOf<Long?>(null) }
    var duplicates by remember { mutableStateOf<List<WordEntity>>(emptyList()) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(text) { duplicates = if (text.isBlank()) emptyList() else repo.findDuplicates(text, null) }

    fun save() {
        if (text.isBlank()) return
        scope.launch {
            val id = repo.quickAdd(text, languageId)
            actions.message("“${text.trim()}” foi guardada.")
            onSaved(id)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.paper,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding().imePadding()) {
            SmallCaps("Guardar uma palavra", color = p.secondary)
            Spacer(Modifier.height(14.dp))
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = t.wordLarge.copy(color = p.ink),
                singleLine = true,
                cursorBrush = SolidColor(p.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Palavra" },
                decorationBox = { inner ->
                    Column {
                        if (text.isEmpty()) Text("escreva a palavra…", style = t.wordLarge, color = p.inkFaint.copy(alpha = 0.6f))
                        inner()
                        Spacer(Modifier.height(8.dp))
                        HairLine(Modifier.fillMaxWidth(), color = p.inkFaint)
                    }
                },
            )
            if (duplicates.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Esta palavra já está na biblioteca — você pode guardá-la de novo mesmo assim.", style = t.metaSmall, color = p.secondary)
            }
            Spacer(Modifier.height(18.dp))
            SmallCaps("Idioma (opcional)")
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(languages, key = { it.id }) { l ->
                    FilterPill(l.name, languageId == l.id, { languageId = if (languageId == l.id) null else l.id })
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Ficha completa", { onOpenFullEditor(text, languageId) }, Modifier.weight(1f))
                InkButton("Guardar", ::save, Modifier.weight(1f), icon = Icons.Outlined.Check, enabled = text.isNotBlank())
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
