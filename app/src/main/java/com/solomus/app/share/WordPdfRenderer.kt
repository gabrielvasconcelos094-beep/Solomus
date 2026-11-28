package com.solomus.app.share

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.RelatedWordRow
import com.solomus.app.data.db.WordFull
import com.solomus.app.data.settings.ThemeKey
import com.solomus.app.domain.LanguageNames
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.Roman
import com.solomus.app.domain.catalogNumber
import com.solomus.app.ui.components.Botanical
import com.solomus.app.util.Dates
import java.io.File
import java.io.FileOutputStream

/**
 * Ficha completa em PDF (A5), diagramada como página de caderno: margem dupla, cabeçalho corrente,
 * seções com versalete, anotação pessoal manuscrita, carimbo de data e paginação automática.
 * Também gera o catálogo de uma coleção inteira.
 */
class WordPdfRenderer(private val context: Context) {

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

    /** Fábrica do destino; os testes substituem por um destino em bitmaps. */
    var sinkFactory: () -> PageSink = { PdfSink() }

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

    /** Escreve páginas em sequência, quebrando parágrafos linha a linha quando necessário. */
    private inner class Pager(val k: PrintKit, val runningHead: String, val runningRight: String?) {
        private val sink = sinkFactory()
        private var open = false
        private var number = 0
        lateinit var canvas: Canvas
        var y = TOP

        fun newPage() {
            finishPage()
            number++
            canvas = sink.begin(number, W, H)
            open = true
            k.drawPage(canvas, W.toFloat(), H.toFloat(), dotStep = 14f, marginX = MARGIN_X, grain = 1600)
            canvas.drawText(runningHead.uppercase(), LEFT, 34f, k.paint(k.sans, 6.2f, k.faint, 0.3f))
            runningRight?.let {
                val p2 = k.paint(k.mono, 7f, k.faint)
                canvas.drawText(it, RIGHT - p2.measureText(it), 34f, p2)
            }
            val r = Paint().apply { color = k.rule; strokeWidth = 0.5f }
            canvas.drawLine(LEFT, 40f, RIGHT, 40f, r)
            y = TOP
        }

        private fun finishPage() {
            if (!open) return
            val foot = k.paint(k.sans, 6f, k.faint, 0.3f)
            val label = "solomus · p. $number"
            canvas.drawText(label, RIGHT - foot.measureText(label), H - 26f, foot)
            sink.end()
            open = false
        }

        fun ensure(height: Float) {
            if (y + height > BOTTOM) newPage()
        }

        /** Desenha um parágrafo; quebra de página entre linhas. [decorate] desenha algo ao lado de cada linha. */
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

        fun label(text: String) {
            // Reserva espaço para o rótulo e ao menos duas linhas: nunca deixa um título órfão no pé da página.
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
            return sink.finish(file)
        }
    }

    // ------------------------------------------------------------------ ficha

    fun renderWord(item: WordFull, relations: List<RelatedWordRow>, number: Int?, theme: ThemeKey): File {
        val k = PrintKit(context, theme)
        val w = item.word
        val pager = Pager(k, "Solomus · caderno de palavras", number?.let { catalogNumber(it) })
        pager.newPage()
        val c = { pager.canvas }

        // Ilustração no canto superior direito da primeira página
        k.drawArt(c(), Botanical.forSeed(w.id), (RIGHT - 92).toInt(), 46, 96, alpha = 225)

        // Idioma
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

        // A palavra
        val avail = width - 70
        val wp = k.paint(k.display, 48f, k.ink)
        while (wp.textSize > 22f && wp.measureText(w.text) > avail) wp.textSize -= 1f
        pager.paragraph(k.layout(w.text, wp, avail, spacing = 0.95f))
        val script = listOfNotNull(w.originalScript, w.transliteration?.let { "($it)" }).joinToString("   ")
        if (script.isNotBlank()) {
            pager.y += 2f
            pager.paragraph(k.layout(script, k.paint(k.italic, 15f, k.soft), avail))
        }
        w.ipa?.let {
            pager.y += 4f
            pager.paragraph(k.layout("/${it.trim('/', '[', ']')}/", k.paint(k.mono, 9.5f, k.accent), avail))
        }
        k.drawHandLine(c(), LEFT, pager.y + 8f, 54f, k.secondary, 1.3f)
        pager.y += 18f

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
                    RelationType.fromKey(r.type).label.lowercase() + " — " + r.word.text + (r.note?.let { " ($it)" } ?: "")
                },
                k.paint(k.body, 10.5f, k.ink),
            )
        }

        // Etiqueta de registro com carimbo de data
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
            c().save(); c().translate(LEFT + 78f, ly); vl.draw(c()); c().restore()
            ly += maxOf(14f, vl.height.toFloat() + 3f)
        }
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.faint; strokeWidth = 0.6f }
        c().drawRect(LEFT, boxTop, LEFT + 250f, ly + 6f, box)
        drawStamp(k, c(), RIGHT - 46f, boxTop + 40f, 36f, Dates.short(w.createdAt))
        pager.y = ly + 20f

        return pager.finish(File(sharedDir(context), "solomus-${safeName(w.text)}.pdf"))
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

    // ------------------------------------------------------------------ coleção

    fun renderCollection(
        collection: CollectionEntity,
        chapter: Int,
        words: List<WordFull>,
        numbers: Map<Long, Int>,
        theme: ThemeKey,
    ): File {
        val k = PrintKit(context, theme)
        val pager = Pager(k, "Solomus · ${collection.name}", null)
        pager.newPage()
        // Capa
        k.drawArt(pager.canvas, Botanical.forSeed(collection.id + 3), (W / 2 - 75), 90, 150)
        pager.y = 270f
        val center = { text: String, p: TextPaint ->
            val l = k.layout(text, p, width)
            pager.canvas.save()
            pager.canvas.translate(LEFT, pager.y)
            // centraliza cada linha manualmente
            for (i in 0 until l.lineCount) {
                val lw = l.getLineWidth(i)
                pager.canvas.save(); pager.canvas.translate((width - lw) / 2 - l.getLineLeft(i), 0f)
                pager.canvas.clipRect(l.getLineLeft(i), l.getLineTop(i).toFloat(), l.getLineRight(i), l.getLineBottom(i).toFloat())
                l.draw(pager.canvas); pager.canvas.restore()
            }
            pager.canvas.restore()
            pager.y += l.height
        }
        center("CAPÍTULO ${Roman.of(chapter.coerceAtLeast(1))}", k.paint(k.sans, 7.5f, k.secondary, 0.3f))
        pager.y += 10f
        center(collection.name, k.paint(k.display, 34f, k.ink))
        collection.description?.let { pager.y += 8f; center(it, k.paint(k.italic, 13f, k.soft)) }
        pager.y += 16f
        center("${words.size} ${if (words.size == 1) "palavra" else "palavras"} · desde ${Dates.long(collection.createdAt)}", k.paint(k.hand, 13f, k.soft))

        pager.newPage()
        words.sortedBy { it.word.text.lowercase() }.forEach { item ->
            val w = item.word
            pager.ensure(70f)
            pager.y += 10f
            val head = k.paint(k.display, 22f, k.ink)
            pager.canvas.drawText(w.text, LEFT, pager.y + 20f, head)
            numbers[w.id]?.let {
                val np = k.paint(k.mono, 7f, k.faint)
                val t = catalogNumber(it)
                pager.canvas.drawText(t, RIGHT - np.measureText(t), pager.y + 18f, np)
            }
            pager.y += 28f
            val meta = listOfNotNull(item.language?.name, w.originalScript, w.ipa?.let { "/${it.trim('/', '[', ']')}/" }).joinToString("  ·  ")
            if (meta.isNotBlank()) pager.paragraph(k.layout(meta, k.paint(k.italic, 11.5f, k.soft), width))
            w.translation?.let { pager.y += 3f; pager.paragraph(k.layout(it, k.paint(k.italic, 13f, k.ink), width)) }
            w.definition?.let { pager.y += 3f; pager.paragraph(k.layout(k.rich(it, 10.2f), k.paint(k.body, 10.2f, k.ink), width, spacing = 1.15f)) }
            w.note?.let { pager.y += 4f; pager.paragraph(k.layout(it, k.paint(k.hand, 13f, k.accent), width)) }
            pager.y += 10f
            pager.ensure(10f)
            k.drawHandLine(pager.canvas, LEFT + width / 2f - 20f, pager.y, 40f, k.rule, 1f)
            pager.y += 6f
        }
        return pager.finish(File(sharedDir(context), "solomus-colecao-${safeName(collection.name)}.pdf"))
    }
}
