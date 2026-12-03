package com.solomus.app.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.RelatedWordRow
import com.solomus.app.data.db.WordEntity
import com.solomus.app.data.db.WordFull
import com.solomus.app.data.images.ImageStore
import com.solomus.app.data.settings.ThemeKey
import com.solomus.app.domain.ImageFrame
import com.solomus.app.domain.LanguageNames
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.Roman
import com.solomus.app.domain.WordDisplay
import com.solomus.app.domain.catalogNumber
import com.solomus.app.domain.headword
import com.solomus.app.domain.romanization
import com.solomus.app.ui.components.Botanical
import com.solomus.app.ui.theme.CollectionColors
import com.solomus.app.util.Dates
import java.io.File
import java.io.FileOutputStream

/** Opções do livro (todas as coleções reunidas) ou do catálogo de uma coleção. */
data class BookSpec(
    val title: String,
    val subtitle: String? = null,
    val signature: String? = null,
    val theme: ThemeKey = ThemeKey.CADERNO,
    val includeCover: Boolean = true,
    val includeToc: Boolean = true,
    val onePerPage: Boolean = false,
    val includeGallery: Boolean = true,
)

/** Um capítulo do livro: uma coleção (ou as palavras fora de coleções). */
data class BookChapter(
    val name: String,
    val description: String?,
    val colorKey: String?,
    val symbolKey: String?,
    val words: List<WordFull>,
)

/**
 * Diagramação editorial em A5: ficha de uma palavra, catálogo de uma coleção e livro de todas as coleções.
 *
 * O livro é composto em duas passagens: a primeira, “a seco” (sem gerar arquivo), descobre em que página
 * começa cada capítulo e cada palavra; a segunda escreve o PDF com o sumário já numerado.
 */
class WordPdfRenderer(private val context: Context, private val images: ImageStore? = null) {

    /** Destino das páginas: um PDF em produção; bitmaps nos testes de captura. */
    interface PageSink {
        fun begin(number: Int, width: Int, height: Int): Canvas
        fun end()
        fun finish(file: File): File
    }

    class PdfSink : PageSink {
        private val doc = PdfDocument()
        private var page: PdfDocument.Page? = null
        override fun begin(number: Int, width: Int, height: Int): Canvas =
            doc.startPage(PdfDocument.PageInfo.Builder(width, height, number).create()).also { page = it }.canvas
        override fun end() { page?.let { doc.finishPage(it) }; page = null }
        override fun finish(file: File): File {
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            return file
        }
    }

    /** Passagem “a seco”: grava em Picture e descarta (só mede). */
    private class DrySink : PageSink {
        private var picture: Picture? = null
        override fun begin(number: Int, width: Int, height: Int): Canvas = Picture().also { picture = it }.beginRecording(width, height)
        override fun end() { picture?.endRecording(); picture = null }
        override fun finish(file: File): File = file
    }

    /** Fábrica do destino; os testes substituem por um destino em bitmaps. */
    var sinkFactory: () -> PageSink = { PdfSink() }

    /** Páginas da última composição (âncora → página), útil para testes do sumário. */
    var lastAnchors: Map<String, Int> = emptyMap()
        private set
    var lastPageCount: Int = 0
        private set

    /** Verdadeiro quando a composição final caiu nas mesmas páginas medidas na 1ª passagem (sumário correto). */
    var lastTocConsistent: Boolean = true
        private set

    private companion object {
        const val W = 420 // A5 em pontos
        const val H = 595
        const val MARGIN_X = 46f
        const val LEFT = 64f
        const val RIGHT = 382f
        const val TOP = 62f
        const val BOTTOM = 548f
    }

    private val width = (RIGHT - LEFT).toInt()
    private var typeLabels: Map<String, String> = emptyMap()

    // ================================================================== paginação

    private inner class Pager(val k: PrintKit, private val sink: PageSink, val dry: Boolean = false) {
        var number = 0
            private set
        private var open = false
        private var plain = false
        lateinit var canvas: Canvas
        var y = TOP
        var runningHead: String = "Solomus · caderno de palavras"
        var runningRight: String? = null
        val anchors = mutableMapOf<String, Int>()

        /** Nova página. [plain]: sem cabeçalho/rodapé/margem (capas e aberturas de capítulo). */
        fun newPage(plain: Boolean = false) {
            finishPage()
            number++
            canvas = sink.begin(number, W, H)
            open = true
            this.plain = plain
            k.drawPage(canvas, W.toFloat(), H.toFloat(), dotStep = 14f, marginX = if (plain) null else MARGIN_X, grain = 1600)
            if (!plain) {
                canvas.drawText(runningHead.uppercase(), LEFT, 34f, k.paint(k.sans, 6.2f, k.faint, 0.3f))
                runningRight?.let {
                    val p2 = k.paint(k.mono, 7f, k.faint)
                    canvas.drawText(it, RIGHT - p2.measureText(it), 34f, p2)
                }
                canvas.drawLine(LEFT, 40f, RIGHT, 40f, Paint().apply { color = k.rule; strokeWidth = 0.5f })
            }
            y = TOP
        }

        fun finishPage() {
            if (!open) return
            if (!plain) {
                val foot = k.paint(k.hand, 11f, k.faint)
                val label = "— $number —"
                canvas.drawText(label, W / 2f - foot.measureText(label) / 2, H - 24f, foot)
            }
            sink.end()
            open = false
        }

        fun mark(anchor: String) { anchors[anchor] = number }

        fun room() = BOTTOM - y

        fun ensure(height: Float) { if (y + height > BOTTOM) newPage() }

        /** Parágrafo com quebra de página entre linhas; [decorate] desenha algo ao lado de cada linha. */
        fun paragraph(layout: StaticLayout, x: Float = LEFT, decorate: ((Canvas, Float, Float) -> Unit)? = null) {
            for (i in 0 until layout.lineCount) {
                val top = layout.getLineTop(i).toFloat()
                val bottom = layout.getLineBottom(i).toFloat()
                ensure(bottom - top)
                canvas.save()
                canvas.translate(x, y - top)
                canvas.clipRect(-4f, top, layout.width + 4f, bottom)
                layout.draw(canvas)
                canvas.restore()
                decorate?.invoke(canvas, y, y + bottom - top)
                y += bottom - top
            }
        }

        fun drawLayout(layout: StaticLayout, x: Float, top: Float) {
            canvas.save(); canvas.translate(x, top); layout.draw(canvas); canvas.restore()
        }

        fun label(text: String) {
            // Reserva espaço para o rótulo e ao menos duas linhas: nunca um título órfão no pé da página.
            ensure(62f)
            y += 14f
            val p = k.paint(k.sans, 6.6f, k.secondary, 0.28f)
            canvas.drawText(text.uppercase(), LEFT, y + 6f, p)
            val start = LEFT + p.measureText(text.uppercase()) + 8f
            canvas.drawLine(start, y + 4f, RIGHT, y + 4f, Paint().apply { color = k.rule; strokeWidth = 0.5f })
            y += 14f
        }

        fun finish(file: File): File {
            finishPage()
            lastAnchors = anchors.toMap()
            lastPageCount = number
            return sink.finish(file)
        }
    }

    /**
     * A imagem de uma palavra, para desenhar. Na passagem de medição não decodifica nada: usa as
     * dimensões gravadas no banco e um bitmap mínimo com a mesma proporção (o layout depende só dela).
     * Assim um livro com muitas fotos decodifica cada uma uma única vez.
     */
    private fun photoOf(pager: Pager, w: WordEntity): Bitmap? {
        val file = w.imageFile ?: return null
        val store = images ?: return null
        if (!pager.dry) return store.load(file, 1200)
        if (!store.exists(file)) return null
        val (iw, ih) = if ((w.imageWidth ?: 0) > 0 && (w.imageHeight ?: 0) > 0) w.imageWidth!! to w.imageHeight!!
            else ImageStore.probe(store.file(file)) ?: return null
        val ratio = ih.toFloat() / iw
        return placeholders.getOrPut((ratio * 1000).toInt()) {
            Bitmap.createBitmap(100, (100 * ratio).toInt().coerceAtLeast(1), Bitmap.Config.ALPHA_8)
        }
    }

    private val placeholders = HashMap<Int, Bitmap>()

    // ================================================================== ficha individual

    fun renderWord(item: WordFull, relations: List<RelatedWordRow>, number: Int?, theme: ThemeKey, typeLabels: Map<String, String> = emptyMap()): File {
        this.typeLabels = typeLabels
        val k = PrintKit(context, theme)
        val pager = Pager(k, sinkFactory())
        pager.runningRight = number?.let { catalogNumber(it) }
        pager.newPage()
        drawFicha(pager, k, item, relations, number, withRegister = true)
        return pager.finish(File(sharedDir(context), "solomus-${safeName(item.headword)}.pdf"))
    }

    /** Ficha completa de uma palavra a partir da posição atual (usada também no modo “uma por página”). */
    private fun drawFicha(pager: Pager, k: PrintKit, item: WordFull, relations: List<RelatedWordRow>, number: Int?, withRegister: Boolean) {
        val w = item.word
        val c = { pager.canvas }
        val image = photoOf(pager, w)
        if (image == null) k.drawArt(c(), Botanical.forSeed(w.id), (RIGHT - 92).toInt(), (pager.y - 16).toInt(), 96, alpha = 225)

        item.language?.let { lang ->
            val code = LanguageNames.mark(lang.code, lang.name)
            val sw = k.drawSeal(c(), code, LEFT, pager.y + 10f, 7.5f)
            val lp = k.paint(k.sans, 7.5f, k.secondary, 0.22f)
            c().drawText(lang.name.uppercase(), LEFT + sw + 7f, pager.y + 10f, lp)
            LanguageNames.endonym(lang.code)?.takeIf { !it.equals(lang.name, true) }?.let {
                c().drawText(it, LEFT + sw + 7f + lp.measureText(lang.name.uppercase()) + 7f, pager.y + 10f, k.paint(k.italic, 10.5f, k.soft))
            }
            pager.y += 22f
        }
        val avail = width - 70
        val wp = k.paint(k.display, 48f, k.ink)
        while (wp.textSize > 22f && wp.measureText(item.headword) > avail) wp.textSize -= 1f
        pager.paragraph(k.layout(item.headword, wp, avail, spacing = 0.95f))
        item.romanization?.let {
            pager.y += 2f
            pager.paragraph(k.layout(it, k.paint(k.italic, 15f, k.soft), avail))
        }
        w.ipa?.let {
            pager.y += 4f
            pager.paragraph(k.layout("/${it.trim('/', '[', ']')}/", k.paint(k.mono, 9.5f, k.accent), avail))
        }
        k.drawHandLine(c(), LEFT, pager.y + 8f, 54f, k.secondary, 1.3f)
        pager.y += 18f

        if (image != null) {
            val frame = ImageFrame.fromKey(w.imageStyle)
            val imgW = if (frame == ImageFrame.POLAROID) 190f else 220f
            val h = measureFramed(image, imgW, frame)
            pager.ensure(h + 16f)
            drawFramed(k, c(), image, (LEFT + RIGHT) / 2 - imgW / 2, pager.y + 8f, imgW, frame, w.imageCaption, rotation = -1.6f)
            pager.y += h + 22f
        }

        fun section(title: String, text: CharSequence, paint: TextPaint, quoteRule: Boolean = false) {
            pager.label(title)
            val x = if (quoteRule) LEFT + 10f else LEFT
            val layout = k.layout(text, paint, (RIGHT - x).toInt(), spacing = 1.18f)
            val rule = Paint().apply { color = k.wash; strokeWidth = 1.4f }
            pager.paragraph(layout, x, if (quoteRule) { cv, t, b -> cv.drawLine(LEFT + 1f, t + 1f, LEFT + 1f, b - 1f, rule) } else null)
        }
        w.translation?.let { section("Tradução", it, k.paint(k.italic, 16f, k.ink)) }
        w.definition?.let { section("Definição", k.rich(it, 10.8f), k.paint(k.body, 10.8f, k.ink)) }
        w.example?.let { section("Exemplo", "“$it”", k.paint(k.bodyItalic, 10.8f, k.ink), quoteRule = true) }
        if (w.foundSentence != null || w.source != null) {
            val text = buildString {
                w.foundSentence?.let { append("“").append(it).append("”") }
                w.source?.let { if (isNotEmpty()) append("\n"); append("— ").append(it) }
            }
            section("Onde foi encontrada", text, k.paint(k.bodyItalic, 10.8f, k.ink), quoteRule = true)
        }
        w.note?.let { section("Anotação pessoal", it, k.paint(k.hand, 15f, k.accent)) }
        if (item.categories.isNotEmpty()) section("Categorias", item.categories.joinToString("  ·  ") { it.name }, k.paint(k.body, 10.5f, k.soft))
        if (item.collections.isNotEmpty()) section("Coleções", item.collections.joinToString("  ·  ") { it.name }, k.paint(k.italic, 13f, k.soft))
        if (relations.isNotEmpty()) {
            section(
                "Relações",
                relations.joinToString("\n") { r ->
                    (typeLabels[r.type] ?: RelationType.fromKey(r.type).label).lowercase() + " — " + r.word.headword + (r.note?.let { " ($it)" } ?: "")
                },
                k.paint(k.body, 10.5f, k.ink),
            )
        }
        if (!withRegister) return
        pager.ensure(110f)
        pager.y += 22f
        val boxTop = pager.y
        val lines = buildList {
            add("Recolhida em" to Dates.long(w.createdAt))
            if (w.updatedAt - w.createdAt > 60_000) add("Revista em" to Dates.long(w.updatedAt))
            number?.let { add("Catálogo" to catalogNumber(it)) }
            w.source?.let { add("Procedência" to it) }
        }
        val lp = k.paint(k.sans, 7f, k.faint, 0.05f)
        val vp = k.paint(k.bodyItalic, 10f, k.ink)
        var ly = boxTop + 22f
        c().drawText("REGISTRO", LEFT + 10f, boxTop + 12f, k.paint(k.sans, 6.2f, k.ink, 0.3f))
        lines.forEach { (l, v) ->
            c().drawText(l, LEFT + 10f, ly + 8f, lp)
            val vl = k.layout(v, vp, 150, 2)
            pager.drawLayout(vl, LEFT + 78f, ly)
            ly += maxOf(14f, vl.height.toFloat() + 3f)
        }
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.faint; strokeWidth = 0.6f }
        c().drawRect(LEFT, boxTop, LEFT + 250f, ly + 6f, box)
        drawStamp(k, c(), RIGHT - 46f, boxTop + 40f, 36f, Dates.short(w.createdAt))
        pager.y = ly + 20f
    }

    private fun drawStamp(k: PrintKit, canvas: Canvas, cx: Float, cy: Float, r: Float, date: String) {
        canvas.save()
        canvas.rotate(-10f, cx, cy)
        val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.secondary; alpha = 200; strokeWidth = 1f }
        canvas.drawCircle(cx, cy, r, s)
        s.strokeWidth = 0.5f
        canvas.drawCircle(cx, cy, r - 3f, s)
        canvas.drawLine(cx - r * 0.85f, cy - r * 0.32f, cx + r * 0.85f, cy - r * 0.32f, s)
        canvas.drawLine(cx - r * 0.85f, cy + r * 0.32f, cx + r * 0.85f, cy + r * 0.32f, s)
        fun centered(t: String, p: TextPaint, y: Float) = canvas.drawText(t, cx - p.measureText(t) / 2, y, p)
        centered("RECOLHIDA", k.paint(k.sans, 5f, k.secondary, 0.2f), cy - r * 0.5f)
        centered(date, k.paint(k.hand, 11f, k.secondary), cy + 4f)
        centered("SOLOMUS", k.paint(k.sans, 5f, k.secondary, 0.2f), cy + r * 0.62f)
        canvas.restore()
    }

    // ================================================================== imagens

    private fun measureFramed(bmp: Bitmap, w: Float, frame: ImageFrame): Float {
        val ratio = (bmp.height.toFloat() / bmp.width).coerceIn(0.4f, 2.2f)
        return when (frame) {
            ImageFrame.POLAROID -> { val pad = w * 0.055f; pad + (w - 2 * pad) * ratio + w * 0.2f }
            ImageFrame.PLATE -> 14f + (w - 14f) * ratio + 22f
        }
    }

    /** Polaroid (borda clara, margem inferior maior, legenda à mão, fita) ou Prancha (moldura fina, “fig.”). */
    private fun drawFramed(k: PrintKit, canvas: Canvas, bmp: Bitmap, x: Float, y: Float, w: Float, frame: ImageFrame, caption: String?, rotation: Float) {
        val ratio = (bmp.height.toFloat() / bmp.width).coerceIn(0.4f, 2.2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        when (frame) {
            ImageFrame.POLAROID -> {
                val pad = w * 0.055f
                val imgH = (w - 2 * pad) * ratio
                val h = pad + imgH + w * 0.2f
                canvas.save()
                canvas.rotate(rotation, x + w / 2, y + h / 2)
                canvas.drawRect(x + 1.5f, y + 2.5f, x + w + 1.5f, y + h + 2.5f, Paint().apply { color = 0x22000000 })
                canvas.drawRect(x, y, x + w, y + h, Paint().apply { color = 0xFFFBFAF5.toInt() })
                canvas.drawBitmap(bmp, null, RectF(x + pad, y + pad, x + w - pad, y + pad + imgH), paint)
                caption?.takeIf { it.isNotBlank() }?.let {
                    val cp = k.paint(k.hand, (w * 0.075f).coerceIn(9f, 15f), 0xFF2C3340.toInt())
                    val text = TextUtilsEllipsize(it, cp, w - 2 * pad)
                    canvas.drawText(text, x + w / 2 - cp.measureText(text) / 2, y + pad + imgH + w * 0.13f, cp)
                }
                canvas.restore()
                k.drawTape(canvas, x + w / 2, y + 2f, w * 0.34f, 13f, rotation + 3f)
            }
            ImageFrame.PLATE -> {
                val imgW = w - 14f
                val imgH = imgW * ratio
                val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.faint; strokeWidth = 0.6f }
                canvas.drawRect(x, y, x + w, y + imgH + 14f, box)
                box.color = k.rule
                canvas.drawRect(x + 3f, y + 3f, x + w - 3f, y + imgH + 11f, box)
                canvas.drawBitmap(bmp, null, RectF(x + 7f, y + 7f, x + 7f + imgW, y + 7f + imgH), paint)
                caption?.takeIf { it.isNotBlank() }?.let {
                    val cp = k.paint(k.sans, 6.4f, k.soft, 0.2f)
                    val text = TextUtilsEllipsize("FIG. — ${it.uppercase()}", cp, w)
                    canvas.drawText(text, x + w / 2 - cp.measureText(text) / 2, y + imgH + 28f, cp)
                }
            }
        }
    }

    private fun TextUtilsEllipsize(text: String, paint: TextPaint, width: Float): String =
        android.text.TextUtils.ellipsize(text, paint, width, android.text.TextUtils.TruncateAt.END).toString()

    // ================================================================== livro e catálogo

    /** Catálogo de uma coleção: capa da coleção, sumário das palavras, verbetes e pranchas. */
    fun renderCollection(collection: CollectionEntity, chapter: Int, words: List<WordFull>, numbers: Map<Long, Int>, theme: ThemeKey): File {
        val spec = BookSpec(title = collection.name, subtitle = collection.description, theme = theme)
        val ch = BookChapter(collection.name, collection.description, collection.colorKey, collection.symbolKey, words)
        return compose(spec, listOf(ch), numbers, single = true, chapterOffset = chapter.coerceAtLeast(1) - 1,
            file = File(sharedDir(context), "solomus-colecao-${safeName(collection.name)}.pdf"))
    }

    /** Livro com todas as coleções: capa, sumário geral, capítulos, pranchas e colofão. */
    fun renderBook(spec: BookSpec, chapters: List<BookChapter>, numbers: Map<Long, Int>): File =
        compose(spec, chapters, numbers, single = false, chapterOffset = 0, file = File(sharedDir(context), "solomus-livro-${safeName(spec.title)}.pdf"))

    private fun compose(spec: BookSpec, chapters: List<BookChapter>, numbers: Map<Long, Int>, single: Boolean, chapterOffset: Int, file: File): File {
        // 1ª passagem: mede as páginas (sumário com números provisórios de mesma largura).
        val dry = Pager(PrintKit(context, spec.theme), DrySink(), dry = true)
        layout(dry, spec, chapters, numbers, single, chapterOffset, pages = emptyMap())
        dry.finishPage()
        val pages = dry.anchors.toMap()
        // 2ª passagem: a composição real, com o sumário numerado.
        val real = Pager(PrintKit(context, spec.theme), sinkFactory())
        layout(real, spec, chapters, numbers, single, chapterOffset, pages)
        val out = real.finish(file)
        lastTocConsistent = real.anchors == pages
        return out
    }

    private fun layout(pager: Pager, spec: BookSpec, chapters: List<BookChapter>, numbers: Map<Long, Int>, single: Boolean, chapterOffset: Int, pages: Map<String, Int>) {
        val k = pager.k
        if (spec.includeCover) {
            if (single) {
                val ch = chapters.first()
                drawChapterOpener(pager, k, ch, chapterOffset + 1, standalone = true)
            } else {
                drawCover(pager, k, spec, chapters)
            }
        }
        if (spec.includeToc) drawToc(pager, k, spec, chapters, single, chapterOffset, pages)

        chapters.forEachIndexed { i, ch ->
            val n = chapterOffset + i + 1
            // A âncora é registrada depois de a página existir (o sumário aponta para a abertura do capítulo).
            if (!single) {
                drawChapterOpener(pager, k, ch, n, standalone = false)
                pager.mark("chapter-$i")
            }
            pager.runningHead = if (single) "Solomus · ${ch.name}" else "${spec.title} · ${ch.name}"
            val sorted = ch.words.sortedBy { it.headword.lowercase() }
            if (sorted.isEmpty()) {
                pager.newPage()
                pager.paragraph(k.layout("Capítulo ainda em branco.", k.paint(k.hand, 15f, k.soft), width))
                return@forEachIndexed
            }
            if (spec.onePerPage) {
                sorted.forEachIndexed { j, item ->
                    pager.runningRight = numbers[item.word.id]?.let { catalogNumber(it) }
                    pager.newPage()
                    if (single && j == 0) pager.mark("chapter-$i")
                    pager.mark("word-$i-${item.word.id}")
                    drawFicha(pager, k, item, emptyList(), numbers[item.word.id], withRegister = false)
                }
                pager.runningRight = null
            } else {
                pager.newPage()
                if (single) pager.mark("chapter-$i")
                sorted.forEach { item ->
                    drawEntry(pager, k, item, numbers[item.word.id]) { pager.mark("word-$i-${item.word.id}") }
                }
            }
            if (spec.includeGallery) drawGallery(pager, k, ch)
        }
        if (!single && spec.includeCover) drawColophon(pager, k, spec, chapters)
    }

    /** Capa do livro: título, subtítulo, assinatura e uma gravura. */
    private fun drawCover(pager: Pager, k: PrintKit, spec: BookSpec, chapters: List<BookChapter>) {
        pager.newPage(plain = true)
        val c = pager.canvas
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.ink; alpha = 110; strokeWidth = 0.7f }
        c.drawRect(28f, 28f, W - 28f, H - 28f, frame)
        frame.alpha = 60
        c.drawRect(33f, 33f, W - 33f, H - 33f, frame)
        center(c, "SOLOMUS · CADERNO DE PALAVRAS", k.paint(k.sans, 6.8f, k.faint, 0.32f), 78f)
        k.drawArt(c, Botanical.QUILL, W / 2 - 70, 120, 140)
        var y = 300f
        val tp = k.paint(k.display, 34f, k.ink)
        while (tp.textSize > 18f && tp.measureText(spec.title) > width + 20) tp.textSize -= 1f
        val tl = k.layout(spec.title, tp, width + 20, 3, 0.95f)
        y = centerLayout(c, tl, y)
        spec.subtitle?.takeIf { it.isNotBlank() }?.let {
            y += 8f
            y = centerLayout(c, k.layout(it, k.paint(k.italic, 14f, k.soft), width, 3), y)
        }
        k.drawHandLine(c, W / 2f - 26f, y + 14f, 52f, k.secondary, 1.3f)
        spec.signature?.takeIf { it.isNotBlank() }?.let {
            center(c, "palavras recolhidas por", k.paint(k.sans, 6.6f, k.faint, 0.2f), y + 46f)
            center(c, it, k.paint(k.hand, 17f, k.accent), y + 66f)
        }
        val words = chapters.flatMap { it.words }.distinctBy { it.word.id }
        val years = words.map { Dates.toLocalDate(it.word.createdAt).year }.ifEmpty { listOf(java.time.LocalDate.now().year) }
        val span = if (years.min() == years.max()) "${years.min()}" else "${years.min()}–${years.max()}"
        center(c, "${chapters.size} ${if (chapters.size == 1) "capítulo" else "capítulos"} · ${words.size} ${if (words.size == 1) "palavra" else "palavras"} · $span",
            k.paint(k.italic, 11f, k.soft), H - 70f)
    }

    /** Abertura de capítulo: tecido na cor da coleção, lombada e etiqueta com símbolo, número e nome. */
    private fun drawChapterOpener(pager: Pager, k: PrintKit, ch: BookChapter, number: Int, standalone: Boolean) {
        pager.newPage(plain = true)
        val c = pager.canvas
        val fill = CollectionColors.of(ch.colorKey).toArgb()
        val ink = CollectionColors.ink(ch.colorKey).toArgb()
        val onFill = CollectionColors.onFill(ch.colorKey).toArgb()
        val clothTop = 0f
        val clothBottom = H * 0.56f
        c.drawRect(0f, clothTop, W.toFloat(), clothBottom, Paint().apply { color = fill })
        // trama do tecido
        val r = kotlin.random.Random(number)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() }
        repeat(2600) { dot.alpha = r.nextInt(4, 16); c.drawPoint(r.nextFloat() * W, r.nextFloat() * clothBottom, dot) }
        // lombada pespontada
        c.drawRect(0f, clothTop, 26f, clothBottom, Paint().apply { color = 0x22000000 })
        val stitch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onFill; alpha = 140; strokeWidth = 0.8f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }
        c.drawLine(20f, 10f, 20f, clothBottom - 10f, stitch)
        // etiqueta de papel
        val lw = 230f
        val lh = 150f
        val lx = W / 2f - lw / 2 + 8f
        val ly = clothBottom / 2 - lh / 2 + 6f
        c.save()
        c.rotate(-1f, lx + lw / 2, ly + lh / 2)
        c.drawRect(lx + 1.5f, ly + 2.5f, lx + lw + 1.5f, ly + lh + 2.5f, Paint().apply { color = 0x26000000 })
        c.drawRect(lx, ly, lx + lw, ly + lh, Paint().apply { color = k.paper })
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = ink; alpha = 110; strokeWidth = 0.8f }
        c.drawRect(lx + 4f, ly + 4f, lx + lw - 4f, ly + lh - 4f, border)
        drawSymbol(k, c, ch.symbolKey, lx + lw / 2 - 15f, ly + 16f, 30f, ink)
        centerIn(c, "CAPÍTULO ${Roman.of(number)}", k.paint(k.sans, 7f, ink, 0.3f), lx + lw / 2, ly + 64f)
        val np = k.paint(k.display, 22f, k.ink)
        while (np.textSize > 12f && np.measureText(ch.name) > lw - 24) np.textSize -= 0.5f
        val nl = k.layout(ch.name, np, (lw - 24).toInt(), 2, 0.95f)
        drawCentered(c, nl, lx + 12f, ly + 74f, lw - 24)
        c.restore()
        // descrição e contagem, no papel abaixo do tecido
        var y = clothBottom + 46f
        ch.description?.takeIf { it.isNotBlank() }?.let {
            y = centerLayout(c, k.layout(it, k.paint(k.italic, 14f, k.soft), width, 5), y) + 12f
        }
        val count = "${ch.words.size} ${if (ch.words.size == 1) "palavra" else "palavras"}"
        center(c, count, k.paint(k.hand, 15f, k.secondary), y + 16f)
        if (standalone) center(c, "solomus · caderno de palavras", k.paint(k.sans, 6.4f, k.faint, 0.3f), H - 40f)
    }

    private fun drawSymbol(k: PrintKit, c: Canvas, key: String?, x: Float, y: Float, size: Float, color: Int) {
        val sym = com.solomus.app.ui.components.BotanicalSymbol.fromKey(key) ?: return
        androidx.core.content.ContextCompat.getDrawable(context, sym.res)?.mutate()?.let { d ->
            d.colorFilter = android.graphics.PorterDuffColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN)
            d.setBounds(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt())
            d.draw(c)
        }
    }

    /** Sumário: capítulos com numeração romana e, abaixo, as palavras — cada linha com sua página. */
    private fun drawToc(pager: Pager, k: PrintKit, spec: BookSpec, chapters: List<BookChapter>, single: Boolean, chapterOffset: Int, pages: Map<String, Int>) {
        pager.runningHead = if (single) "Solomus · ${chapters.first().name}" else spec.title
        pager.newPage()
        val c = { pager.canvas }
        c().drawText("Sumário", LEFT, pager.y + 26f, k.paint(k.display, 28f, k.ink))
        k.drawHandLine(c(), LEFT, pager.y + 36f, 46f, k.secondary, 1.2f)
        pager.y += 62f
        fun page(anchor: String) = pages[anchor]?.toString() ?: "00"
        fun leaderLine(text: String, paint: TextPaint, pageText: String, x: Float, numPaint: TextPaint, lineH: Float) {
            pager.ensure(lineH)
            val baseline = pager.y + lineH * 0.72f
            val maxW = RIGHT - x - 34f
            val shown = TextUtilsEllipsize(text, paint, maxW)
            c().drawText(shown, x, baseline, paint)
            val endX = x + paint.measureText(shown) + 6f
            val numW = numPaint.measureText(pageText)
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = k.faint }
            var dx = endX
            while (dx < RIGHT - numW - 6f) { c().drawCircle(dx, baseline - 2f, 0.55f, dot); dx += 3.6f }
            c().drawText(pageText, RIGHT - numW, baseline, numPaint)
            pager.y += lineH
        }
        chapters.forEachIndexed { i, ch ->
            if (!single) {
                pager.ensure(44f)
                pager.y += 6f
                val roman = Roman.of(chapterOffset + i + 1)
                c().drawText(roman, LEFT, pager.y + 13f, k.paint(k.italic, 12f, CollectionColors.ink(ch.colorKey).toArgb()))
                leaderLine(ch.name, k.paint(k.display, 13.5f, k.ink), page("chapter-$i"), LEFT + 26f, k.paint(k.mono, 8.5f, k.soft), 19f)
            }
            ch.words.sortedBy { it.headword.lowercase() }.forEach { item ->
                val label = item.headword + (item.romanization?.let { "  ($it)" } ?: "")
                leaderLine(label, k.paint(k.body, 9.8f, k.ink), page("word-$i-${item.word.id}"), LEFT + if (single) 0f else 26f, k.paint(k.mono, 7.5f, k.faint), 13.5f)
            }
            pager.y += 4f
        }
    }

    /**
     * Verbete compacto: título, identificação e o essencial. Com imagem, texto e foto ficam lado a lado
     * (a foto à direita); se o verbete for longo demais, a foto vai acima e o texto corre normalmente.
     */
    private fun drawEntry(pager: Pager, k: PrintKit, item: WordFull, number: Int?, onPlaced: () -> Unit) {
        val w = item.word
        val bmp = photoOf(pager, w)
        val frame = ImageFrame.fromKey(w.imageStyle)
        val imgW = 118f
        val textW = if (bmp != null) width - imgW.toInt() - 16 else width
        val blocks = buildList {
            val ident = WordDisplay.identification(item.language?.name, item.romanization)
            val metaLine = listOfNotNull(ident.ifBlank { null }, w.ipa?.let { "/${it.trim('/', '[', ']')}/" }).joinToString("  ·  ")
            if (metaLine.isNotBlank()) add(k.layout(metaLine, k.paint(k.italic, 11.5f, k.soft), textW))
            w.translation?.let { add(k.layout(it, k.paint(k.italic, 13f, k.ink), textW)) }
            w.definition?.let { add(k.layout(k.rich(it, 10.2f), k.paint(k.body, 10.2f, k.ink), textW, spacing = 1.15f)) }
            w.note?.let { add(k.layout(it, k.paint(k.hand, 13f, k.accent), textW)) }
        }
        val headH = 30f
        val textH = blocks.sumOf { it.height + 3 }.toFloat()
        val imgH = bmp?.let { measureFramed(it, imgW, frame) } ?: 0f
        val total = headH + maxOf(textH, imgH) + 16f
        val sideBySide = bmp != null && total <= BOTTOM - TOP
        pager.ensure(if (sideBySide) total else headH + 40f)
        onPlaced()
        pager.y += 8f
        val head = k.paint(k.display, 22f, k.ink)
        val title = TextUtilsEllipsize(item.headword, head, textW.toFloat())
        pager.canvas.drawText(title, LEFT, pager.y + 20f, head)
        number?.let {
            val np = k.paint(k.hand, 11f, k.faint)
            val t = "nº $it"
            pager.canvas.drawText(t, RIGHT - np.measureText(t), pager.y + 18f, np)
        }
        pager.y += headH - 4f
        if (sideBySide) {
            val top = pager.y
            drawFramed(k, pager.canvas, bmp!!, RIGHT - imgW, top + 4f, imgW, frame, w.imageCaption, rotation = if (w.id % 2 == 0L) 2f else -2f)
            var ty = top
            blocks.forEach { l -> pager.drawLayout(l, LEFT, ty); ty += l.height + 3 }
            pager.y = top + maxOf(textH, imgH + 8f)
        } else {
            if (bmp != null) {
                pager.ensure(imgH + 12f)
                drawFramed(k, pager.canvas, bmp, LEFT + 6f, pager.y + 6f, imgW + 40f, frame, w.imageCaption, rotation = -1.5f)
                pager.y += measureFramed(bmp, imgW + 40f, frame) + 14f
            }
            blocks.forEach { l -> pager.paragraph(l); pager.y += 3f }
        }
        pager.y += 8f
        pager.ensure(10f)
        k.drawHandLine(pager.canvas, LEFT + width / 2f - 20f, pager.y, 40f, k.rule, 1f)
        pager.y += 6f
    }

    /**
     * Prancha de descobertas: quando um capítulo reúne duas ou mais fotografias, elas ganham
     * uma página própria, como Polaroids presas num caderno de viagem (até quatro por página).
     */
    private fun drawGallery(pager: Pager, k: PrintKit, ch: BookChapter) {
        val photos = ch.words.filter { it.word.imageFile != null && ImageFrame.fromKey(it.word.imageStyle) == ImageFrame.POLAROID }
            .mapNotNull { item -> photoOf(pager, item.word)?.let { item to it } }
        if (photos.size < 2) return
        photos.chunked(4).forEach { group ->
            pager.newPage()
            center(pager.canvas, "pranchas · ${ch.name.lowercase()}", k.paint(k.hand, 15f, k.secondary), pager.y + 10f)
            // Composição conforme o número de fotos: em diagonal, em triângulo ou em quadro.
            val (slots, wPol) = when (group.size) {
                1 -> listOf(W / 2f - 95f to 130f) to 190f
                2 -> listOf(LEFT + 6f to 96f, LEFT + 132f to 300f) to 176f
                3 -> listOf(LEFT + 4f to 92f, LEFT + 166f to 140f, LEFT + 70f to 330f) to 148f
                else -> listOf(LEFT + 4f to 92f, LEFT + 168f to 110f, LEFT + 18f to 322f, LEFT + 176f to 300f) to 138f
            }
            group.forEachIndexed { i, (item, bmp) ->
                val (x, y) = slots[i]
                val caption = item.word.imageCaption?.takeIf { it.isNotBlank() } ?: item.headword
                drawFramed(k, pager.canvas, bmp, x, y, wPol, ImageFrame.POLAROID, caption, rotation = listOf(-3f, 2.5f, 1.5f, -2f)[i])
            }
        }
    }

    /** Colofão: a última página, como nos livros. */
    private fun drawColophon(pager: Pager, k: PrintKit, spec: BookSpec, chapters: List<BookChapter>) {
        pager.newPage(plain = true)
        val c = pager.canvas
        k.drawArt(c, Botanical.SPRIG, W / 2 - 40, 170, 80, alpha = 200)
        var y = 290f
        val text = "Este livro reúne ${chapters.size} ${if (chapters.size == 1) "coleção" else "coleções"} de palavras recolhidas " +
            "e foi composto no Solomus em ${Dates.long(System.currentTimeMillis())}, em Cormorant Garamond e EB Garamond."
        y = centerLayout(c, k.layout(text, k.paint(k.italic, 11.5f, k.soft), width - 40, 6), y)
        center(c, "solomus", k.paint(k.sans, 6.6f, k.faint, 0.35f), y + 30f)
    }

    // ------------------------------------------------------------------ utilidades de texto centralizado

    private fun center(c: Canvas, text: String, p: TextPaint, baseline: Float) =
        c.drawText(text, W / 2f - p.measureText(text) / 2, baseline, p)

    private fun centerIn(c: Canvas, text: String, p: TextPaint, cx: Float, baseline: Float) =
        c.drawText(text, cx - p.measureText(text) / 2, baseline, p)

    /** Desenha um StaticLayout centralizado na página, linha a linha; devolve o y final. */
    private fun centerLayout(c: Canvas, l: StaticLayout, top: Float): Float {
        drawCentered(c, l, (W - l.width) / 2f, top, l.width.toFloat())
        return top + l.height
    }

    private fun drawCentered(c: Canvas, l: StaticLayout, x: Float, top: Float, boxW: Float) {
        for (i in 0 until l.lineCount) {
            val lw = l.getLineWidth(i)
            c.save()
            c.translate(x + (boxW - lw) / 2 - l.getLineLeft(i), top)
            c.clipRect(l.getLineLeft(i), l.getLineTop(i).toFloat(), l.getLineRight(i), l.getLineBottom(i).toFloat())
            l.draw(c)
            c.restore()
        }
    }
}
