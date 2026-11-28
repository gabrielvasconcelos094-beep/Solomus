package com.solomus.app.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.solomus.app.data.settings.ThemeKey
import com.solomus.app.domain.LanguageNames
import com.solomus.app.ui.components.Botanical
import com.solomus.app.util.Dates
import java.io.File
import java.io.FileOutputStream

data class ShareCardContent(
    val word: String,
    val language: String?,
    /** Linha abaixo do título: a transliteração (ver WordDisplay). */
    val originalScript: String?,
    val ipa: String?,
    val definition: String?,
    val translation: String?,
    val catalogLabel: String?,
    /** Quando verdadeiro, o cartão traz uma tradução ou significado breve. */
    val includeDefinition: Boolean,
    val languageCode: String? = null,
    val collectedAt: Long? = null,
    val artSeed: Long = 0,
    val imageFile: String? = null,
    val imageCaption: String? = null,
)

/**
 * Cartão em imagem (1080×1350): uma página de caderno concisa — a palavra em destaque,
 * o idioma, a grafia original e, no máximo, uma tradução ou significado breve.
 * A ficha completa fica para o PDF (ver [WordPdfRenderer]).
 */
class ShareCardRenderer(private val context: Context, private val images: com.solomus.app.data.images.ImageStore? = null) {

    fun render(content: ShareCardContent, theme: ThemeKey): Bitmap {
        val w = 1080
        val h = 1350
        val k = PrintKit(context, theme)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val marginX = 120f
        k.drawPage(canvas, w.toFloat(), h.toFloat(), dotStep = 54f, marginX = marginX, grain = 9000)

        // Fita adesiva prendendo o cartão
        k.drawTape(canvas, w / 2f, 64f, 230f, 62f, -3f)

        val left = marginX + 70f
        val right = w - 90f
        val avail = (right - left).toInt()

        // Cabeçalho
        canvas.drawText("SOLOMUS", left, 190f, k.paint(k.sans, 26f, k.faint, 0.3f))
        canvas.drawText("caderno de palavras", left, 236f, k.paint(k.hand, 40f, k.secondary))
        content.catalogLabel?.let {
            val p = k.paint(k.hand, 46f, k.faint)
            val label = it.replace("Nº ", "nº ")
            canvas.save(); canvas.rotate(4f, right, 200f)
            canvas.drawText(label, right - p.measureText(label), 210f, p)
            canvas.restore()
        }

        // Idioma: selo + nome + endônimo
        var y = 470f
        content.language?.let { name ->
            val code = LanguageNames.mark(content.languageCode, name)
            val sealW = k.drawSeal(canvas, code, left, y, 28f)
            val lp = k.paint(k.sans, 28f, k.secondary, 0.22f)
            canvas.drawText(name.uppercase(), left + sealW + 22f, y, lp)
            LanguageNames.endonym(content.languageCode)?.takeIf { !it.equals(name, true) }?.let { endo ->
                canvas.drawText(endo, left + sealW + 22f + lp.measureText(name.uppercase()) + 22f, y, k.paint(k.italic, 40f, k.soft))
            }
            y += 40f
        }

        // A palavra: ajusta-se à largura, nunca quebra no meio
        val wordPaint = k.paint(k.display, 200f, k.ink)
        while (wordPaint.textSize > 70f && wordPaint.measureText(content.word) > avail) wordPaint.textSize -= 4f
        val wordLayout = k.layout(content.word, wordPaint, avail, maxLines = 3, spacing = 0.95f)
        canvas.save(); canvas.translate(left, y); wordLayout.draw(canvas); canvas.restore()
        y += wordLayout.height + 20f

        val script = listOfNotNull(content.originalScript).joinToString()
        if (script.isNotBlank()) {
            val l = k.layout(script, k.paint(k.italic, 64f, k.soft), avail, 2)
            canvas.save(); canvas.translate(left, y); l.draw(canvas); canvas.restore()
            y += l.height + 10f
        }
        content.ipa?.let {
            canvas.drawText("/${it.trim('/', '[', ']')}/", left, y + 44f, k.paint(k.mono, 36f, k.accent))
            y += 70f
        }
        k.drawHandLine(canvas, left, y + 30f, 180f, k.secondary, 5f)
        y += 90f

        // Significado breve (nunca a definição inteira)
        if (content.includeDefinition) {
            val brief = content.translation?.let { briefOf(it, 80) } ?: briefOf(com.solomus.app.domain.RichText.plain(content.definition))
            brief?.let {
                val l = k.layout("“$it”", k.paint(k.italic, 58f, k.ink), (avail * 0.82f).toInt(), 3)
                canvas.save(); canvas.translate(left, y); l.draw(canvas); canvas.restore()
            }
        }

        // Ilustração e assinatura
        val photo = content.imageFile?.let { images?.load(it, 900) }
        if (photo != null) {
            // A fotografia da palavra, como uma Polaroid presa no canto do cartão.
            val pw = 330f
            val pad = pw * 0.055f
            val ratio = (photo.height.toFloat() / photo.width).coerceIn(0.5f, 1.6f)
            val imgH = (pw - 2 * pad) * ratio
            val ph = pad + imgH + pw * 0.2f
            val px = w - pw - 80f
            val py = h - ph - 150f
            canvas.save()
            canvas.rotate(3f, px + pw / 2, py + ph / 2)
            canvas.drawRect(px + 4f, py + 6f, px + pw + 4f, py + ph + 6f, android.graphics.Paint().apply { color = 0x26000000 })
            canvas.drawRect(px, py, px + pw, py + ph, android.graphics.Paint().apply { color = 0xFFFBFAF5.toInt() })
            canvas.drawBitmap(photo, null, android.graphics.RectF(px + pad, py + pad, px + pw - pad, py + pad + imgH), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            content.imageCaption?.takeIf { it.isNotBlank() }?.let {
                val cp = k.paint(k.hand, 30f, 0xFF2C3340.toInt())
                val text = android.text.TextUtils.ellipsize(it, cp, pw - 2 * pad, android.text.TextUtils.TruncateAt.END).toString()
                canvas.drawText(text, px + pw / 2 - cp.measureText(text) / 2, py + pad + imgH + pw * 0.13f, cp)
            }
            canvas.restore()
            k.drawTape(canvas, px + pw / 2, py + 4f, 120f, 34f, 6f)
        } else {
            k.drawArt(canvas, Botanical.forSeed(content.artSeed), w - 400, h - 470, 330, alpha = 235)
        }
        val foot = h - 110f
        content.collectedAt?.let {
            val p = k.paint(k.hand, 42f, k.soft)
            canvas.save(); canvas.rotate(-2f, left, foot)
            canvas.drawText("recolhida em ${Dates.long(it)}", left, foot, p)
            canvas.restore()
        }
        canvas.drawText("solomus", left, foot + 52f, k.paint(k.sans, 22f, k.faint, 0.35f))
        return bitmap
    }

    /** Salva o cartão no cache compartilhável e devolve o arquivo. */
    fun saveToCache(bitmap: Bitmap, name: String): File {
        val file = File(sharedDir(context), "solomus-${safeName(name)}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }
}

internal fun sharedDir(context: Context): File {
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
    return dir
}

internal fun safeName(name: String) = name.replace("[^\\p{L}\\p{N}_-]+".toRegex(), "_").take(40).ifBlank { "palavra" }
