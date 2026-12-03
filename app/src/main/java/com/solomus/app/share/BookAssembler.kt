package com.solomus.app.share

import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.WordFull

/** Organiza a biblioteca em capítulos: uma coleção por capítulo, na ordem escolhida pela pessoa. */
object BookAssembler {
    const val LOOSE_NAME = "Palavras avulsas"

    fun chapters(collections: List<CollectionEntity>, words: List<WordFull>, includeLoose: Boolean): List<BookChapter> {
        val byCollection = collections.sortedWith(compareBy({ it.sortOrder }, { it.createdAt })).map { c ->
            BookChapter(c.name, c.description, c.colorKey, c.symbolKey, words.filter { w -> w.collections.any { it.id == c.id } })
        }
        val loose = words.filter { it.collections.isEmpty() }
        return if (includeLoose && loose.isNotEmpty()) {
            byCollection + BookChapter(LOOSE_NAME, "As que ainda não encontraram um capítulo.", "mist", "feather", loose)
        } else {
            byCollection
        }
    }
}
