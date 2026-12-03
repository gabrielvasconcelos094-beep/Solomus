package com.solomus.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.solomus.app.data.backup.BackupManager
import com.solomus.app.data.backup.ImportMode
import com.solomus.app.data.backup.ImportPreview
import com.solomus.app.ui.LocalActions
import com.solomus.app.ui.components.GhostButton
import com.solomus.app.ui.components.HairLine
import com.solomus.app.ui.components.SectionLabel
import com.solomus.app.ui.components.SmallCaps
import com.solomus.app.ui.theme.Solomus
import com.solomus.app.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate


@Composable
fun DataSettings(onBack: () -> Unit) {
    val actions = LocalActions.current
    val backup = actions.container.backup
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = Solomus.palette
    val t = Solomus.type
    var preview by remember { mutableStateOf<ImportPreview?>(null) }
    var busy by remember { mutableStateOf(false) }
    var copies by remember { mutableStateOf(listOf<BackupManager.SafetyCopy>()) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) { copies = withContext(Dispatchers.IO) { backup.listSafetyCopies() } }

    fun write(uri: Uri?, producer: suspend () -> String, done: String) {
        if (uri == null) return
        scope.launch {
            busy = true
            val result = runCatching {
                val text = producer()
                withContext(Dispatchers.IO) {
                    openForWrite(context, uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: error("Não foi possível abrir o arquivo.")
                }
            }
            busy = false
            actions.message(if (result.isSuccess) done else "Falha ao exportar: ${result.exceptionOrNull()?.message}")
        }
    }

    fun previewFrom(read: suspend () -> ImportPreview) {
        scope.launch {
            busy = true
            val result = runCatching { read() }
            busy = false
            result.onSuccess { preview = it }.onFailure { actions.message(it.message ?: "Arquivo inválido.") }
        }
    }

    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    openForWrite(context, uri)?.use { backup.exportZip(it) } ?: error("Não foi possível abrir o arquivo.")
                }
            }
            busy = false
            result.onSuccess { r ->
                val size = if (r.bytes > 1024 * 1024) "%.1f MB".format(r.bytes / 1048576.0) else "${r.bytes / 1024} KB"
                actions.message(
                    "Backup completo: ${r.words} palavras e ${r.images} imagens ($size)." +
                        if (r.missingImages > 0) " ${r.missingImages} imagem(ns) não encontrada(s) no aparelho." else "",
                )
            }.onFailure { actions.message("Falha ao exportar: ${it.message}") }
        }
    }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        write(uri, backup::exportJson, "Backup completo exportado.")
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        write(uri, backup::exportCsv, "Planilha CSV exportada.")
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) previewFrom {
            withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { backup.previewStream(it).getOrThrow() }
                    ?: error("Não foi possível ler o arquivo.")
            }
        }
    }

    SettingsSubpage("Dados", onBack = onBack) {
        Text(
            "Sua biblioteca fica apenas neste aparelho. Exporte um backup de tempos em tempos e guarde-o onde preferir.",
            style = t.bodySmall, color = p.inkSoft,
        )
        Spacer(Modifier.height(22.dp))
        SectionLabel("Exportar")
        Spacer(Modifier.height(12.dp))
        val stamp = LocalDate.now().toString()
        GhostButton("Backup completo, com imagens (.zip)", { exportZip.launch("solomus-backup-$stamp.zip") }, icon = Icons.Outlined.Download)
        Spacer(Modifier.height(10.dp))
        GhostButton("Somente texto (JSON)", { exportJson.launch("solomus-backup-$stamp.json") }, icon = Icons.Outlined.Download)
        Spacer(Modifier.height(10.dp))
        GhostButton("Planilha (CSV)", { exportCsv.launch("solomus-palavras-$stamp.csv") }, icon = Icons.Outlined.TableChart)
        Spacer(Modifier.height(8.dp))
        Text(
            "O .zip é o backup completo: palavras, coleções, categorias, relações, histórico e as imagens, verificadas na restauração. " +
                "O JSON guarda os mesmos dados, sem as imagens. O CSV é uma planilha para leitura, sem imagens nem coleções detalhadas.",
            style = t.metaSmall, color = p.inkFaint,
        )

        Spacer(Modifier.height(26.dp))
        SectionLabel("Importar e restaurar")
        Spacer(Modifier.height(12.dp))
        GhostButton("Escolher arquivo de backup", { importJson.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/json", "text/plain", "application/octet-stream")) }, icon = Icons.Outlined.Upload)
        Spacer(Modifier.height(6.dp))
        Text(
            "Antes de aplicar, você verá uma prévia e escolherá entre mesclar ou substituir. Arquivos inválidos são recusados sem tocar na biblioteca.",
            style = t.metaSmall, color = p.inkFaint,
        )
        if (busy) {
            Spacer(Modifier.height(10.dp)); Text("Trabalhando…", style = t.metaSmall, color = p.accent)
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel("Cópias de segurança automáticas")
        Spacer(Modifier.height(8.dp))
        Text(
            "Criadas, com as imagens, sempre que uma importação substitui a biblioteca (até ${BackupManager.MAX_SAFETY_COPIES}).",
            style = t.metaSmall, color = p.inkFaint,
        )
        if (copies.isEmpty()) {
            Spacer(Modifier.height(8.dp)); Text("Nenhuma cópia ainda.", style = t.bodySmall, color = p.inkSoft)
        }
        copies.forEach { copy ->
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) {
                    previewFrom { withContext(Dispatchers.IO) { File(copy.file.path).inputStream().use { backup.previewStream(it).getOrThrow() } } }
                }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(Dates.long(copy.createdAt), style = t.meta, color = p.ink)
                    Text("${copy.sizeBytes / 1024} KB", style = t.metaSmall, color = p.inkFaint)
                }
                Text("restaurar", style = t.metaSmall, color = p.accent)
            }
            HairLine(Modifier.fillMaxWidth())
        }
    }

    preview?.let { pv ->
        ImportDialog(pv, onDismiss = { backup.discard(pv); preview = null }) { mode, withSettings ->
            preview = null
            scope.launch {
                busy = true
                val result = runCatching { withContext(Dispatchers.IO) { backup.apply(pv, mode, withSettings) } }
                busy = false
                refresh++
                result.onSuccess { r ->
                    actions.message(
                        "Importação concluída: ${r.added} nova(s), ${r.updated} atualizada(s), ${r.skipped} mantida(s)" +
                            (if (r.images > 0) ", ${r.images} imagem(ns)" else "") +
                            (if (r.settings > 0) "; preferências restauradas." else "."),
                    )
                }.onFailure { actions.message("A importação falhou e nada foi alterado: ${it.message}") }
            }
        }
    }
}

@Composable
private fun ImportDialog(pv: ImportPreview, onDismiss: () -> Unit, onConfirm: (ImportMode, Boolean) -> Unit) {
    val p = Solomus.palette
    val t = Solomus.type
    var mode by remember { mutableStateOf(ImportMode.MERGE_SKIP) }
    var confirmReplace by remember { mutableStateOf(false) }
    var withSettings by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surfaceRaised,
        title = { Text("Prévia da importação", style = t.wordSmall) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                if (pv.exportedAt > 0) Text("Backup de ${Dates.long(pv.exportedAt)}", style = t.metaSmall, color = p.inkFaint)
                Spacer(Modifier.height(8.dp))
                Text("${pv.totalWords} palavras · ${pv.collections} coleções · ${pv.relations} relações", style = t.meta, color = p.ink)
                Text("${pv.newWords} novas · ${pv.duplicates.size} já existentes", style = t.meta, color = p.inkSoft)
                if (pv.isFullBackup) {
                    Text("${pv.imagesValid} de ${pv.imagesInFile} imagens verificadas", style = t.meta, color = p.inkSoft)
                } else {
                    Text("Backup somente de texto: nenhuma imagem será alterada.", style = t.metaSmall, color = p.inkFaint)
                }
                if (pv.duplicates.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Duplicadas: " + pv.duplicates.take(8).joinToString(", ") + if (pv.duplicates.size > 8) "…" else "",
                        style = t.metaSmall, color = p.inkFaint,
                    )
                }
                pv.warnings.forEach { Text("• $it", style = t.metaSmall, color = p.secondary) }
                Spacer(Modifier.height(14.dp))
                SmallCaps("Como importar")
                ImportMode.entries.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { mode = m }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        RadioButton(mode == m, null, colors = RadioButtonDefaults.colors(selectedColor = p.accent))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(m.label, style = t.meta, color = if (m == ImportMode.REPLACE) p.wine else p.ink)
                            Text(m.description, style = t.metaSmall, color = p.inkFaint)
                        }
                    }
                }
                if (pv.settingsCount > 0) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { withSettings = !withSettings }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Checkbox(withSettings, null, colors = CheckboxDefaults.colors(checkedColor = p.accent))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Restaurar também as preferências", style = t.meta, color = p.ink)
                            Text("Tema, papel, fonte, leitura em voz alta, widgets e livro em PDF, como estavam no backup.", style = t.metaSmall, color = p.inkFaint)
                        }
                    }
                }
                if (confirmReplace) {
                    Spacer(Modifier.height(8.dp))
                    Text("Tem certeza? A biblioteca atual será substituída. Uma cópia de segurança será criada antes.", style = t.metaSmall, color = p.wine)
                }
            }
        },
        confirmButton = {
            TextButton({
                if (mode == ImportMode.REPLACE && !confirmReplace) confirmReplace = true else onConfirm(mode, withSettings)
            }) { Text(if (mode == ImportMode.REPLACE && confirmReplace) "Substituir" else "Importar", color = if (mode == ImportMode.REPLACE) p.wine else p.accent) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

/**
 * Abre o destino para escrita, truncando. Alguns provedores de documentos não aceitam o modo "wt";
 * nesses, "w" é o equivalente.
 */
private fun openForWrite(context: android.content.Context, uri: Uri): java.io.OutputStream? =
    try {
        context.contentResolver.openOutputStream(uri, "wt")
    } catch (e: IllegalArgumentException) {
        context.contentResolver.openOutputStream(uri, "w")
    } catch (e: java.io.FileNotFoundException) {
        context.contentResolver.openOutputStream(uri, "w")
    }
