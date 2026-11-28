package com.solomus.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WordOfDaySelectorTest {
    private val words = (1L..10L).map { WordOfDaySelector.Candidate(it, favorite = it % 3 == 0L) }

    @Test fun `biblioteca vazia nao escolhe nada`() {
        assertNull(WordOfDaySelector.select(emptyList(), emptyMap(), LocalDate.of(2026, 1, 1)))
    }

    @Test fun `mesmo dia e mesmo estado produzem a mesma escolha`() {
        val day = LocalDate.of(2026, 3, 14)
        val a = WordOfDaySelector.select(words, emptyMap(), day)
        val b = WordOfDaySelector.select(words, emptyMap(), day)
        assertEquals(a, b)
    }

    @Test fun `percorre toda a colecao antes de repetir`() {
        val shown = mutableMapOf<Long, Long>()
        var day = LocalDate.of(2026, 1, 1)
        val picks = mutableListOf<Long>()
        repeat(words.size) {
            val id = WordOfDaySelector.select(words, shown, day)!!
            picks += id
            shown[id] = day.toEpochDay()
            day = day.plusDays(1)
        }
        assertEquals(words.size, picks.toSet().size)
    }

    @Test fun `depois de percorrer tudo escolhe entre as menos recentes`() {
        val start = LocalDate.of(2026, 1, 1)
        val shown = words.associate { it.id to start.plusDays(it.id).toEpochDay() }
        val pick = WordOfDaySelector.select(words, shown, start.plusDays(30))!!
        // terço mais antigo de 10 palavras = 4 palavras (ids 1..4)
        assertTrue(pick in 1L..4L)
    }

    @Test fun `prioriza favoritas quando configurado`() {
        repeat(20) { offset ->
            val pick = WordOfDaySelector.select(words, emptyMap(), LocalDate.of(2026, 5, 1).plusDays(offset.toLong()), preferFavorites = true)!!
            assertTrue(words.first { it.id == pick }.favorite)
        }
    }
}
