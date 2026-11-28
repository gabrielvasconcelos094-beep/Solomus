package com.solomus.app.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.solomus.app.R
import com.solomus.app.data.settings.ThemeKey
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

data class ShareCardContent(
    val word: String,
    val language: String?,
    val originalScript: String?,
    val ipa: String?,
    val definition: String?,
    val translation: String?,
    val catalogLabel: String?,
    val includeDefinition: Boolean,
)

/**
 * Gera um cartão de herbário (1080×1350) com a identidade do Solomus: papel, ramo botânico,
 * palavra em Cormorant, etiqueta de catalogação. Tudo desenhado localmente.
 */
class ShareCardRenderer(private val context: Context) {

    private data class CardColors(val paper: Int, val ink: Int, val soft: Int, val accent: Int, val ornament: Int, val rule: Int)

    private fun colorsFor(theme: ThemeKey) = when (theme) {
        ThemeKey.HERBARIO -> CardColors(0xFFF3EEE2.toInt(), 0xFF2B2E24.toInt(), 0xFF6A6F5C.toInt(), 0xFF5E6E4E.toInt(), 0xFF8A9A74.toInt(), 0xFFCFC8B2.toInt())
        ThemeKey.PAPEL -> CardColors(0xFFEFE4CC.toInt(), 0xFF3B2E22.toInt(), 0xFF7D6A54.toInt(), 0xFF8A5F3C.toInt(), 0xFFA88A62.toInt(), 0xFFD2BF9C.toInt())
        ThemeKey.OLIVA -> CardColors(0xFFF2EEDF.toInt(), 0xFF2F2F1E.toInt(), 0xFF6E6A4C.toInt(), 0xFF6B6B2E.toInt(), 0xFF8E8C52.toInt(), 0xFFD5CDB0.toInt())
        ThemeKey.TERRACOTA -> CardColors(0xFFF5EDE3.toInt(), 0xFF3A2A22.toInt(), 0xFF83675A.toInt(), 0xFFA4553A.toInt(), 0xFFC07A5C.toInt(), 0xFFE0CDBE.toInt())
        ThemeKey.EDITORIAL -> CardColors(0xFFF6F5F1.toInt(), 0xFF1E1E1C.toInt(), 0xFF6B6A64.toInt(), 0xFF8A3B33.toInt(), 0xFF9C9A92.toInt(), 0xFFDAD8D0.toInt())
        ThemeKey.NOTURNO -> CardColors(0xFF1C211B.toInt(), 0xFFEAE4D2.toInt(), 0xFFA9A68F.toInt(), 0xFFB3C196.toInt(), 0xFF7F8E6C.toInt(), 0xFF3A4236.toInt())
    }

    private fun font(id: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback

    fun render(content: ShareCardContent, theme: ThemeKey): Bitmap {
        val w = 1080
        val h = 1350
        val c = colorsFor(theme)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(c.paper)
        drawGrain(canvas, w, h, c.ink)

        val margin = 96f
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.rule; strokeWidth = 2f }
        // Moldura de folha de herbário
        canvas.drawRect(RectF(48f, 48f, w - 48f, h - 48f), Paint(rulePaint).apply { style = Paint.Style.STROKE })

        // Ramo botânico no canto superior direito
        ContextCompat.getDrawable(context, R.drawable.botanical_sprig)?.mutate()?.let { d ->
            d.colorFilter = PorterDuffColorFilter(c.ornament, PorterDuff.Mode.SRC_IN)
            d.setBounds(w - 420, 80, w - 80, 500)
            d.alpha = 210
            d.draw(canvas)
        }

        val serif = font(R.font.cormorant_semibold, Typeface.SERIF)
        val serifItalic = font(R.font.cormorant_italic, Typeface.create(Typeface.SERIF, Typeface.ITALIC))
        val body = font(R.font.ebgaramond_regular, Typeface.SERIF)
        val sans = font(R.font.inter_medium, Typeface.SANS_SERIF)
        val mono = font(R.font.jetbrains_mono_regular, Typeface.MONOSPACE)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sans; textSize = 28f; color = c.soft; letterSpacing = 0.22f
        }
        canvas.drawText("SOLOMUS · HERBÁRIO DE PALAVRAS", margin, 150f, labelPaint)
        content.catalogLabel?.let {
            canvas.drawText(it, margin, 200f, TextPaint(labelPaint).apply { typeface = mono; letterSpacing = 0.05f; color = c.accent })
        }

        // Palavra: tamanho ajustado à largura disponível
        val wordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = serif; color = c.ink }
        val available = w - margin * 2
        var size = 190f
        wordPaint.textSize = size
        while (size > 70f && wordPaint.measureText(content.word) > available) {
            size -= 6f; wordPaint.textSize = size
        }
        val wordLayout = staticLayout(content.word, wordPaint, available.toInt(), maxLines = 3)
        var y = 560f - wordLayout.height / 2f
        canvas.save(); canvas.translate(margin, y); wordLayout.draw(canvas); canvas.restore()
        y += wordLayout.height + 36f

        val metaLine = listOfNotNull(content.language, content.originalScript).joinToString("  ·  ")
        if (metaLine.isNotBlank()) {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = serifItalic; textSize = 52f; color = c.soft }
            val l = staticLayout(metaLine, p, available.toInt(), 2)
            canvas.save(); canvas.translate(margin, y); l.draw(canvas); canvas.restore()
            y += l.height + 16f
        }
        content.ipa?.let {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = mono; textSize = 38f; color = c.accent }
            canvas.drawText("/${it.trim('/', '[', ']')}/", margin, y + 40f, p)
            y += 72f
        }

        if (content.includeDefinition && (content.definition != null || content.translation != null)) {
            y += 30f
            canvas.drawLine(margin, y, margin + 160f, y, Paint(rulePaint).apply { color = c.ornament; strokeWidth = 3f })
            y += 56f
            val text = buildString {
                content.translation?.let { append(it) }
                if (content.translation != null && content.definition != null) append(" — ")
                content.definition?.let { append(it) }
            }
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = body; textSize = 44f; color = c.ink }
            val maxLines = ((h - 240f - y) / (p.fontSpacing * 1.1f)).toInt().coerceIn(1, 8)
            val l = staticLayout(text, p, available.toInt(), maxLines)
            canvas.save(); canvas.translate(margin, y); l.draw(canvas); canvas.restore()
        }

        // Etiqueta de rodapé
        val footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = serifItalic; textSize = 34f; color = c.soft }
        canvas.drawLine(margin, h - 170f, w - margin, h - 170f, rulePaint)
        canvas.drawText("recolhida no caderno de palavras", margin, h - 110f, footer)
        return bitmap
    }

    private fun staticLayout(text: String, paint: TextPaint, width: Int, maxLines: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.05f)
            .setMaxLines(maxLines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()

    /** Grão de papel muito sutil, determinístico. */
    private fun drawGrain(canvas: Canvas, w: Int, h: Int, ink: Int) {
        val random = Random(42)
        val paint = Paint().apply { color = ink }
        repeat(9000) {
            paint.alpha = random.nextInt(4, 14)
            canvas.drawPoint(random.nextFloat() * w, random.nextFloat() * h, paint)
        }
        paint.color = Color.TRANSPARENT
    }

    /** Salva o cartão no cache compartilhável e devolve o arquivo. */
    fun saveToCache(bitmap: Bitmap, name: String): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
        val safe = name.replace("[^\\p{L}\\p{N}_-]+".toRegex(), "_").take(40).ifBlank { "palavra" }
        val file = File(dir, "solomus-$safe.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }
}
