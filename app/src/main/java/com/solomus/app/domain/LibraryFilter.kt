package com.solomus.app.domain

import com.solomus.app.data.db.WordFull
import kotlin.random.Random

data class LibraryQuery(
    val text: String = "",
    val languageId: Long? = null,
    val categoryId: Long? = null,
    val collectionId: Long? = null,
    val favoritesOnly: Boolean = false,
    val recentOnly: Boolean = false,
    val sort: LibrarySort = LibrarySort.RECENT,
    val randomSeed: Long = 0,
    val favoritesFirst: Boolean = false,
) {
    val hasFilters: Boolean
        get() = text.isNotBlank() || languageId != null || categoryId != null || collectionId != null || favoritesOnly || recentOnly
}

/** Palavra com o texto de busca pré-normalizado (sem acentos, minúsculas). */
class IndexedWord(val item: WordFull) {
    val primary: String = TextNormalizer.fold(
        listOfNotNull(item.word.text, item.word.originalScript, item.word.transliteration).joinToString(" "),
    )
    val secondary: String = TextNormalizer.fold(
        listOfNotNull(
            RichText.plain(item.word.definition), item.word.translation, item.word.note, item.word.example,
            item.word.foundSentence, item.word.source,
        ).joinToString(" "),
    )
    val sortKey: String = TextNormalizer.fold(item.word.text)
}

/** Busca e filtragem locais, em memória: rápidas para bibliotecas de milhares de palavras. */
object LibraryFilter {
    const val RECENT_LIMIT = 30

    fun index(words: List<WordFull>): List<IndexedWord> = words.map(::IndexedWord)

    fun apply(index: List<IndexedWord>, q: LibraryQuery): List<WordFull> {
        val needle = TextNormalizer.fold(q.text.trim())
        val terms = needle.split(' ').filter { it.isNotEmpty() }
        var result = index.asSequence()
            .filter { q.languageId == null || it.item.word.languageId == q.languageId }
            .filter { q.categoryId == null || it.item.categories.any { c -> c.id == q.categoryId } }
            .filter { q.collectionId == null || it.item.collections.any { c -> c.id == q.collectionId } }
            .filter { !q.favoritesOnly || it.item.word.favorite }
            .filter { iw -> terms.all { term -> term in iw.primary || term in iw.secondary } }
            .toList()

        if (q.recentOnly) {
            result = result.sortedByDescending { it.item.word.createdAt }.take(RECENT_LIMIT)
        }

        // Correspondências na própria palavra aparecem antes das encontradas em definições/notas.
        val relevance: (IndexedWord) -> Int = { iw -> if (terms.isNotEmpty() && terms.all { it in iw.primary }) 0 else 1 }

        val sorted = when (q.sort) {
            LibrarySort.RECENT -> result.sortedWith(compareBy(relevance).thenByDescending { it.item.word.createdAt })
            LibrarySort.OLDEST -> result.sortedWith(compareBy(relevance).thenBy { it.item.word.createdAt })
            LibrarySort.ALPHABETICAL -> result.sortedWith(compareBy(relevance).thenBy { it.sortKey })
            LibrarySort.RANDOM -> result.shuffled(Random(q.randomSeed))
        }
        val ordered = if (q.favoritesFirst) sorted.sortedBy { if (it.item.word.favorite) 0 else 1 } else sorted
        return ordered.map { it.item }
    }

    /** Letra inicial para os cabeçalhos da ordem alfabética ("#" para números e símbolos). */
    fun initial(text: String): String {
        val first = TextNormalizer.fold(text.trim()).firstOrNull() ?: return "#"
        return if (first.isLetter()) first.uppercase() else "#"
    }
}
