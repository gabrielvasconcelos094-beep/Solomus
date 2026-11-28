package com.solomus.app.domain

import com.solomus.app.TestData
import com.solomus.app.TestData.german
import com.solomus.app.TestData.japanese
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.CollectionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFilterTest {
    private val nature = CategoryEntity(1, "natureza")
    private val chapter = CollectionEntity(5, "c5", "Palavras da natureza", null, "moss", null, 0)
    private val words = listOf(
        TestData.word(1, "Komorebi", japanese, definition = "Luz do sol entre as folhas", categories = listOf(nature), collections = listOf(chapter), originalScript = "木漏れ日"),
        TestData.word(2, "Sehnsucht", german, translation = "anseio", favorite = true),
        TestData.word(3, "Waldeinsamkeit", german, definition = "Solidão da floresta", categories = listOf(nature), collections = listOf(chapter)),
        TestData.word(4, "Saudade", note = "Minha palavra preferida, sem tradução exata"),
        TestData.word(5, "árvore", translation = "tree"),
    )
    private val index = LibraryFilter.index(words)
    private fun ids(q: LibraryQuery) = LibraryFilter.apply(index, q).map { it.word.id }

    @Test fun `busca na palavra ignora acentos e maiusculas`() {
        assertEquals(listOf(5L), ids(LibraryQuery(text = "ARVORE")))
    }

    @Test fun `busca na definicao, traducao e anotacao`() {
        assertEquals(listOf(1L), ids(LibraryQuery(text = "folhas")))
        assertEquals(listOf(2L), ids(LibraryQuery(text = "anseio")))
        assertEquals(listOf(4L), ids(LibraryQuery(text = "preferida")))
        assertEquals(listOf(3L), ids(LibraryQuery(text = "solidao")))
    }

    @Test fun `busca pela grafia original`() {
        assertEquals(listOf(1L), ids(LibraryQuery(text = "木漏れ日")))
    }

    @Test fun `filtros combinados`() {
        assertEquals(setOf(2L, 3L), ids(LibraryQuery(languageId = german.id)).toSet())
        assertEquals(setOf(1L, 3L), ids(LibraryQuery(categoryId = nature.id)).toSet())
        assertEquals(listOf(3L), ids(LibraryQuery(collectionId = chapter.id, languageId = german.id)))
        assertEquals(listOf(2L), ids(LibraryQuery(favoritesOnly = true)))
    }

    @Test fun `ordenacoes`() {
        assertEquals(listOf(5L, 4L, 3L, 2L, 1L), ids(LibraryQuery(sort = LibrarySort.RECENT)))
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), ids(LibraryQuery(sort = LibrarySort.OLDEST)))
        assertEquals(listOf(5L, 1L, 4L, 2L, 3L), ids(LibraryQuery(sort = LibrarySort.ALPHABETICAL)))
        val random = ids(LibraryQuery(sort = LibrarySort.RANDOM, randomSeed = 7))
        assertEquals(random, ids(LibraryQuery(sort = LibrarySort.RANDOM, randomSeed = 7)))
        assertEquals(words.size, random.toSet().size)
    }

    @Test fun `favoritas primeiro`() {
        assertEquals(2L, ids(LibraryQuery(sort = LibrarySort.ALPHABETICAL, favoritesFirst = true)).first())
    }

    @Test fun `iniciais para cabecalhos`() {
        assertEquals("A", LibraryFilter.initial("árvore"))
        assertEquals("#", LibraryFilter.initial("1984"))
    }
}
