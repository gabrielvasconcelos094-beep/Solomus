package com.solomus.app.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solomus.app.TestData
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.images.ImageStore
import com.solomus.app.data.settings.ThemeKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Estrutura dos PDFs: capa, sumário com páginas corretas, capítulos, verbetes e pranchas. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BookPdfTest {
    private lateinit var ctx: Context
    private lateinit var images: ImageStore
    private lateinit var renderer: WordPdfRenderer
    private var pages = 0

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        images = ImageStore(File(ctx.cacheDir, "pdf-img").apply { deleteRecursively() })
        renderer = WordPdfRenderer(ctx, images)
        pages = 0
        renderer.sinkFactory = {
            object : WordPdfRenderer.PageSink {
                val bmp = Bitmap.createBitmap(420, 595, Bitmap.Config.ARGB_8888)
                override fun begin(number: Int, width: Int, height: Int): Canvas { pages++; return Canvas(bmp) }
                override fun end() = Unit
                override fun finish(file: File) = file
            }
        }
    }

    private fun photo(): String {
        val f = File(ctx.cacheDir, "p${System.nanoTime()}.jpg")
        f.outputStream().use { Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return images.adopt(f).file
    }

    private fun col(id: Long, name: String) = CollectionEntity(id, "c$id", name, "desc", "moss", "leaf", id)

    private fun wordsFor(c: CollectionEntity, from: Long, n: Int, withPhotos: Boolean) = (0 until n).map { i ->
        val w = TestData.word(from + i, "palavra${from + i}", definition = "Uma definição razoavelmente longa para ocupar algumas linhas no verbete. ".repeat(3), collections = listOf(c))
        if (withPhotos && i < 3) w.copy(word = w.word.copy(imageFile = photo(), imageWidth = 300, imageHeight = 200, imageStyle = "polaroid", imageCaption = "foto $i")) else w
    }

    @Test fun `livro com sumario aponta para as paginas reais`() {
        val a = col(1, "Natureza"); val b = col(2, "Sentimentos")
        val chapters = listOf(
            BookChapter(a.name, a.description, a.colorKey, a.symbolKey, wordsFor(a, 1, 14, withPhotos = true)),
            BookChapter(b.name, b.description, "rose", "moon", wordsFor(b, 100, 9, withPhotos = false)),
        )
        renderer.renderBook(BookSpec("Meu caderno", "palavras recolhidas", "Ana"), chapters, emptyMap())
        val anchors = renderer.lastAnchors
        assertTrue("sumário consistente com a composição", renderer.lastTocConsistent)
        assertEquals(pages, renderer.lastPageCount)
        // capa (1) + sumário (≥2) → capítulo I começa depois do sumário; capítulo II depois do I.
        val ch1 = anchors.getValue("chapter-0")
        val ch2 = anchors.getValue("chapter-1")
        assertTrue(ch1 >= 3)
        assertTrue(ch2 > ch1)
        // todas as palavras têm página, dentro do seu capítulo
        chapters[0].words.forEach { assertTrue(anchors.getValue("word-0-${it.word.id}") in (ch1 + 1) until ch2) }
        chapters[1].words.forEach { assertTrue(anchors.getValue("word-1-${it.word.id}") > ch2) }
    }

    @Test fun `opcoes alteram a estrutura`() {
        val a = col(1, "Natureza")
        val ch = listOf(BookChapter(a.name, null, a.colorKey, a.symbolKey, wordsFor(a, 1, 5, withPhotos = false)))
        renderer.renderBook(BookSpec("X", includeCover = false, includeToc = false, onePerPage = true), ch, emptyMap())
        // sem capa e sem sumário: abertura do capítulo é a página 1; uma palavra por página
        assertEquals(1, renderer.lastAnchors.getValue("chapter-0"))
        assertEquals(1 + 5, renderer.lastPageCount)
    }

    @Test fun `catalogo de uma colecao tem capa, sumario e verbetes`() {
        val a = col(1, "Natureza")
        renderer.renderCollection(a, 1, wordsFor(a, 1, 6, withPhotos = true), emptyMap(), ThemeKey.CADERNO)
        assertTrue(renderer.lastTocConsistent)
        assertTrue(renderer.lastAnchors.getValue("word-0-1") >= 3)
    }

    @Test fun `montagem dos capitulos inclui avulsas quando pedido`() {
        val a = col(1, "Natureza")
        val inA = TestData.word(1, "a", collections = listOf(a))
        val loose = TestData.word(2, "b")
        assertEquals(listOf("Natureza", BookAssembler.LOOSE_NAME), BookAssembler.chapters(listOf(a), listOf(inA, loose), true).map { it.name })
        assertEquals(listOf("Natureza"), BookAssembler.chapters(listOf(a), listOf(inA, loose), false).map { it.name })
    }
}
