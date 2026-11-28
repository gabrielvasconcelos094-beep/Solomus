package com.solomus.app.data.repo

import androidx.room.withTransaction
import com.solomus.app.data.db.DailyWordEntity
import com.solomus.app.data.db.DailyWordRow
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.domain.WordOfDaySelector
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class DailyWordRepository(
    private val db: SolomusDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private val dao = db.dailyWordDao()

    fun observeHistory(): Flow<List<DailyWordRow>> = dao.observeHistory()

    /**
     * Retorna a palavra do dia, escolhendo e persistindo-a na primeira consulta do dia.
     * Se a palavra escolhida tiver sido excluída (o registro some em cascata), uma nova é escolhida.
     */
    suspend fun wordIdFor(day: LocalDate, preferFavorites: Boolean): Long? = db.withTransaction {
        val key = day.toString()
        dao.get(key)?.let { return@withTransaction it.wordId }
        // Somente o dia corrente recebe uma escolha nova: dias passados sem registro
        // não são inventados retroativamente e dias futuros não são antecipados.
        if (day != today()) return@withTransaction null
        val words = db.wordDao().getAll()
        if (words.isEmpty()) return@withTransaction null
        val lastShown = dao.getAll()
            .groupBy { it.wordId }
            .mapValues { (_, entries) -> entries.maxOf { LocalDate.parse(it.day).toEpochDay() } }
        val chosen = WordOfDaySelector.select(
            words = words.map { WordOfDaySelector.Candidate(it.id, it.favorite) },
            lastShown = lastShown,
            day = day,
            preferFavorites = preferFavorites,
        ) ?: return@withTransaction null
        dao.upsert(DailyWordEntity(day = key, wordId = chosen, chosenAt = clock()))
        chosen
    }
}
