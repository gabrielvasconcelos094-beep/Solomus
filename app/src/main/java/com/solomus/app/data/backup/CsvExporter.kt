package com.solomus.app.data.backup

import com.solomus.app.data.db.WordFull
import com.solomus.app.domain.RichText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Exportação em CSV (RFC 4180, UTF-8 com BOM para abrir corretamente em planilhas). */
object CsvExporter {
    val HEADER = listOf(
        "palavra", "idioma", "grafia_original", "transliteracao", "ipa", "definicao", "traducao",
        "observacao", "exemplo", "frase_original", "fonte", "categorias", "colecoes", "favorita", "adicionada_em", "imagem",
    )

    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun export(words: List<WordFull>, zone: ZoneId = ZoneId.systemDefault()): String {
        val sb = StringBuilder("\uFEFF")
        sb.append(HEADER.joinToString(",")).append("\r\n")
        for (f in words) {
            val w = f.word
            val row = listOf(
                w.text, f.language?.name, w.originalScript, w.transliteration, w.ipa, RichText.plain(w.definition), w.translation,
                w.note, w.example, w.foundSentence, w.source,
                f.categories.joinToString("; ") { it.name },
                f.collections.joinToString("; ") { it.name },
                if (w.favorite) "sim" else "não",
                dateFormat.format(Instant.ofEpochMilli(w.createdAt).atZone(zone)),
                // O CSV não carrega arquivos: indica apenas que existe imagem (e sua legenda).
                w.imageFile?.let { w.imageCaption?.let { c -> "sim — $c" } ?: "sim" },
            )
            sb.append(row.joinToString(",") { escape(it.orEmpty()) }).append("\r\n")
        }
        return sb.toString()
    }

    fun escape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' } ||
            value.startsWith(" ") || value.endsWith(" ")
        return if (needsQuotes) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }
}
