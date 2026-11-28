package com.solomus.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solomus.app.data.backup.BackupManager
import com.solomus.app.data.backup.ImportMode
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.repo.LibraryRepository
import com.solomus.app.data.repo.SampleLibrary
import com.solomus.app.domain.WordDraft
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BackupManagerTest {
    private lateinit var source: SolomusDatabase
    private lateinit var target: SolomusDatabase
    private lateinit var dir: File

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        source = SolomusDatabase.build(ctx, inMemory = true)
        target = SolomusDatabase.build(ctx, inMemory = true)
        dir = File(ctx.cacheDir, "backup-test").apply { deleteRecursively(); mkdirs() }
    }

    @After fun tearDown() {
        source.close(); target.close()
    }

    @Test fun `exportar e restaurar reproduz a biblioteca`() = runTest {
        val repo = LibraryRepository(source)
        SampleLibrary.install(repo)
        repo.addLanguage("Galês", "cy")
        val json = BackupManager(source, dir, "test").exportJson()

        val manager = BackupManager(target, dir, "test")
        val preview = manager.preview(json).getOrThrow()
        assertEquals(6, preview.totalWords)
        assertEquals(6, preview.newWords)
        val report = manager.apply(preview.backup, ImportMode.REPLACE)
        assertEquals(6, report.added)

        val restored = target.wordDao().getAllFull()
        val komorebi = restored.first { it.word.text == "Komorebi" }
        assertEquals("木漏れ日", komorebi.word.originalScript)
        assertEquals("Japonês", komorebi.language?.name)
        assertEquals(listOf("Palavras da natureza"), komorebi.collections.map { it.name })
        assertEquals(3, target.relationDao().getAll().size)
        assertTrue(target.languageDao().getAll().any { it.name == "Galês" })
    }

    @Test fun `mesclar trata duplicadas`() = runTest {
        val src = LibraryRepository(source)
        src.saveWord(WordDraft(text = "Saudade", definition = "do arquivo"))
        src.quickAdd("Hiraeth", null)
        val json = BackupManager(source, dir, "t").exportJson()

        val tgt = LibraryRepository(target)
        tgt.saveWord(WordDraft(text = "saudade", definition = "minha"))
        val manager = BackupManager(target, dir, "t")
        val pv = manager.preview(json).getOrThrow()
        assertEquals(listOf("Saudade"), pv.duplicates)

        val skip = manager.apply(pv.backup, ImportMode.MERGE_SKIP)
        assertEquals(1, skip.added); assertEquals(1, skip.skipped)
        assertEquals("minha", target.wordDao().findByText("saudade").single().definition)

        val update = manager.apply(manager.preview(json).getOrThrow().backup, ImportMode.MERGE_UPDATE)
        assertEquals(0, update.added); assertEquals(2, update.updated)
        assertEquals("do arquivo", target.wordDao().findByText("saudade").single().definition)
        assertEquals(2, target.wordDao().count())
    }

    @Test fun `arquivo invalido nao altera a biblioteca`() = runTest {
        LibraryRepository(target).quickAdd("Petrichor", null)
        val manager = BackupManager(target, dir, "t")
        assertTrue(manager.preview("{\"format\":\"solomus-backup\",\"words\":[{\"semtexto\":1}]}").isFailure)
        assertTrue(manager.preview("lixo").isFailure)
        assertEquals(1, target.wordDao().count())
    }

    @Test fun `substituir cria copia de seguranca`() = runTest {
        LibraryRepository(target).quickAdd("Petrichor", null)
        val manager = BackupManager(target, dir, "t")
        val empty = manager.preview("{\"format\":\"solomus-backup\",\"version\":1}").getOrThrow()
        manager.apply(empty.backup, ImportMode.REPLACE)
        assertEquals(0, target.wordDao().count())
        val copy = manager.listSafetyCopies().single()
        val restore = manager.preview(copy.file.readText()).getOrThrow()
        manager.apply(restore.backup, ImportMode.REPLACE)
        assertEquals(listOf("Petrichor"), target.wordDao().getAll().map { it.text })
    }

    @Test fun `csv contem cabecalho e uma linha por palavra`() = runTest {
        LibraryRepository(source).saveWord(WordDraft(text = "Komorebi", definition = "luz, folhas"))
        val csv = BackupManager(source, dir, "t").exportCsv()
        val lines = csv.trimEnd().split("\r\n")
        assertEquals(2, lines.size)
        assertTrue(lines[1].startsWith("Komorebi,"))
        assertTrue(lines[1].contains("\"luz, folhas\""))
    }
}
