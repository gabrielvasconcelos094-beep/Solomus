package com.solomus.app.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solomus.app.data.db.DailyWordEntity
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.repo.DailyWordRepository
import com.solomus.app.data.repo.LibraryRepository
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.WordDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class LibraryRepositoryTest {
    private lateinit var db: SolomusDatabase
    private lateinit var repo: LibraryRepository
    private var now = 1_000L

    @Before fun setUp() {
        db = SolomusDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        repo = LibraryRepository(db, clock = { now++ })
    }

    @After fun tearDown() = db.close()

    @Test fun `idiomas iniciais sao semeados`() = runTest {
        val names = repo.observeLanguages().first().map { it.name }
        assertEquals(
            listOf("Português", "Inglês", "Francês", "Alemão", "Italiano", "Espanhol", "Japonês", "Grego", "Latim", "Outros"),
            names,
        )
    }

    @Test fun `cadastro rapido apenas com a palavra`() = runTest {
        val id = repo.quickAdd("Komorebi", null)
        val w = repo.getWordFull(id)!!
        assertEquals("Komorebi", w.word.text)
        assertNull(w.word.definition)
        assertNull(w.language)
        assertTrue(w.word.uid.isNotBlank())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `palavra vazia e recusada`() = runTest { repo.quickAdd("   ", null) }

    @Test fun `edicao completa e campos vazios viram nulos`() = runTest {
        val id = repo.quickAdd("Sehnsucht", null)
        val de = repo.observeLanguages().first().first { it.name == "Alemão" }
        val col = repo.saveCollection(null, "Sentimentos", null, "wine", "moon")
        repo.saveWord(
            repo.draftFor(id)!!.copy(
                languageId = de.id, definition = "Anseio profundo", ipa = "ˈzeːnˌzʊxt", note = "   ",
                categories = listOf("desejo", " Nostalgia ", "desejo"), collectionIds = setOf(col),
            ),
        )
        val w = repo.getWordFull(id)!!
        assertEquals("Alemão", w.language?.name)
        assertEquals("Anseio profundo", w.word.definition)
        assertNull(w.word.note)
        assertEquals(setOf("desejo", "Nostalgia"), w.categories.map { it.name }.toSet())
        assertEquals(listOf("Sentimentos"), w.collections.map { it.name })
        assertTrue(w.word.updatedAt > w.word.createdAt)
    }

    @Test fun `exclusao remove vinculos sem deixar orfaos`() = runTest {
        val a = repo.saveWord(WordDraft(text = "Komorebi", categories = listOf("natureza")))
        val b = repo.quickAdd("Petrichor", null)
        val col = repo.saveCollection(null, "Natureza", null, "moss", null)
        repo.addToCollection(col, listOf(a, b))
        assertTrue(repo.addRelation(a, b, RelationType.THEME, "natureza"))
        db.dailyWordDao().upsert(DailyWordEntity("2026-01-01", a, 0))

        repo.deleteWord(a)

        assertNull(repo.getWordFull(a))
        assertEquals(1, repo.observeCollections().first().single().wordCount)
        assertTrue(repo.observeRelations(b).first().isEmpty())
        assertTrue(db.dailyWordDao().getAll().isEmpty())
        // 1.4: categorias são geridas pela pessoa (Organizar); ficar sem palavras não as apaga.
        assertEquals(listOf("natureza"), repo.observeCategories().first().map { it.name })
        assertTrue("nenhum vínculo órfão", db.categoryDao().getAllLinks().isEmpty())
    }

    @Test fun `excluir colecao preserva as palavras`() = runTest {
        val a = repo.quickAdd("Hiraeth", null)
        val col = repo.saveCollection(null, "Galês", null, "slate", null)
        repo.addToCollection(col, listOf(a))
        repo.deleteCollection(col)
        assertNotNull(repo.getWordFull(a))
        assertTrue(repo.getWordFull(a)!!.collections.isEmpty())
    }

    @Test fun `relacao e simetrica e sem duplicatas`() = runTest {
        val a = repo.quickAdd("Sehnsucht", null)
        val b = repo.quickAdd("Saudade", null)
        assertTrue(repo.addRelation(b, a, RelationType.MEANING, null))
        assertFalse(repo.addRelation(a, b, RelationType.MEANING, null))
        assertFalse(repo.addRelation(a, a, RelationType.MEANING, null))
        assertEquals("Saudade", repo.observeRelations(a).first().single().word.text)
        assertEquals("Sehnsucht", repo.observeRelations(b).first().single().word.text)
    }

    @Test fun `idioma personalizado e unicode`() = runTest {
        val id = repo.addLanguage("Sânscrito", "sa")
        val w = repo.saveWord(WordDraft(text = "सत्य", languageId = id, transliteration = "satya"))
        assertEquals("सत्य", repo.getWordFull(w)!!.word.text)
        repo.deleteLanguage(id)
        assertNull("palavra fica sem idioma, sem ser apagada", repo.getWordFull(w)!!.language)
    }

    @Test fun `palavra do dia e estavel e persistida`() = runTest {
        val today = LocalDate.of(2026, 11, 27)
        val daily = DailyWordRepository(db, { 0 }, { today })
        (1..5).forEach { repo.quickAdd("p$it", null) }
        val first = daily.wordIdFor(today, false)
        assertNotNull(first)
        assertEquals(first, daily.wordIdFor(today, false))
        assertEquals(first, DailyWordRepository(db, { 0 }, { today }).wordIdFor(today, false))
        assertNull("dias passados não são inventados", daily.wordIdFor(today.minusDays(3), false))
    }

    @Test fun `palavra do dia percorre a colecao sem repetir`() = runTest {
        (1..6).forEach { repo.quickAdd("p$it", null) }
        val seen = mutableListOf<Long>()
        var day = LocalDate.of(2026, 1, 1)
        repeat(6) {
            val d = day
            seen += DailyWordRepository(db, { 0 }, { d }).wordIdFor(d, false)!!
            day = day.plusDays(1)
        }
        assertEquals(6, seen.toSet().size)
    }
}
