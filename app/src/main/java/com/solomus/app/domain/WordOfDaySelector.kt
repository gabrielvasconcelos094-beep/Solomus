package com.solomus.app.domain

import java.time.LocalDate
import kotlin.random.Random

/**
 * Escolhe a palavra do dia de forma estável e com prioridade para a descoberta.
 *
 * Regras:
 * 1. Palavras nunca apresentadas têm prioridade absoluta — a coleção inteira é
 *    percorrida antes de qualquer repetição.
 * 2. Depois de percorrer tudo, o sorteio acontece entre o terço da coleção apresentado
 *    há mais tempo, evitando repetições frequentes.
 * 3. O sorteio usa uma semente derivada da data, de modo que o mesmo dia produz a mesma
 *    escolha para o mesmo estado da biblioteca. O resultado também é persistido.
 */
object WordOfDaySelector {

    data class Candidate(val id: Long, val favorite: Boolean)

    /**
     * @param lastShown mapa palavra → dia (epochDay) em que foi apresentada pela última vez.
     * @param preferFavorites quando verdadeiro, favoritas dentro do grupo elegível têm prioridade.
     */
    fun select(
        words: List<Candidate>,
        lastShown: Map<Long, Long>,
        day: LocalDate,
        preferFavorites: Boolean = false,
    ): Long? {
        if (words.isEmpty()) return null
        val ordered = words.sortedBy { it.id }
        val neverShown = ordered.filter { it.id !in lastShown }
        val pool: List<Candidate> = if (neverShown.isNotEmpty()) {
            neverShown
        } else {
            val byAge = ordered.sortedWith(compareBy<Candidate> { lastShown[it.id] ?: Long.MIN_VALUE }.thenBy { it.id })
            val size = maxOf(1, (byAge.size + 2) / 3)
            byAge.take(size)
        }
        val refined = if (preferFavorites) pool.filter { it.favorite }.ifEmpty { pool } else pool
        val random = Random(day.toEpochDay() * 31 + 7)
        return refined[random.nextInt(refined.size)].id
    }
}
