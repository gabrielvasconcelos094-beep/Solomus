package com.solomus.app.domain

import kotlin.random.Random

/**
 * Lógica pura de rotação das palavras do widget.
 *
 * - Sequencial: percorre a ordem de catalogação.
 * - Aleatória: percorre um "baralho" embaralhado com uma semente; ao terminar, nova semente.
 *   Assim nenhuma palavra se repete antes de todas as outras aparecerem.
 */
object WidgetWordPicker {

    data class State(val position: Int, val seed: Long, val currentId: Long?)

    data class Pick(val wordId: Long, val position: Int, val seed: Long, val total: Int)

    fun deck(ids: List<Long>, order: WordOrder, seed: Long): List<Long> = when (order) {
        WordOrder.SEQUENTIAL -> ids
        WordOrder.RANDOM -> ids.shuffled(Random(seed))
    }

    /** Palavra atual se ainda for válida; caso contrário, a próxima. */
    fun current(ids: List<Long>, order: WordOrder, state: State, newSeed: () -> Long): Pick? {
        if (ids.isEmpty()) return null
        val current = state.currentId
        if (current != null && current in ids) {
            val deck = deck(ids, order, state.seed)
            return Pick(current, deck.indexOf(current).coerceAtLeast(0), state.seed, ids.size)
        }
        return next(ids, order, state, newSeed)
    }

    fun next(ids: List<Long>, order: WordOrder, state: State, newSeed: () -> Long): Pick? {
        if (ids.isEmpty()) return null
        var seed = state.seed
        var deck = deck(ids, order, seed)
        val currentIndex = state.currentId?.let { deck.indexOf(it) }?.takeIf { it >= 0 } ?: (state.position - 1)
        var nextIndex = currentIndex + 1
        if (nextIndex >= deck.size || nextIndex < 0) {
            nextIndex = 0
            if (order == WordOrder.RANDOM) {
                seed = newSeed()
                deck = deck(ids, order, seed)
                // Evita repetir a mesma palavra na virada do baralho.
                if (deck.size > 1 && deck[0] == state.currentId) nextIndex = 1
            }
        }
        return Pick(deck[nextIndex], nextIndex, seed, ids.size)
    }

    /**
     * Decide se o intervalo já passou. Aceita 90% do intervalo, porque o WorkManager
     * pode executar levemente antes do horário exato dentro da janela de flexibilidade.
     */
    fun isDue(lastAdvancedAt: Long, intervalMinutes: Int, now: Long): Boolean {
        if (lastAdvancedAt <= 0L) return true
        val interval = intervalMinutes * 60_000L
        return now - lastAdvancedAt >= (interval * 9) / 10
    }
}
