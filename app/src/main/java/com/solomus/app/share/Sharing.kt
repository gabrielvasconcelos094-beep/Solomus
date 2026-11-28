package com.solomus.app.share

import android.content.ClipData
import com.solomus.app.domain.romanization
import com.solomus.app.domain.headword
import com.solomus.app.domain.WordDisplay
import com.solomus.app.domain.RichText
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.WordFull
import java.io.File

object Sharing {

    fun wordOnly(w: WordFull): String = w.headword

    fun wordWithDefinition(w: WordFull): String = buildString {
        append(w.headword)
        val meta = WordDisplay.identification(w.language?.name, w.romanization)
        if (meta.isNotBlank()) append(" (").append(meta).append(")")
        w.word.ipa?.let { append("\n/").append(it.trim('/', '[', ']')).append("/") }
        w.word.translation?.let { append("\n\n").append(it) }
        RichText.plain(w.word.definition)?.let { append(if (w.word.translation != null) "\n" else "\n\n").append(it) }
        w.word.example?.let { append("\n\n“").append(it).append("”") }
        append("\n\n— recolhida no Solomus, caderno de palavras")
    }

    fun collectionText(collection: CollectionEntity, words: List<WordFull>): String = buildString {
        append(collection.name.uppercase())
        collection.description?.let { append("\n").append(it) }
        append("\n")
        words.sortedBy { it.word.text.lowercase() }.forEachIndexed { i, w ->
            append("\n").append(i + 1).append(". ").append(w.headword)
            w.language?.let { append(" — ").append(it.name) }
            (w.word.translation ?: RichText.plain(w.word.definition))?.let { append(": ").append(it) }
        }
        append("\n\n— ${words.size} palavra(s) do Solomus, caderno de palavras")
    }

    fun shareText(context: Context, text: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_TITLE, title)
        }
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun sharePdf(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareImage(context: Context, file: File, title: String, text: String?) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            text?.let { putExtra(Intent.EXTRA_TEXT, it) }
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
