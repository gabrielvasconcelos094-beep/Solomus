package com.solomus.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solomus.app.data.backup.BackupManager
import com.solomus.app.data.backup.ImportMode
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.images.ImageStore
import com.solomus.app.data.repo.LibraryRepository
import com.solomus.app.domain.ImageFrame
import com.solomus.app.domain.WordDraft
import com.solomus.app.domain.WordImage
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Backup completo (.zip) com imagens: dois “aparelhos” independentes (bancos e pastas de imagens). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageBackupTest {
    private lateinit var ctx: Context
    private lateinit var root: File
    private lateinit var dbA: SolomusDatabase
    private lateinit var dbB: SolomusDatabase
    private lateinit var imgA: ImageStore
    private lateinit var imgB: ImageStore

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        root = File(ctx.cacheDir, "img-test").apply { deleteRecursively(); mkdirs() }
        dbA = SolomusDatabase.build(ctx, inMemory = true)
        dbB = SolomusDatabase.build(ctx, inMemory = true)
        imgA = ImageStore(File(root, "a/images"))
        imgB = ImageStore(File(root, "b/images"))
    }

    @After fun tearDown() { dbA.close(); dbB.close() }

    private fun managerA() = BackupManager(dbA, File(root, "a/backups"), "t", imgA)
    private fun managerB() = BackupManager(dbB, File(root, "b/backups"), "t", imgB)

    /** Cria uma imagem real (JPEG) e a guarda no aparelho A. */
    private fun photo(w: Int, h: Int, color: Int): WordImage {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        val tmp = File(root, "tmp-${System.nanoTime()}.jpg")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val stored = imgA.adopt(tmp)
        return WordImage(stored.file, stored.width, stored.height, "luz da tarde", ImageFrame.POLAROID)
    }

    private suspend fun zipOfA(): ByteArray = ByteArrayOutputStream().also { managerA().exportZip(it) }.toByteArray()

    @Test fun `backup completo restaura imagens nas palavras certas`() = runTest {
        val repo = LibraryRepository(dbA, imgA)
        val komorebi = photo(800, 600, Color.GREEN)
        val petrichor = photo(300, 500, Color.BLUE)
        repo.saveWord(WordDraft(text = "Komorebi", image = komorebi))
        repo.saveWord(WordDraft(text = "Petrichor", image = petrichor))
        repo.saveWord(WordDraft(text = "Saudade"))
        val bytes = zipOfA()

        val pv = managerB().previewStream(ByteArrayInputStream(bytes)).getOrThrow()
        assertTrue(pv.isFullBackup)
        assertEquals(2, pv.imagesInFile)
        assertEquals(2, pv.imagesValid)
        val report = managerB().apply(pv, ImportMode.REPLACE)
        assertEquals(3, report.added)
        assertEquals(2, report.images)

        val restored = dbB.wordDao().getAll().associateBy { it.text }
        for ((word, original) in listOf("Komorebi" to komorebi, "Petrichor" to petrichor)) {
            val w = restored.getValue(word)
            assertNotNull(w.imageFile)
            assertTrue(imgB.exists(w.imageFile))
            assertEquals(original.width, w.imageWidth)
            assertEquals(original.height, w.imageHeight)
            assertEquals("luz da tarde", w.imageCaption)
            assertEquals("polaroid", w.imageStyle)
            assertArrayEquals(imgA.file(original.file).readBytes(), imgB.file(w.imageFile!!).readBytes())
        }
        assertNull(restored.getValue("Saudade").imageFile)
        assertFalse("a área temporária é apagada", pv.stagingDir!!.exists())
    }

    @Test fun `imagem corrompida ou ausente nao impede a restauracao`() = runTest {
        val repo = LibraryRepository(dbA, imgA)
        val a = photo(200, 200, Color.RED)
        val b = photo(200, 200, Color.YELLOW)
        repo.saveWord(WordDraft(text = "Alfa", image = a))
        repo.saveWord(WordDraft(text = "Beta", image = b))
        val original = zipOfA()
        // Reescreve o zip: imagem de Alfa adulterada, imagem de Beta removida.
        val tampered = ByteArrayOutputStream()
        ZipOutputStream(tampered).use { out ->
            ZipInputStream(ByteArrayInputStream(original)).use { zin ->
                while (true) {
                    val e = zin.nextEntry ?: break
                    val data = zin.readBytes()
                    when {
                        e.name.endsWith(b.file) -> Unit
                        e.name.endsWith(a.file) -> { out.putNextEntry(ZipEntry(e.name)); out.write(data.copyOf(data.size / 2)); out.closeEntry() }
                        else -> { out.putNextEntry(ZipEntry(e.name)); out.write(data); out.closeEntry() }
                    }
                }
            }
        }
        val pv = managerB().previewStream(ByteArrayInputStream(tampered.toByteArray())).getOrThrow()
        assertEquals(2, pv.imagesInFile)
        assertEquals(0, pv.imagesValid)
        assertEquals(2, pv.warnings.count { it.contains("imagem") })
        managerB().apply(pv, ImportMode.REPLACE)
        assertEquals(setOf("Alfa", "Beta"), dbB.wordDao().getAll().map { it.text }.toSet())
        assertTrue(dbB.wordDao().getAll().all { it.imageFile == null })
    }

    @Test fun `nomes perigosos no zip sao ignorados`() = runTest {
        LibraryRepository(dbA, imgA).saveWord(WordDraft(text = "Alfa", image = photo(50, 50, Color.GRAY)))
        val original = zipOfA()
        val evil = ByteArrayOutputStream()
        ZipOutputStream(evil).use { out ->
            ZipInputStream(ByteArrayInputStream(original)).use { zin ->
                while (true) {
                    val e = zin.nextEntry ?: break
                    out.putNextEntry(ZipEntry(e.name)); out.write(zin.readBytes()); out.closeEntry()
                }
            }
            out.putNextEntry(ZipEntry("images/../../escape.jpg")); out.write(byteArrayOf(1, 2, 3)); out.closeEntry()
        }
        val pv = managerB().previewStream(ByteArrayInputStream(evil.toByteArray())).getOrThrow()
        managerB().apply(pv, ImportMode.REPLACE)
        assertFalse(File(root, "escape.jpg").exists())
        assertFalse(File(root, "b/escape.jpg").exists())
        assertEquals(1, pv.imagesValid)
    }

    @Test fun `json somente texto nao apaga imagens existentes ao mesclar`() = runTest {
        val repoB = LibraryRepository(dbB, imgB)
        val tmp = File(root, "b.jpg")
        tmp.outputStream().use { Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val mine = imgB.adopt(tmp)
        repoB.saveWord(WordDraft(text = "Komorebi", image = WordImage(mine.file, mine.width, mine.height)))
        LibraryRepository(dbA, imgA).saveWord(WordDraft(text = "Komorebi", definition = "do arquivo"))
        val json = managerA().exportJson()
        val pv = managerB().preview(json).getOrThrow()
        assertFalse(pv.isFullBackup)
        managerB().apply(pv, ImportMode.MERGE_UPDATE)
        val w = dbB.wordDao().getAll().single()
        assertEquals("do arquivo", w.definition)
        assertEquals(mine.file, w.imageFile)
        assertTrue(imgB.exists(mine.file))
    }

    @Test fun `substituir apaga imagens antigas e cria copia de seguranca com imagens`() = runTest {
        val repoB = LibraryRepository(dbB, imgB)
        val tmp = File(root, "old.jpg")
        tmp.outputStream().use { Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val old = imgB.adopt(tmp)
        repoB.saveWord(WordDraft(text = "Antiga", image = WordImage(old.file, old.width, old.height)))
        LibraryRepository(dbA, imgA).saveWord(WordDraft(text = "Nova", image = photo(60, 60, Color.CYAN)))
        val pv = managerB().previewStream(ByteArrayInputStream(zipOfA())).getOrThrow()
        managerB().apply(pv, ImportMode.REPLACE)
        assertFalse("imagem antiga removida após o sucesso", imgB.exists(old.file))
        val copy = managerB().listSafetyCopies().single()
        assertTrue(copy.file.name.endsWith(".zip"))
        // A cópia de segurança restaura a palavra antiga com a imagem.
        val back = managerB().previewStream(copy.file.inputStream()).getOrThrow()
        assertEquals(1, back.imagesValid)
        managerB().apply(back, ImportMode.REPLACE)
        val restored = dbB.wordDao().getAll().single()
        assertEquals("Antiga", restored.text)
        assertTrue(imgB.exists(restored.imageFile))
    }

    @Test fun `excluir palavra e trocar imagem nao deixam arquivos orfaos`() = runTest {
        val repo = LibraryRepository(dbA, imgA)
        val first = photo(30, 30, Color.RED)
        val id = repo.saveWord(WordDraft(text = "Alfa", image = first))
        val second = photo(30, 30, Color.BLUE)
        repo.saveWord(repo.draftFor(id)!!.copy(image = second))
        assertFalse(imgA.exists(first.file))
        repo.deleteWord(id)
        assertFalse(imgA.exists(second.file))
    }
}
