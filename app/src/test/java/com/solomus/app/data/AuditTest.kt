package com.solomus.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solomus.app.data.backup.BACKUP_REVISION
import com.solomus.app.data.backup.BackupCodec
import com.solomus.app.data.backup.BackupManager
import com.solomus.app.data.backup.DecodeResult
import com.solomus.app.data.backup.ImportMode
import com.solomus.app.data.backup.SettingsPort
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.repo.LibraryRepository
import com.solomus.app.data.repo.OrganizerRepository
import com.solomus.app.data.repo.SampleLibrary
import com.solomus.app.domain.LibraryFilter
import com.solomus.app.domain.LibraryQuery
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.WordDraft
import com.solomus.app.domain.headword
import com.solomus.app.domain.romanization
import com.solomus.app.share.BookAssembler
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/** Testes da auditoria 1.4: organização, backup v3, compatibilidade, falhas, volume e escrita RTL. */
@RunWith(AndroidJUnit4::class)
class AuditTest {
    private lateinit var a: SolomusDatabase
    private lateinit var b: SolomusDatabase
    private lateinit var dir: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        a = SolomusDatabase.build(ctx, inMemory = true)
        b = SolomusDatabase.build(ctx, inMemory = true)
        dir = File(ctx.cacheDir, "audit-test").apply { deleteRecursively(); mkdirs() }
    }

    @After fun tearDown() {
        a.close(); b.close()
    }

    private class FakeSettings(var values: Map<String, String> = emptyMap()) : SettingsPort {
        override suspend fun exportPortable() = values
        override suspend fun importPortable(values: Map<String, String>): Int { this.values = values; return values.size }
    }

    // ------------------------------------------------------------------ organização

    @Test fun `renomear idioma e categoria preserva os vinculos`() = runTest {
        val lib = LibraryRepository(a)
        val org = OrganizerRepository(a)
        val lang = lib.addLanguage("Quechua", "qu")
        val id = lib.saveWord(WordDraft(text = "pacha", languageId = lang, categories = listOf("cosmos")))
        org.saveLanguage(lang, "Quíchua", "qu")
        val cat = a.categoryDao().findByName("cosmos")!!
        assertEquals(OrganizerRepository.Result.Ok, org.saveCategory(cat.id, "Cosmologia", "moss", "fern"))

        val w = a.wordDao().getFull(id)!!
        assertEquals("Quíchua", w.language?.name)
        assertEquals(listOf("Cosmologia"), w.categories.map { it.name })
        assertEquals("moss", w.categories.single().colorKey)
    }

    @Test fun `categoria com nome existente pede mesclagem e mesclar une as palavras`() = runTest {
        val lib = LibraryRepository(a)
        val org = OrganizerRepository(a)
        val w1 = lib.saveWord(WordDraft(text = "um", categories = listOf("Natureza")))
        val w2 = lib.saveWord(WordDraft(text = "dois", categories = listOf("Plantas")))
        val nat = a.categoryDao().findByName("Natureza")!!
        val pla = a.categoryDao().findByName("Plantas")!!
        val r = org.saveCategory(pla.id, "natureza", null, null)
        assertTrue(r is OrganizerRepository.Result.NameTaken)
        org.mergeCategories(pla.id, nat.id)
        assertNull(a.categoryDao().getById(pla.id))
        assertEquals(listOf("Natureza"), a.wordDao().getFull(w1)!!.categories.map { it.name })
        assertEquals(listOf("Natureza"), a.wordDao().getFull(w2)!!.categories.map { it.name })
    }

    @Test fun `excluir idioma reatribui as palavras e excluir categoria nao apaga palavras`() = runTest {
        val lib = LibraryRepository(a)
        val org = OrganizerRepository(a)
        val l1 = lib.addLanguage("Tupi antigo", null)
        val l2 = lib.addLanguage("Nheengatu", "yrl")
        val id = lib.saveWord(WordDraft(text = "ybytu", languageId = l1, categories = listOf("ar")))
        org.deleteLanguage(l1, reassignTo = l2)
        assertEquals("Nheengatu", a.wordDao().getFull(id)!!.language?.name)
        org.deleteCategory(a.categoryDao().findByName("ar")!!.id)
        assertEquals(1, a.wordDao().count())
        assertTrue(a.wordDao().getFull(id)!!.categories.isEmpty())
        // Categoria sem palavras não some sozinha ao editar outra palavra (não há mais "poda").
        org.saveCategory(null, "Vazia", "rose", null)
        lib.saveWord(WordDraft(text = "outra"))
        assertTrue(a.categoryDao().findByName("Vazia") != null)
    }

    @Test fun `tipos de relacao renomear excluir e reatribuir`() = runTest {
        val lib = LibraryRepository(a)
        val org = OrganizerRepository(a)
        val x = lib.quickAdd("x", null); val y = lib.quickAdd("y", null); val z = lib.quickAdd("z", null)
        org.saveRelationType(null, "Rima")
        val rima = a.relationTypeDao().getAll().first { it.label == "Rima" }.key
        lib.addRelation(x, y, rima, null)
        lib.addRelation(x, z, RelationType.SOUND.key, null)
        lib.addRelation(x, y, RelationType.SOUND.key, null)
        org.saveRelationType(RelationType.SOUND.key, "Som")
        assertEquals("Som", a.relationTypeDao().getAll().first { it.key == "sound" }.label)
        // Reatribuir "Rima" a "Som": x–y já existe como Som, então a duplicata é descartada sem erro.
        org.deleteRelationType(rima, reassignTo = RelationType.SOUND.key)
        val all = a.relationDao().getAll()
        assertEquals(2, all.size)
        assertTrue(all.all { it.type == "sound" })
        assertFalse(a.relationTypeDao().getAll().any { it.key == rima })
    }

    @Test fun `ordem dos capitulos vale para o livro`() = runTest {
        val lib = LibraryRepository(a)
        val org = OrganizerRepository(a)
        val c1 = lib.saveCollection(null, "Primeira", null, "moss", null)
        lib.saveCollection(null, "Segunda", null, "moss", null)
        org.moveCollection(c1, +1)
        val chapters = BookAssembler.chapters(a.collectionDao().getAll(), emptyList(), includeLoose = false)
        assertEquals(listOf("Segunda", "Primeira"), chapters.map { it.name })
    }

    // ------------------------------------------------------------------ backup v3

    @Test fun `backup v3 leva categorias tipos ordem e preferencias`() = runTest {
        val lib = LibraryRepository(a)
        val org = OrganizerRepository(a)
        SampleLibrary.install(lib)
        org.saveCategory(null, "Sem palavras ainda", "rose", "fern")
        org.saveRelationType(null, "Eco")
        val eco = a.relationTypeDao().getAll().first { it.label == "Eco" }.key
        val words = a.wordDao().getAll()
        lib.addRelation(words[0].id, words[5].id, eco, "nota")
        org.saveRelationType(RelationType.THEME.key, "Tema comum")
        val galês = lib.addLanguage("Galês", "cy")
        org.moveLanguage(galês, -50)
        val cols = a.collectionDao().getAll()
        if (cols.size > 1) org.moveCollection(cols.first().id, +1)

        val prefs = FakeSettings(mapOf("theme" to "kraft", "book_title" to "Meu herbário"))
        val src = BackupManager(a, dir, "t", settings = prefs)
        val json = src.exportJson()
        assertTrue(json.contains("\"revision\": $BACKUP_REVISION"))

        val restoredPrefs = FakeSettings()
        val dst = BackupManager(b, dir, "t", settings = restoredPrefs)
        val pv = dst.preview(json).getOrThrow()
        assertEquals(2, pv.settingsCount)
        val report = dst.apply(pv, ImportMode.REPLACE, restoreSettings = true)
        assertEquals(2, report.settings)
        assertEquals("kraft", restoredPrefs.values["theme"])

        val cat = b.categoryDao().findByName("Sem palavras ainda")!!
        assertEquals("rose", cat.colorKey); assertEquals("fern", cat.symbolKey)
        val types = b.relationTypeDao().getAll()
        assertTrue(types.any { it.key == eco && it.label == "Eco" })
        assertEquals("Tema comum", types.first { it.key == "theme" }.label)
        val ecoRel = b.relationDao().getAll().single { it.type == eco }
        assertEquals("nota", ecoRel.note)
        assertEquals(a.collectionDao().getAll().map { it.name }, b.collectionDao().getAll().map { it.name })
        assertEquals(a.languageDao().getAll().map { it.name }, b.languageDao().getAll().map { it.name })
        assertEquals("Galês", b.languageDao().getAll().first().name)
    }

    @Test fun `preferencias nao sao restauradas sem pedir`() = runTest {
        LibraryRepository(a).quickAdd("x", null)
        val json = BackupManager(a, dir, "t", settings = FakeSettings(mapOf("theme" to "kraft"))).exportJson()
        val target = FakeSettings(mapOf("theme" to "oliva"))
        val r = BackupManager(b, dir, "t", settings = target).apply(BackupCodec.decode(json).let { (it as DecodeResult.Success).backup }, ImportMode.MERGE_SKIP)
        assertEquals(0, r.settings)
        assertEquals("oliva", target.values["theme"])
    }

    @Test fun `mesclar mantendo nao sobrescreve rotulos e cores locais`() = runTest {
        val la = LibraryRepository(a); val oa = OrganizerRepository(a)
        la.saveWord(WordDraft(text = "um", categories = listOf("Mar")))
        oa.saveCategory(a.categoryDao().findByName("Mar")!!.id, "Mar", "sea", null)
        oa.saveRelationType(RelationType.MEANING.key, "Sentido (do arquivo)")
        val json = BackupManager(a, dir, "t").exportJson()

        val lb = LibraryRepository(b); val ob = OrganizerRepository(b)
        lb.saveWord(WordDraft(text = "dois", categories = listOf("mar")))
        ob.saveCategory(b.categoryDao().findByName("mar")!!.id, "mar", "rose", "fern")
        BackupManager(b, dir, "t").apply(BackupCodec.decode(json).let { (it as DecodeResult.Success).backup }, ImportMode.MERGE_SKIP)
        assertEquals("rose", b.categoryDao().findByName("mar")!!.colorKey)
        assertEquals("Significado", b.relationTypeDao().getAll().first { it.key == "meaning" }.label)
    }

    // ------------------------------------------------------------------ compatibilidade

    @Test fun `arquivo da versao 1_0 sem revisao continua legivel`() = runTest {
        val v1 = """
            {"format":"solomus-backup","version":1,"exportedAt":1700000000000,
             "languages":[{"name":"Grego","code":"el"}],
             "words":[{"uid":"a","text":"metanoia","language":"Grego","originalScript":"μετάνοια","categories":["Ideias"]},
                      {"uid":"b","text":"kairos","language":"Grego"}],
             "relations":[{"a":"a","b":"b","type":"tipo-que-nao-existe"}]}
        """.trimIndent()
        val d = BackupCodec.decode(v1) as DecodeResult.Success
        assertEquals(0, d.backup.revision)
        assertEquals(RelationType.PERSONAL.key, d.backup.relations.single().type)
        val r = BackupManager(b, dir, "t").apply(d.backup, ImportMode.REPLACE)
        assertEquals(2, r.added)
        // Os tipos de relação embutidos continuam lá: um backup antigo não os apaga.
        assertEquals(RelationType.entries.size, b.relationTypeDao().getAll().size)
        assertEquals("μετάνοια", b.wordDao().findByText("metanoia").single().originalScript)
    }

    @Test fun `revisao futura com campos desconhecidos e aceita, versao futura e recusada`() {
        val newer = """{"format":"solomus-backup","version":2,"revision":9,"campoNovo":{"x":1},"words":[{"text":"a","outroCampo":true}]}"""
        assertTrue(BackupCodec.decode(newer) is DecodeResult.Success)
        val incompatible = """{"format":"solomus-backup","version":3,"words":[]}"""
        assertTrue(BackupCodec.decode(incompatible) is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("""{"format":"outro","version":2}""") is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("""{"format":"solomus-backup","version":0}""") is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("não é json") is DecodeResult.Failure)
        assertTrue(BackupCodec.decode("") is DecodeResult.Failure)
    }

    @Test fun `zip invalido truncado ou sem backup e recusado sem tocar a biblioteca`() = runTest {
        LibraryRepository(b).quickAdd("intacta", null)
        val m = BackupManager(b, dir, "t")
        val notZip = m.previewStream(ByteArrayInputStream("PK\u0003\u0004lixo".toByteArray()))
        assertTrue(notZip.isFailure)
        val empty = ByteArrayOutputStream().also { java.util.zip.ZipOutputStream(it).use { z -> z.putNextEntry(java.util.zip.ZipEntry("outro.txt")); z.write(1) } }
        assertTrue(m.previewStream(ByteArrayInputStream(empty.toByteArray())).isFailure)
        val full = ByteArrayOutputStream().also { BackupManager(a, dir, "t").exportZip(it) }.toByteArray()
        assertTrue(m.previewStream(ByteArrayInputStream(full.copyOf(full.size / 2))).isFailure)
        assertEquals(1, b.wordDao().count())
    }

    // ------------------------------------------------------------------ falha no meio da restauração

    @Test fun `restauracao interrompida nao altera a biblioteca`() = runTest {
        SampleLibrary.install(LibraryRepository(a))
        val json = BackupManager(a, dir, "t").exportJson()

        val lb = LibraryRepository(b)
        lb.saveWord(WordDraft(text = "minha palavra", categories = listOf("minha categoria")))
        OrganizerRepository(b).saveRelationType(null, "Meu tipo")
        val before = b.wordDao().getAllFull().map { it.word.text to it.categories.map { c -> c.name } }
        val typesBefore = b.relationTypeDao().getAll()

        val m = BackupManager(b, dir, "t")
        m.onWordApplied = { n -> if (n == 3) throw IllegalStateException("falha simulada") }
        for (mode in ImportMode.entries) {
            try {
                m.apply(m.preview(json).getOrThrow(), mode)
                fail("deveria falhar")
            } catch (e: IllegalStateException) {
                assertEquals("falha simulada", e.message)
            }
            assertEquals(before, b.wordDao().getAllFull().map { it.word.text to it.categories.map { c -> c.name } })
            assertEquals(typesBefore, b.relationTypeDao().getAll())
        }
        // A cópia de segurança do modo "substituir" foi feita antes de tentar.
        assertTrue(m.listSafetyCopies().isNotEmpty())
    }

    // ------------------------------------------------------------------ volume

    @Test fun `biblioteca grande exporta importa e filtra em tempo razoavel`() = runTest {
        val lib = LibraryRepository(a)
        val lang = lib.addLanguage("Latim", "la")
        val col = lib.saveCollection(null, "Grande", null, "moss", null)
        repeat(3000) { i ->
            lib.saveWord(
                WordDraft(
                    text = "verbum$i", languageId = if (i % 2 == 0) lang else null,
                    definition = "**definição** número $i com um texto um pouco mais longo para pesar",
                    categories = listOf("cat${i % 12}"), collectionIds = if (i % 3 == 0) setOf(col) else emptySet(),
                ),
            )
        }
        var t = System.nanoTime()
        val json = BackupManager(a, dir, "t").exportJson()
        val exportMs = (System.nanoTime() - t) / 1_000_000
        t = System.nanoTime()
        val m = BackupManager(b, dir, "t")
        val r = m.apply(m.preview(json).getOrThrow(), ImportMode.REPLACE)
        val importMs = (System.nanoTime() - t) / 1_000_000
        assertEquals(3000, r.added)
        assertEquals(12, b.categoryDao().getAll().size)
        assertEquals(1000, b.wordDao().getAllFull().count { w -> w.collections.isNotEmpty() })

        val index = LibraryFilter.index(b.wordDao().getAllFull())
        t = System.nanoTime()
        repeat(20) { LibraryFilter.apply(index, LibraryQuery(text = "numero 29")) }
        val filterMs = (System.nanoTime() - t) / 1_000_000 / 20
        val hits = LibraryFilter.apply(index, LibraryQuery(text = "verbum2999"))
        assertEquals("verbum2999", hits.first().word.text)
        println("3000 palavras: exportar ${exportMs}ms, importar ${importMs}ms, busca ${filterMs}ms")
        assertTrue("busca lenta: $filterMs ms", filterMs < 300)
    }

    // ------------------------------------------------------------------ árabe e outras escritas

    @Test fun `arabe da direita para a esquerda e preservado e encontrado`() = runTest {
        val lib = LibraryRepository(a)
        val ar = a.languageDao().findByName("Árabe")?.id ?: lib.addLanguage("Árabe", "ar")
        val id = lib.saveWord(
            WordDraft(text = "kitāb", languageId = ar, originalScript = "كِتَاب", transliteration = "kitāb", ipa = "kiˈtaːb", translation = "livro"),
        )
        val w = a.wordDao().getFull(id)!!
        assertEquals("كِتَاب", w.headword)
        assertEquals("kitāb", w.romanization)
        val index = LibraryFilter.index(a.wordDao().getAllFull())
        assertEquals(id, LibraryFilter.apply(index, LibraryQuery(text = "كتاب")).single().word.id) // sem harakat
        assertEquals(id, LibraryFilter.apply(index, LibraryQuery(text = "kitab")).single().word.id) // sem mácron

        val json = BackupManager(a, dir, "t").exportJson()
        BackupManager(b, dir, "t").apply(BackupCodec.decode(json).let { (it as DecodeResult.Success).backup }, ImportMode.REPLACE)
        val back = b.wordDao().getAllFull().single()
        assertEquals("كِتَاب", back.word.originalScript)
        assertEquals("kiˈtaːb", back.word.ipa)
    }
}
