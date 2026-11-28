package com.solomus.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetWordPickerTest {
    private val ids = listOf(10L, 20L, 30L, 40L, 50L)
    private var seedCounter = 100L
    private val newSeed = { seedCounter++ }

    @Test fun `lista vazia nao produz palavra`() {
        assertNull(WidgetWordPicker.next(emptyList(), WordOrder.RANDOM, WidgetWordPicker.State(0, 1, null), newSeed))
        assertNull(WidgetWordPicker.current(emptyList(), WordOrder.SEQUENTIAL, WidgetWordPicker.State(0, 1, null), newSeed))
    }

    @Test fun `ordem sequencial percorre e volta ao inicio`() {
        var state = WidgetWordPicker.State(0, 1, null)
        val seen = mutableListOf<Long>()
        repeat(7) {
            val pick = WidgetWordPicker.next(ids, WordOrder.SEQUENTIAL, state, newSeed)!!
            seen += pick.wordId
            state = WidgetWordPicker.State(pick.position, pick.seed, pick.wordId)
        }
        assertEquals(listOf(10L, 20L, 30L, 40L, 50L, 10L, 20L), seen)
    }

    @Test fun `ordem aleatoria mostra todas antes de repetir e nao repete na virada`() {
        var state = WidgetWordPicker.State(0, 42, null)
        val seen = mutableListOf<Long>()
        repeat(ids.size * 4) {
            val pick = WidgetWordPicker.next(ids, WordOrder.RANDOM, state, newSeed)!!
            if (seen.isNotEmpty()) assertNotEquals("repetição imediata", seen.last(), pick.wordId)
            seen += pick.wordId
            state = WidgetWordPicker.State(pick.position, pick.seed, pick.wordId)
        }
        // O primeiro ciclo completo contém todas as palavras.
        assertEquals(ids.toSet(), seen.take(ids.size).toSet())
    }

    @Test fun `current mantem a palavra atual se ainda for valida`() {
        val pick = WidgetWordPicker.current(ids, WordOrder.SEQUENTIAL, WidgetWordPicker.State(2, 1, 30L), newSeed)!!
        assertEquals(30L, pick.wordId)
    }

    @Test fun `current escolhe outra se a atual saiu do filtro`() {
        val pick = WidgetWordPicker.current(ids, WordOrder.SEQUENTIAL, WidgetWordPicker.State(2, 1, 999L), newSeed)!!
        assertTrue(pick.wordId in ids)
    }

    @Test fun `intervalo vencido`() {
        val hour = 60
        assertTrue(WidgetWordPicker.isDue(0, hour, 1_000))
        assertFalse(WidgetWordPicker.isDue(1_000_000, hour, 1_000_000 + 30 * 60_000))
        assertTrue(WidgetWordPicker.isDue(1_000_000, hour, 1_000_000 + 55 * 60_000))
    }
}
